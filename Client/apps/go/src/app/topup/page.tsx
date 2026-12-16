"use client";

// SRS Traceability: U19 (Napthe.vn-style Quick Top-Up with Idempotency-Key & Server Bonus), Policy D01 Sandbox
import Link from "next/link";
import { useState } from "react";
import { AlertBanner, formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

const PACKAGES = [
  { amount: 50000, bonus: 0, tag: "" },
  { amount: 100000, bonus: 2000, tag: "Phổ biến" },
  { amount: 200000, bonus: 5000, tag: "Tiết kiệm" },
  { amount: 500000, bonus: 15000, tag: "Khuyên dùng" },
];

export default function GoTopupPage() {
  const { topupWallet } = useGo();
  const [selected, setSelected] = useState(PACKAGES[1]!);
  const [method, setMethod] = useState("VIETQR");
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ ok: boolean; message: string } | null>(null);

  async function handleConfirm() {
    setSubmitting(true);
    const res = await topupWallet(selected.amount, method);
    setSubmitting(false);
    setFeedback(res);
  }

  return (
    <GoShell
      headerTitle="Nạp tiền nhanh"
      headerSubtitle="Nạp ví SmartPark • Tối đa 2 thao tác"
      backHref="/wallet"
      showBottomNav={false}
    >
      {feedback ? (
        <AlertBanner
          tone={feedback.ok ? "success" : "error"}
          title={feedback.ok ? "Nạp tiền thành công" : "Nạp tiền thất bại"}
        >
          {feedback.message}{" "}
          {feedback.ok ? (
            <Link href="/wallet" className="font-semibold underline">
              Xem số dư ví →
            </Link>
          ) : null}
        </AlertBanner>
      ) : null}

      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">1. Chọn mệnh giá nạp</h2>
        <div className="grid grid-cols-2 gap-3">
          {PACKAGES.map((pkg) => {
            const active = pkg.amount === selected.amount;
            return (
              <button
                key={pkg.amount}
                type="button"
                onClick={() => {
                  setSelected(pkg);
                  setFeedback(null);
                }}
                className={`flex min-h-[76px] flex-col items-start justify-center rounded-xl border p-3 text-left ${
                  active
                    ? "border-action-blue bg-action-tint text-on-action-tint"
                    : "border-border-default bg-surface-bg text-text-main"
                }`}
              >
                <span className="font-mono text-mono-lg tabular-nums">{formatVnd(pkg.amount)}</span>
                <span className="text-xs text-success">
                  {pkg.bonus > 0 ? `+${formatVnd(pkg.bonus)} thưởng` : "Không kèm thưởng"}
                </span>
              </button>
            );
          })}
        </div>
      </section>

      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">2. Kênh thanh toán</h2>
        <div className="flex flex-wrap gap-2">
          {[
            { code: "VIETQR", label: "VietQR" },
            { code: "ATM_LOCAL", label: "Thẻ ATM / Nội địa" },
            { code: "SCRATCH_CARD", label: "Thẻ cào SmartPark" },
          ].map((m) => (
            <button
              key={m.code}
              type="button"
              onClick={() => setMethod(m.code)}
              className={`min-h-[44px] rounded-lg border px-3.5 text-label-sm ${
                method === m.code
                  ? "border-primary-navy bg-primary-navy text-white"
                  : "border-border-strong bg-surface text-text-main"
              }`}
            >
              {m.label}
            </button>
          ))}
        </div>
      </section>

      <button
        type="button"
        disabled={submitting}
        onClick={() => void handleConfirm()}
        className="min-h-[52px] rounded-xl bg-action-blue font-title text-card-title text-on-action-blue disabled:opacity-60"
      >
        {submitting ? "Đang xử lý giao dịch..." : `Xác nhận nạp ${formatVnd(selected.amount)}`}
      </button>
    </GoShell>
  );
}
