"use client";

import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { TOPUP_DENOMINATIONS_SANDBOX } from "@/lib/mock-data";

export default function ControlPaymentsPage() {
  return (
    <ControlShell
      title="Cấu hình Cổng thanh toán & Bảng Mệnh giá Nạp"
      subtitle="Cấu hình kênh thanh toán VietQR/Ví/Thẻ và mệnh giá nạp nhanh kiểu napthe.vn (S05)"
      srsTag="CONTROL / S05 · SANDBOX"
    >
      <AlertBanner tone="warning" title="Cấu hình mẫu Sandbox (SRS 3.3)">
        Mệnh giá nạp và mức thưởng khuyến mãi bên dưới là cấu hình mẫu từ SRS V4.2 mục 3.3, chưa áp
        dụng cho giao dịch tiền thật.
      </AlertBanner>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3 text-right">Mệnh giá thanh toán</th>
              <th scope="col" className="px-4 py-3 text-right">Số dư chính (main_balance)</th>
              <th scope="col" className="px-4 py-3 text-right">Thưởng (bonus_balance)</th>
              <th scope="col" className="px-4 py-3 text-right">Điểm Loyalty</th>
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
