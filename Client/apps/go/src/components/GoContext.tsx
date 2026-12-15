"use client";

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import {
  formatShortVnTime,
  smartParkFetch,
  type AuthLoginResponse,
  type LiveGoDashboard,
  type LiveLotSummary,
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

interface GoStateValue {
  backendConnected: boolean;
  userFullName: string;
  userSmartId: string;
  largeText: boolean;
  toggleLargeText: () => void;
  mainBalance: number;
  bonusBalance: number;
  autoPay: boolean;
  setAutoPay: (v: boolean) => void;
  sessionPaid: boolean;
  activeSessionId: string | null;
  activeSession: GoActiveSession | null;
  parkingNote: string;
  setParkingNote: (note: string) => void;
  transactions: GoTransaction[];
  publicLots: LiveLotSummary[];
  vehicles: LiveGoDashboard["vehicles"];
  topupWallet: (amount: number, bonus: number) => void;
  payCurrentSession: (fee: number) => { ok: boolean; message: string };
  createReservationLive: (lotId: string, arrivalInMinutes?: number) => Promise<{ ok: boolean; message: string }>;
  addVehicleLive: (plate: string, vehicleType: string) => Promise<{ ok: boolean; message: string }>;
  toggleTheftLockLive: (vehicleId: string, theftLocked: boolean) => Promise<{ ok: boolean; message: string }>;
  removeVehicleLive: (vehicleId: string) => Promise<{ ok: boolean; message: string }>;
}

const GoContext = createContext<GoStateValue | null>(null);

export function GoProvider({ children }: { children: ReactNode }) {
  const [backendConnected, setBackendConnected] = useState(false);
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [userFullName, setUserFullName] = useState("Đang tải...");
  const [userSmartId, setUserSmartId] = useState("—");
  const [largeText, setLargeText] = useState(false);
  const [mainBalance, setMainBalance] = useState(0);
  const [bonusBalance, setBonusBalance] = useState(0);
  const [autoPay, setAutoPay] = useState(false);
  const [sessionPaid, setSessionPaid] = useState(false);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [activeSession, setActiveSession] = useState<GoActiveSession | null>(null);
  const [parkingNote, setParkingNote] = useState("");
  const [transactions, setTransactions] = useState<GoTransaction[]>([]);
  const [publicLots, setPublicLots] = useState<LiveLotSummary[]>([]);
  const [vehicles, setVehicles] = useState<LiveGoDashboard["vehicles"]>([]);

  const applyDashboard = useCallback((data: LiveGoDashboard) => {
    setUserFullName(data.fullName);
    setUserSmartId(data.smartId);
    setMainBalance(data.wallet.mainBalance);
    setBonusBalance(data.wallet.bonusBalance);
    setAutoPay(data.wallet.oneTapEnabled);
    setVehicles(data.vehicles);
    const openSession = data.sessions.find((s) => s.status === "ACTIVE" || s.status === "AWAITING_PAYMENT" || s.status === "PAID");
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
        setAccessToken(loginRes.data.accessToken);
        await refreshGoLive(loginRes.data.accessToken);
      } else {
        setBackendConnected(false);
        setAccessToken(null);
      }
    }
    void connectGo();
    return () => {
      active = false;
    };
  }, [refreshGoLive]);

  function toggleLargeText() {
    setLargeText((v) => !v);
  }

  function topupWallet(amount: number, bonus: number) {
    setMainBalance((prev) => prev + amount);
    if (bonus > 0) setBonusBalance((prev) => prev + bonus);
    setTransactions((prev) => [
      {
        id: `TX-${882 + prev.length}`,
        title: "Nạp ví nhanh SmartPark",
        time: "Vừa xong",
        amount,
        type: "TOPUP",
      },
      ...prev,
    ]);
    if (backendConnected && accessToken) {
      void smartParkFetch<LiveGoDashboard>("/api/v1/me/wallet/topup", {
        method: "POST",
        token: accessToken,
        body: { amount, channel: "VIETQR" },
      }).then((res) => {
        if (res.ok && res.data) applyDashboard(res.data);
      });
    }
  }

  function payCurrentSession(fee: number): { ok: boolean; message: string } {
    if (sessionPaid) {
      return { ok: true, message: "Phiên gửi xe đã được thanh toán trước đó." };
    }
    if (mainBalance < fee) {
      return { ok: false, message: "Số dư ví chính không đủ. Vui lòng nạp thêm tiền." };
    }
    setMainBalance((prev) => prev - fee);
    setSessionPaid(true);
    setTransactions((prev) => [
      {
        id: `TX-${882 + prev.length}`,
        title: "Thanh toán phiên gửi xe • Cầu Giấy",
        time: "Vừa xong",
        amount: -fee,
        type: "PAY",
      },
      ...prev,
    ]);
    if (backendConnected && accessToken && activeSessionId) {
      void smartParkFetch<LiveGoDashboard>(`/api/v1/me/sessions/${activeSessionId}/pay`, {
        method: "POST",
        token: accessToken,
      }).then((res) => {
        if (res.ok && res.data) applyDashboard(res.data);
      });
    }
    return {
      ok: true,
      message:
        "Thanh toán thành công! Lưu ý: Trạng thái đã thanh toán tách biệt với xác nhận xe ra khỏi bãi — vui lòng quét mã SmartPass tại cổng ra.",
    };
  }

  async function createReservationLive(
    lotId: string,
    arrivalInMinutes = 30
  ): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) {
      return { ok: true, message: "Đã giữ suất thành công (chế độ cục bộ)." };
    }
    const res = await smartParkFetch<LiveGoDashboard>("/api/v1/me/reservations", {
      method: "POST",
      token: accessToken,
      body: { lotId, arrivalInMinutes },
    });
    if (!res.ok || !res.data) {
      return { ok: false, message: res.errorMessage ?? "Đặt chỗ thất bại" };
    }
    applyDashboard(res.data);
    await refreshGoLive(accessToken);
    return { ok: true, message: "Đã đặt chỗ & giữ suất thật trên PostgreSQL (+1 held trên toàn hệ thống)." };
  }

  async function addVehicleLive(plate: string, vehicleType: string): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) {
      const clean = plate.replace(/[^A-Za-z0-9]/g, "").toUpperCase();
      setVehicles((prev) => [
        ...prev,
        { id: `LOCAL-${Date.now()}`, plate: clean, vehicleType, verified: false, theftLocked: false },
      ]);
      return { ok: true, message: `Đã thêm xe ${clean} (chờ duyệt KYC).` };
    }
    const res = await smartParkFetch<LiveGoDashboard>("/api/v1/me/vehicles", {
      method: "POST",
      token: accessToken,
      body: { plate, vehicleType },
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Đăng ký xe thất bại" };
    applyDashboard(res.data);
    return { ok: true, message: "Đã đăng ký phương tiện mới vào PostgreSQL (hiển thị ngay ở Control /customers để duyệt KYC)." };
  }

  async function toggleTheftLockLive(vehicleId: string, theftLocked: boolean): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) {
      setVehicles((prev) => prev.map((v) => (v.id === vehicleId ? { ...v, theftLocked } : v)));
      return { ok: true, message: theftLocked ? "Đã bật khóa chống trộm." : "Đã tắt khóa chống trộm." };
    }
    const res = await smartParkFetch<LiveGoDashboard>(`/api/v1/me/vehicles/${vehicleId}/theft-lock`, {
      method: "PATCH",
      token: accessToken,
      body: { theftLocked },
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Cập nhật khóa chống trộm thất bại" };
    applyDashboard(res.data);
    return { ok: true, message: theftLocked ? "Đã bật khóa chống trộm trên PostgreSQL." : "Đã tắt khóa chống trộm trên PostgreSQL." };
  }

  async function removeVehicleLive(vehicleId: string): Promise<{ ok: boolean; message: string }> {
    if (!backendConnected || !accessToken) {
      setVehicles((prev) => prev.filter((v) => v.id !== vehicleId));
      return { ok: true, message: "Đã gỡ phương tiện." };
    }
    const res = await smartParkFetch<LiveGoDashboard>(`/api/v1/me/vehicles/${vehicleId}`, {
      method: "DELETE",
      token: accessToken,
    });
    if (!res.ok || !res.data) return { ok: false, message: res.errorMessage ?? "Không thể gỡ phương tiện" };
    applyDashboard(res.data);
    return { ok: true, message: "Đã gỡ phương tiện khỏi tài khoản trên PostgreSQL." };
  }

  return (
    <GoContext.Provider
      value={{
        backendConnected,
        userFullName,
        userSmartId,
        largeText,
        toggleLargeText,
        mainBalance,
        bonusBalance,
        autoPay,
        setAutoPay,
        sessionPaid,
        activeSessionId,
        activeSession,
        parkingNote,
        setParkingNote,
        transactions,
        publicLots,
        vehicles,
        topupWallet,
        payCurrentSession,
        createReservationLive,
        addVehicleLive,
        toggleTheftLockLive,
        removeVehicleLive,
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
