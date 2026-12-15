"use client";

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import {
  computeAvailableCapacity,
  formatShortVnTime,
  smartParkFetch,
  type AuthLoginResponse,
  type LiveCapabilitiesResponse,
  type LivePartnerLot,
  type LivePartnerSession,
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

interface PartnerStateValue {
  role: PartnerRole;
  setRole: (role: PartnerRole) => void;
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
  offlineMode: boolean;
  setOfflineMode: (v: boolean) => void;
  offlineQueueCount: number;
  recordVehicleEntry: (plate: string, vehicleType: string) => { ok: boolean; message: string };
  markSessionPaid: (id: string) => { ok: boolean; message: string };
  confirmVehicleExited: (id: string) => { ok: boolean; message: string };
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
}

const INITIAL_LOTS: PartnerLot[] = [
  {
    id: "LOT-CG01",
    name: "SmartPark Cầu Giấy",
    capacity: 120,
    present: 84,
    held: 12,
    mode: "Tự động",
    lotType: "Thương mại",
  },
  {
    id: "LOT-AP01",
    name: "Chung cư mini An Phát",
    capacity: 40,
    present: 32,
    held: 0,
    mode: "Thủ công",
    lotType: "Cư dân / Chung cư mini",
  },
];

const INITIAL_SESSIONS: PartnerSession[] = [
  {
    id: "SES-901",
    plate: "29-B1 123.45",
    customer: "Nguyễn Minh An",
    smartId: "SP-849201",
    entryTime: "10/12 08:15",
    fee: 25000,
    state: "ACTIVE",
    evidenceSaved: true,
  },
  {
    id: "SES-902",
    plate: "30H-456.78",
    customer: "Trần Thị Bình (Vé tháng)",
    smartId: "SP-410220",
    entryTime: "10/12 07:45",
    fee: 0,
    state: "ACTIVE",
    evidenceSaved: true,
  },
  {
    id: "SES-903",
    plate: "29-D2 889.10",
    customer: "Khách vãng lai",
    smartId: "Vãng lai",
    entryTime: "10/12 09:20",
    fee: 15000,
    state: "PAID_PENDING_EXIT",
    evidenceSaved: false,
  },
];

const PartnerContext = createContext<PartnerStateValue | null>(null);

export function PartnerProvider({ children }: { children: ReactNode }) {
  const [role, setRole] = useState<PartnerRole>("OWNER");
  const [backendConnected, setBackendConnected] = useState(false);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [lots, setLots] = useState<PartnerLot[]>(INITIAL_LOTS);
  const [selectedLotId, setSelectedLotId] = useState<string>("LOT-CG01");
  const [sessions, setSessions] = useState<PartnerSession[]>(INITIAL_SESSIONS);
  const [liveCapabilities, setLiveCapabilities] = useState<LiveCapabilitiesResponse | null>(null);
  const [liveResidents, setLiveResidents] = useState<LiveResidentRoom[]>([]);
  const [liveServices, setLiveServices] = useState<LiveServicePlan[]>([]);
  const [liveStaff, setLiveStaff] = useState<LiveStaffMember[]>([]);
  const [offlineMode, setOfflineMode] = useState<boolean>(false);
  const [offlineQueueCount, setOfflineQueueCount] = useState<number>(0);

  const loadLotDetails = useCallback(async (token: string, lotId: string, activeRole: PartnerRole) => {
    const [sessRes, resRes, svcRes, stfRes] = await Promise.all([
      smartParkFetch<LivePartnerSession[]>(`/api/v1/partner/lots/${lotId}/sessions`, { token }),
      smartParkFetch<LiveResidentRoom[]>(`/api/v1/partner/lots/${lotId}/residents`, { token }),
      smartParkFetch<LiveServicePlan[]>(`/api/v1/partner/lots/${lotId}/services`, { token }),
      smartParkFetch<LiveStaffMember[]>(`/api/v1/partner/lots/${lotId}/staff`, { token }),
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
        }))
      );
    }
    if (resRes.ok && resRes.data) setLiveResidents(resRes.data);
    if (svcRes.ok && svcRes.data) setLiveServices(svcRes.data);
    if (stfRes.ok && stfRes.data) setLiveStaff(stfRes.data);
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
    async function connectPartner() {
      const creds = DEV_PARTNER_ACCOUNTS[role];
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
        setBackendConnected(true);
        setAccessToken(loginRes.data.accessToken);
        await refreshLotsAndSessions(loginRes.data.accessToken, null, role);
      } else {
        setBackendConnected(false);
        setAccessToken(null);
      }
    }
    void connectPartner();
    return () => {
      active = false;
    };
  }, [role, refreshLotsAndSessions]);

  useEffect(() => {
    if (!backendConnected || !accessToken || selectedLotId.startsWith("LOT-")) return;
    void loadLotDetails(accessToken, selectedLotId, role);
  }, [backendConnected, accessToken, selectedLotId, role, loadLotDetails]);

  const currentLot = lots.find((l) => l.id === selectedLotId) ?? lots[0]!;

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
      },
      ...prev,
    ]);
    if (offlineMode) {
      setOfflineQueueCount((c) => c + 1);
    } else if (backendConnected && accessToken && !currentLot.id.startsWith("LOT-")) {
      void smartParkFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/entry`, {
        method: "POST",
        token: accessToken,
        body: { plate: norm, vehicleType },
      }).then(() => refreshLotsAndSessions(accessToken, currentLot.id, role));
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
    if (backendConnected && accessToken && !id.startsWith("SES-")) {
      void smartParkFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/${id}/pay`, {
        method: "POST",
        token: accessToken,
      }).then(() => refreshLotsAndSessions(accessToken, currentLot.id, role));
    }
    return {
      ok: true,
      message: `Bước 1 hoàn tất: Đã thu phí cho xe ${target.plate}. Vui lòng xác nhận xe qua barrier ở bước 2.`,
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
    if (backendConnected && accessToken && !id.startsWith("SES-")) {
      void smartParkFetch(`/api/v1/partner/lots/${currentLot.id}/sessions/${id}/exit`, {
        method: "POST",
        token: accessToken,
      }).then(() => refreshLotsAndSessions(accessToken, currentLot.id, role));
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
    if (!backendConnected || !accessToken || !liveCapabilities) {
      return { ok: false, message: "Backend chưa kết nối" };
    }
    const res = await smartParkFetch<LiveCapabilitiesResponse>(
      `/api/v1/partner/lots/${currentLot.id}/capabilities`,
      {
        method: "PATCH",
        token: accessToken,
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
    await refreshLotsAndSessions(accessToken, currentLot.id, role);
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
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveResidentRoom>(`/api/v1/partner/lots/${currentLot.id}/residents`, {
      method: "POST",
      token: accessToken,
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm cư dân thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: `Đã lưu cư dân phòng ${payload.roomCode} xuống PostgreSQL.` };
  }

  async function collectResidentFeeLive(billingItemId: string): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveResidentRoom>(
      `/api/v1/partner/lots/${currentLot.id}/residents/billing/${billingItemId}/collect`,
      { method: "POST", token: accessToken }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thu phí cư dân thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: "Đã xác nhận thu phí tháng và lưu vào PostgreSQL." };
  }

  async function createServiceLive(payload: {
    name: string;
    vehicleType: string;
    price: number;
    validDays: number;
  }): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveServicePlan>(`/api/v1/partner/lots/${currentLot.id}/services`, {
      method: "POST",
      token: accessToken,
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm gói dịch vụ thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: `Đã thêm gói "${payload.name}" vào PostgreSQL.` };
  }

  async function updateServiceLive(
    planId: string,
    payload: { price?: number; active?: boolean }
  ): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveServicePlan>(
      `/api/v1/partner/lots/${currentLot.id}/services/${planId}`,
      { method: "PATCH", token: accessToken, body: payload }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật gói dịch vụ thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: "Đã cập nhật biểu phí / trạng thái gói trên PostgreSQL." };
  }

  async function createStaffLive(payload: {
    fullName: string;
    email: string;
    phone: string;
    role: "MANAGER" | "GUARD";
  }): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveStaffMember>(`/api/v1/partner/lots/${currentLot.id}/staff`, {
      method: "POST",
      token: accessToken,
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm nhân sự thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: `Đã tạo tài khoản nhân sự ${payload.fullName} trên PostgreSQL.` };
  }

  async function updateStaffStatusLive(
    roleGrantId: string,
    status: "ACTIVE" | "SUSPENDED"
  ): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveStaffMember>(
      `/api/v1/partner/lots/${currentLot.id}/staff/${roleGrantId}`,
      { method: "PATCH", token: accessToken, body: { status } }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật trạng thái nhân sự thất bại" };
    await loadLotDetails(accessToken, currentLot.id, role);
    return { ok: true, message: "Đã cập nhật trạng thái nhân sự trên PostgreSQL." };
  }

  return (
    <PartnerContext.Provider
      value={{
        role,
        setRole,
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
        offlineMode,
        setOfflineMode,
        offlineQueueCount,
        recordVehicleEntry,
        markSessionPaid,
        confirmVehicleExited,
        saveEvidence,
        updateLotOperatingMode,
        updateCapabilitiesLive,
        createResidentLive,
        collectResidentFeeLive,
        createServiceLive,
        updateServiceLive,
        createStaffLive,
        updateStaffStatusLive,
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
