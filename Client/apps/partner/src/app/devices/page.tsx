"use client";

// SRS Traceability: A36-A40 (Devices & Security), G01/G02 Links
import Link from "next/link";
import { useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

const TELEMETRY_LABEL: Record<string, string> = {
  NO_HARDWARE_TELEMETRY: "Chưa kết nối phần cứng thật",
  SANDBOX_SIMULATED: "Heartbeat mô phỏng Sandbox",
  LIVE_HEARTBEAT: "Heartbeat phần cứng thật",
};

export default function PartnerDevicesPage() {
  const { role, currentLot, liveDevices, performDeviceActionLive } = usePartner();
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const canManage = role === "OWNER" || role === "MANAGER";

  async function triggerAction(
    deviceId: string,
    action: "PING" | "RESTART" | "SET_DEGRADED" | "SET_MAINTENANCE"
  ) {
    setBusyId(deviceId);
    const res = await performDeviceActionLive(deviceId, action);
    setBusyId(null);
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <PartnerShell
      title={`Thiết bị cổng & Bảo mật — ${currentLot.name}`}
      actions={
        <>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center rounded-md border border-border-strong bg-surface px-4 text-label-sm font-semibold text-text-main"
          >
            Trình giả lập cổng
          </Link>
          <Link
            href="/gate/display"
            className="inline-flex min-h-[44px] items-center rounded-md bg-primary-navy px-4 text-label-sm font-semibold text-white"
          >
            Màn hình hiển thị tại cổng
          </Link>
        </>
      }
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard
          label="Tổng thiết bị cổng tại bãi"
          value={String(liveDevices?.totalDevices ?? 0)}
          hint={`Trực tuyến: ${liveDevices?.onlineDevices ?? 0}`}
          tone="blue"
        />
        <KpiCard
          label="Cảnh báo / Bảo trì"
          value={String(liveDevices?.warningDevices ?? 0)}
          hint={`Sự cố đang mở: ${liveDevices?.openIncidents ?? 0}`}
          tone={(liveDevices?.warningDevices ?? 0) > 0 ? "warning" : "success"}
        />
        <KpiCard
          label="Nguồn đo độ trễ"
          value={liveDevices?.hasLiveHardwareTelemetry ? "Phần cứng thật" : "Chưa có phần cứng"}
          hint="Không giả lập số liệu độ trễ"
          tone="default"
        />
      </section>

      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      {!liveDevices || liveDevices.devices.length === 0 ? (
        <section className="rounded-xl border border-border-default bg-surface p-6 text-sm text-text-secondary">
          Bãi xe này hiện chưa gắn thiết bị phần cứng (chế độ vận hành thủ công / tùy chọn phần cứng).
        </section>
      ) : (
        <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {liveDevices.devices.map((dev) => (
            <div
              key={dev.id}
              className="flex flex-col justify-between gap-4 rounded-xl border border-border-default bg-surface p-5"
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="font-semibold text-text-main">{dev.name}</div>
                  <div className="mt-0.5 font-mono text-xs text-text-secondary">
                    Cổng {dev.gateCode} • {dev.connectionType} •{" "}
                    {dev.latencyMs !== null ? `Độ trễ ${dev.latencyMs} ms` : "Chưa có độ trễ đo được"}
                  </div>
                  <div className="mt-1 text-xs text-text-secondary">
                    Nguồn tín hiệu: {TELEMETRY_LABEL[dev.telemetryMode] ?? dev.telemetryMode}
                    {dev.lastHeartbeatAt ? ` • Heartbeat cuối: ${formatShortVnTime(dev.lastHeartbeatAt)}` : ""}
                  </div>
                  {dev.pendingCommand ? (
                    <div className="mt-1 font-mono text-xs font-semibold text-action-blue">
                      Lệnh đang chờ thiết bị phản hồi: {dev.pendingCommand}
                    </div>
                  ) : null}
                </div>
                <StatusBadge
                  tone={
                    dev.status === "ACTIVE"
                      ? "success"
                      : dev.status === "MAINTENANCE"
                        ? "info"
                        : "error"
                  }
                >
                  {dev.status === "ACTIVE"
                    ? "Trực tuyến"
                    : dev.status === "MAINTENANCE"
                      ? "Bảo trì"
                      : dev.status === "DEGRADED"
                        ? "Suy giảm"
                        : "Ngoại tuyến"}
                </StatusBadge>
              </div>

              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={busyId === dev.id}
                  onClick={() => triggerAction(dev.id, "PING")}
                  className="min-h-[36px] rounded-md border border-border-strong px-3 text-xs font-semibold text-text-main hover:bg-surface-bg disabled:opacity-50"
                >
                  Gửi PING
                </button>
                {canManage ? (
                  <>
                    <button
                      type="button"
                      disabled={busyId === dev.id}
                      onClick={() => triggerAction(dev.id, "RESTART")}
                      className="min-h-[36px] rounded-md border border-action-blue px-3 text-xs font-semibold text-action-blue hover:bg-primary-tint disabled:opacity-50"
                    >
                      Yêu cầu khởi động lại
                    </button>
                    <button
                      type="button"
                      disabled={busyId === dev.id}
                      onClick={() => triggerAction(dev.id, "SET_MAINTENANCE")}
                      className="min-h-[36px] rounded-md border border-warning px-3 text-xs font-semibold text-on-warning-bg hover:bg-warning-bg disabled:opacity-50"
                    >
                      Chuyển bảo trì
                    </button>
                  </>
                ) : null}
              </div>
            </div>
          ))}
        </section>
      )}
    </PartnerShell>
  );
}
