"use client";

import { useState } from "react";
import {
  AlertBanner,
  CapacityBar,
  EmptyState,
  StatusBadge,
  formatVnd,
  type SessionLifecycleState,
} from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { INITIAL_LOTS, INITIAL_SESSIONS } from "@/lib/mock-data";

const STATE_LABELS: Record<SessionLifecycleState, { label: string; tone: "info" | "warning" | "success" | "error" | "neutral" }> = {
  ENTRY_PENDING: { label: "Chờ vào cổng", tone: "neutral" },
  ACTIVE: { label: "Đang gửi", tone: "info" },
  AWAITING_PAYMENT: { label: "Chờ thanh toán", tone: "warning" },
  PAID_PENDING_EXIT: { label: "Đã thanh toán (Chờ ra cổng)", tone: "success" },
  EXIT_AUTHORIZED: { label: "Được phép ra", tone: "success" },
  EXITED: { label: "Đã ra khỏi bãi", tone: "neutral" },
  EXCEPTION: { label: "Ngoại lệ", tone: "error" },
};

export default function ControlLotsAndSessionsPage() {
  const [filterState, setFilterState] = useState<string>("ALL");
  const [plateQuery, setPlateQuery] = useState("");

  const filteredSessions = INITIAL_SESSIONS.filter((s) => {
    const matchState = filterState === "ALL" || s.state === filterState;
    const matchPlate =
      !plateQuery.trim() ||
      s.plate.toLowerCase().includes(plateQuery.trim().toLowerCase()) ||
      s.smartId.toLowerCase().includes(plateQuery.trim().toLowerCase());
    return matchState && matchPlate;
  });

  return (
    <ControlShell
      title="Mạng lưới bãi xe & Phiên gửi toàn hệ thống"
      subtitle="Quản lý sức chứa theo loại bãi (S49) và giám sát phiên gửi / ngoại lệ (S21–S24)"
      srsTag="CONTROL / S21–S24 · S49"
    >
      <AlertBanner tone="info" title="Nguyên tắc nghiệp vụ bất biến (SRS V4.2)">
        Trạng thái <strong>PAID_PENDING_EXIT</strong> (Đã thanh toán) luôn tách biệt với{" "}
        <strong>EXITED</strong> (Đã xác nhận xe ra khỏi bãi). Sức chứa tính theo công thức{" "}
        <span className="font-mono">available = capacity − present − held</span>.
      </AlertBanner>

      <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {INITIAL_LOTS.map((lot) => (
          <div key={lot.id} className="rounded-xl border border-border-default bg-surface p-5">
            <div className="mb-3 flex items-start justify-between gap-2">
              <div>
                <h2 className="font-title text-base font-semibold text-primary-navy">{lot.name}</h2>
                <p className="text-xs text-text-secondary">
                  {lot.id} • {lot.lotType} • {lot.operatingMode}
                </p>
              </div>
              <StatusBadge tone={lot.status === "ONLINE" ? "success" : "warning"}>
                {lot.status}
              </StatusBadge>
            </div>
            <CapacityBar snapshot={lot.snapshot} />
          </div>
        ))}
      </section>

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Danh sách phiên gửi toàn hệ thống (S22 / S23)
          </h2>
          <div className="flex flex-wrap items-center gap-3">
            <label className="text-sm">
              <span className="sr-only">Tìm biển số hoặc SmartID</span>
              <input
                type="search"
                value={plateQuery}
                onChange={(e) => setPlateQuery(e.target.value)}
                placeholder="Lọc biển số / SmartID..."
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="text-sm">
              <span className="sr-only">Lọc trạng thái phiên</span>
              <select
                value={filterState}
                onChange={(e) => setFilterState(e.target.value)}
                aria-label="Lọc theo trạng thái phiên gửi xe"
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Đang gửi</option>
                <option value="AWAITING_PAYMENT">Chờ thanh toán</option>
                <option value="PAID_PENDING_EXIT">Đã thanh toán (Chờ ra cổng)</option>
                <option value="EXITED">Đã ra khỏi bãi</option>
                <option value="EXCEPTION">Ngoại lệ</option>
              </select>
            </label>
          </div>
        </div>

        {filteredSessions.length === 0 ? (
          <EmptyState
            title="Không tìm thấy phiên gửi xe phù hợp"
            description="Thử xóa bộ lọc biển số hoặc chọn lại trạng thái 'Tất cả trạng thái'."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                  <th scope="col" className="px-4 py-3">Mã phiên / Biển số</th>
                  <th scope="col" className="px-4 py-3">Khách hàng</th>
                  <th scope="col" className="px-4 py-3">Bãi xe</th>
                  <th scope="col" className="px-4 py-3">Giờ vào</th>
                  <th scope="col" className="px-4 py-3 text-right">Phí</th>
                  <th scope="col" className="px-4 py-3">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-default">
                {filteredSessions.map((s) => {
                  const meta = STATE_LABELS[s.state];
                  return (
                    <tr key={s.id} className="hover:bg-surface-bg">
                      <td className="px-4 py-3">
                        <div className="font-mono font-semibold text-primary-navy">{s.plate}</div>
                        <div className="font-mono text-xs text-text-secondary">#{s.id}</div>
                      </td>
                      <td className="px-4 py-3">
                        <div>{s.customer}</div>
                        <div className="font-mono text-xs text-text-secondary">{s.smartId}</div>
                      </td>
                      <td className="px-4 py-3">{s.lotName}</td>
                      <td className="px-4 py-3 font-mono text-xs tabular-nums">{s.entryTime}</td>
                      <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.fee)}</td>
                      <td className="px-4 py-3">
                        <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </ControlShell>
  );
}
