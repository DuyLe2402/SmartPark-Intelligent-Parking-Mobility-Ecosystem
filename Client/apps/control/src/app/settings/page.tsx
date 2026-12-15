"use client";

// SRS Traceability: S13 (System Policies & Notifications), S47 (Maintenance Mode)
import { useEffect, useState } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSettingsPage() {
  const { role, backendConnected, liveMaintenance, appendAuditLog, toggleMaintenanceLive } = useControlRole();
  const [maintenance, setMaintenance] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (backendConnected && liveMaintenance) {
      setMaintenance(liveMaintenance.enabled);
    }
  }, [backendConnected, liveMaintenance]);

  async function toggleMaintenance() {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được bật/tắt chế độ bảo trì.",
      });
      return;
    }
    const next = !maintenance;
    setMaintenance(next);
    if (backendConnected) {
      const res = await toggleMaintenanceLive(next);
      if (!res.ok) {
        setMaintenance(!next);
        setFeedback({ tone: "error", text: res.message });
        return;
      }
      setFeedback({ tone: "success", text: res.message });
      return;
    }
    appendAuditLog("Cấu hình", next ? "Bật chế độ bảo trì toàn hệ thống" : "Tắt chế độ bảo trì hệ thống", "PLATFORM");
    setFeedback({
      tone: "success",
      text: next
        ? "Đã bật chế độ bảo trì hệ thống và ghi nhận nhật ký."
        : "Đã tắt chế độ bảo trì hệ thống và ghi nhận nhật ký.",
    });
  }

  return (
    <ControlShell
      title="Cấu hình Chính sách & Bảo trì Nền tảng"
      subtitle="Quản lý điều khoản sử dụng, thông báo toàn hệ thống và trạng thái vận hành"
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-border-default bg-surface p-6">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Chế độ Bảo trì Hệ thống
            </h2>
            <StatusBadge tone={maintenance ? "error" : "success"}>
              {maintenance ? "Đang bảo trì" : "Hoạt động bình thường"}
            </StatusBadge>
          </div>
          <p className="mt-1 text-sm text-text-secondary">
            Khi kích hoạt, hệ thống tạm dừng đặt chỗ mới và hiển thị thông báo bảo trì trên SmartPark Go và Partner.
          </p>
        </div>
        <button
          type="button"
          onClick={toggleMaintenance}
          className={`min-h-[44px] rounded-md px-4 py-2 text-sm font-semibold ${
            maintenance ? "bg-success text-white" : "bg-error text-white"
          }`}
        >
          {maintenance ? "Tắt chế độ bảo trì" : "Bật bảo trì khẩn cấp"}
        </button>
      </section>
    </ControlShell>
  );
}
