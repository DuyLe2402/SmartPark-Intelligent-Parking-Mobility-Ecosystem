"use client";

// SRS Traceability: S14 (Immutable Audit Log), S45-S48 (Security & API Monitoring)
import { StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSecurityAuditPage() {
  const { auditLogs } = useControlRole();

  return (
    <ControlShell
      title="Bảo mật & Nhật ký Kiểm toán"
      subtitle="Lịch sử ghi vết toàn bộ thao tác quản trị trên toàn hệ thống"
    >
      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Mã log</th>
              <th scope="col" className="px-4 py-3">Thời gian</th>
              <th scope="col" className="px-4 py-3">Vai trò</th>
              <th scope="col" className="px-4 py-3">Phân hệ</th>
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
                <td className="px-4 py-3 text-xs font-medium">{log.screenCode}</td>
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
