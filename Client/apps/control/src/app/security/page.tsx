"use client";

import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSecurityAuditPage() {
  const { auditLogs } = useControlRole();

  return (
    <ControlShell
      title="Bảo mật & Nhật ký Kiểm toán Bất biến"
      subtitle="Mọi thao tác quản trị (S03, S10, S11, S15, S20, S47) đều ghi vết tại S14"
      srsTag="CONTROL / S14 · S45–S48"
    >
      <AlertBanner tone="info">
        Nhật ký dưới đây cập nhật trực tiếp từ các thao tác trong phiên làm việc hiện tại. Trong hệ
        thống production, nhật ký S14 là bảng chỉ ghi thêm (append-only) tại PostgreSQL.
      </AlertBanner>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Mã log</th>
              <th scope="col" className="px-4 py-3">Thời gian (UTC)</th>
              <th scope="col" className="px-4 py-3">Vai trò</th>
              <th scope="col" className="px-4 py-3">Màn hình</th>
              <th scope="col" className="px-4 py-3">Hành động</th>
              <th scope="col" className="px-4 py-3">Đối tượng</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {auditLogs.map((log) => (
              <tr key={log.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-mono text-xs font-semibold text-primary-navy">{log.id}</td>
                <td className="px-4 py-3 font-mono text-xs tabular-nums">{log.timestamp}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone="info">{log.actorRole}</StatusBadge>
                </td>
                <td className="px-4 py-3 font-mono text-xs">{log.screenCode}</td>
                <td className="px-4 py-3 font-medium">{log.action}</td>
                <td className="px-4 py-3 font-mono text-xs text-text-secondary">{log.target}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
