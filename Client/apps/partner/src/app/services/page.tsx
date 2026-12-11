"use client";

// SRS Traceability: A09 (Pricing & Fee Preview), A28-A32 (Services & Business)
import { StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

const SERVICES = [
  { name: "Gửi xe máy theo lượt (06:00–18:00)", price: 5000, status: "Đang áp dụng" },
  { name: "Gửi ô tô theo giờ (giờ đầu)", price: 25000, status: "Đang áp dụng" },
  { name: "Vé tháng xe máy cư dân", price: 120000, status: "Đang áp dụng" },
  { name: "Rửa xe nhanh trong bãi", price: 45000, status: "Đang áp dụng" },
];

export default function PartnerServicesPage() {
  return (
    <PartnerShell title="Dịch vụ, Biểu phí & Kinh doanh">
      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Dịch vụ / Biểu phí</th>
              <th scope="col" className="px-4 py-3 text-right">Đơn giá</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {SERVICES.map((s) => (
              <tr key={s.name} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-medium">{s.name}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.price)}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone="success">{s.status}</StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
