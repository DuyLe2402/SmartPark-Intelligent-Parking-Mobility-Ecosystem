"use client";

// SRS Traceability: U16 (Offline Backup Exit Voucher — derived strictly from live active session)
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoOfflineVoucherPage() {
  const { activeSession, sessionPaid, userSmartId } = useGo();
  const isAvailable = Boolean(activeSession);
  const voucherCode = activeSession ? `OFF-${activeSession.shortCode}` : "CHƯA KHẢ DỤNG";

  return (
    <GoShell
      headerTitle="Phiếu ra dự phòng"
      headerSubtitle="Dùng khi hầm xe mất sóng Internet"
      backHref="/smartpass"
      showBottomNav={false}
    >
      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border-default bg-surface p-5 text-center">
        <span
          data-testid="offline-badge"
          className={`rounded-sm px-3 py-1 font-label text-label-sm ${
            isAvailable
              ? "bg-success-bg text-on-success-bg"
              : "bg-error-bg text-on-error-bg"
          }`}
        >
          {isAvailable
            ? sessionPaid
              ? "Đã thanh toán • Sẵn sàng ra cổng"
              : "Sẵn sàng dự phòng"
            : "Không khả dụng"}
        </span>
        <div className="font-mono text-mono-lg text-text-main">
          {activeSession
            ? `${activeSession.plate} • #${activeSession.shortCode}`
            : "Chưa có phiên gửi đang hoạt động"}
        </div>
        <div className="text-body-sm text-text-secondary">
          {activeSession
            ? `${activeSession.lotName} • Vào lúc ${activeSession.entryTime}`
            : `Tài khoản ${userSmartId} hiện chưa có xe trong bãi. Phiếu dự phòng sẽ tự động đồng bộ khi xe đi qua cổng vào.`}
        </div>
        <div className="w-full rounded-xl border border-border-strong bg-surface-bg p-4 font-mono text-page-title tracking-widest text-primary-navy">
          {voucherCode}
        </div>
        <p className="text-body-sm text-text-secondary">
          {isAvailable
            ? "Đưa mã này cùng biển số xe cho bảo vệ kiểm tra khi thiết bị mất sóng. Chỉ dùng 1 lần cho phiên gửi hiện tại."
            : "Không thể phát hành phiếu dự phòng khi không có phiên gửi xe hợp lệ trên hệ thống."}
        </p>
      </section>
    </GoShell>
  );
}
