"use client";

import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import {
  formatShortVnTime,
  smartParkFetch,
  type ApiResult,
  type AuthLoginResponse,
  type LiveGoDashboard,
  type LiveLotSummary,
  type LiveSmartPassQrResponse,
} from "@smartpark/ui";

interface GoTransaction {
  id: string;
  title: string;
  time: string;
  amount: number;
  type: "TOPUP" | "PAY";
}

export interface GoActiveSession {
  id: string;
  shortCode: string;
  lotName: string;
  plate: string;
  vehicleType: string;
  entryTime: string;
  fee: number;
  status: string;
}

export interface GoCreditSummary {
  creditEnabled: boolean;
  creditLimit: number;
  creditUsed: number;
  creditStatus: string;
}

interface GoStateValue {
  backendConnected: boolean;
  userFullName: string;
  userSmartId: string;
  userEmail: string;
  userPhone: string;
  largeText: boolean;
  toggleLargeText: () => void;
  mainBalance: number;
  bonusBalance: number;
  creditSummary: GoCreditSummary;
  autoPay: boolean;
  toggleAutoPayLive: (enabled: boolean) => Promise<{ ok: boolean; message: string }>;
  sessionPaid: boolean;
  activeSessionId: string | null;
  activeSession: GoActiveSession | null;
  parkingNote: string;
  saveParkingNoteLive: (note: string) => Promise<{ ok: boolean; message: string }>;
  transactions: GoTransaction[];
  reservations: LiveGoDashboard["reservations"];
  publicLots: LiveLotSummary[];
  vehicles: LiveGoDashboard["vehicles"];
  loginWithCredentials: (payload: {
    identifier: string;
    password: string;
  }) => Promise<{ ok: boolean; message: string }>;
  logoutGo: () => Promise<void>;
  topupWallet: (amount: number, channel?: string) => Promise<{ ok: boolean; message: string }>;
  payCurrentSession: () => Promise<{ ok: boolean; message: string }>;
  createReservationLive: (
    lotId: string,
    arrivalInMinutes?: number,
    vehicleId?: string
  ) => Promise<{ ok: boolean; message: string }>;
  cancelReservationLive: (reservationId: string) => Promise<{ ok: boolean; message: string }>;
  addVehicleLive: (plate: string, vehicleType: string) => Promise<{ ok: boolean; message: string }>;
  toggleTheftLockLive: (vehicleId: string, theftLocked: boolean) => Promise<{ ok: boolean; message: string }>;
  removeVehicleLive: (vehicleId: string) => Promise<{ ok: boolean; message: string }>;
  issueSmartPassQrLive: () => Promise<{ ok: boolean; message?: string; data?: LiveSmartPassQrResponse }>;
}

const GoContext = createContext<GoStateValue | null>(null);

const DEFAULT_CREDIT: GoCreditSummary = {
  creditEnabled: false,
  creditLimit: 0,
  creditUsed: 0,
  creditStatus: "INACTIVE",
};

