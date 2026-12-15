"use client";

import { createContext, useContext, useState, type ReactNode } from "react";
import { computeAvailableCapacity, type PartnerRole, type SessionLifecycleState } from "@smartpark/ui";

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

interface PartnerStateValue {
  role: PartnerRole;
  setRole: (role: PartnerRole) => void;
  lots: PartnerLot[];
  selectedLotId: string;
  setSelectedLotId: (id: string) => void;
  currentLot: PartnerLot;
  sessions: PartnerSession[];
  offlineMode: boolean;
  setOfflineMode: (v: boolean) => void;
  offlineQueueCount: number;
  recordVehicleEntry: (plate: string, vehicleType: string) => { ok: boolean; message: string };
  markSessionPaid: (id: string) => { ok: boolean; message: string };
  confirmVehicleExited: (id: string) => { ok: boolean; message: string };
  saveEvidence: (id: string) => void;
  updateLotOperatingMode: (lotId: string, mode: PartnerLot["mode"]) => void;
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
  const [lots, setLots] = useState<PartnerLot[]>(INITIAL_LOTS);
  const [selectedLotId, setSelectedLotId] = useState<string>("LOT-CG01");
  const [sessions, setSessions] = useState<PartnerSession[]>(INITIAL_SESSIONS);
  const [offlineMode, setOfflineMode] = useState<boolean>(false);
  const [offlineQueueCount, setOfflineQueueCount] = useState<number>(0);

  const currentLot = lots.find((l) => l.id === selectedLotId) ?? lots[0]!;

  function recordVehicleEntry(plate: string, vehicleType: string): { ok: boolean; message: string } {
    const norm = plate.trim().toUpperCase();
    if (!norm) return { ok: false, message: "Vui lòng nhập biển số xe hợp lệ." };
    const duplicate = sessions.some(
      (s) => s.plate.toUpperCase() === norm && s.state !== "EXITED"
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
    if (offlineMode) setOfflineQueueCount((c) => c + 1);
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

  return (
    <PartnerContext.Provider
      value={{
        role,
        setRole,
        lots,
        selectedLotId,
        setSelectedLotId,
        currentLot,
        sessions,
        offlineMode,
        setOfflineMode,
        offlineQueueCount,
        recordVehicleEntry,
        markSessionPaid,
        confirmVehicleExited,
        saveEvidence,
        updateLotOperatingMode,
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
