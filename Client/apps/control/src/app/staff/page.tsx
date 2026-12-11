"use client";

import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";

const PERMISSION_MATRIX = [
  { capability: "Phê duyệt / Tạm ngưng đối tác (S03, S20)", admin: true, accountant: false, support: false },
  { capability: "Đối soát doanh thu & chi trả chủ bãi (S30–S37)", admin: true, accountant: true, support: false },
  { capability: "Tăng / Giảm / Khóa hạn mức Ví trả sau (S15)", admin: true, accountant: false, support: false },
  { capability: "Xem công nợ & gửi nhắc nợ (S15)", admin: true, accountant: true, support: false },
  { capability: "Duyệt KYC phương tiện & xử lý tranh chấp (S10, S11)", admin: true, accountant: false, support: true },
  { capability: "Cấu hình bảo trì & chính sách toàn nền tảng (S13, S47)", admin: true, accountant: false, support: false },
];

export default function ControlStaffPage() {
  return (
    <ControlShell
      title="Nhân sự nội bộ & Ma trận Phân quyền"
      subtitle="Quy tắc Deny-by-Default (D-V3-01) cho SYS_ADMIN, SYS_ACCOUNTANT, SYS_SUPPORT"
      srsTag="CONTROL / S28"
    >
      <AlertBanner tone="info" title="Chính sách phân quyền (SRS D-V3-01)">
        Mặc định từ chối (Deny-by-Default). Không cấp quyền ngoài phạm vi vai trò; kiểm tra thực thi
        bắt buộc ở tầng Backend API.
      </AlertBanner>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Nhóm quyền / Chức năng SRS</th>
              <th scope="col" className="px-4 py-3 text-center">SYS_ADMIN</th>
              <th scope="col" className="px-4 py-3 text-center">SYS_ACCOUNTANT</th>
              <th scope="col" className="px-4 py-3 text-center">SYS_SUPPORT</th>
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
