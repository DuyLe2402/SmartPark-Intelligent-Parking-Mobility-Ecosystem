"use client";

// SRS Traceability: S05 (Payment Gateways & Napthe.vn-style Top-up Denominations)
import { StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { TOPUP_DENOMINATIONS_SANDBOX } from "@/lib/mock-data";

export default function ControlPaymentsPage() {
  return (
    <ControlShell
      title="Cấu hình Cổng thanh toán & Bảng Mệnh giá Nạp"
      subtitle="Quản lý kênh thanh toán VietQR, ví điện tử và mệnh giá nạp nhanh"
    >
      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3 text-right">Mệnh giá thanh toán</th>
              <th scope="col" className="px-4 py-3 text-right">Số dư chính</th>
              <th scope="col" className="px-4 py-3 text-right">Thưởng khuyến mãi</th>
              <th scope="col" className="px-4 py-3 text-right">Điểm thành viên</th>
              <th scope="col" className="px-4 py-3">Nhãn hiển thị</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {TOPUP_DENOMINATIONS_SANDBOX.map((row) => (
              <tr key={row.pay} className="hover:bg-surface-bg">
                <td className="px-4 py-3 text-right font-mono font-semibold tabular-nums">{formatVnd(row.pay)}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(row.main)}</td>
                <td className="px-4 py-3 text-right font-mono text-success tabular-nums">{formatVnd(row.bonus)}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">+{row.points} điểm</td>
                <td className="px-4 py-3">
                  {row.label !== "—" ? <StatusBadge tone="yellow">{row.label}</StatusBadge> : "—"}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
