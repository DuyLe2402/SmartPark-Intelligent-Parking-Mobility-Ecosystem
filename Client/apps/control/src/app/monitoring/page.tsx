"use client";

// SRS Traceability: S12, S42-S44 (Devices, ALPR & System Health Monitoring, NFR <= 3s)
import { useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlMonitoringPage() {
  const { role, liveMonitoring, performDeviceActionLive, refreshControlData } = useControlRole();
  const [busyId, setBusyId] = useState<string | null>(null);
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const canOperate = role === "SYS_ADMIN" || role === "SYS_SUPPORT";
  const devices = liveMonitoring?.devices ?? [];

  async function runAction(
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE" | "SET_OFFLINE"
  ) {
    if (!canOperate) {
      setNotice({ tone: "error", text: "Kế toán nền tảng không có quyền điều khiển thiết bị kỹ thuật." });
      return;
    }
    setBusyId(deviceId);
    const res = await performDeviceActionLive(deviceId, action);
    setBusyId(null);
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <ControlShell
      title="Giám sát Thiết bị, ALPR & Sức khỏe Hệ thống"
      subtitle="Theo dõi độ trễ xử lý cổng, sự cố vận hành và điều khiển kiểm tra thiết bị trực tiếp trên PostgreSQL"
      actions={
        <button
          type="button"
          onClick={() => void refreshControlData()}
          className="min-h-[40px] rounded-md border border-border-strong bg-surface px-4 text-xs font-semibold text-primary-navy hover:bg-surface-subtle"
        >
          Làm mới trạng thái
        </button>
      }
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-4">
        <KpiCard
          label="Độ trễ đo thực tế (Heartbeat)"
          value={
            liveMonitoring?.avgLatencySec !== null && liveMonitoring?.avgLatencySec !== undefined
              ? `${liveMonitoring.avgLatencySec.toFixed(2).replace(".", ",")}s`
              : "Chưa có dữ liệu"
          }
          hint={liveMonitoring?.hasLiveHardwareTelemetry ? "Ngưỡng SLA ≤ 3,0s" : "Chưa kết nối cảm biến/ALPR thật"}
          tone={
            liveMonitoring?.avgLatencySec === null || liveMonitoring?.avgLatencySec === undefined
              ? "default"
              : liveMonitoring.avgLatencySec <= 3
                ? "success"
                : "warning"
          }
        />
        <KpiCard
          label="Thiết bị trực tuyến"
          value={`${liveMonitoring?.onlineDevices ?? 0} / ${liveMonitoring?.totalDevices ?? 0}`}
          tone="blue"
        />
        <KpiCard
          label="Thiết bị cần chú ý"
          value={String(liveMonitoring?.warningDevices ?? 0)}
          tone={(liveMonitoring?.warningDevices ?? 0) > 0 ? "warning" : "success"}
        />
        <KpiCard
          label="Sự cố kỹ thuật đang mở"
          value={String(liveMonitoring?.openIncidents ?? 0)}
          tone={(liveMonitoring?.openIncidents ?? 0) > 0 ? "warning" : "success"}
        />
      </section>

      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Thiết bị &amp; Loại kết nối</th>
              <th scope="col" className="px-4 py-3">Bãi xe / Cổng</th>
              <th scope="col" className="px-4 py-3 text-right">Độ trễ</th>
              <th scope="col" className="px-4 py-3">Tín hiệu gần nhất</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Điều khiển</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {devices.map((d) => (
              <tr key={d.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-mono font-semibold text-primary-navy">{d.name}</div>
                  <div className="text-xs text-text-secondary">{d.connectionType}</div>
                </td>
                <td className="px-4 py-3">
                  <div className="font-medium">{d.lotName}</div>
                  <div className="text-xs text-text-secondary">{d.gateCode}</div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">
                  {d.latencyMs !== null && d.latencyMs > 0
                    ? `${(d.latencyMs / 1000).toFixed(2).replace(".", ",")}s`
                    : "Chưa đo"}
                </td>
                <td className="px-4 py-3 font-mono text-xs text-text-secondary">
                  <div>{d.lastHeartbeatAt ? formatShortVnTime(d.lastHeartbeatAt) : "Chưa có heartbeat"}</div>
                  {d.pendingCommand ? (
                    <div className="text-[11px] font-semibold text-action-blue">Chờ phản hồi: {d.pendingCommand}</div>
                  ) : null}
                </td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={d.status === "ACTIVE" ? "success" : d.status === "DEGRADED" ? "warning" : "error"}
                  >
                    {d.status === "ACTIVE"
                      ? "Ổn định"
                      : d.status === "DEGRADED"
                        ? "Chậm (> 3s)"
                        : "Đang bảo trì"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  <div className="inline-flex flex-wrap justify-end gap-1.5">
                    {d.status !== "ACTIVE" ? (
                      <button
                        type="button"
                        disabled={!canOperate || busyId === d.id}
                        onClick={() => runAction(d.id, "RESTART")}
                        className="min-h-[34px] rounded-md bg-action-blue px-3 text-xs font-semibold text-white disabled:opacity-50"
                      >
                        Khởi động lại
                      </button>
                    ) : (
                      <button
                        type="button"
                        disabled={!canOperate || busyId === d.id}
                        onClick={() => runAction(d.id, "PING")}
                        className="min-h-[34px] rounded-md border border-action-blue px-2.5 text-xs font-semibold text-action-blue disabled:opacity-50"
                      >
                        Ping kiểm tra
                      </button>
                    )}
                    {d.status !== "MAINTENANCE" ? (
                      <button
                        type="button"
                        disabled={!canOperate || busyId === d.id}
                        onClick={() => runAction(d.id, "SET_MAINTENANCE")}
                        className="min-h-[34px] rounded-md border border-border-strong px-2.5 text-xs font-semibold hover:bg-surface-subtle disabled:opacity-50"
                      >
                        Bảo trì
                      </button>
                    ) : null}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
