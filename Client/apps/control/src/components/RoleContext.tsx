"use client";

import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import {
  formatShortVnTime,
  smartParkFetch,
  type ApiResult,
  type AuthLoginResponse,
  type LiveAuditLog,
  type LiveAuthSessionItem,
  type LiveCampaignItem,
  type LiveControlStaff,
  type LiveCustomerSummary,
  type LiveDisputeTicket,
  type LiveFinanceOverview,
  type LiveKycVehicle,
  type LiveLotSummary,
  type LiveMaintenanceState,
  type LiveMarketingOverview,
  type LiveMonitoringDevice,
  type LiveMonitoringOverview,
  type LivePartnerSummary,
  type LivePaymentConfig,
  type LivePaymentGatewayConfig,
  type LivePlatformPolicies,
  type LivePostpaidAccount,
  type LivePostpaidHistoryItem,
  type LiveSettlementItem,
  type LiveSystemSession,
  type LiveTopupDenominationConfig,
  type PlatformRole,
} from "@smartpark/ui";
import type { AuditLogItem } from "@/lib/mock-data";

const DEV_CONTROL_ACCOUNTS: Record<PlatformRole, { identifier: string; password: string; totpCode: string }> = {
  SYS_ADMIN: { identifier: "admin.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
  SYS_ACCOUNTANT: { identifier: "accountant.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
  SYS_SUPPORT: { identifier: "support.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
};

export interface ActionResult {
  ok: boolean;
  message: string;
  newVersion?: number;
}

interface RoleContextValue {
  role: PlatformRole;
  setRole: (role: PlatformRole) => void;
  backendConnected: boolean;
  accessToken: string | null;
  liveLots: LiveLotSummary[];
  liveSessions: LiveSystemSession[];
  livePostpaid: LivePostpaidAccount[];
  liveCustomers: LiveCustomerSummary[];
  livePartners: LivePartnerSummary[];
  liveKycVehicles: LiveKycVehicle[];
  liveMaintenance: LiveMaintenanceState | null;
  liveControlStaff: LiveControlStaff[];
  liveFinance: LiveFinanceOverview | null;
  livePaymentConfig: LivePaymentConfig | null;
  liveDisputes: LiveDisputeTicket[];
  liveMarketing: LiveMarketingOverview | null;
  liveMonitoring: LiveMonitoringOverview | null;
  liveAuthSessions: LiveAuthSessionItem[];
  livePolicies: LivePlatformPolicies | null;
  auditLogs: AuditLogItem[];
  appendAuditLog: (screenCode: string, action: string, target: string) => void;
  refreshControlData: () => Promise<void>;
  loginWithCredentials: (payload: {
    identifier: string;
    password: string;
    totpCode: string;
  }) => Promise<{ ok: boolean; role?: PlatformRole; message: string }>;
  createPartnerLotLive: (payload: {
    lotName: string;
    address: string;
    ownerFullName: string;
    ownerEmail: string;
    ownerPhone: string;
    lotType: string;
    operatingMode: string;
    environment: string;
    motorbikeCapacity: number;
    carCapacity: number;
  }) => Promise<ActionResult>;
  adjustLotCapacityLive: (lotId: string, newTotalCapacity: number, reason: string) => Promise<ActionResult>;
  updateLotCapabilitiesLive: (
    lotId: string,
    configVersion: number,
    payload: {
      lotType?: string;
      operatingMode?: string;
      uiPreset?: string;
      capabilities: Record<string, boolean>;
      reason: string;
    }
  ) => Promise<ActionResult>;
  updatePostpaidLive: (
    userId: string,
    payload: { creditLimit?: number; creditStatus?: string; reason: string }
  ) => Promise<ActionResult>;
  sendPostpaidReminderLive: (userId: string, message?: string) => Promise<ActionResult>;
  fetchPostpaidHistoryLive: (userId: string) => Promise<LivePostpaidHistoryItem[]>;
  updatePartnerStatusLive: (
    lotId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ) => Promise<ActionResult>;
  updateCustomerStatusLive: (
    userId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ) => Promise<ActionResult>;
  reviewKycVehicleLive: (vehicleId: string, decision: "APPROVED" | "REJECTED") => Promise<ActionResult>;
  createControlStaffLive: (payload: {
    fullName: string;
    email: string;
    phone: string;
    role: PlatformRole;
  }) => Promise<ActionResult>;
  updateControlStaffLive: (
    roleGrantId: string,
    payload: { status?: "ACTIVE" | "SUSPENDED"; role?: PlatformRole }
  ) => Promise<ActionResult>;
  settlePartnerLotLive: (
    lotId: string,
    transferRef: string,
    reason?: string,
    settlementId?: string | null
  ) => Promise<ActionResult>;
  updatePaymentConfigLive: (payload: {
    gateways: LivePaymentGatewayConfig[];
    denominations: LiveTopupDenominationConfig[];
    expectedVersion?: number;
    reason: string;
  }) => Promise<ActionResult>;
  createDisputeLive: (payload: {
    smartId: string;
    lotId?: string | null;
    subject: string;
    message: string;
  }) => Promise<ActionResult>;
  updateDisputeLive: (
    ticketId: string,
    payload: { status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED"; resolutionNote: string }
  ) => Promise<ActionResult>;
  createCampaignLive: (payload: {
    code: string;
    title: string;
    discountType: "FIXED_VND" | "PERCENT";
    discountValue: number;
    maxDiscount?: number;
    usageLimit?: number;
    validDays?: number;
  }) => Promise<ActionResult>;
  updateCampaignLive: (
    promoId: string,
    payload: { active?: boolean; discountValue?: number }
  ) => Promise<ActionResult>;
  performDeviceActionLive: (
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE" | "SET_OFFLINE",
    reason?: string
  ) => Promise<ActionResult>;
  revokeAuthSessionLive: (sessionId: string, reason?: string) => Promise<ActionResult>;
  toggleMaintenanceLive: (enabled: boolean, reason?: string) => Promise<ActionResult>;
  updatePlatformPoliciesLive: (payload: {
    commissionRatePercent: number;
    defaultHoldMinutes: number;
    defaultPostpaidLimitVnd: number;
    overdueLockDays: number;
    announcementActive: boolean;
    systemAnnouncement: string;
    expectedVersion?: number;
    reason: string;
  }) => Promise<ActionResult>;
}

const RoleContext = createContext<RoleContextValue | null>(null);

function mapAuditRow(row: LiveAuditLog, idx: number): AuditLogItem {
  const actorRole: PlatformRole =
    row.actorRole === "SYS_ACCOUNTANT" || row.actorRole === "SYS_SUPPORT" ? row.actorRole : "SYS_ADMIN";
  return {
    id: `AUD-${String(idx + 1).padStart(4, "0")}`,
    timestamp: formatShortVnTime(row.createdAt),
    actorRole,
    screenCode: row.entityType,
    action: row.action,
    target: row.reason ?? row.entityId ?? "Hệ thống",
  };
}

export function RoleProvider({ children }: { children: ReactNode }) {
  const [role, setRole] = useState<PlatformRole>("SYS_ADMIN");
  const [backendConnected, setBackendConnected] = useState(false);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const tokenRef = useRef<string | null>(null);
  const manualLoginRef = useRef(false);
  const [liveLots, setLiveLots] = useState<LiveLotSummary[]>([]);
  const [liveSessions, setLiveSessions] = useState<LiveSystemSession[]>([]);
  const [livePostpaid, setLivePostpaid] = useState<LivePostpaidAccount[]>([]);
  const [liveCustomers, setLiveCustomers] = useState<LiveCustomerSummary[]>([]);
  const [livePartners, setLivePartners] = useState<LivePartnerSummary[]>([]);
  const [liveKycVehicles, setLiveKycVehicles] = useState<LiveKycVehicle[]>([]);
  const [liveMaintenance, setLiveMaintenance] = useState<LiveMaintenanceState | null>(null);
  const [liveControlStaff, setLiveControlStaff] = useState<LiveControlStaff[]>([]);
  const [liveFinance, setLiveFinance] = useState<LiveFinanceOverview | null>(null);
  const [livePaymentConfig, setLivePaymentConfig] = useState<LivePaymentConfig | null>(null);
  const [liveDisputes, setLiveDisputes] = useState<LiveDisputeTicket[]>([]);
  const [liveMarketing, setLiveMarketing] = useState<LiveMarketingOverview | null>(null);
  const [liveMonitoring, setLiveMonitoring] = useState<LiveMonitoringOverview | null>(null);
  const [liveAuthSessions, setLiveAuthSessions] = useState<LiveAuthSessionItem[]>([]);
  const [livePolicies, setLivePolicies] = useState<LivePlatformPolicies | null>(null);
  const [auditLogs, setAuditLogs] = useState<AuditLogItem[]>([]);

  const loadWithToken = useCallback(async (token: string, activeRole: PlatformRole) => {
    const [
      lotsRes,
      sessRes,
      postRes,
      auditRes,
      custRes,
      partnerRes,
      kycRes,
      maintRes,
      staffRes,
      payCfgRes,
      disputeRes,
      mktRes,
      monRes,
      polRes,
    ] = await Promise.all([
      smartParkFetch<LiveLotSummary[]>("/api/v1/super-admin/lots", { token }),
      smartParkFetch<LiveSystemSession[]>("/api/v1/super-admin/sessions", { token }),
      smartParkFetch<LivePostpaidAccount[]>("/api/v1/super-admin/postpaid", { token }),
      smartParkFetch<LiveAuditLog[]>("/api/v1/super-admin/audit-logs", { token }),
      smartParkFetch<LiveCustomerSummary[]>("/api/v1/super-admin/customers", { token }),
      smartParkFetch<LivePartnerSummary[]>("/api/v1/super-admin/partners", { token }),
      smartParkFetch<LiveKycVehicle[]>("/api/v1/super-admin/kyc-vehicles", { token }),
      smartParkFetch<LiveMaintenanceState>("/api/v1/super-admin/settings/maintenance", { token }),
      smartParkFetch<LiveControlStaff[]>("/api/v1/super-admin/staff", { token }),
      smartParkFetch<LivePaymentConfig>("/api/v1/super-admin/payments/config", { token }),
      smartParkFetch<LiveDisputeTicket[]>("/api/v1/super-admin/disputes", { token }),
      smartParkFetch<LiveMarketingOverview>("/api/v1/super-admin/marketing", { token }),
      smartParkFetch<LiveMonitoringOverview>("/api/v1/super-admin/monitoring", { token }),
      smartParkFetch<LivePlatformPolicies>("/api/v1/super-admin/settings/policies", { token }),
    ]);

    if (lotsRes.ok && lotsRes.data) setLiveLots(lotsRes.data);
    if (sessRes.ok && sessRes.data) setLiveSessions(sessRes.data);
    if (postRes.ok && postRes.data) setLivePostpaid(postRes.data);
    if (custRes.ok && custRes.data) setLiveCustomers(custRes.data);
    if (partnerRes.ok && partnerRes.data) setLivePartners(partnerRes.data);
    if (kycRes.ok && kycRes.data) setLiveKycVehicles(kycRes.data);
    if (maintRes.ok && maintRes.data) setLiveMaintenance(maintRes.data);
    if (staffRes.ok && staffRes.data) setLiveControlStaff(staffRes.data);
    if (payCfgRes.ok && payCfgRes.data) setLivePaymentConfig(payCfgRes.data);
    if (disputeRes.ok && disputeRes.data) setLiveDisputes(disputeRes.data);
    if (mktRes.ok && mktRes.data) setLiveMarketing(mktRes.data);
    if (monRes.ok && monRes.data) setLiveMonitoring(monRes.data);
    if (polRes.ok && polRes.data) setLivePolicies(polRes.data);
    if (auditRes.ok && auditRes.data) setAuditLogs(auditRes.data.map(mapAuditRow));

    if (activeRole === "SYS_ADMIN") {
      const authSessRes = await smartParkFetch<LiveAuthSessionItem[]>("/api/v1/super-admin/security/sessions", { token });
      if (authSessRes.ok && authSessRes.data) setLiveAuthSessions(authSessRes.data);
    } else {
      setLiveAuthSessions([]);
    }

    if (activeRole === "SYS_ADMIN" || activeRole === "SYS_ACCOUNTANT") {
      const finRes = await smartParkFetch<LiveFinanceOverview>("/api/v1/super-admin/finance/overview", { token });
      if (finRes.ok && finRes.data) setLiveFinance(finRes.data);
    } else {
      setLiveFinance(null);
    }
  }, []);

  const saveToken = useCallback((token: string | null) => {
    tokenRef.current = token;
    setAccessToken(token);
  }, []);

  const refreshOrReauthenticate = useCallback(
    async (activeRole: PlatformRole): Promise<string | null> => {
      // 1. Try silent refresh via HttpOnly cookie first
      const refreshRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/refresh", {
        method: "POST",
        body: { deviceLabel: "SmartPark Control Web" },
      });
      if (refreshRes.ok && refreshRes.data?.accessToken) {
        const refreshedRole = refreshRes.data.roles?.[0]?.role;
        if (!refreshedRole || refreshedRole === activeRole) {
          setBackendConnected(true);
          saveToken(refreshRes.data.accessToken);
          return refreshRes.data.accessToken;
        }
      }

      // 2. Fallback to dev control session for the active role if refresh cookie expired/revoked
      const creds = DEV_CONTROL_ACCOUNTS[activeRole];
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "CONTROL",
          identifier: creds.identifier,
          password: creds.password,
          totpCode: creds.totpCode,
          deviceLabel: "SmartPark Control Web",
        },
      });
      if (loginRes.ok && loginRes.data?.accessToken) {
        setBackendConnected(true);
        saveToken(loginRes.data.accessToken);
        return loginRes.data.accessToken;
      }
      setBackendConnected(false);
      saveToken(null);
      return null;
    },
    [saveToken]
  );

  const authedFetch = useCallback(
    async <T,>(
      path: string,
      options: {
        method?: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
        ifMatch?: string | null;
        body?: unknown;
      } = {}
    ): Promise<ApiResult<T>> => {
      let token = tokenRef.current;
      if (!token) {
        token = await refreshOrReauthenticate(role);
      }
      if (!token) {
        return { ok: false, offline: true, status: 503, errorMessage: "Backend chưa kết nối" };
      }
      let res = await smartParkFetch<T>(path, { ...options, token });
      if (!res.ok && res.status === 401) {
        const freshToken = await refreshOrReauthenticate(role);
        if (freshToken) {
          res = await smartParkFetch<T>(path, { ...options, token: freshToken });
        }
      }
      return res;
    },
    [role, refreshOrReauthenticate]
  );

  useEffect(() => {
    let active = true;
    async function connectRole() {
      if (manualLoginRef.current && tokenRef.current) {
        manualLoginRef.current = false;
        await loadWithToken(tokenRef.current, role);
        return;
      }
      const creds = DEV_CONTROL_ACCOUNTS[role];
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "CONTROL",
          identifier: creds.identifier,
          password: creds.password,
          totpCode: creds.totpCode,
          deviceLabel: "SmartPark Control Web",
        },
      });
      if (!active) return;
      if (loginRes.ok && loginRes.data?.accessToken) {
        setBackendConnected(true);
        saveToken(loginRes.data.accessToken);
        await loadWithToken(loginRes.data.accessToken, role);
      } else {
        setBackendConnected(false);
        saveToken(null);
      }
    }
    void connectRole();
    const keepAlive = window.setInterval(() => {
      void refreshOrReauthenticate(role);
    }, 8 * 60 * 1000);
    return () => {
      active = false;
      window.clearInterval(keepAlive);
    };
  }, [role, loadWithToken, saveToken, refreshOrReauthenticate]);

  const refreshControlData = useCallback(async () => {
    let token = tokenRef.current;
    if (!token) {
      token = await refreshOrReauthenticate(role);
    }
    if (!token) return;
    await loadWithToken(token, role);
  }, [role, loadWithToken, refreshOrReauthenticate]);

  const loginWithCredentials = useCallback(
    async (payload: {
      identifier: string;
      password: string;
      totpCode: string;
    }): Promise<{ ok: boolean; role?: PlatformRole; message: string }> => {
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "CONTROL",
          identifier: payload.identifier.trim(),
          password: payload.password,
          totpCode: payload.totpCode.replace(/\s+/g, ""),
          deviceLabel: "SmartPark Control Web",
        },
      });
      if (!loginRes.ok || !loginRes.data?.accessToken) {
        return {
          ok: false,
          message: loginRes.errorMessage ?? "Đăng nhập thất bại. Vui lòng kiểm tra email, mật khẩu và mã 2FA.",
        };
      }
      const granted = loginRes.data.roles?.[0]?.role;
      const nextRole: PlatformRole =
        granted === "SYS_ACCOUNTANT" || granted === "SYS_SUPPORT" ? granted : "SYS_ADMIN";
      setBackendConnected(true);
      saveToken(loginRes.data.accessToken);
      if (nextRole !== role) {
        manualLoginRef.current = true;
        setRole(nextRole);
      }
      await loadWithToken(loginRes.data.accessToken, nextRole);
      return { ok: true, role: nextRole, message: "Đăng nhập thành công." };
    },
    [role, saveToken, loadWithToken]
  );

  function appendAuditLog(screenCode: string, action: string, target: string) {
    const now = new Date().toISOString().replace("T", " ").slice(0, 19);
    setAuditLogs((prev) => [
      {
        id: `AUD-${1043 + prev.length}`,
        timestamp: now,
        actorRole: role,
        screenCode,
        action,
        target,
      },
      ...prev,
    ]);
  }

  async function createPartnerLotLive(payload: {
    lotName: string;
    address: string;
    ownerFullName: string;
    ownerEmail: string;
    ownerPhone: string;
    lotType: string;
    operatingMode: string;
    environment: string;
    motorbikeCapacity: number;
    carCapacity: number;
  }): Promise<ActionResult> {
    const res = await authedFetch("/api/v1/super-admin/partners", {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Tạo đối tác & bãi xe mới thất bại" };
    await refreshControlData();
    return { ok: true, message: `Đã tạo đối tác & bãi xe "${payload.lotName}" xuống PostgreSQL và ghi audit log.` };
  }

  async function adjustLotCapacityLive(
    lotId: string,
    newTotalCapacity: number,
    reason: string
  ): Promise<ActionResult> {
    const res = await authedFetch(`/api/v1/super-admin/lots/${lotId}/capacity`, {
      method: "PATCH",
      body: { newTotalCapacity, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Điều chỉnh sức chứa thất bại" };
    await refreshControlData();
    return { ok: true, message: `Đã điều chỉnh sức chứa tổng lên ${newTotalCapacity} chỗ trên PostgreSQL.` };
  }

  async function updateLotCapabilitiesLive(
    lotId: string,
    configVersion: number,
    payload: {
      lotType?: string;
      operatingMode?: string;
      uiPreset?: string;
      capabilities: Record<string, boolean>;
      reason: string;
    }
  ): Promise<ActionResult> {
    const res = await authedFetch<{ configVersion: number }>(
      `/api/v1/super-admin/lots/${lotId}/capabilities`,
      {
        method: "PATCH",
        ifMatch: `"${configVersion}"`,
        body: payload,
      }
    );
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật cấu hình bãi xe thất bại" };
    await refreshControlData();
    return {
      ok: true,
      newVersion: res.data?.configVersion ?? configVersion + 1,
      message: `Đã lưu cấu hình lên PostgreSQL (phiên bản v${res.data?.configVersion ?? configVersion + 1}) và ghi nhật ký kiểm toán.`,
    };
  }

  async function updatePostpaidLive(
    userId: string,
    payload: { creditLimit?: number; creditStatus?: string; reason: string }
  ): Promise<ActionResult> {
    const res = await authedFetch<LivePostpaidAccount>(`/api/v1/super-admin/postpaid/${userId}`, {
      method: "PATCH",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật ví trả sau thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã cập nhật chính sách ví trả sau trên PostgreSQL và ghi audit log." };
  }

  async function sendPostpaidReminderLive(userId: string, message?: string): Promise<ActionResult> {
    const res = await authedFetch(`/api/v1/super-admin/postpaid/${userId}/remind`, {
      method: "POST",
      body: message ? { message } : {},
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Gửi thông báo nhắc nợ thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã gửi thông báo nhắc nợ vào bảng notifications và ghi nhật ký kiểm toán." };
  }

  async function fetchPostpaidHistoryLive(userId: string): Promise<LivePostpaidHistoryItem[]> {
    const res = await authedFetch<LivePostpaidHistoryItem[]>(`/api/v1/super-admin/postpaid/${userId}/history`);
    return res.ok && res.data ? res.data : [];
  }

  async function updatePartnerStatusLive(
    lotId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ): Promise<ActionResult> {
    const res = await authedFetch<LivePartnerSummary>(`/api/v1/super-admin/partners/${lotId}/status`, {
      method: "PATCH",
      body: { status, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật trạng thái đối tác thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã lưu trạng thái đối tác xuống PostgreSQL và ghi nhật ký kiểm toán." };
  }

  async function updateCustomerStatusLive(
    userId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ): Promise<ActionResult> {
    const res = await authedFetch(`/api/v1/super-admin/customers/${userId}/status`, {
      method: "PATCH",
      body: { status, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật trạng thái người dùng thất bại" };
    await refreshControlData();
    return {
      ok: true,
      message:
        status === "SUSPENDED"
          ? "Đã tạm khóa tài khoản người dùng & thu hồi toàn bộ phiên đăng nhập trên PostgreSQL."
          : "Đã mở khóa tài khoản người dùng trên PostgreSQL.",
    };
  }

  async function reviewKycVehicleLive(
    vehicleId: string,
    decision: "APPROVED" | "REJECTED"
  ): Promise<ActionResult> {
    const res = await authedFetch<LiveKycVehicle>(`/api/v1/super-admin/kyc-vehicles/${vehicleId}`, {
      method: "PATCH",
      body: { decision },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật hồ sơ KYC xe thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã lưu quyết định duyệt phương tiện xuống PostgreSQL." };
  }

  async function createControlStaffLive(payload: {
    fullName: string;
    email: string;
    phone: string;
    role: PlatformRole;
  }): Promise<ActionResult> {
    const res = await authedFetch<LiveControlStaff>("/api/v1/super-admin/staff", {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thêm nhân sự nội bộ thất bại" };
    await refreshControlData();
    return { ok: true, message: `Đã tạo tài khoản nhân sự nội bộ ${payload.fullName} (2FA bật sẵn) trên PostgreSQL.` };
  }

  async function updateControlStaffLive(
    roleGrantId: string,
    payload: { status?: "ACTIVE" | "SUSPENDED"; role?: PlatformRole }
  ): Promise<ActionResult> {
    const res = await authedFetch<LiveControlStaff>(`/api/v1/super-admin/staff/${roleGrantId}`, {
      method: "PATCH",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật nhân sự nội bộ thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã cập nhật quyền/trạng thái nhân sự nội bộ trên PostgreSQL." };
  }

  async function settlePartnerLotLive(
    lotId: string,
    transferRef: string,
    reason?: string,
    settlementId?: string | null
  ): Promise<ActionResult> {
    const cleanRef = transferRef.trim().toUpperCase();
    const res = await authedFetch<LiveSettlementItem>(`/api/v1/super-admin/finance/settlements/${lotId}/settle`, {
      method: "POST",
      body: {
        settlementId: settlementId ?? null,
        transferRef: cleanRef,
        idempotencyKey: `UI-${lotId.slice(0, 8)}-${cleanRef}`,
        reason,
      },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Chốt đối soát thất bại" };
    await refreshControlData();
    return {
      ok: true,
      message: `Đã xác nhận chi trả đối soát (chứng từ ${res.data?.transferRef ?? cleanRef}) vào PostgreSQL.`,
    };
  }

  async function updatePaymentConfigLive(payload: {
    gateways: LivePaymentGatewayConfig[];
    denominations: LiveTopupDenominationConfig[];
    expectedVersion?: number;
    reason: string;
  }): Promise<ActionResult> {
    const res = await authedFetch<LivePaymentConfig>("/api/v1/super-admin/payments/config", {
      method: "PUT",
      ifMatch: payload.expectedVersion !== undefined ? `"${payload.expectedVersion}"` : null,
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Lưu cấu hình thanh toán thất bại" };
    await refreshControlData();
    return {
      ok: true,
      newVersion: res.data?.version,
      message: `Đã lưu cấu hình cổng thanh toán & mệnh giá nạp nhanh (v${res.data?.version ?? ""}) xuống PostgreSQL.`,
    };
  }

  async function createDisputeLive(payload: {
    smartId: string;
    lotId?: string | null;
    subject: string;
    message: string;
  }): Promise<ActionResult> {
    const res = await authedFetch<LiveDisputeTicket>("/api/v1/super-admin/disputes", {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Tạo phiếu khiếu nại thất bại" };
    await refreshControlData();
    return { ok: true, message: `Đã tạo phiếu tranh chấp #${res.data?.code ?? ""} và lưu vào PostgreSQL.` };
  }

  async function updateDisputeLive(
    ticketId: string,
    payload: { status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED"; resolutionNote: string }
  ): Promise<ActionResult> {
    const res = await authedFetch<LiveDisputeTicket>(`/api/v1/super-admin/disputes/${ticketId}`, {
      method: "PATCH",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật phiếu tranh chấp thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã cập nhật tiến độ xử lý tranh chấp & lưu lịch sử trao đổi xuống PostgreSQL." };
  }

  async function createCampaignLive(payload: {
    code: string;
    title: string;
    discountType: "FIXED_VND" | "PERCENT";
    discountValue: number;
    maxDiscount?: number;
    usageLimit?: number;
    validDays?: number;
  }): Promise<ActionResult> {
    const res = await authedFetch<LiveCampaignItem>("/api/v1/super-admin/marketing/campaigns", {
      method: "POST",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Tạo chiến dịch thất bại" };
    await refreshControlData();
    return { ok: true, message: `Đã phát hành mã ưu đãi "${payload.code.toUpperCase()}" xuống PostgreSQL.` };
  }

  async function updateCampaignLive(
    promoId: string,
    payload: { active?: boolean; discountValue?: number }
  ): Promise<ActionResult> {
    const res = await authedFetch<LiveCampaignItem>(`/api/v1/super-admin/marketing/campaigns/${promoId}`, {
      method: "PATCH",
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật chiến dịch thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã cập nhật trạng thái/giá trị chiến dịch trên PostgreSQL." };
  }

  async function performDeviceActionLive(
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE" | "SET_OFFLINE",
    reason?: string
  ): Promise<ActionResult> {
    const res = await authedFetch<LiveMonitoringDevice>(`/api/v1/super-admin/monitoring/devices/${deviceId}/action`, {
      method: "POST",
      body: { action, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thao tác thiết bị thất bại" };
    await refreshControlData();
    return {
      ok: true,
      message:
        action === "PING" || action === "RESTART"
          ? `Đã gửi yêu cầu ${action} tới thiết bị (đang chờ tín hiệu heartbeat xác nhận thực tế).`
          : `Đã cập nhật trạng thái thiết bị (${action}) trên PostgreSQL.`,
    };
  }

  async function revokeAuthSessionLive(sessionId: string, reason?: string): Promise<ActionResult> {
    const res = await authedFetch(`/api/v1/super-admin/security/sessions/${sessionId}/revoke`, {
      method: "POST",
      body: reason ? { reason } : {},
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Thu hồi phiên đăng nhập thất bại" };
    await refreshControlData();
    return { ok: true, message: "Đã thu hồi phiên đăng nhập từ xa trên PostgreSQL và ghi audit log." };
  }

  async function toggleMaintenanceLive(enabled: boolean, reason?: string): Promise<ActionResult> {
    const res = await authedFetch<LiveMaintenanceState>("/api/v1/super-admin/settings/maintenance", {
      method: "POST",
      body: { enabled, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật chế độ bảo trì thất bại" };
    await refreshControlData();
    return {
      ok: true,
      message: enabled
        ? "Đã bật chế độ bảo trì toàn hệ thống (lưu vào system_settings + audit_logs)."
        : "Đã tắt chế độ bảo trì toàn hệ thống (lưu vào system_settings + audit_logs).",
    };
  }

  async function updatePlatformPoliciesLive(payload: {
    commissionRatePercent: number;
    defaultHoldMinutes: number;
    defaultPostpaidLimitVnd: number;
    overdueLockDays: number;
    announcementActive: boolean;
    systemAnnouncement: string;
    expectedVersion?: number;
    reason: string;
  }): Promise<ActionResult> {
    const res = await authedFetch<LivePlatformPolicies>("/api/v1/super-admin/settings/policies", {
      method: "PUT",
      ifMatch: payload.expectedVersion !== undefined ? `"${payload.expectedVersion}"` : null,
      body: payload,
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Lưu chính sách nền tảng thất bại" };
    await refreshControlData();
    return {
      ok: true,
      newVersion: res.data?.version,
      message: `Đã lưu chính sách nền tảng (phiên bản v${res.data?.version ?? ""}) xuống PostgreSQL và ghi audit log.`,
    };
  }

  return (
    <RoleContext.Provider
      value={{
        role,
        setRole,
        backendConnected,
        accessToken,
        liveLots,
        liveSessions,
        livePostpaid,
        liveCustomers,
        livePartners,
        liveKycVehicles,
        liveMaintenance,
        liveControlStaff,
        liveFinance,
        livePaymentConfig,
        liveDisputes,
        liveMarketing,
        liveMonitoring,
        liveAuthSessions,
        livePolicies,
        auditLogs,
        appendAuditLog,
        refreshControlData,
        loginWithCredentials,
        createPartnerLotLive,
        adjustLotCapacityLive,
        updateLotCapabilitiesLive,
        updatePostpaidLive,
        sendPostpaidReminderLive,
        fetchPostpaidHistoryLive,
        updatePartnerStatusLive,
        updateCustomerStatusLive,
        reviewKycVehicleLive,
        createControlStaffLive,
        updateControlStaffLive,
        settlePartnerLotLive,
        updatePaymentConfigLive,
        createDisputeLive,
        updateDisputeLive,
        createCampaignLive,
        updateCampaignLive,
        performDeviceActionLive,
        revokeAuthSessionLive,
        toggleMaintenanceLive,
        updatePlatformPoliciesLive,
      }}
    >
      {children}
    </RoleContext.Provider>
  );
}

export function useControlRole(): RoleContextValue {
  const ctx = useContext(RoleContext);
  if (!ctx) {
    throw new Error("useControlRole must be used within RoleProvider");
  }
  return ctx;
}
