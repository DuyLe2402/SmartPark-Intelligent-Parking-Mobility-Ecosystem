"use client";

// SRS Traceability: U16 (Offline Backup Exit Voucher — 4 states)
import { useState } from "react";
import { GoShell } from "@/components/GoShell";

type VoucherState = "valid" | "unavailable" | "expired" | "used";

const VOUCHER_META: Record<VoucherState, { badge: string; cls: string; desc: string }> = {
  valid: {
    badge: "Sẵn sàng dự phòng",
    cls: "bg-success-bg text-on-success-bg",
    desc: "Đưa mã này cho bảo vệ kiểm tra khi thiết bị mất mạng. Chỉ dùng 1 lần cho phiên hiện tại.",
  },
  unavailable: {
    badge: "Không khả dụng",
    cls: "bg-error-bg text-on-error-bg",
    desc: "Chưa có phiên gửi xe hợp lệ hoặc chưa đồng bộ mã ngoại tuyến.",
  },
  expired: {
    badge: "Đã hết hạn",
    cls: "bg-warning-bg text-on-warning-bg",
    desc: "Phiếu ra dự phòng đã quá thời gian hiệu lực.",
  },
  used: {
    badge: "Đã sử dụng",
    cls: "bg-surface-subtle text-on-surface-subtle",
    desc: "Phiếu này đã được xác nhận ra cổng.",
  },
};

export default function GoOfflineVoucherPage() {
  const [state, setState] = useState<VoucherState>("valid");
  const meta = VOUCHER_META[state];

  return (
    <GoShell
      headerTitle="Phiếu ra dự phòng"
      headerSubtitle="Dùng khi hầm xe mất sóng Internet"
      backHref="/smartpass"
      showBottomNav={false}
    >
      <div className="flex flex-wrap gap-2">
        {(
          [
            ["valid", "Hợp lệ"],
            ["unavailable", "Không khả dụng"],
            ["expired", "Hết hạn"],
            ["used", "Đã dùng"],
          ] as const
        ).map(([k, label]) => (
          <button
            key={k}
            type="button"
            onClick={() => setState(k)}
            className={`min-h-[40px] rounded-full px-3.5 py-1.5 text-label-sm ${
              state === k
                ? "bg-primary-navy font-label text-on-primary-navy"
                : "border border-border-default bg-surface text-text-main"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border-default bg-surface p-5 text-center">
        <span data-testid="offline-badge" className={`rounded-sm px-3 py-1 font-label text-label-sm ${meta.cls}`}>
          {meta.badge}
        </span>
        <div className="font-mono text-mono-lg text-text-main">29-B1 123.45 • #SES-901</div>
        <div className="text-body-sm text-text-secondary">
          SmartPark Cầu Giấy • Hiệu lực đến 11:15 (10/12/2026)
        </div>
        <div className="w-full rounded-xl border border-border-strong bg-surface-bg p-4 font-mono text-page-title tracking-widest text-primary-navy">
          OFF-849-201
        </div>
        <p className="text-body-sm text-text-secondary">{meta.desc}</p>
      </section>
    </GoShell>
  );
}
