"use client";

// SRS Traceability: S13 (System Policies & Notifications), S47 (Maintenance Mode)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSettingsPage() {
  const {
    role,
    backendConnected,
    liveMaintenance,
    livePolicies,
    toggleMaintenanceLive,
    updatePlatformPoliciesLive,
  } = useControlRole();

  const [maintenance, setMaintenance] = useState(false);
  const [maintReason, setMaintReason] = useState("");
  const [commissionRate, setCommissionRate] = useState("5");
  const [holdMinutes, setHoldMinutes] = useState("60");
  const [defaultLimit, setDefaultLimit] = useState("500000");
  const [overdueDays, setOverdueDays] = useState("7");
  const [announcementActive, setAnnouncementActive] = useState(true);
  const [announcementText, setAnnouncementText] = useState("");
  const [policyReason, setPolicyReason] = useState("");
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (backendConnected && liveMaintenance) {
      setMaintenance(liveMaintenance.enabled);
    }
  }, [backendConnected, liveMaintenance]);

  useEffect(() => {
    if (!livePolicies) return;
    setCommissionRate(String(livePolicies.commissionRatePercent));
    setHoldMinutes(String(livePolicies.defaultHoldMinutes));
    setDefaultLimit(String(livePolicies.defaultPostpaidLimitVnd));
    setOverdueDays(String(livePolicies.overdueLockDays));
    setAnnouncementActive(livePolicies.announcementActive);
    setAnnouncementText(livePolicies.systemAnnouncement);
  }, [livePolicies]);

  const isAdmin = role === "SYS_ADMIN";

  async function toggleMaintenance() {
    if (!isAdmin) {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được bật/tắt chế độ bảo trì.",
      });
      return;
    }
    const next = !maintenance;
    const res = await toggleMaintenanceLive(
      next,
      maintReason.trim() || (next ? "Bật bảo trì định kỳ toàn hệ thống" : "Hoàn tất bảo trì, mở lại toàn hệ thống")
    );
    if (res.ok) {
      setMaintenance(next);
      setMaintReason("");
    }
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleSavePolicies(e: FormEvent) {
    e.preventDefault();
    if (!isAdmin) {
      setFeedback({ tone: "error", text: "Chỉ Quản trị hệ thống mới được thay đổi chính sách vận hành." });
      return;
    }
    const res = await updatePlatformPoliciesLive({
      commissionRatePercent: Number(commissionRate),
      defaultHoldMinutes: Number(holdMinutes),
      defaultPostpaidLimitVnd: Number(defaultLimit),
      overdueLockDays: Number(overdueDays),
      announcementActive,
      systemAnnouncement: announcementText,
      expectedVersion: livePolicies?.version,
      reason: policyReason.trim() || "Cập nhật chính sách vận hành & thông báo toàn nền tảng",
    });
    if (res.ok) setPolicyReason("");
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <ControlShell
      title="Cấu hình Chính sách & Bảo trì Nền tảng"
      subtitle="Quản lý tham số vận hành toàn hệ thống, thông báo diện rộng và chế độ bảo trì lưu version trên PostgreSQL"
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="font-title text-base font-semibold text-primary-navy">Chế độ Bảo trì Hệ thống</h2>
              <StatusBadge tone={maintenance ? "error" : "success"}>
                {maintenance ? "Đang bảo trì" : "Hoạt động bình thường"}
              </StatusBadge>
              <StatusBadge tone="info">v{liveMaintenance?.version ?? 1}</StatusBadge>
            </div>
            <p className="mt-1 text-sm text-text-secondary">
              Khi kích hoạt, hệ thống tạm dừng đặt chỗ mới và hiển thị thông báo bảo trì trên SmartPark Go &amp; Partner.
            </p>
          </div>
          <button
            type="button"
            disabled={!isAdmin}
            onClick={toggleMaintenance}
            className={`min-h-[44px] rounded-md px-4 py-2 text-sm font-semibold disabled:opacity-50 ${
              maintenance ? "bg-success text-white" : "bg-error text-white"
            }`}
          >
            {maintenance ? "Tắt chế độ bảo trì" : "Bật bảo trì khẩn cấp"}
          </button>
        </div>
        <input
          type="text"
          disabled={!isAdmin}
          value={maintReason}
          onChange={(e) => setMaintReason(e.target.value)}
          placeholder="Nhập lý do bật/tắt bảo trì để lưu vào nhật ký kiểm toán..."
          className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm disabled:opacity-60"
        />
      </section>

      <section className="rounded-xl border border-border-default bg-surface p-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Tham số Chính sách &amp; Thông báo Toàn nền tảng
            </h2>
            <p className="text-xs text-text-secondary">
              Mọi thay đổi được lưu phiên bản mới trong bảng system_settings và ghi vết audit_logs.
            </p>
          </div>
          <StatusBadge tone="info">Chính sách v{livePolicies?.version ?? 1}</StatusBadge>
        </div>

        <form onSubmit={handleSavePolicies} className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Tỷ lệ hoa hồng nền tảng (%)</span>
            <input
              type="number"
              step="0.5"
              min={0}
              max={30}
              disabled={!isAdmin}
              value={commissionRate}
              onChange={(e) => setCommissionRate(e.target.value)}
              className="min-h-[42px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Thời gian giữ suất đặt chỗ mặc định (phút)</span>
            <input
              type="number"
              min={10}
              max={240}
              disabled={!isAdmin}
              value={holdMinutes}
              onChange={(e) => setHoldMinutes(e.target.value)}
              className="min-h-[42px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Hạn mức Ví trả sau mặc định (₫)</span>
            <input
              type="number"
              min={0}
              step={50000}
              disabled={!isAdmin}
              value={defaultLimit}
              onChange={(e) => setDefaultLimit(e.target.value)}
              className="min-h-[42px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Số ngày quá hạn tự động khóa Ví trả sau</span>
            <input
              type="number"
              min={1}
              max={60}
              disabled={!isAdmin}
              value={overdueDays}
              onChange={(e) => setOverdueDays(e.target.value)}
              className="min-h-[42px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>

          <div className="sm:col-span-2 flex flex-col gap-2 rounded-lg border border-border-default bg-surface-bg p-4">
            <label className="flex items-center justify-between gap-3 text-sm font-semibold text-primary-navy">
              <span>Hiển thị biểu ngữ Thông báo toàn hệ thống</span>
              <input
                type="checkbox"
                disabled={!isAdmin}
                checked={announcementActive}
                onChange={(e) => setAnnouncementActive(e.target.checked)}
                className="h-5 w-5 accent-action-blue"
              />
            </label>
            <textarea
              rows={2}
              disabled={!isAdmin}
              value={announcementText}
              onChange={(e) => setAnnouncementText(e.target.value)}
              placeholder="Nội dung thông báo hiển thị trên thanh đầu trang..."
              className="rounded-md border border-border-strong bg-surface p-3 text-sm"
            />
          </div>

          <label className="flex flex-col gap-1 text-xs sm:col-span-2">
            <span className="font-semibold">Lý do cập nhật chính sách (ghi audit log)</span>
            <input
              type="text"
              disabled={!isAdmin}
              value={policyReason}
              onChange={(e) => setPolicyReason(e.target.value)}
              placeholder="VD: Điều chỉnh tỷ lệ hoa hồng ưu đãi Q1/2027..."
              className="min-h-[42px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>

          <div className="sm:col-span-2 flex justify-end">
            <button
              type="submit"
              disabled={!isAdmin}
              className="min-h-[44px] rounded-md bg-action-blue px-6 text-sm font-semibold text-white hover:bg-action-blue-hover disabled:opacity-50"
            >
              Lưu chính sách nền tảng
            </button>
          </div>
        </form>
      </section>
    </ControlShell>
  );
}
