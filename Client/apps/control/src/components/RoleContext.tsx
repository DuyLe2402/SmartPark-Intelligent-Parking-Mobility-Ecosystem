"use client";

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import {
  formatShortVnTime,
  smartParkFetch,
  type AuthLoginResponse,
  type LiveAuditLog,
  type LiveCustomerSummary,
  type LiveKycVehicle,
  type LiveLotSummary,
  type LiveMaintenanceState,
  type LivePartnerSummary,
  type LivePostpaidAccount,
  type LiveSystemSession,
  type PlatformRole,
} from "@smartpark/ui";
import { INITIAL_AUDIT_LOGS, type AuditLogItem } from "@/lib/mock-data";

const DEV_CONTROL_ACCOUNTS: Record<PlatformRole, { identifier: string; password: string; totpCode: string }> = {
  SYS_ADMIN: { identifier: "admin.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
  SYS_ACCOUNTANT: { identifier: "accountant.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
  SYS_SUPPORT: { identifier: "support.dev@smartpark.local", password: "SmartPark@2026", totpCode: "123456" },
};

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
  auditLogs: AuditLogItem[];
  appendAuditLog: (screenCode: string, action: string, target: string) => void;
  refreshControlData: () => Promise<void>;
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
  ) => Promise<{ ok: boolean; message: string; newVersion?: number }>;
  updatePostpaidLive: (
    userId: string,
    payload: { creditLimit?: number; creditStatus?: string; reason: string }
  ) => Promise<{ ok: boolean; message: string }>;
  updatePartnerStatusLive: (
    lotId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ) => Promise<{ ok: boolean; message: string }>;
  reviewKycVehicleLive: (
    vehicleId: string,
    decision: "APPROVED" | "REJECTED"
  ) => Promise<{ ok: boolean; message: string }>;
  toggleMaintenanceLive: (enabled: boolean) => Promise<{ ok: boolean; message: string }>;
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
  const [liveLots, setLiveLots] = useState<LiveLotSummary[]>([]);
  const [liveSessions, setLiveSessions] = useState<LiveSystemSession[]>([]);
  const [livePostpaid, setLivePostpaid] = useState<LivePostpaidAccount[]>([]);
  const [liveCustomers, setLiveCustomers] = useState<LiveCustomerSummary[]>([]);
  const [livePartners, setLivePartners] = useState<LivePartnerSummary[]>([]);
  const [liveKycVehicles, setLiveKycVehicles] = useState<LiveKycVehicle[]>([]);
  const [liveMaintenance, setLiveMaintenance] = useState<LiveMaintenanceState | null>(null);
  const [auditLogs, setAuditLogs] = useState<AuditLogItem[]>(INITIAL_AUDIT_LOGS);

  const loadWithToken = useCallback(async (token: string) => {
    const [lotsRes, sessRes, postRes, auditRes, custRes, partnerRes, kycRes, maintRes] = await Promise.all([
      smartParkFetch<LiveLotSummary[]>("/api/v1/super-admin/lots", { token }),
      smartParkFetch<LiveSystemSession[]>("/api/v1/super-admin/sessions", { token }),
      smartParkFetch<LivePostpaidAccount[]>("/api/v1/super-admin/postpaid", { token }),
      smartParkFetch<LiveAuditLog[]>("/api/v1/super-admin/audit-logs", { token }),
      smartParkFetch<LiveCustomerSummary[]>("/api/v1/super-admin/customers", { token }),
      smartParkFetch<LivePartnerSummary[]>("/api/v1/super-admin/partners", { token }),
      smartParkFetch<LiveKycVehicle[]>("/api/v1/super-admin/kyc-vehicles", { token }),
      smartParkFetch<LiveMaintenanceState>("/api/v1/super-admin/settings/maintenance", { token }),
    ]);

    if (lotsRes.ok && lotsRes.data) setLiveLots(lotsRes.data);
    if (sessRes.ok && sessRes.data) setLiveSessions(sessRes.data);
    if (postRes.ok && postRes.data) setLivePostpaid(postRes.data);
    if (custRes.ok && custRes.data) setLiveCustomers(custRes.data);
    if (partnerRes.ok && partnerRes.data) setLivePartners(partnerRes.data);
    if (kycRes.ok && kycRes.data) setLiveKycVehicles(kycRes.data);
    if (maintRes.ok && maintRes.data) setLiveMaintenance(maintRes.data);
    if (auditRes.ok && auditRes.data && auditRes.data.length > 0) {
      setAuditLogs(auditRes.data.map(mapAuditRow));
    }
  }, []);

  useEffect(() => {
    let active = true;
    async function connectRole() {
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
        setAccessToken(loginRes.data.accessToken);
        await loadWithToken(loginRes.data.accessToken);
      } else {
        setBackendConnected(false);
        setAccessToken(null);
      }
    }
    void connectRole();
    return () => {
      active = false;
    };
  }, [role, loadWithToken]);

  const refreshControlData = useCallback(async () => {
    if (!accessToken) return;
    await loadWithToken(accessToken);
  }, [accessToken, loadWithToken]);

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
  ): Promise<{ ok: boolean; message: string; newVersion?: number }> {
    if (!accessToken) {
      return { ok: false, message: "Backend chưa kết nối" };
    }
    const res = await smartParkFetch<{ configVersion: number }>(
      `/api/v1/super-admin/lots/${lotId}/capabilities`,
      {
        method: "PATCH",
        token: accessToken,
        ifMatch: `"${configVersion}"`,
        body: payload,
      }
    );
    if (!res.ok) {
      return { ok: false, message: res.errorMessage ?? "Cập nhật cấu hình bãi xe thất bại" };
    }
    await loadWithToken(accessToken);
    return {
      ok: true,
      newVersion: res.data?.configVersion ?? configVersion + 1,
      message: `Đã lưu cấu hình lên PostgreSQL (phiên bản v${res.data?.configVersion ?? configVersion + 1}) và ghi nhật ký kiểm toán.`,
    };
  }

  async function updatePostpaidLive(
    userId: string,
    payload: { creditLimit?: number; creditStatus?: string; reason: string }
  ): Promise<{ ok: boolean; message: string }> {
    if (!accessToken) {
      return { ok: false, message: "Backend chưa kết nối" };
    }
    const res = await smartParkFetch<LivePostpaidAccount>(`/api/v1/super-admin/postpaid/${userId}`, {
      method: "PATCH",
      token: accessToken,
      body: payload,
    });
    if (!res.ok) {
      return { ok: false, message: res.errorMessage ?? "Cập nhật ví trả sau thất bại" };
    }
    await loadWithToken(accessToken);
    return { ok: true, message: "Đã cập nhật chính sách ví trả sau trên PostgreSQL và ghi audit log." };
  }

  async function updatePartnerStatusLive(
    lotId: string,
    status: "ACTIVE" | "SUSPENDED",
    reason?: string
  ): Promise<{ ok: boolean; message: string }> {
    if (!accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LivePartnerSummary>(`/api/v1/super-admin/partners/${lotId}/status`, {
      method: "PATCH",
      token: accessToken,
      body: { status, reason },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật trạng thái đối tác thất bại" };
    await loadWithToken(accessToken);
    return { ok: true, message: "Đã lưu trạng thái đối tác xuống PostgreSQL và ghi nhật ký kiểm toán." };
  }

  async function reviewKycVehicleLive(
    vehicleId: string,
    decision: "APPROVED" | "REJECTED"
  ): Promise<{ ok: boolean; message: string }> {
    if (!accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveKycVehicle>(`/api/v1/super-admin/kyc-vehicles/${vehicleId}`, {
      method: "PATCH",
      token: accessToken,
      body: { decision },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật hồ sơ KYC xe thất bại" };
    await loadWithToken(accessToken);
    return { ok: true, message: "Đã lưu quyết định duyệt phương tiện xuống PostgreSQL." };
  }

  async function toggleMaintenanceLive(enabled: boolean): Promise<{ ok: boolean; message: string }> {
    if (!accessToken) return { ok: false, message: "Backend chưa kết nối" };
    const res = await smartParkFetch<LiveMaintenanceState>("/api/v1/super-admin/settings/maintenance", {
      method: "POST",
      token: accessToken,
      body: { enabled },
    });
    if (!res.ok) return { ok: false, message: res.errorMessage ?? "Cập nhật chế độ bảo trì thất bại" };
    await loadWithToken(accessToken);
    return {
      ok: true,
      message: enabled
        ? "Đã bật chế độ bảo trì toàn hệ thống (lưu vào system_settings + audit_logs)."
        : "Đã tắt chế độ bảo trì toàn hệ thống (lưu vào system_settings + audit_logs).",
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
        auditLogs,
        appendAuditLog,
        refreshControlData,
        updateLotCapabilitiesLive,
        updatePostpaidLive,
        updatePartnerStatusLive,
        reviewKycVehicleLive,
        toggleMaintenanceLive,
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