export function GoProvider({ children }: { children: ReactNode }) {
  const [backendConnected, setBackendConnected] = useState(false);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const tokenRef = useRef<string | null>(null);
  const loggedOutRef = useRef(false);

  const [userFullName, setUserFullName] = useState("Đang tải...");
  const [userSmartId, setUserSmartId] = useState("—");
  const [userEmail, setUserEmail] = useState("");
  const [userPhone, setUserPhone] = useState("");
  const [largeText, setLargeText] = useState(false);
  const [mainBalance, setMainBalance] = useState(0);
  const [bonusBalance, setBonusBalance] = useState(0);
  const [creditSummary, setCreditSummary] = useState<GoCreditSummary>(DEFAULT_CREDIT);
  const [autoPay, setAutoPay] = useState(false);
  const [sessionPaid, setSessionPaid] = useState(false);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [activeSession, setActiveSession] = useState<GoActiveSession | null>(null);
  const [parkingNote, setParkingNote] = useState("");
  const [transactions, setTransactions] = useState<GoTransaction[]>([]);
  const [reservations, setReservations] = useState<LiveGoDashboard["reservations"]>([]);
  const [publicLots, setPublicLots] = useState<LiveLotSummary[]>([]);
  const [vehicles, setVehicles] = useState<LiveGoDashboard["vehicles"]>([]);

  const saveToken = useCallback((token: string | null) => {
    tokenRef.current = token;
    setAccessToken(token);
  }, []);

  const applyDashboard = useCallback((data: LiveGoDashboard) => {
    setUserFullName(data.fullName);
    setUserSmartId(data.smartId);
    setUserEmail(data.email ?? "");
    setUserPhone(data.phone ?? "");
    setMainBalance(data.wallet.mainBalance);
    setBonusBalance(data.wallet.bonusBalance);
    setAutoPay(data.wallet.oneTapEnabled);
    setCreditSummary({
      creditEnabled: data.wallet.creditEnabled,
      creditLimit: data.wallet.creditLimit,
      creditUsed: data.wallet.creditUsed,
      creditStatus: data.wallet.creditStatus,
    });
    setVehicles(data.vehicles);
    setReservations(data.reservations ?? []);

    const openSession = data.sessions.find(
      (s) => s.status === "ACTIVE" || s.status === "AWAITING_PAYMENT" || s.status === "PAID"
    );
    if (openSession) {
      setActiveSessionId(openSession.id);
      setActiveSession({
        id: openSession.id,
        shortCode: openSession.id.slice(0, 8).toUpperCase(),
        lotName: openSession.lotName,
        plate: openSession.plate,
        vehicleType: openSession.vehicleType,
        entryTime: formatShortVnTime(openSession.entryAt),
        fee: openSession.totalFee,
        status: openSession.status,
      });
      setSessionPaid(openSession.status === "PAID");
      setParkingNote(openSession.parkingNote ?? "");
    } else {
      setActiveSessionId(null);
      setActiveSession(null);
      setSessionPaid(false);
      setParkingNote("");
    }
    setTransactions(
      data.transactions.map((t) => ({
        id: t.id.slice(0, 8).toUpperCase(),
        title:
          t.type === "TOPUP"
            ? "Nạp ví SmartPark"
            : t.type === "TOPUP_BONUS"
              ? "Thưởng nạp ví SmartPark"
              : t.type === "POSTPAID_CHARGE"
                ? "Ghi nhận ví trả sau"
                : "Thanh toán phí gửi xe",
        time: formatShortVnTime(t.createdAt),
        amount: t.delta,
        type: t.delta >= 0 ? "TOPUP" : "PAY",
      }))
    );
  }, []);

  const refreshOrReauthenticate = useCallback(async (): Promise<string | null> => {
    if (loggedOutRef.current) return null;
    const refreshRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/refresh", {
      method: "POST",
      body: { deviceLabel: "SmartPark Go Web" },
    });
    if (refreshRes.ok && refreshRes.data?.accessToken) {
      setBackendConnected(true);
      saveToken(refreshRes.data.accessToken);
      return refreshRes.data.accessToken;
    }
    setBackendConnected(false);
    saveToken(null);
    return null;
  }, [saveToken]);

  const authedFetch = useCallback(
    async <T,>(
      path: string,
      options: {
        method?: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
        idempotencyKey?: string | null;
        body?: unknown;
      } = {}
    ): Promise<ApiResult<T>> => {
      let token = tokenRef.current;
      if (!token) {
        token = await refreshOrReauthenticate();
      }
      if (!token) {
        return {
          ok: false,
          status: 401,
          errorMessage: "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại SmartPark Go.",
        };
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

  const refreshGoLive = useCallback(
    async (token: string | null) => {
      const lotsRes = await smartParkFetch<LiveLotSummary[]>("/api/v1/public/lots");
      if (lotsRes.ok && lotsRes.data) {
        setPublicLots(lotsRes.data);
      }
      if (token) {
        const dashRes = await smartParkFetch<LiveGoDashboard>("/api/v1/me/dashboard", { token });
        if (dashRes.ok && dashRes.data) {
          applyDashboard(dashRes.data);
        }
      }
    },
    [applyDashboard]
  );

  useEffect(() => {
    let active = true;
    async function connectGo() {
      const lotsRes = await smartParkFetch<LiveLotSummary[]>("/api/v1/public/lots");
      if (!active) return;
      if (lotsRes.ok && lotsRes.data) {
        setPublicLots(lotsRes.data);
      }
      // 1. Try restoring existing authenticated Go user via HttpOnly refresh cookie
      const refreshRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/refresh", {
        method: "POST",
        body: { deviceLabel: "SmartPark Go Web" },
      });
      if (!active) return;
      if (refreshRes.ok && refreshRes.data?.accessToken) {
        setBackendConnected(true);
        saveToken(refreshRes.data.accessToken);
        await refreshGoLive(refreshRes.data.accessToken);
        return;
      }
      if (loggedOutRef.current) return;
      // 2. First-load dev sandbox bootstrap if no cookie exists yet
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "GO",
          identifier: "driver.dev@smartpark.local",
          password: "SmartPark@2026",
          deviceLabel: "SmartPark Go Web",
        },
      });
      if (!active) return;
      if (loginRes.ok && loginRes.data?.accessToken) {
        setBackendConnected(true);
        saveToken(loginRes.data.accessToken);
        await refreshGoLive(loginRes.data.accessToken);
      } else {
        setBackendConnected(false);
        saveToken(null);
      }
    }
    void connectGo();
    return () => {
      active = false;
    };
  }, [refreshGoLive, saveToken]);

  // Silent keep-alive refresh every 8 minutes (JWT TTL is 10 minutes)
  useEffect(() => {
    if (!accessToken) return;
    const timer = window.setInterval(() => {
      void refreshOrReauthenticate();
    }, 8 * 60 * 1000);
    return () => window.clearInterval(timer);
  }, [accessToken, refreshOrReauthenticate]);

  const loginWithCredentials = useCallback(
    async (payload: { identifier: string; password: string }): Promise<{ ok: boolean; message: string }> => {
      const loginRes = await smartParkFetch<AuthLoginResponse>("/api/v1/auth/login", {
        method: "POST",
        body: {
          portal: "GO",
          identifier: payload.identifier.trim(),
          password: payload.password,
          deviceLabel: "SmartPark Go Web",
        },
      });
      if (!loginRes.ok || !loginRes.data?.accessToken) {
        return {
          ok: false,
          message: loginRes.errorMessage ?? "Đăng nhập thất bại. Vui lòng kiểm tra tài khoản và mật khẩu.",
        };
      }
      loggedOutRef.current = false;
      setBackendConnected(true);
      saveToken(loginRes.data.accessToken);
      await refreshGoLive(loginRes.data.accessToken);
      return { ok: true, message: "Đăng nhập SmartPark Go thành công." };
    },
    [refreshGoLive, saveToken]
  );

  const logoutGo = useCallback(async () => {
    loggedOutRef.current = true;
    if (tokenRef.current) {
      await smartParkFetch("/api/v1/auth/logout", {
        method: "POST",
        token: tokenRef.current,
      });
    }
    saveToken(null);
    setBackendConnected(false);
    setUserFullName("Chưa đăng nhập");
    setUserSmartId("—");
    setUserEmail("");
    setUserPhone("");
    setMainBalance(0);
    setBonusBalance(0);
    setCreditSummary(DEFAULT_CREDIT);
    setAutoPay(false);
    setSessionPaid(false);
    setActiveSessionId(null);
    setActiveSession(null);
    setParkingNote("");
    setTransactions([]);
    setReservations([]);
    setVehicles([]);
  }, [saveToken]);

  function toggleLargeText() {
    setLargeText((v) => !v);
  }

  async function topupWallet(amount: number, channel = "VIETQR"): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>("/api/v1/me/wallet/topup", {
      method: "POST",
      idempotencyKey: `go-topup-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      body: { amount, channel },
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Nạp tiền vào ví thất bại." };
    }
    applyDashboard(res.data);
    return { ok: true, message: "Nạp tiền vào ví SmartPark thành công (đã lưu PostgreSQL)." };
  }

  async function toggleAutoPayLive(enabled: boolean): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>("/api/v1/me/wallet/auto-pay", {
      method: "PATCH",
      body: { enabled },
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Không thể cập nhật cài đặt Auto-Pay." };
    }
    applyDashboard(res.data);
    return {
      ok: true,
      message: enabled
        ? "Đã bật tự động trừ ví khi ra cổng (Auto-Pay)."
        : "Đã tắt tự động trừ ví khi ra cổng (Auto-Pay).",
    };
  }

  async function payCurrentSession(): Promise<{ ok: boolean; message: string }> {
    if (!activeSessionId) {
      return { ok: false, message: "Hiện chưa có phiên gửi xe đang hoạt động để thanh toán." };
    }
    if (sessionPaid) {
      return { ok: true, message: "Phiên gửi xe đã được thanh toán trước đó." };
    }
    const res = await authedFetch<LiveGoDashboard>(`/api/v1/me/sessions/${activeSessionId}/pay`, {
      method: "POST",
      idempotencyKey: `go-pay-${activeSessionId}-${Date.now()}`,
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Thanh toán phiên gửi xe thất bại." };
    }
    applyDashboard(res.data);
    return {
      ok: true,
      message:
        "Thanh toán thành công! Lưu ý: Trạng thái đã thanh toán tách biệt với xác nhận xe ra khỏi bãi — vui lòng đưa mã SmartPass tại cổng ra để hoàn tất.",
    };
  }

  async function saveParkingNoteLive(note: string): Promise<{ ok: boolean; message: string }> {
    if (!activeSessionId) {
      return { ok: false, message: "Chưa có phiên gửi xe đang hoạt động để lưu vị trí đỗ." };
    }
    const res = await authedFetch<LiveGoDashboard>(`/api/v1/me/sessions/${activeSessionId}/note`, {
      method: "PATCH",
      body: { note },
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Không thể lưu ghi chú vị trí đỗ." };
    }
    applyDashboard(res.data);
    return { ok: true, message: "Đã lưu ghi chú vị trí đỗ xe." };
  }

  async function createReservationLive(
    lotId: string,
    arrivalInMinutes = 30,
    vehicleId?: string
  ): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>("/api/v1/me/reservations", {
      method: "POST",
      body: { lotId, vehicleId: vehicleId || undefined, arrivalInMinutes },
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Đặt chỗ thất bại" };
    }
    applyDashboard(res.data);
    await refreshGoLive(tokenRef.current);
    return { ok: true, message: "Đã đặt chỗ & giữ suất thật trên PostgreSQL (+1 held trên toàn hệ thống)." };
  }

  async function cancelReservationLive(reservationId: string): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>(`/api/v1/me/reservations/${reservationId}`, {
      method: "DELETE",
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Không thể hủy đặt chỗ." };
    }
    applyDashboard(res.data);
    await refreshGoLive(tokenRef.current);
    return { ok: true, message: "Đã hủy đặt chỗ và giải phóng suất giữ (-1 held)." };
  }

  async function addVehicleLive(plate: string, vehicleType: string): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>("/api/v1/me/vehicles", {
      method: "POST",
      body: { plate, vehicleType },
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Đăng ký xe thất bại" };
    applyDashboard(res.data);
    return { ok: true, message: "Đã đăng ký phương tiện mới vào PostgreSQL (chờ duyệt KYC tại Control)." };
  }

  async function toggleTheftLockLive(vehicleId: string, theftLocked: boolean): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>(`/api/v1/me/vehicles/${vehicleId}/theft-lock`, {
      method: "PATCH",
      body: { theftLocked },
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Cập nhật khóa chống trộm thất bại" };
    applyDashboard(res.data);
    return { ok: true, message: theftLocked ? "Đã bật khóa chống trộm trên PostgreSQL." : "Đã tắt khóa chống trộm trên PostgreSQL." };
  }

  async function removeVehicleLive(vehicleId: string): Promise<{ ok: boolean; message: string }> {
    const res = await authedFetch<LiveGoDashboard>(`/api/v1/me/vehicles/${vehicleId}`, {
      method: "DELETE",
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Không thể gỡ phương tiện" };
    applyDashboard(res.data);
    return { ok: true, message: "Đã gỡ phương tiện khỏi tài khoản trên PostgreSQL." };
  }

  async function issueSmartPassQrLive(): Promise<{
    ok: boolean;
    message?: string;
    data?: LiveSmartPassQrResponse;
  }> {
    const res = await authedFetch<LiveSmartPassQrResponse>("/api/v1/me/smartpass-qr", {
      method: "POST",
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Không thể cấp mã SmartPass QR mới" };
    }
    return { ok: true, data: res.data };
  }

  return (
    <GoContext.Provider
      value={{
        backendConnected,
        userFullName,
        userSmartId,
        userEmail,
        userPhone,
        largeText,
        toggleLargeText,
        mainBalance,
        bonusBalance,
        creditSummary,
        autoPay,
        toggleAutoPayLive,
        sessionPaid,
        activeSessionId,
        activeSession,
        parkingNote,
        saveParkingNoteLive,
        transactions,
        reservations,
        publicLots,
        vehicles,
        loginWithCredentials,
        logoutGo,
        topupWallet,
        payCurrentSession,
        createReservationLive,
        cancelReservationLive,
        addVehicleLive,
        toggleTheftLockLive,
        removeVehicleLive,
        issueSmartPassQrLive,
      }}
    >
      {children}
    </GoContext.Provider>
  );
}

export function useGo(): GoStateValue {
  const ctx = useContext(GoContext);
  if (!ctx) throw new Error("useGo must be used within GoProvider");
  return ctx;
}
