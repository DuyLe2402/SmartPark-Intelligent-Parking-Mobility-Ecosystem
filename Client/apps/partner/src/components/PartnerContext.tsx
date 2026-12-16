"use client";

import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import {
  computeAvailableCapacity,
  formatShortVnTime,
  smartParkFetch,
  type ApiResult,
  type AuthLoginResponse,
  type LiveAssistedTopupResponse,
  type LiveCapabilitiesResponse,
  type LivePartnerDevice,
  type LivePartnerDevicesOverview,
  type LivePartnerFinanceOverview,
  type LivePartnerLot,
  type LivePartnerSession,
  type LivePartnerSupportTicket,
  type LiveResidentRoom,
  type LiveServicePlan,
  type LiveStaffMember,
  type PartnerRole,
  type SessionLifecycleState,
} from "@smartpark/ui";

export interface PartnerLot {
  id: string;
  name: string;
  capacity: number;
  present: number;
  held: number;
  mode: "Tự động" | "Bán tự động" | "Thủ công";
  lotType: string;
}

export interface PartnerSession {
  id: string;
  plate: string;
  customer: string;
  smartId: string;
  entryTime: string;
  fee: number;
  state: SessionLifecycleState;
  evidenceSaved: boolean;
  ticketQrCode: string;
  theftLocked: boolean;
  requiresSmartPassQr: boolean;
  exitQrVerified: boolean;
}

const DEV_PARTNER_ACCOUNTS: Record<PartnerRole, { identifier: string; password: string }> = {
  OWNER: { identifier: "owner.alpha@smartpark.local", password: "SmartPark@2026" },
  MANAGER: { identifier: "manager.alpha@smartpark.local", password: "SmartPark@2026" },
  GUARD: { identifier: "guard.alpha@smartpark.local", password: "SmartPark@2026" },
};

const LOT_TYPE_VI: Record<string, string> = {
  COMMERCIAL: "Thương mại",
  MINI_APARTMENT: "Chung cư mini",
  RESIDENTIAL: "Cư dân / Chung cư",
  OFFICE: "Văn phòng",
  PUBLIC: "Công cộng",
  HOUSEHOLD: "Hộ gia đình",
};

function mapApiModeToVi(mode: string): PartnerLot["mode"] {
  if (mode === "AUTOMATED") return "Tự động";
  if (mode === "SEMI_AUTOMATED") return "Bán tự động";
  return "Thủ công";
}

function mapViModeToApi(mode: PartnerLot["mode"]): "AUTOMATED" | "SEMI_AUTOMATED" | "MANUAL" {
  if (mode === "Tự động") return "AUTOMATED";
  if (mode === "Bán tự động") return "SEMI_AUTOMATED";
  return "MANUAL";
}

function mapApiSessionState(status: LivePartnerSession["status"]): SessionLifecycleState {
  if (status === "PAID") return "PAID_PENDING_EXIT";
  if (status === "COMPLETED") return "EXITED";
  if (status === "AWAITING_PAYMENT") return "AWAITING_PAYMENT";
  if (status === "EXCEPTION") return "EXCEPTION";
  return "ACTIVE";
}

export interface PartnerUserInfo {
  userId: string;
  smartId: string;
  fullName: string;
  grants: Array<{ role: PartnerRole; lotId: string | null }>;
}

