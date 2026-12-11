"use client";

import { useState } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSettingsPage() {
  const { role, appendAuditLog } = useControlRole();
  const [maintenance, setMaintenance] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  function toggleMaintenance() {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được bật/tắt chế độ bảo trì hệ thống (S47).",
      });
      return;
    }
    const next = !maintenance;
    setMaintenance(next);
    appendAuditLog("S47", next ? "Bật chế độ bảo trì toàn hệ thống" : "Tắt chế độ bảo trì hệ thống", "PLATFORM");
    setFeedback({
      tone: "success",
      text: next
        ? "Đã bật chế độ bảo trì (S47) và ghi nhật ký kiểm toán S14 [MOCK_PROTOTYPE]."
        : "Đã tắt chế độ bảo trì (S47) và ghi nhật ký kiểm toán S14 [MOCK_PROTOTYPE].",
    });
  }

  return (
    <ControlShell
      title="Cấu hình Chính sách & Bảo trì Nền tảng"
      subtitle="Điều khoản, thông báo toàn hệ thống (S13) và công tắc bảo trì khẩn cấp (S47)"
      srsTag="CONTROL / S13 · S47"
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-border-default bg-surface p-6">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Chế độ Bảo trì Hệ thống (S47)
            </h2>
            <StatusBadge tone={maintenance ? "error" : "success"}>
              {maintenance ? "Đang bảo trì" : "Hoạt động bình thường"}
            </StatusBadge>
          </div>
          <p className="mt-1 text-sm text-text-secondary">
            Khi kích hoạt, hệ thống tạm dừng đặt chỗ mới và hiển thị thông báo bảo trì cho SmartPark Go &amp; Partner.
          </p>
        </div>
        <button
          type="button"
          onClick={toggleMaintenance}
          className={`min-h-[44px] rounded-md px-4 py-2 text-sm font-semibold ${
            maintenance
              ? "bg-success text-white"
              : "bg-error text-white"
          }`}
        >
          {maintenance ? "Tắt chế độ bảo trì" : "Bật bảo trì khẩn cấp (S47)"}
        </button>
      </section>
    </ControlShell>
  );
}
