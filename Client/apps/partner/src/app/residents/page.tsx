"use client";

// SRS Traceability: A44-A49 (Residential Rooms, Residents, Vehicles, Monthly Fees, Move-out)
import { useState } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

interface RoomItem {
  room: string;
  resident: string;
  vehicles: string;
  fee: number;
  paid: boolean;
}

const INITIAL_ROOMS: RoomItem[] = [
  { room: "P.302", resident: "Nguyễn Minh An", vehicles: "29-B1 123.45 (Xe máy)", fee: 120000, paid: true },
  { room: "P.405", resident: "Trần Quốc Bảo", vehicles: "29-E1 999.01 (Xe máy)", fee: 120000, paid: false },
  { room: "P.501", resident: "Lê Thu Hương", vehicles: "30H-456.78 (Ô tô)", fee: 1200000, paid: true },
];

export default function PartnerResidentsPage() {
  const [rooms, setRooms] = useState<RoomItem[]>(INITIAL_ROOMS);
  const [notice, setNotice] = useState<string | null>(null);

  function collectFee(roomCode: string) {
    setRooms((prev) => prev.map((r) => (r.room === roomCode ? { ...r, paid: true } : r)));
    setNotice(`Đã ghi nhận thu phí gửi xe tháng 12/2026 cho phòng ${roomCode} và xuất biên nhận.`);
  }

  return (
    <PartnerShell title="Khách hàng, Cư dân & Quản lý Phòng">
      {notice ? <AlertBanner tone="success">{notice}</AlertBanner> : null}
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
              <tr key={r.room} className="hover:bg-surface-bg">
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
                      onClick={() => collectFee(r.room)}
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
