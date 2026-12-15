"use client";

// SRS Traceability: S02 (Platform Dashboard), S16 (Work Center), S21 (Network Capacity), S14 (Export Audit)
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { Car, ClipboardCheck, Download, MapPin, Plus, Wallet, X } from "lucide-react";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

type LotFilter = "all" | "commercial" | "residential";

const KEY_LOTS = [
  {
    name: "SmartPark Cầu Giấy",
    sub: "Thương mại • Gói Advanced",
    group: "commercial" as const,
    capacity: 120,
    present: 84,
    held: 12,
    available: 24,
    availTone: "text-success",
    status: "Trực tuyến",
  },
  {
    name: "Chung cư mini An Phát",
    sub: "Cư dân • Gói Standard",
    group: "residential" as const,
    capacity: 40,
    present: 32,
    held: 0,
    available: 8,
    availTone: "text-warning-text",
    status: "Trực tuyến",
  },
  {
    name: "Hầm B1 Tòa nhà Horizon",
    sub: "Thương mại • Văn phòng",
    group: "commercial" as const,
    capacity: 240,
    present: 218,
    held: 18,
    available: 4,
    availTone: "text-warning-text",
    status: "Trực tuyến",
  },
  {
    name: "Khu dân cư Nam Trung Yên",
    sub: "Cư dân • Gói Standard",
    group: "residential" as const,
    capacity: 90,
    present: 54,
    held: 6,
    available: 30,
    availTone: "text-success",
    status: "Trực tuyến",
  },
];

