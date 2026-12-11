"use client";

// SRS Traceability: S28 (Internal Staff & RBAC Permission Matrix, D-V3-01)
import { StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";

const PERMISSION_MATRIX = [
  { capability: "Phê duyệt / Tạm ngưng đối tác bãi xe", admin: true, accountant: false, support: false },
  { capability: "Đối soát doanh thu & chi trả chủ bãi", admin: true, accountant: true, support: false },
  { capability: "Tăng / Giảm / Khóa hạn mức Ví trả sau", admin: true, accountant: false, support: false },
  { capability: "Xem công nợ & gửi nhắc nợ tự động", admin: true, accountant: true, support: false },
  { capability: "Duyệt giấy đăng ký xe & xử lý tranh chấp", admin: true, accountant: false, support: true },
  { capability: "Cấu hình bảo trì & chính sách toàn nền tảng", admin: true, accountant: false, support: false },
];

export default function ControlStaffPage() {
  return (
    <ControlShell
      title="Nhân sự nội bộ & Ma trận Phân quyền"
      subtitle="Phân quyền theo nguyên tắc từ chối mặc định cho các vai trò quản trị"
    >
      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Nhóm chức năng</th>
              <th scope="col" className="px-4 py-3 text-center">Quản trị hệ thống</th>
              <th scope="col" className="px-4 py-3 text-center">Kế toán nền tảng</th>
              <th scope="col" className="px-4 py-3 text-center">CSKH nền tảng</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {PERMISSION_MATRIX.map((row) => (
              <tr key={row.capability} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-medium text-text-main">{row.capability}</td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.admin ? "success" : "neutral"}>{row.admin ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.accountant ? "success" : "neutral"}>{row.accountant ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.support ? "success" : "neutral"}>{row.support ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
