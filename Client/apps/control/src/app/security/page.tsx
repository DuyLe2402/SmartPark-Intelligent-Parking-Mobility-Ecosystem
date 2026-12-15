"use client";

// SRS Traceability: S14 (Immutable Audit Log), S45-S48 (Security & Active Auth Sessions)
import { useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSecurityAuditPage() {
  const { role, auditLogs, liveAuthSessions, revokeAuthSessionLive } = useControlRole();
  const [tab, setTab] = useState<"audit" | "sessions">("audit");
  const [roleFilter, setRoleFilter] = useState<string>("ALL");
  const [search, setSearch] = useState("");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const isAdmin = role === "SYS_ADMIN";
  const q = search.trim().toLowerCase();

  const filteredLogs = auditLogs.filter((log) => {
    const matchRole = roleFilter === "ALL" || log.actorRole === roleFilter;
    const matchQ =
      !q ||
      log.action.toLowerCase().includes(q) ||
      log.target.toLowerCase().includes(q) ||
      log.screenCode.toLowerCase().includes(q);
    return matchRole && matchQ;
  });

  const activeSessionCount = liveAuthSessions.filter((s) => s.active).length;

  async function handleRevoke(sessionId: string) {
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được thu hồi phiên đăng nhập từ xa." });
      return;
    }
    const res = await revokeAuthSessionLive(sessionId);
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  function handleExportAuditCsv() {
    if (filteredLogs.length === 0) return;
    const header = "Mã log,Thời gian,Vai trò,Phân hệ,Hành động,Chi tiết\n";
    const body = filteredLogs
      .map(
        (l) =>
          `"${l.id}","${l.timestamp}","${l.actorRole}","${l.screenCode}","${l.action.replace(/"/g, '""')}","${l.target.replace(/"/g, '""')}"`
      )
      .join("\n");
    const blob = new Blob(["\uFEFF" + header + body], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "smartpark-nhat-ky-kiem-toan.csv";
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <ControlShell
      title="Bảo mật & Nhật ký Kiểm toán"
      subtitle="Lịch sử ghi vết bất biến (Append-Only Audit Logs) và quản trị phiên đăng nhập toàn hệ thống"
      actions={
        <button
          type="button"
          onClick={handleExportAuditCsv}
          disabled={filteredLogs.length === 0}
          className="min-h-[40px] rounded-md border border-border-strong bg-surface px-4 text-xs font-semibold text-primary-navy hover:bg-surface-subtle disabled:opacity-50"
        >
          Xuất Audit Log CSV
        </button>
      }
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Tổng bản ghi kiểm toán" value={String(auditLogs.length)} hint="Bất biến (chỉ ghi nối tiếp)" tone="blue" />
        <KpiCard label="Phiên đăng nhập đang mở" value={String(activeSessionCount)} tone="success" />
        <KpiCard label="Tổng phiên ghi nhận gần nhất" value={String(liveAuthSessions.length)} tone="default" />
      </section>

      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-lg border border-border-default bg-surface p-1">
          <button
            type="button"
            onClick={() => setTab("audit")}
            className={`min-h-[38px] rounded-md px-4 text-xs font-semibold ${
              tab === "audit" ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
            }`}
          >
            Nhật ký kiểm toán ({auditLogs.length})
          </button>
          <button
            type="button"
            onClick={() => setTab("sessions")}
            className={`min-h-[38px] rounded-md px-4 text-xs font-semibold ${
              tab === "sessions" ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
            }`}
          >
            Phiên đăng nhập ({activeSessionCount} hoạt động)
          </button>
        </div>

        {tab === "audit" ? (
          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="Lọc theo vai trò thực hiện"
              value={roleFilter}
              onChange={(e) => setRoleFilter(e.target.value)}
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-xs font-semibold"
            >
              <option value="ALL">Tất cả vai trò</option>
              <option value="SYS_ADMIN">SYS_ADMIN</option>
              <option value="SYS_ACCOUNTANT">SYS_ACCOUNTANT</option>
              <option value="SYS_SUPPORT">SYS_SUPPORT</option>
            </select>
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Lọc theo hành động, phân hệ, lý do..."
              className="min-h-[40px] w-72 rounded-md border border-border-strong bg-surface px-3 text-sm"
            />
          </div>
        ) : null}
      </div>

      {tab === "audit" ? (
        <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                <th scope="col" className="px-4 py-3">Mã log</th>
                <th scope="col" className="px-4 py-3">Thời gian</th>
                <th scope="col" className="px-4 py-3">Vai trò</th>
                <th scope="col" className="px-4 py-3">Phân hệ</th>
                <th scope="col" className="px-4 py-3">Hành động</th>
                <th scope="col" className="px-4 py-3">Đối tượng / Lý do</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {filteredLogs.map((log) => (
                <tr key={log.id} className="hover:bg-surface-bg">
                  <td className="px-4 py-3 font-mono text-xs font-semibold text-primary-navy">{log.id}</td>
                  <td className="px-4 py-3 font-mono text-xs tabular-nums">{log.timestamp}</td>
                  <td className="px-4 py-3">
                    <StatusBadge tone="info">{log.actorRole}</StatusBadge>
                  </td>
                  <td className="px-4 py-3 text-xs font-medium">{log.screenCode}</td>
                  <td className="px-4 py-3 font-mono text-xs font-semibold">{log.action}</td>
                  <td className="px-4 py-3 text-xs text-text-secondary">{log.target}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      ) : (
        <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                <th scope="col" className="px-4 py-3">Tài khoản</th>
                <th scope="col" className="px-4 py-3">Cổng / Thiết bị</th>
                <th scope="col" className="px-4 py-3">Đăng nhập lúc</th>
                <th scope="col" className="px-4 py-3">Trạng thái</th>
                <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {liveAuthSessions.map((s) => (
                <tr key={s.id} className="hover:bg-surface-bg">
                  <td className="px-4 py-3">
                    <div className="font-semibold text-text-main">{s.fullName}</div>
                    <div className="font-mono text-xs text-text-secondary">
                      {s.smartId} • {s.email}
                    </div>
                  </td>
                  <td className="px-4 py-3 text-xs">
                    <StatusBadge tone="info">{s.portal}</StatusBadge>{" "}
                    <span className="ml-1 text-text-secondary">{s.deviceLabel}</span>
                  </td>
                  <td className="px-4 py-3 font-mono text-xs">{formatShortVnTime(s.createdAt)}</td>
                  <td className="px-4 py-3">
                    <StatusBadge tone={s.active ? "success" : "neutral"}>
                      {s.active ? "Đang hoạt động" : "Đã thu hồi / Hết hạn"}
                    </StatusBadge>
                  </td>
                  <td className="px-4 py-3 text-right">
                    {s.active ? (
                      <button
                        type="button"
                        disabled={!isAdmin}
                        onClick={() => handleRevoke(s.id)}
                        className="min-h-[34px] rounded-md border border-error px-3 text-xs font-semibold text-error hover:bg-error-bg disabled:opacity-50"
                      >
                        Thu hồi phiên
                      </button>
                    ) : (
                      <span className="text-xs text-text-secondary">—</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </ControlShell>
  );
}
