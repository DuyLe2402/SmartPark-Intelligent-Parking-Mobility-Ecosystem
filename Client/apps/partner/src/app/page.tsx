"use client";

// SRS Traceability: A01 (Partner Desktop Dashboard), A43 (Desktop Lite), A04 (Active Vehicles), A23 (Capacity)
import Link from "next/link";
import { useState } from "react";
import { ArrowDownCircle, ArrowUpCircle } from "lucide-react";
import { StatusBadge, computeAvailableCapacity, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerDashboardPage() {
  const { currentLot, sessions } = usePartner();
  const [mode, setMode] = useState<"full" | "lite">("full");
  const [plateSearch, setPlateSearch] = useState("");
  const [feePaidP405, setFeePaidP405] = useState(false);

  const available = computeAvailableCapacity(currentLot);
  const activeSessions = sessions.filter((s) => s.state !== "EXITED");
  const filteredLite = activeSessions.filter(
    (s) =>
      !plateSearch.trim() ||
      s.plate.toLowerCase().includes(plateSearch.trim().toLowerCase()) ||
      s.customer.toLowerCase().includes(plateSearch.trim().toLowerCase())
  );

  return (
    <PartnerShell
      title={`Điều hành bãi xe ${currentLot.name}`}
      actions={
        <div
          className="inline-flex gap-1 rounded-md border border-border-strong bg-surface p-1"
          role="group"
          aria-label="Chế độ hiển thị"
        >
          <button
            type="button"
            onClick={() => setMode("full")}
            className={`min-h-[40px] rounded-sm px-3 py-1 font-label text-label-sm ${
              mode === "full"
                ? "bg-primary-navy text-on-primary-navy"
                : "text-text-main hover:bg-surface-subtle"
            }`}
          >
            Chế độ đầy đủ
          </button>
          <button
            type="button"
            onClick={() => setMode("lite")}
            className={`min-h-[40px] rounded-sm px-3 py-1 font-label text-label-sm ${
              mode === "lite"
                ? "bg-primary-navy text-on-primary-navy"
                : "text-text-main hover:bg-surface-subtle"
            }`}
          >
            Desktop Lite
          </button>
        </div>
      }
    >
      {mode === "lite" ? (
        <section className="flex flex-col gap-5" aria-label="Không gian làm việc Desktop Lite">
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <Link
              href="/operations"
              className="flex min-h-[64px] items-center justify-center gap-3 rounded-xl bg-brand-yellow font-title text-section-title text-on-brand-yellow shadow-sm"
            >
              <ArrowDownCircle className="h-6 w-6" aria-hidden="true" />
              <span>XE VÀO NHANH</span>
            </Link>
            <Link
              href="/operations"
              className="flex min-h-[64px] items-center justify-center gap-3 rounded-xl bg-action-blue font-title text-section-title text-on-action-blue shadow-sm"
            >
              <ArrowUpCircle className="h-6 w-6" aria-hidden="true" />
              <span>XE RA &amp; THU PHÍ</span>
            </Link>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 md:grid-cols-4">
            <article className="rounded-lg border border-border-default bg-surface p-4">
              <span className="text-body-sm text-text-secondary">Xe đang gửi</span>
              <div className="mt-1 font-mono text-mono-lg text-action-blue tabular-nums">
                {currentLot.present} xe
              </div>
            </article>
            <article className="rounded-lg border border-border-default bg-surface p-4">
              <span className="text-body-sm text-text-secondary">Chỗ trống khả dụng</span>
              <div className="mt-1 font-mono text-mono-lg text-success tabular-nums">
                {available} / {currentLot.capacity}
              </div>
            </article>
            <article className="rounded-lg border border-border-default bg-surface p-4">
              <span className="text-body-sm text-text-secondary">Doanh thu hôm nay</span>
              <div className="mt-1 font-mono text-mono-lg text-text-main tabular-nums">2.450.000 ₫</div>
            </article>
            <article className="rounded-lg border border-error bg-surface p-4">
              <span className="text-body-sm text-error">Cảnh báo vận hành</span>
              <div className="mt-1 font-label text-label-md text-error">
                {feePaidP405 ? "Không có cảnh báo" : "1 phòng quá hạn (P.405)"}
              </div>
            </article>
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <div className="flex flex-col gap-3 rounded-lg border border-border-default bg-surface p-4">
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-title text-card-title">Tra cứu biển số nhanh</h2>
                <input
                  type="search"
                  aria-label="Tìm biển số xe trong bãi"
                  value={plateSearch}
                  onChange={(e) => setPlateSearch(e.target.value)}
                  placeholder="Nhập biển số..."
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface-bg px-3 text-body-sm"
                />
              </div>
              <div className="divide-y divide-border-default text-body-sm">
                {filteredLite.map((s) => (
                  <div key={s.id} className="flex items-center justify-between py-2.5">
                    <div>
                      <span className="font-mono font-semibold">{s.plate}</span> • {s.customer}
                    </div>
                    <span className="font-mono text-action-blue tabular-nums">{formatVnd(s.fee)}</span>
                  </div>
                ))}
              </div>
            </div>

            <div className="flex flex-col gap-3 rounded-lg border border-border-default bg-surface p-4">
              <div className="flex items-center justify-between">
                <h2 className="font-title text-card-title">Thu phí cư dân &amp; Quản lý phòng</h2>
                <Link href="/residents" className="text-label-sm text-action-blue hover:underline">
                  Mở chi tiết
                </Link>
              </div>
              <div className="divide-y divide-border-default text-body-sm">
                <div className="flex items-center justify-between py-2.5">
                  <span>P.302 • Nguyễn Minh An (2/2 xe)</span>
                  <StatusBadge tone="success">Đã đóng</StatusBadge>
                </div>
                <div className="flex items-center justify-between py-2.5">
                  <span>P.405 • Trần Quốc Bảo (120.000 ₫)</span>
                  {feePaidP405 ? (
                    <StatusBadge tone="success">Đã thu</StatusBadge>
                  ) : (
                    <button
                      type="button"
                      onClick={() => setFeePaidP405(true)}
                      className="min-h-[36px] rounded-sm bg-action-blue px-3 py-1 text-label-sm text-on-action-blue"
                    >
                      Thu phí tháng
                    </button>
                  )}
                </div>
              </div>
            </div>
          </div>
        </section>
      ) : (
        <div className="flex flex-col gap-6">
          {/* Capacity Breakdown Cards — Stitch V22 */}
          <section aria-label="Sức chứa bãi xe" className="grid grid-cols-1 gap-4 sm:grid-cols-2 md:grid-cols-4">
            <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5">
              <span className="text-body-sm text-text-secondary">Tổng sức chứa</span>
              <span className="font-mono text-mono-lg tabular-nums text-text-main">
                {currentLot.capacity} chỗ
              </span>
            </article>
            <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5">
              <span className="text-body-sm text-text-secondary">Xe đang đỗ thực tế</span>
              <span className="font-mono text-mono-lg tabular-nums text-action-blue">
                {currentLot.present} xe
              </span>
            </article>
            <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5">
              <span className="text-body-sm text-text-secondary">Đã đặt trước</span>
              <span className="font-mono text-mono-lg tabular-nums text-warning-text">
                {currentLot.held} chỗ
              </span>
            </article>
            <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5">
              <span className="text-body-sm text-text-secondary">Còn trống khả dụng</span>
              <span className="font-mono text-mono-lg tabular-nums text-success">{available} chỗ</span>
            </article>
          </section>

          {/* Active Vehicles Table — Stitch V22 */}
          <section className="overflow-hidden rounded-lg border border-border-default bg-surface">
            <div className="flex items-center justify-between gap-4 border-b border-border-default p-5">
              <h2 className="font-title text-section-title text-text-main">Xe đang gửi trong bãi</h2>
              <Link href="/operations" className="text-label-md text-action-blue hover:underline">
                Mở trung tâm vận hành
              </Link>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full border-collapse text-left">
                <thead>
                  <tr className="border-b border-border-default bg-surface-subtle">
                    <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                      Biển số
                    </th>
                    <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                      Khách hàng / SmartID
                    </th>
                    <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                      Giờ vào
                    </th>
                    <th scope="col" className="px-4 py-3 text-right font-label text-label-md text-on-surface-subtle">
                      Phí tạm tính
                    </th>
                    <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                      Trạng thái
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border-default">
                  {activeSessions.map((s) => (
                    <tr key={s.id} className="hover:bg-surface-bg">
                      <td className="px-4 py-3 font-mono text-mono-md text-text-main">{s.plate}</td>
                      <td className="px-4 py-3 text-body-sm text-text-main">
                        {s.customer} • {s.smartId}
                      </td>
                      <td className="px-4 py-3 font-mono text-mono-md tabular-nums text-text-secondary">
                        {s.entryTime}
                      </td>
                      <td className="px-4 py-3 text-right font-mono text-mono-md tabular-nums text-text-main">
                        {formatVnd(s.fee)}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge tone={s.state === "PAID_PENDING_EXIT" ? "success" : "info"}>
                          {s.state === "PAID_PENDING_EXIT" ? "Đã thanh toán (Chờ ra)" : "Đang gửi"}
                        </StatusBadge>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        </div>
      )}
    </PartnerShell>
  );
}
