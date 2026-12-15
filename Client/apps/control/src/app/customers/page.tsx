"use client";

// SRS Traceability: S04 (Customer Directory), S10 (Vehicle KYC Approval)
import { useEffect, useState } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

interface KycVehicleItem {
  id: string;
  smartId: string;
  owner: string;
  plate: string;
  vehicleType: string;
  status: "PENDING" | "APPROVED" | "REJECTED";
}

const INITIAL_KYC: KycVehicleItem[] = [
  { id: "KYC-301", smartId: "SP-849201", owner: "Nguyễn Minh An", plate: "29-B1 123.45", vehicleType: "Xe máy", status: "APPROVED" },
  { id: "KYC-302", smartId: "SP-612093", owner: "Vũ Thị Lan", plate: "30G-882.19", vehicleType: "Ô tô 5 chỗ", status: "PENDING" },
  { id: "KYC-303", smartId: "SP-509112", owner: "Đỗ Hoàng Nam", plate: "30H-109.22", vehicleType: "Ô tô 7 chỗ", status: "PENDING" },
];

export default function ControlCustomersPage() {
  const { role, backendConnected, liveKycVehicles, appendAuditLog, reviewKycVehicleLive } = useControlRole();
  const [items, setItems] = useState<KycVehicleItem[]>(INITIAL_KYC);
  const [msg, setMsg] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!backendConnected || liveKycVehicles.length === 0) return;
    setItems(
      liveKycVehicles.map((v) => ({
        id: v.vehicleId,
        smartId: v.smartId,
        owner: v.ownerName,
        plate: v.plate,
        vehicleType: v.vehicleType === "CAR" ? "Ô tô" : v.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy",
        status: v.status,
      }))
    );
  }, [backendConnected, liveKycVehicles]);

  async function decide(id: string, next: "APPROVED" | "REJECTED") {
    if (role === "SYS_ACCOUNTANT") {
      setMsg({ tone: "error", text: "Không có quyền thực hiện: Kế toán nền tảng không được duyệt hồ sơ phương tiện." });
      return;
    }
    setItems((prev) => prev.map((x) => (x.id === id ? { ...x, status: next } : x)));
    if (backendConnected && !id.startsWith("KYC-")) {
      const res = await reviewKycVehicleLive(id, next);
      if (!res.ok) {
        setMsg({ tone: "error", text: res.message });
        return;
      }
      setMsg({ tone: "success", text: res.message });
      return;
    }
    appendAuditLog("Phương tiện", next === "APPROVED" ? "Duyệt giấy đăng ký xe" : "Từ chối giấy đăng ký xe", id);
    setMsg({
      tone: "success",
      text: `Đã ${next === "APPROVED" ? "phê duyệt" : "từ chối"} hồ sơ phương tiện ${id}.`,
    });
  }

  return (
    <ControlShell
      title="Người dùng & Duyệt hồ sơ phương tiện"
      subtitle="Quản lý danh bạ khách hàng và phê duyệt giấy đăng ký xe tập trung"
    >
      {msg ? <AlertBanner tone={msg.tone}>{msg.text}</AlertBanner> : null}
      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Hồ sơ / SmartID</th>
              <th scope="col" className="px-4 py-3">Chủ xe</th>
              <th scope="col" className="px-4 py-3">Biển số &amp; Loại xe</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {items.map((item) => (
              <tr key={item.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-mono text-xs">
                  <div className="font-semibold text-primary-navy">{item.id}</div>
                  <div className="text-text-secondary">{item.smartId}</div>
                </td>
                <td className="px-4 py-3 font-medium">{item.owner}</td>
                <td className="px-4 py-3">
                  <div className="font-mono font-semibold">{item.plate}</div>
                  <div className="text-xs text-text-secondary">{item.vehicleType}</div>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={item.status === "APPROVED" ? "success" : item.status === "REJECTED" ? "error" : "warning"}
                  >
                    {item.status === "APPROVED" ? "Đã duyệt" : item.status === "REJECTED" ? "Từ chối" : "Chờ duyệt"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {item.status === "PENDING" ? (
                    <div className="inline-flex gap-2">
                      <button
                        type="button"
                        onClick={() => decide(item.id, "APPROVED")}
                        className="min-h-[40px] rounded-md bg-action-blue px-3 py-1.5 text-xs font-semibold text-white"
                      >
                        Duyệt hồ sơ
                      </button>
                      <button
                        type="button"
                        onClick={() => decide(item.id, "REJECTED")}
                        className="min-h-[40px] rounded-md border border-error px-3 py-1.5 text-xs font-semibold text-error"
                      >
                        Từ chối
                      </button>
                    </div>
                  ) : (
                    <span className="text-xs text-text-secondary">Hoàn tất</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
