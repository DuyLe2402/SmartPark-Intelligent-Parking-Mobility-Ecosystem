"use client";

// SRS Traceability: S30-S37 (Finance & Reconciliation), S09 (Platform Packages & Commission)
import { KpiCard, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlFinancePage() {
  const { livePartners } = useControlRole();
  const gross = livePartners.reduce((acc, p) => acc + p.monthlyRevenue, 0);
  const commissionSandbox = Math.round(gross * 0.05);

  return (
    <ControlShell
      title="Tài chính, Đối soát & Hoa hồng Nền tảng"
      subtitle="Quản lý sổ cái đối soát đối tác, gói dịch vụ và chiết khấu nền tảng"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Tổng dòng tiền qua nền tảng" value={formatVnd(gross)} tone="blue" />
        <KpiCard label="Phí nền tảng tạm tính (5%)" value={formatVnd(commissionSandbox)} tone="success" />
        <KpiCard label="Chờ chi trả đối tác" value={formatVnd(gross - commissionSandbox)} tone="default" />
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Đối tác</th>
              <th scope="col" className="px-4 py-3 text-right">Doanh thu gộp</th>
              <th scope="col" className="px-4 py-3 text-right">Thực nhận đối tác</th>
              <th scope="col" className="px-4 py-3">Trạng thái kỳ T12/2026</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {livePartners.map((p) => (
              <tr key={p.lotId} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-semibold">{p.name}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(p.monthlyRevenue)}</td>
                <td className="px-4 py-3 text-right font-mono text-success tabular-nums">
                  {formatVnd(Math.round(p.monthlyRevenue * 0.95))}
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone="success">Khớp sổ cái</StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
