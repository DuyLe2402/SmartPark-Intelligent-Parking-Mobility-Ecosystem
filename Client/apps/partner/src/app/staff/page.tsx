"use client";

// SRS Traceability: A03 (Employee Directory & Role), A33-A35 (Staff & Shifts)
import { StatusBadge } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

const STAFF = [
  { name: "Lê Văn Hùng", role: "Chủ bãi xe", shift: "Toàn thời gian", active: true },
  { name: "Nguyễn Thị Lan", role: "Quản lý bãi", shift: "Ca hành chính 08:00–17:00", active: true },
  { name: "Phạm Tuấn Kiệt", role: "Bảo vệ trực cổng", shift: "Ca sáng 06:00–14:00", active: true },
];

export default function PartnerStaffPage() {
  return (
    <PartnerShell title="Nhân sự bãi xe & Ca trực">
      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Họ và tên</th>
              <th scope="col" className="px-4 py-3">Vai trò</th>
              <th scope="col" className="px-4 py-3">Ca trực hiện tại</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {STAFF.map((m) => (
              <tr key={m.name} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-semibold">{m.name}</td>
                <td className="px-4 py-3">{m.role}</td>
                <td className="px-4 py-3 font-mono text-xs">{m.shift}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone="success">Đang trực</StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