interface PartnerStateValue {
  role: PartnerRole;
  setRole: (role: PartnerRole) => void;
  currentUser: PartnerUserInfo | null;
  backendConnected: boolean;
  lots: PartnerLot[];
  selectedLotId: string;
  setSelectedLotId: (id: string) => void;
  currentLot: PartnerLot;
  sessions: PartnerSession[];
  liveCapabilities: LiveCapabilitiesResponse | null;
  liveResidents: LiveResidentRoom[];
  liveServices: LiveServicePlan[];
  liveStaff: LiveStaffMember[];
  liveFinance: LivePartnerFinanceOverview | null;
  liveDevices: LivePartnerDevicesOverview | null;
  liveSupportTickets: LivePartnerSupportTicket[];
  offlineMode: boolean;
  setOfflineMode: (v: boolean) => void;
  offlineQueueCount: number;
  loginWithCredentials: (payload: {
    identifier: string;
    password: string;
  }) => Promise<{ ok: boolean; role?: PartnerRole; message: string }>;
  logoutPartner: () => Promise<void>;
  recordVehicleEntry: (plate: string, vehicleType: string) => { ok: boolean; message: string };
  markSessionPaid: (id: string) => { ok: boolean; message: string };
  confirmVehicleExited: (id: string) => { ok: boolean; message: string };
  markSessionPaidLive: (
    id: string,
    verification: { exitPlate: string; qrToken?: string; manualOverrideReason?: string }
  ) => Promise<{ ok: boolean; message: string }>;
  confirmVehicleExitedLive: (
    id: string,
    verification: { exitPlate: string; qrToken?: string; manualOverrideReason?: string }
  ) => Promise<{ ok: boolean; message: string }>;
  saveEvidence: (id: string) => void;
  updateLotOperatingMode: (lotId: string, mode: PartnerLot["mode"]) => void;
  updateCapabilitiesLive: (payload: {
    operatingMode: PartnerLot["mode"];
    uiPreset: "LITE" | "STANDARD" | "ADVANCED";
    capabilities: Record<string, boolean>;
    reason: string;
  }) => Promise<{ ok: boolean; message: string; newVersion?: number }>;
  createResidentLive: (payload: {
    roomCode: string;
    residentName: string;
    plate: string;
    vehicleType: string;
    monthlyFee: number;
  }) => Promise<{ ok: boolean; message: string }>;
  collectResidentFeeLive: (billingItemId: string) => Promise<{ ok: boolean; message: string }>;
  createServiceLive: (payload: {
    name: string;
    vehicleType: string;
    price: number;
    validDays: number;
  }) => Promise<{ ok: boolean; message: string }>;
  updateServiceLive: (
    planId: string,
    payload: { price?: number; active?: boolean }
  ) => Promise<{ ok: boolean; message: string }>;
  createStaffLive: (payload: {
    fullName: string;
    email: string;
    phone: string;
    role: "MANAGER" | "GUARD";
  }) => Promise<{ ok: boolean; message: string }>;
  updateStaffStatusLive: (
    roleGrantId: string,
    status: "ACTIVE" | "SUSPENDED"
  ) => Promise<{ ok: boolean; message: string }>;
  assistedTopupLive: (payload: {
    recipientSmartId: string;
    amount: number;
    note?: string;
  }) => Promise<{ ok: boolean; message: string; data?: LiveAssistedTopupResponse }>;
  performDeviceActionLive: (
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE",
    reason?: string
  ) => Promise<{ ok: boolean; message: string }>;
  createSupportTicketLive: (payload: {
    subject: string;
    message?: string;
  }) => Promise<{ ok: boolean; message: string }>;
}

const EMPTY_LOT: PartnerLot = {
  id: "",
  name: "Đang tải bãi xe từ PostgreSQL...",
  capacity: 0,
  present: 0,
  held: 0,
  mode: "Thủ công",
  lotType: "—",
};

const PartnerContext = createContext<PartnerStateValue | null>(null);