export default function ControlDashboardPage() {
  const { appendAuditLog, backendConnected, liveLots } = useControlRole();
  const [lotFilter, setLotFilter] = useState<LotFilter>("all");
  const [exportOpen, setExportOpen] = useState(false);
  const [reportDate, setReportDate] = useState("2026-12-10");
  const [reportFormat, setReportFormat] = useState("xlsx");
  const [exportSuccess, setExportSuccess] = useState(false);

  const effectiveLots =
    backendConnected && liveLots.length > 0
      ? liveLots.map((l) => {
          const isRes = l.lotType === "RESIDENTIAL" || l.lotType === "MINI_APARTMENT" || l.lotType === "HOUSEHOLD";
          return {
            name: l.name,
            sub: `${isRes ? "Cư dân" : "Thương mại / Công cộng"} • ${l.uiPreset}`,
            group: (isRes ? "residential" : "commercial") as "commercial" | "residential",
            capacity: l.capacity,
            present: l.present,
            held: l.held,
            available: l.available,
            availTone: l.available > 10 ? "text-success" : "text-warning-text",
            status: l.status === "ACTIVE" ? "Trực tuyến" : "Cảnh báo",
          };
        })
      : KEY_LOTS;

  const visibleLots = effectiveLots.filter((l) => lotFilter === "all" || l.group === lotFilter);

  function handleExportSubmit(e: FormEvent) {
    e.preventDefault();
    setExportSuccess(true);
    appendAuditLog("Báo cáo", `Xuất báo cáo vận hành ngày (${reportFormat.toUpperCase()})`, reportDate);
  }

  return (
    <ControlShell
      title="Tổng quan điều hành toàn mạng lưới"
      subtitle="Theo dõi sức chứa bãi xe, phê duyệt đối tác và giao dịch thời gian thực trên toàn hệ thống."
      actions={
        <>
          <button
            type="button"
            onClick={() => {
              setExportSuccess(false);
              setExportOpen(true);
            }}
            className="inline-flex min-h-[48px] items-center gap-2 rounded-md border border-border-strong bg-surface px-4 py-2 font-label text-label-md text-text-main hover:bg-surface-subtle"
          >
            <Download className="h-4 w-4" aria-hidden="true" />
            <span>Xuất báo cáo ngày</span>
          </button>
          <Link
            href="/partners"
            className="inline-flex min-h-[48px] items-center gap-2 rounded-md bg-action-blue px-5 py-2 font-label text-label-md text-on-action-blue hover:bg-action-blue-hover"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            <span>Mở trung tâm việc cần xử lý</span>
          </Link>
        </>
      }
    >
      {/* KPI Summary Grid — Exact 1:1 Stitch V22 S02 */}
      <section aria-label="Chỉ số điều hành" className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
        <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-body-sm text-text-secondary">Bãi xe đang hoạt động</span>
            <MapPin className="h-5 w-5 text-action-blue" aria-hidden="true" />
          </div>
          <div className="font-mono text-mono-lg tabular-nums text-text-main">48 bãi</div>
          <span className="text-label-sm text-success">46 trực tuyến • 2 ngoại tuyến</span>
        </article>

        <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-body-sm text-text-secondary">Phiên gửi đang mở</span>
            <Car className="h-5 w-5 text-primary-navy" aria-hidden="true" />
          </div>
          <div className="font-mono text-mono-lg tabular-nums text-text-main">2.846 lượt</div>
          <span className="text-label-sm text-text-secondary">Tỷ lệ lấp đầy 74% toàn mạng</span>
        </article>

        <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-body-sm text-text-secondary">Doanh thu qua ví hôm nay</span>
            <Wallet className="h-5 w-5 text-success" aria-hidden="true" />
          </div>
          <div className="font-mono text-mono-lg tabular-nums text-text-main">184.520.000 ₫</div>
          <span className="text-label-sm text-success">+12,4% so với hôm qua</span>
        </article>

        <article className="flex flex-col gap-2 rounded-lg border border-border-default bg-surface p-5 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-body-sm text-text-secondary">Việc chờ phê duyệt</span>
            <ClipboardCheck className="h-5 w-5 text-warning-text" aria-hidden="true" />
          </div>
          <div className="font-mono text-mono-lg tabular-nums text-text-main">7 hồ sơ</div>
          <span className="text-label-sm text-warning-text">3 đối tác mới • 4 xác minh xe</span>
        </article>
      </section>

      {/* Network Capacity Table — Exact 1:1 Stitch V22 S02 */}
      <section className="overflow-hidden rounded-lg border border-border-default bg-surface">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-border-default p-5">
          <div>
            <h2 className="font-title text-section-title text-text-main">
              Sức chứa mạng lưới bãi xe trọng điểm
            </h2>
            <p className="text-body-sm text-text-secondary">
              Dữ liệu đồng bộ theo sức chứa thực tế (không chia ô đỗ cá nhân).
            </p>
          </div>
          <div role="tablist" aria-label="Lọc mô hình bãi xe" className="flex items-center gap-2">
            {(
              [
                { key: "all", label: "Tất cả (48)" },
                { key: "commercial", label: "Thương mại" },
                { key: "residential", label: "Cư dân" },
              ] as const
            ).map((tab) => {
              const selected = lotFilter === tab.key;
              return (
                <button
                  key={tab.key}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  onClick={() => setLotFilter(tab.key)}
                  className={`rounded-sm px-3 py-1.5 text-label-sm transition-colors ${
                    selected
                      ? "bg-action-tint text-on-action-tint"
                      : "bg-surface-subtle text-on-surface-subtle hover:bg-border-default"
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle">
                <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                  Bãi xe / Mô hình
                </th>
                <th scope="col" className="px-4 py-3 text-right font-label text-label-md text-on-surface-subtle">
                  Tổng sức chứa
                </th>
                <th scope="col" className="px-4 py-3 text-right font-label text-label-md text-on-surface-subtle">
                  Đang đỗ
                </th>
                <th scope="col" className="px-4 py-3 text-right font-label text-label-md text-on-surface-subtle">
                  Đặt trước
                </th>
                <th scope="col" className="px-4 py-3 text-right font-label text-label-md text-on-surface-subtle">
                  Còn trống
                </th>
                <th scope="col" className="px-4 py-3 font-label text-label-md text-on-surface-subtle">
                  Trạng thái
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {visibleLots.map((lot) => (
                <tr key={lot.name} className="hover:bg-surface-bg">
                  <td className="px-4 py-3">
                    <div className="font-label text-label-md text-text-main">{lot.name}</div>
                    <div className="text-body-sm text-text-secondary">{lot.sub}</div>
                  </td>
                  <td className="px-4 py-3 text-right font-mono text-mono-md tabular-nums text-text-main">
                    {lot.capacity}
                  </td>
                  <td className="px-4 py-3 text-right font-mono text-mono-md tabular-nums text-text-main">
                    {lot.present}
                  </td>
                  <td className="px-4 py-3 text-right font-mono text-mono-md tabular-nums text-text-main">
                    {lot.held}
                  </td>
                  <td className={`px-4 py-3 text-right font-mono text-mono-md tabular-nums ${lot.availTone}`}>
                    {lot.available}
                  </td>
                  <td className="px-4 py-3">
                    <span className="inline-flex items-center rounded-sm bg-success-bg px-2 py-1 text-label-sm text-on-success-bg">
                      {lot.status}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Export Daily Report Modal — Exact 1:1 Stitch V22 S02 */}
      {exportOpen ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="export-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-text-main/50 p-4"
        >
          <div className="flex w-full max-w-md flex-col gap-4 rounded-2xl border border-border-default bg-surface p-6 shadow-lg">
            <div className="flex items-center justify-between">
              <h2 id="export-title" className="font-title text-card-title text-text-main">
                Xuất báo cáo vận hành ngày
              </h2>
              <button
                type="button"
                onClick={() => setExportOpen(false)}
                aria-label="Đóng"
                className="rounded-sm p-2 hover:bg-surface-subtle"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
            <form onSubmit={handleExportSubmit} className="flex flex-col gap-4">
              <label className="flex flex-col gap-2">
                <span className="font-label text-label-md text-text-main">Ngày báo cáo</span>
                <input
                  type="date"
                  value={reportDate}
                  onChange={(e) => setReportDate(e.target.value)}
                  className="min-h-[44px] w-full rounded-md border border-border-strong bg-surface px-3 text-body-sm"
                />
              </label>
              <label className="flex flex-col gap-2">
                <span className="font-label text-label-md text-text-main">Định dạng tệp</span>
                <select
                  value={reportFormat}
                  onChange={(e) => setReportFormat(e.target.value)}
                  className="min-h-[44px] w-full rounded-md border border-border-strong bg-surface px-3 text-body-sm"
                >
                  <option value="xlsx">Excel (.xlsx) — Kèm bảng sức chứa &amp; doanh thu</option>
                  <option value="csv">CSV (.csv) — Dữ liệu thô kiểm toán</option>
                </select>
              </label>
              {exportSuccess ? (
                <div role="alert" className="rounded-md bg-success-bg p-3 text-body-sm text-on-success-bg">
                  Đã khởi tạo tệp báo cáo ngày {reportDate} và ghi nhận lịch sử xuất dữ liệu.
                </div>
              ) : null}
              <div className="flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setExportOpen(false)}
                  className="min-h-[44px] rounded-md border border-border-strong px-4 py-2 text-label-sm"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  className="min-h-[44px] rounded-md bg-action-blue px-4 py-2 font-label text-label-sm text-on-action-blue"
                >
                  Tạo báo cáo
                </button>
              </div>
            </form>
          </div>
        </div>
      ) : null}
    </ControlShell>
  );
}
