"use client";

import { createContext, useContext, useState, type ReactNode } from "react";

interface GoTransaction {
  id: string;
  title: string;
  time: string;
  amount: number;
  type: "TOPUP" | "PAY";
}

interface GoStateValue {
  largeText: boolean;
  toggleLargeText: () => void;
  mainBalance: number;
  bonusBalance: number;
  autoPay: boolean;
  setAutoPay: (v: boolean) => void;
  sessionPaid: boolean;
  parkingNote: string;
  setParkingNote: (note: string) => void;
  transactions: GoTransaction[];
  topupWallet: (amount: number, bonus: number) => void;
  payCurrentSession: (fee: number) => { ok: boolean; message: string };
}

const INITIAL_TX: GoTransaction[] = [
  { id: "TX-881", title: "Nạp ví qua VietQR", time: "09/12 19:20", amount: 200000, type: "TOPUP" },
  { id: "TX-880", title: "Phí gửi xe SmartPark Cầu Giấy", time: "08/12 17:45", amount: -20000, type: "PAY" },
];

const GoContext = createContext<GoStateValue | null>(null);

export function GoProvider({ children }: { children: ReactNode }) {
  const [largeText, setLargeText] = useState(false);
  const [mainBalance, setMainBalance] = useState(345000);
  const [bonusBalance, setBonusBalance] = useState(25000);
  const [autoPay, setAutoPay] = useState(true);
  const [sessionPaid, setSessionPaid] = useState(false);
  const [parkingNote, setParkingNote] = useState("Khu xe máy gần cột B2, đối diện thang máy");
  const [transactions, setTransactions] = useState<GoTransaction[]>(INITIAL_TX);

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
  }

  function payCurrentSession(fee: number): { ok: boolean; message: string } {
    if (sessionPaid) {
      return { ok: true, message: "Phiên gửi xe #SES-901 đã được thanh toán trước đó." };
    }
    if (mainBalance < fee) {
      return { ok: false, message: "Số dư ví chính không đủ. Vui lòng nạp thêm tiền." };
    }
    setMainBalance((prev) => prev - fee);
    setSessionPaid(true);
    setTransactions((prev) => [
      {
        id: `TX-${882 + prev.length}`,
        title: "Thanh toán phiên #SES-901 • Cầu Giấy",
        time: "Vừa xong",
        amount: -fee,
        type: "PAY",
      },
      ...prev,
    ]);
    return {
      ok: true,
      message:
        "Thanh toán thành công! Lưu ý: Trạng thái đã thanh toán tách biệt với xác nhận xe ra khỏi bãi — vui lòng quét mã SmartPass tại cổng ra.",
    };
  }

  return (
    <GoContext.Provider
      value={{
        largeText,
        toggleLargeText,
        mainBalance,
        bonusBalance,
        autoPay,
        setAutoPay,
        sessionPaid,
        parkingNote,
        setParkingNote,
        transactions,
        topupWallet,
        payCurrentSession,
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