export function PartnerProvider({ children }: { children: ReactNode }) {
  const [role, setRoleState] = useState<PartnerRole>("OWNER");
  const [currentUser, setCurrentUser] = useState<PartnerUserInfo | null>(null);
  const [backendConnected, setBackendConnected] = useState(false);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const tokenRef = useRef<string | null>(null);
  const loggedOutRef = useRef(false);

  const [lots, setLots] = useState<PartnerLot[]>([]);
  const [selectedLotId, setSelectedLotId] = useState<string>("");
  const [sessions, setSessions] = useState<PartnerSession[]>([]);
  const [liveCapabilities, setLiveCapabilities] = useState<LiveCapabilitiesResponse | null>(null);
  const [liveResidents, setLiveResidents] = useState<LiveResidentRoom[]>([]);
  const [liveServices, setLiveServices] = useState<LiveServicePlan[]>([]);
  const [liveStaff, setLiveStaff] = useState<LiveStaffMember[]>([]);
  const [liveFinance, setLiveFinance] = useState<LivePartnerFinanceOverview | null>(null);
  const [liveDevices, setLiveDevices] = useState<LivePartnerDevicesOverview | null>(null);
  const [liveSupportTickets, setLiveSupportTickets] = useState<LivePartnerSupportTicket[]>([]);
  const [offlineMode, setOfflineMode] = useState<boolean>(false);
  const [offlineQueueCount, setOfflineQueueCount] = useState<number>(0);

  const saveToken = useCallback((token: string | null) => {
    tokenRef.current = token;
    setAccessToken(token);
  }, []);

  const extractUserFromAuth = useCallback((data: AuthLoginResponse): PartnerUserInfo => {
    const rawRoles = data.roles ?? data.user?.grants ?? [];
    const grants: Array<{ role: PartnerRole; lotId: string | null }> = rawRoles
      .filter((g) => g.role === "OWNER" || g.role === "MANAGER" || g.role === "GUARD")
      .map((g) => ({ role: g.role as PartnerRole, lotId: g.lotId ?? null }));
    return {
      userId: data.userId ?? data.user?.id ?? "",
      smartId: data.smartId ?? data.user?.smartId ?? "—",
      fullName: data.fullName ?? data.user?.fullName ?? "Nhân sự bãi xe",
      grants,
    };
  }, []);

  const resolveRoleForLot = useCallback(
    (user: PartnerUserInfo | null, lotId: string | null): PartnerRole => {
      if (!user || user.grants.length === 0) return "GUARD";
      if (lotId) {
        const match = user.grants.find((g) => g.lotId === lotId);
        if (match) return match.role;
      }
      return user.grants[0]!.role;
    },
    []
  );

  const setRole = useCallback((nextRole: PartnerRole) => {
    setRoleState(nextRole);
  }, []);

  const refreshOrReauthenticate = useCallback(
    async (): Promise<string | null> => {
      if (loggedOutRef.current) return null;
      const refreshRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/refresh", {
        method: "POST",
        body: { deviceLabel: "SmartPark Partner Web" },
      });
      if (refreshRes.ok && refreshRes.data?.accessToken) {
        const user = extractUserFromAuth(refreshRes.data);
        setCurrentUser(user);
        setBackendConnected(true);
        saveToken(refreshRes.data.accessToken);
        return refreshRes.data.accessToken;
      }
      setBackendConnected(false);
      saveToken(null);
      return null;
    },
    [extractUserFromAuth, saveToken]
  );

  const authedFetch = useCallback(
    async <T,>(
      path: string,
      options: {
        method?: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
        ifMatch?: string | null;
        idempotencyKey?: string | null;
        body?: unknown;
      } = {}
    ): Promise<ApiResult<T>> => {
      let token = tokenRef.current;
      if (!token) {
        token = await refreshOrReauthenticate();
      }
      if (!token) {
        return { ok: false, status: 401, errorMessage: "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại bằng tài khoản bãi xe của bạn." };
      }
      let res = await smartParkFetch<T>(path, { ...options, token });
      if (!res.ok && res.status === 401) {
        const fresh = await refreshOrReauthenticate();
        if (fresh) {
          res = await smartParkFetch<T>(path, { ...options, token: fresh });
        }
      }
      return res;
    },
    [refreshOrReauthenticate]
  );

  const loadLotDetails = useCallback(async (token: string, lotId: string, activeRole: PartnerRole) => {
    const [sessRes, resRes, svcRes, stfRes, finRes, devRes, supRes] = await Promise.all([
      smartParkFetch<LivePartnerSession[]>(`/api/v1/partner/lots/${lotId}/sessions`, { token }),
      smartParkFetch<LiveResidentRoom[]>(`/api/v1/partner/lots/${lotId}/residents`, { token }),
      smartParkFetch<LiveServicePlan[]>(`/api/v1/partner/lots/${lotId}/services`, { token }),
      smartParkFetch<LiveStaffMember[]>(`/api/v1/partner/lots/${lotId}/staff`, { token }),
      smartParkFetch<LivePartnerFinanceOverview>(`/api/v1/partner/lots/${lotId}/finance`, { token }),
      smartParkFetch<LivePartnerDevicesOverview>(`/api/v1/partner/lots/${lotId}/devices`, { token }),
      smartParkFetch<LivePartnerSupportTicket[]>(`/api/v1/partner/lots/${lotId}/support`, { token }),
    ]);
    if (sessRes.ok && sessRes.data) {
      setSessions(
        sessRes.data.map((s) => ({
          id: s.id,
          plate: s.plate,
          customer: s.customerName,
          smartId: s.smartId,
          entryTime: formatShortVnTime(s.entryAt),
          fee: s.totalFee,
          state: mapApiSessionState(s.status),
          evidenceSaved: Boolean(s.parkingNote),
          ticketQrCode: s.ticketQrCode ?? `SP-TKT-${s.id.slice(0, 6).toUpperCase()}`,
          theftLocked: Boolean(s.theftLocked),
          requiresSmartPassQr: Boolean(s.requiresSmartPassQr),
          exitQrVerified: Boolean(s.exitQrVerified),
        }))
      );
    }
    if (resRes.ok && resRes.data) setLiveResidents(resRes.data);
    if (svcRes.ok && svcRes.data) setLiveServices(svcRes.data);
    if (stfRes.ok && stfRes.data) setLiveStaff(stfRes.data);
    if (finRes.ok && finRes.data) setLiveFinance(finRes.data);
    if (devRes.ok && devRes.data) setLiveDevices(devRes.data);
    if (supRes.ok && supRes.data) setLiveSupportTickets(supRes.data);

    if (activeRole === "OWNER" || activeRole === "MANAGER") {
      const capRes = await smartParkFetch<LiveCapabilitiesResponse>(
        `/api/v1/partner/lots/${lotId}/capabilities`,
        { token }
      );
      if (capRes.ok && capRes.data) {
        setLiveCapabilities(capRes.data);
      }
    } else {
      setLiveCapabilities(null);
    }
  }, []);

  const refreshLotsAndSessions = useCallback(
    async (token: string, preferredLotId: string | null, activeRole: PartnerRole) => {
      const lotsRes = await smartParkFetch<LivePartnerLot[]>("/api/v1/partner/lots", { token });
      if (!lotsRes.ok || !lotsRes.data || lotsRes.data.length === 0) return;
      const mapped: PartnerLot[] = lotsRes.data.map((l) => ({
        id: l.id,
        name: l.name,
        capacity: l.capacity,
        present: l.present,
        held: l.held,
        mode: mapApiModeToVi(l.operatingMode),
        lotType: LOT_TYPE_VI[l.lotType] ?? l.lotType,
      }));
      setLots(mapped);
      const nextLotId =
        preferredLotId && mapped.some((m) => m.id === preferredLotId) ? preferredLotId : mapped[0]!.id;
      setSelectedLotId(nextLotId);
      await loadLotDetails(token, nextLotId, activeRole);
    },
    [loadLotDetails]
  );

  useEffect(() => {
    let active = true;
    async function bootstrapPartnerSession() {
      // 1. Restore existing authenticated session via HttpOnly refresh cookie (preserves exact logged-in lot account)
      const refreshRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/refresh", {
        method: "POST",
        body: { deviceLabel: "SmartPark Partner Web" },
      });
      if (!active) return;
      if (refreshRes.ok && refreshRes.data?.accessToken) {
        const user = extractUserFromAuth(refreshRes.data);
        const initialRole = resolveRoleForLot(user, null);
        setCurrentUser(user);
        setRoleState(initialRole);
        setBackendConnected(true);
        saveToken(refreshRes.data.accessToken);
        await refreshLotsAndSessions(refreshRes.data.accessToken, null, initialRole);
        return;
      }

      // 2. First-visit dev convenience fallback if no session cookie exists yet
      if (loggedOutRef.current) return;
      const creds = DEV_PARTNER_ACCOUNTS.OWNER;
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "PARTNER",
          identifier: creds.identifier,
          password: creds.password,
          deviceLabel: "SmartPark Partner Web",
        },
      });
      if (!active) return;
      if (loginRes.ok && loginRes.data?.accessToken) {
        const user = extractUserFromAuth(loginRes.data);
        const initialRole = resolveRoleForLot(user, null);
        setCurrentUser(user);
        setRoleState(initialRole);
        setBackendConnected(true);
        saveToken(loginRes.data.accessToken);
        await refreshLotsAndSessions(loginRes.data.accessToken, null, initialRole);
      } else {
        setBackendConnected(false);
        saveToken(null);
      }
    }
    void bootstrapPartnerSession();
    const keepAlive = window.setInterval(() => {
      void refreshOrReauthenticate();
    }, 8 * 60 * 1000);
    return () => {
      active = false;
      window.clearInterval(keepAlive);
    };
  }, [extractUserFromAuth, resolveRoleForLot, refreshLotsAndSessions, saveToken, refreshOrReauthenticate]);

  useEffect(() => {
    if (!backendConnected || !accessToken || !selectedLotId) return;
    const lotRole = resolveRoleForLot(currentUser, selectedLotId);
    if (lotRole !== role) {
      setRoleState(lotRole);
    }
    void loadLotDetails(accessToken, selectedLotId, lotRole);
  }, [backendConnected, accessToken, selectedLotId, currentUser, role, resolveRoleForLot, loadLotDetails]);

  const loginWithCredentials = useCallback(
    async (payload: {
      identifier: string;
      password: string;
    }): Promise<{ ok: boolean; role?: PartnerRole; message: string }> => {
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "PARTNER",
          identifier: payload.identifier.trim(),
          password: payload.password,
          deviceLabel: "SmartPark Partner Web",
        },
      });
      if (!loginRes.ok || !loginRes.data?.accessToken) {
        return {
          ok: false,
          message: loginRes.errorMessage ?? "Đăng nhập thất bại. Vui lòng kiểm tra tài khoản và mật khẩu.",
        };
      }
      loggedOutRef.current = false;
      const user = extractUserFromAuth(loginRes.data);
      const nextRole = resolveRoleForLot(user, null);
      setCurrentUser(user);
      setRoleState(nextRole);
      setBackendConnected(true);
      saveToken(loginRes.data.accessToken);
      await refreshLotsAndSessions(loginRes.data.accessToken, null, nextRole);
      return { ok: true, role: nextRole, message: "Đăng nhập thành công." };
    },
    [extractUserFromAuth, resolveRoleForLot, saveToken, refreshLotsAndSessions]
  );

  const logoutPartner = useCallback(async () => {
    loggedOutRef.current = true;
    if (tokenRef.current) {
      await smartParkFetch("/api/v1/auth/logout", {
        method: "POST",
        token: tokenRef.current,
      });
    }
    saveToken(null);
    setCurrentUser(null);
    setLots([]);
    setSelectedLotId("");
    setSessions([]);
    setLiveCapabilities(null);
    setLiveResidents([]);
    setLiveServices([]);
    setLiveStaff([]);
    setLiveFinance(null);
    setLiveDevices(null);
    setLiveSupportTickets([]);
    setBackendConnected(false);
  }, [saveToken]);

  const currentLot = lots.find((l) => l.id === selectedLotId) ?? lots[0] ?? EMPTY_LOT;

  async function reloadCurrentLot() {
    const token = tokenRef.current ?? (await refreshOrReauthenticate());
    if (token && currentLot.id) {
      const lotRole = resolveRoleForLot(currentUser, currentLot.id);
      await refreshLotsAndSessions(token, currentLot.id, lotRole);
    }
  }

  function recordVehicleEntry(plate: string, vehicleType: string): { ok: boolean; message: string } {
    const norm = plate.trim().toUpperCase();
    if (!norm) return { ok: false, message: "Vui lòng nhập biển số xe hợp lệ." };
    const cleanNorm = norm.replace(/[^A-Z0-9]/g, "");
    const duplicate = sessions.some(
      (s) => s.plate.toUpperCase().replace(/[^A-Z0-9]/g, "") === cleanNorm && s.state !== "EXITED"
    );
    if (duplicate) {
      return {
        ok: false,
        message: `Xe ${norm} đang có phiên gửi chưa kết thúc tại bãi. Không thể tạo trùng phiên.`,
      };
    }
    const available = computeAvailableCapacity(currentLot);
    if (available <= 0) {
      return {
        ok: false,
        message: "Bãi xe đã hết sức chứa khả dụng (còn trống = 0). Không thể cho xe vào.",
      };
    }
    setLots((prev) =>
      prev.map((l) => (l.id === currentLot.id ? { ...l, present: l.present + 1 } : l))
    );
    setSessions((prev) => [
      {
        id: `SES-${904 + prev.length}`,
        plate: norm,
        customer: `Khách vào mới (${vehicleType})`,
        smartId: "Vãng lai",
        entryTime: "Hôm nay • Vừa vào",
        fee: vehicleType === "Ô tô con" ? 30000 : 10000,
        state: "ACTIVE",
        evidenceSaved: false,
        ticketQrCode: `SP-TKT-${Math.floor(100000 + Math.random() * 900000)}`,
        theftLocked: false,
        requiresSmartPassQr: false,
        exitQrVerified: false,
      },
      ...prev,
    ]);
    if (offlineMode) {
      setOfflineQueueCount((c) => c + 1);
    } else if (currentLot.id) {
      void authedFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/entry`, {
        method: "POST",
        body: { plate: norm, vehicleType },
      }).then(() => reloadCurrentLot());
    }
    return {
      ok: true,
      message: offlineMode
        ? `Đã lưu tạm xe ${norm} vào hàng đợi ngoại tuyến. Sức chứa cập nhật ${currentLot.present + 1}/${currentLot.capacity}.`
        : `Đã ghi nhận xe ${norm} vào cổng thành công. Sức chứa cập nhật ${currentLot.present + 1}/${currentLot.capacity}.`,
    };
  }

  function markSessionPaid(id: string): { ok: boolean; message: string } {
    const target = sessions.find((s) => s.id === id);
    if (!target) return { ok: false, message: "Không tìm thấy phiên gửi xe." };
    setSessions((prev) =>
      prev.map((s) => (s.id === id ? { ...s, state: "PAID_PENDING_EXIT" } : s))
    );
    if (currentLot.id && !id.startsWith("SES-")) {
      void authedFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/${id}/pay`, {
        method: "POST",
        body: { exitPlate: target.plate, qrToken: target.ticketQrCode },
      }).then(() => reloadCurrentLot());
    }
    return {
      ok: true,
      message: `Bước 1 hoàn tất: Đã thu phí cho xe ${target.plate}. Vui lòng xác nhận xe qua barrier ở bước 2.`,
    };
  }

  async function markSessionPaidLive(
    id: string,
    verification: { exitPlate: string; qrToken?: string; manualOverrideReason?: string }
  ): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LivePartnerSession>(
      `/api/v1/partner/lots/${currentLot.id}/sessions/${id}/pay`,
      {
        method: "POST",
        body: {
          exitPlate: verification.exitPlate.trim(),
          qrToken: verification.qrToken?.trim() || undefined,
          manualOverrideReason: verification.manualOverrideReason?.trim() || undefined,
        },
      }
    );
    if (!res.ok) {
      return { ok: false, message: res.errorMessage ?? "Xác thực cổng ra / thu phí thất bại" };
    }
    await reloadCurrentLot();
    return {
      ok: true,
      message: `Bước 1 hoàn tất: Đã đối chiếu Biển số + QR và thu phí cho xe ${verification.exitPlate.trim().toUpperCase()}. Tiếp tục Bước 2 để xác nhận xe qua cổng.`,
    };
  }

  async function confirmVehicleExitedLive(
    id: string,
    verification: { exitPlate: string; qrToken?: string; manualOverrideReason?: string }
  ): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LivePartnerSession>(
      `/api/v1/partner/lots/${currentLot.id}/sessions/${id}/exit`,
      {
        method: "POST",
        body: {
          exitPlate: verification.exitPlate.trim(),
          qrToken: verification.qrToken?.trim() || undefined,
          manualOverrideReason: verification.manualOverrideReason?.trim() || undefined,
        },
      }
    );
    if (!res.ok) {
      return { ok: false, message: res.errorMessage ?? "Xác nhận xe ra khỏi bãi thất bại" };
    }
    await reloadCurrentLot();
    return {
      ok: true,
      message: `Bước 2 hoàn tất: Đã đối chiếu an ninh, xác nhận xe ${verification.exitPlate.trim().toUpperCase()} qua cổng và giải phóng sức chứa.`,
    };
  }

  function confirmVehicleExited(id: string): { ok: boolean; message: string } {
    const target = sessions.find((s) => s.id === id);
    if (!target) return { ok: false, message: "Không tìm thấy phiên gửi xe." };
    if (target.state !== "PAID_PENDING_EXIT" && target.fee > 0) {
      return {
        ok: false,
        message: "Phiên chưa thanh toán phí gửi xe. Vui lòng hoàn tất bước 1 thu phí trước khi xác nhận xe ra.",
      };
    }
    setSessions((prev) => prev.map((s) => (s.id === id ? { ...s, state: "EXITED" } : s)));
    setLots((prev) =>
      prev.map((l) =>
        l.id === currentLot.id ? { ...l, present: Math.max(0, l.present - 1) } : l
      )
    );
    if (currentLot.id && !id.startsWith("SES-")) {
      void authedFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/${id}/exit`, {
        method: "POST",
        body: { exitPlate: target.plate, qrToken: target.ticketQrCode },
      }).then(() => reloadCurrentLot());
    }
    return {
      ok: true,
      message: `Bước 2 hoàn tất: Đã xác nhận xe ${target.plate} ra khỏi bãi và cập nhật sức chứa.`,
    };
  }

  function saveEvidence(id: string) {
    setSessions((prev) => prev.map((s) => (s.id === id ? { ...s, evidenceSaved: true } : s)));
  }

  function updateLotOperatingMode(lotId: string, mode: PartnerLot["mode"]) {
    setLots((prev) => prev.map((l) => (l.id === lotId ? { ...l, mode } : l)));
  }

  async function updateCapabilitiesLive(payload: {
    operatingMode: PartnerLot["mode"];
    uiPreset: "LITE" | "STANDARD" | "ADVANCED";
    capabilities: Record<string, boolean>;
    reason: string;
  }): Promise<{ ok: boolean; message: string; newVersion?: number }> {
    if (!liveCapabilities || !currentLot.id) {
      return { ok: false, message: "Backend chưa kết nối" };
    }
    const res = await authedFetch<LiveCapabilitiesResponse>(
      `/api/v1/partner/lots/${currentLot.id}/capabilities`,
      {
        method: "PATCH",
        ifMatch: `"${liveCapabilities.configVersion}"`,
        body: {
          operatingMode: mapViModeToApi(payload.operatingMode),
          uiPreset: payload.uiPreset,
          capabilities: payload.capabilities,
          reason: payload.reason,
        },
      }
    );
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Lưu cấu hình thất bại" };
    }
    setLiveCapabilities(res.data);
    await reloadCurrentLot();
    return {
      ok: true,
      newVersion: res.data.configVersion,
      message: `Đã lưu cấu hình khả năng vận hành lên PostgreSQL (phiên bản v${res.data.configVersion}) và ghi nhật ký kiểm toán.`,
    };
  }

  async function createResidentLive(payload: {
    roomCode: string;
    residentName: string;
    plate: string;
    vehicleType: string;
    monthlyFee: number;
  }): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveResidentRoom>(`/api/v1/partner/lots/${currentLot.id}/residents`, {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm cư dân thất bại" };
    await reloadCurrentLot();
    return { ok: true, message: `Đã lưu cư dân phòng ${payload.roomCode} xuống PostgreSQL.` };
  }

  async function collectResidentFeeLive(billingItemId: string): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveResidentRoom>(
      `/api/v1/partner/lots/${currentLot.id}/residents/billing/${billingItemId}/collect`,
      { method: "POST" }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thu phí cư dân thất bại" };
    await reloadCurrentLot();
    return { ok: true, message: "Đã xác nhận thu phí tháng và lưu vào PostgreSQL." };
  }

  async function createServiceLive(payload: {
    name: string;
    vehicleType: string;
    price: number;
    validDays: number;
  }): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveServicePlan>(`/api/v1/partner/lots/${currentLot.id}/services`, {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm gói dịch vụ thất bại" };
    await reloadCurrentLot();
    return { ok: true, message: `Đã thêm gói "${payload.name}" vào PostgreSQL.` };
  }

  async function updateServiceLive(
    planId: string,
    payload: { price?: number; active?: boolean }
  ): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveServicePlan>(
      `/api/v1/partner/lots/${currentLot.id}/services/${planId}`,
      { method: "PATCH", body: payload }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật gói dịch vụ thất bại" };
    await reloadCurrentLot();
    return { ok: true, message: "Đã cập nhật biểu phí / trạng thái gói trên PostgreSQL." };
  }

  async function createStaffLive(payload: {
    fullName: string;
    email: string;
    phone: string;
    role: "MANAGER" | "GUARD";
  }): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveStaffMember>(`/api/v1/partner/lots/${currentLot.id}/staff`, {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm nhân sự thất bại" };
    await reloadCurrentLot();
    return {
      ok: true,
      message: `Đã tạo tài khoản nhân sự ${payload.fullName} với mật khẩu tạm ngẫu nhiên (yêu cầu đổi khi đăng nhập) trên PostgreSQL.`,
    };
  }

  async function updateStaffStatusLive(
    roleGrantId: string,
    status: "ACTIVE" | "SUSPENDED"
  ): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LiveStaffMember>(
      `/api/v1/partner/lots/${currentLot.id}/staff/${roleGrantId}`,
      { method: "PATCH", body: { status } }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật trạng thái nhân sự thất bại" };
    await reloadCurrentLot();
    return {
      ok: true,
      message:
        status === "SUSPENDED"
          ? "Đã tạm ngưng nhân sự & thu hồi ngay phiên đăng nhập đang mở trên PostgreSQL."
          : "Đã kích hoạt lại nhân sự trên PostgreSQL.",
    };
  }

  async function assistedTopupLive(payload: {
    recipientSmartId: string;
    amount: number;
    note?: string;
  }): Promise<{ ok: boolean; message: string; data?: LiveAssistedTopupResponse }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const idemKey = `PT-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const res = await authedFetch<LiveAssistedTopupResponse>(
      `/api/v1/partner/lots/${currentLot.id}/finance/assisted-topup`,
      {
        method: "POST",
        idempotencyKey: idemKey,
        body: {
          recipientSmartId: payload.recipientSmartId.trim().toUpperCase(),
          amount: payload.amount,
          idempotencyKey: idemKey,
          note: payload.note?.trim() || undefined,
        },
      }
    );
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Nạp hộ ví thất bại" };
    }
    await reloadCurrentLot();
    return {
      ok: true,
      data: res.data,
      message: `Đã nạp hộ ${res.data.amount.toLocaleString("vi-VN")} ₫ vào Ví chính của ${res.data.recipientName} (${res.data.recipientSmartId}). Mã đơn: ${res.data.orderCode}.`,
    };
  }

  async function performDeviceActionLive(
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE",
    reason?: string
  ): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LivePartnerDevice>(
      `/api/v1/partner/lots/${currentLot.id}/devices/${deviceId}/action`,
      {
        method: "POST",
        body: { action, reason },
      }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Gửi lệnh thiết bị thất bại" };
    await reloadCurrentLot();
    return {
      ok: true,
      message:
        action === "PING" || action === "RESTART"
          ? `Đã gửi yêu cầu ${action} xuống thiết bị (đang chờ heartbeat thực tế xác nhận).`
          : `Đã cập nhật trạng thái thiết bị (${action}) trên PostgreSQL.`,
    };
  }

  async function createSupportTicketLive(payload: {
    subject: string;
    message?: string;
  }): Promise<{ ok: boolean; message: string }> {
    if (!currentLot.id) return { ok: false, message: "Chưa chọn bãi xe" };
    const res = await authedFetch<LivePartnerSupportTicket>(
      `/api/v1/partner/lots/${currentLot.id}/support`,
      {
        method: "POST",
        body: payload,
      }
    );
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Gửi yêu cầu hỗ trợ thất bại" };
    }
    await reloadCurrentLot();
    return {
      ok: true,
      message: `Đã gửi phiếu hỗ trợ #${res.data.code} tới bộ phận CSKH SmartPark Control và lưu vào PostgreSQL.`,
    };
  }

  return (
    <PartnerContext.Provider
      value={{
        role,
        setRole,
        currentUser,
        backendConnected,
        lots,
        selectedLotId,
        setSelectedLotId,
        currentLot,
        sessions,
        liveCapabilities,
        liveResidents,
        liveServices,
        liveStaff,
        liveFinance,
        liveDevices,
        liveSupportTickets,
        offlineMode,
        setOfflineMode,
        offlineQueueCount,
        loginWithCredentials,
        logoutPartner,
        recordVehicleEntry,
        markSessionPaid,
        confirmVehicleExited,
        markSessionPaidLive,
        confirmVehicleExitedLive,
        saveEvidence,
        updateLotOperatingMode,
        updateCapabilitiesLive,
        createResidentLive,
        collectResidentFeeLive,
        createServiceLive,
        updateServiceLive,
        createStaffLive,
        updateStaffStatusLive,
        assistedTopupLive,
        performDeviceActionLive,
        createSupportTicketLive,
      }}
    >
      {children}
    </PartnerContext.Provider>
  );
}

export function usePartner(): PartnerStateValue {
  const ctx = useContext(PartnerContext);
  if (!ctx) throw new Error("usePartner must be used within PartnerProvider");
  return ctx;
}
