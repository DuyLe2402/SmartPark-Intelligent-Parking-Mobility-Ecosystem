"use client";

// SRS Traceability: A44-A49 (Residential Rooms, Residents, Vehicles, Monthly Fees, Move-out)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

interface RoomItem {
  billingId: string;
  room: string;
  resident: string;
  vehicles: string;
  fee: number;
  paid: boolean;
}

const INITIAL_ROOMS: RoomItem[] = [
  { billingId: "LOCAL-302", room: "P.302", resident: "Nguyễn Minh An", vehicles: "29-B1 123.45 (Xe máy)", fee: 120000, paid: true },
  { billingId: "LOCAL-405", room: "P.405", resident: "Trần Quốc Bảo", vehicles: "29-E1 999.01 (Xe máy)", fee: 120000, paid: false },
  { billingId: "LOCAL-501", room: "P.501", resident: "Lê Thu Hương", vehicles: "30H-456.78 (Ô tô)", fee: 1200000, paid: true },
];

export default function PartnerResidentsPage() {
  const { role, backendConnected, liveResidents, createResidentLive, collectResidentFeeLive } = usePartner();
  const [rooms, setRooms] = useState<RoomItem[]>(INITIAL_ROOMS);
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);
  const [roomCode, setRoomCode] = useState("");
  const [residentName, setResidentName] = useState("");
  const [plate, setPlate] = useState("");
  const [vehicleType, setVehicleType] = useState("MOTORBIKE");
  const [monthlyFee, setMonthlyFee] = useState("120000");

  useEffect(() => {
    if (!backendConnected || liveResidents.length === 0) return;
    setRooms(
      liveResidents.map((r) => ({
        billingId: r.billingItemId,
        room: r.roomCode,
        resident: r.residentName,
        vehicles: `${r.plate} (${r.vehicleType === "CAR" ? "Ô tô" : r.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy"})`,
        fee: r.monthlyFee,
        paid: r.paid,
      }))
    );
  }, [backendConnected, liveResidents]);

  async function collectFee(item: RoomItem) {
    setRooms((prev) => prev.map((r) => (r.room === item.room ? { ...r, paid: true } : r)));
    if (backendConnected && !item.billingId.startsWith("LOCAL-")) {
      const res = await collectResidentFeeLive(item.billingId);
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setNotice({
        tone: "success",
        text: `Đã ghi nhận thu phí gửi xe tháng 12/2026 cho phòng ${item.room} và lưu PostgreSQL.`,
      });
      return;
    }
    setNotice({
      tone: "success",
      text: `Đã ghi nhận thu phí gửi xe tháng 12/2026 cho phòng ${item.room} và xuất biên nhận.`,
    });
  }

  async function handleAddResident(e: FormEvent) {
    e.preventDefault();
    if (role === "GUARD") {
      setNotice({ tone: "error", text: "Bảo vệ không có quyền thêm hộ cư dân mới." });
      return;
    }
    const feeNum = Number(monthlyFee);
    if (!roomCode.trim() || !residentName.trim() || !plate.trim() || !Number.isFinite(feeNum) || feeNum < 0) {
      setNotice({ tone: "error", text: "Vui lòng nhập đầy đủ mã phòng, tên cư dân, biển số và mức phí hợp lệ." });
      return;
    }
    if (backendConnected) {
      const res = await createResidentLive({
        roomCode: roomCode.trim(),
        residentName: residentName.trim(),
        plate: plate.trim(),
        vehicleType,
        monthlyFee: feeNum,
      });
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setRoomCode("");
      setResidentName("");
      setPlate("");
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setRooms((prev) => [
      ...prev,
      {
        billingId: `LOCAL-${Date.now()}`,
        room: roomCode.trim().toUpperCase(),
        resident: residentName.trim(),
        vehicles: `${plate.trim().toUpperCase()} (${vehicleType === "CAR" ? "Ô tô" : "Xe máy"})`,
        fee: feeNum,
        paid: false,
      },
    ]);
    setRoomCode("");
    setResidentName("");
    setPlate("");
    setNotice({ tone: "success", text: "Đã thêm hộ cư dân mới thành công." });
  }

  return (
    <PartnerShell title="Khách hàng, Cư dân & Quản lý Phòng">
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-lg border border-border-default bg-surface p-4">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Đăng ký phòng &amp; xe cư dân mới
        </h2>
        <form onSubmit={handleAddResident} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Mã phòng</span>
            <input
              type="text"
              value={roomCode}
              onChange={(e) => setRoomCode(e.target.value)}
              placeholder="VD: P.608"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Tên cư dân</span>
            <input
              type="text"
              value={residentName}
              onChange={(e) => setResidentName(e.target.value)}
              placeholder="Nguyễn Văn A"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Biển số xe</span>
            <input
              type="text"
              value={plate}
              onChange={(e) => setPlate(e.target.value)}
              placeholder="29H1-889.12"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Loại xe</span>
            <select
              value={vehicleType}
              onChange={(e) => setVehicleType(e.target.value)}
              aria-label="Chọn loại xe cư dân"
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="MOTORBIKE">Xe máy</option>
              <option value="CAR">Ô tô</option>
              <option value="EBIKE">Xe điện</option>
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Phí tháng (₫)</span>
            <input
              type="number"
              value={monthlyFee}
              onChange={(e) => setMonthlyFee(e.target.value)}
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={role === "GUARD"}
              className="min-h-[40px] w-full rounded-md bg-primary-navy px-3 text-xs font-semibold text-white hover:bg-primary-navy/90 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Thêm cư dân
            </button>
          </div>
        </form>
      </section>

      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Phòng / Căn hộ</th>
              <th scope="col" className="px-4 py-3">Cư dân đại diện</th>
              <th scope="col" className="px-4 py-3">Phương tiện đăng ký</th>
              <th scope="col" className="px-4 py-3 text-right">Phí tháng</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {rooms.map((r) => (
              <tr key={r.billingId} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-mono font-semibold text-primary-navy">{r.room}</td>
                <td className="px-4 py-3 font-medium">{r.resident}</td>
                <td className="px-4 py-3 font-mono text-xs">{r.vehicles}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(r.fee)}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone={r.paid ? "success" : "warning"}>
                    {r.paid ? "Đã đóng phí" : "Chưa đóng"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {r.paid ? (
                    <span className="text-xs text-text-secondary">Đã xuất biên nhận</span>
                  ) : (
                    <button
                      type="button"
                      onClick={() => collectFee(r)}
                      className="min-h-[40px] rounded-md bg-action-blue px-3 text-xs font-semibold text-white"
                    >
                      Thu phí tháng
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
