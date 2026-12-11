"use client";

// SRS Traceability: S12, S42-S44 (Devices, ALPR & System Health Monitoring, NFR <= 3s)
import { KpiCard, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";

const DEVICES = [
  { id: "CAM-CG-IN01", lot: "SmartPark Cầu Giấy", type: "Camera ALPR Làn vào 01", latency: "1,1s", status: "ONLINE" },
  { id: "BAR-CG-OUT01", lot: "SmartPark Cầu Giấy", type: "Barrier Làn ra 01", latency: "0,4s", status: "ONLINE" },
  { id: "CAM-HZ-IN02", lot: "Hầm B1 Tòa nhà Horizon", type: "Camera ALPR Làn vào 02", latency: "3,4s", status: "DEGRADED" },
];

export default function ControlMonitoringPage() {
  return (
    <ControlShell
      title="Giám sát Thiết bị, ALPR & Sức khỏe Hệ thống"
      subtitle="Theo dõi độ trễ xử lý cổng và trạng thái kết nối thiết bị tại các bãi xe"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Độ trễ mở cổng trung bình" value="1,4s" hint="Ngưỡng mục tiêu ≤ 3,0s" tone="success" />
        <KpiCard label="Thiết bị trực tuyến" value="2 / 3" tone="blue" />
        <KpiCard label="Cảnh báo vượt ngưỡng" value="1" hint="CAM-HZ-IN02 > 3,0s" tone="warning" />
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Mã thiết bị</th>
              <th scope="col" className="px-4 py-3">Bãi xe</th>
              <th scope="col" className="px-4 py-3">Loại thiết bị</th>
              <th scope="col" className="px-4 py-3 text-right">Độ trễ</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {DEVICES.map((d) => (
              <tr key={d.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-mono font-semibold text-primary-navy">{d.id}</td>
                <td className="px-4 py-3">{d.lot}</td>
                <td className="px-4 py-3">{d.type}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{d.latency}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone={d.status === "ONLINE" ? "success" : "warning"}>
                    {d.status === "ONLINE" ? "Ổn định" : "Chậm (> 3s)"}
                  </StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
