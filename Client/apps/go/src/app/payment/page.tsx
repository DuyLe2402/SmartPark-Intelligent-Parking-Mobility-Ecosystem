"use client";

// SRS Traceability: U10 (Session Payment & Receipt — PAID !== EXITED invariant)
import Link from "next/link";
import { useState } from "react";
import { AlertBanner, formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoPaymentPage() {
  const { mainBalance, sessionPaid, activeSession, payCurrentSession } = useGo();
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ ok: boolean; message: string } | null>(null);
  const feeAmount = activeSession?.fee ?? 0;

  async function handlePay() {
    if (!activeSession) {
      setFeedback({ ok: false, message: "Hiện chưa có phiên gửi xe đang hoạt động để thanh toán." });
      return;
    }
    setSubmitting(true);
    const res = await payCurrentSession();
    setSubmitting(false);
    setFeedback(res);
  }

  return (
    <GoShell
      headerTitle="Thanh toán phiên gửi xe"
      headerSubtitle={
        activeSession
          ? `Phiên #${activeSession.shortCode} • ${activeSession.lotName}`
          : "Chưa có phiên gửi xe"
      }
      backHref="/smartpass"
      showBottomNav={false}
    >
      {feedback ? (
        <AlertBanner tone={feedback.ok ? "success" : "error"}>{feedback.message}</AlertBanner>
      ) : null}

      <section className="flex flex-col gap-3 rounded-2xl border border-border-default bg-surface p-5">
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Biển số xe</span>
          <strong className="font-mono">{activeSession?.plate ?? "—"}</strong>
        </div>
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Giờ vào cổng</span>
          <strong>{activeSession?.entryTime ?? "—"}</strong>
        </div>
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Số dư ví chính</span>
          <strong className="font-mono tabular-nums">{formatVnd(mainBalance)}</strong>
        </div>
        <div className="flex justify-between border-t border-border-default pt-3 text-body-md">
          <span className="font-semibold">Tổng tiền thanh toán</span>
          <strong className="font-mono text-mono-lg tabular-nums text-action-blue">
            {formatVnd(feeAmount)}
          </strong>
        </div>
      </section>

      <AlertBanner tone="info">
        Thanh toán thành công không đồng nghĩa xe đã ra khỏi bãi. Vui lòng đưa mã SmartPass tại cổng
        ra để hoàn tất phiên gửi.
      </AlertBanner>

      {sessionPaid ? (
        <Link
          href="/smartpass"
          className="flex min-h-[52px] items-center justify-center rounded-xl bg-brand-yellow font-title text-card-title text-on-brand-yellow"
        >
          Mở SmartPass để qua cổng ra
        </Link>
      ) : (
        <button
          type="button"
          disabled={!activeSession || submitting}
          onClick={() => void handlePay()}
          className="min-h-[52px] rounded-xl bg-action-blue font-title text-card-title text-on-action-blue disabled:cursor-not-allowed disabled:opacity-50"
        >
          {submitting ? "Đang trừ ví SmartPark..." : `Thanh toán ${formatVnd(feeAmount)} bằng Ví SmartPark`}
        </button>
      )}
    </GoShell>
  );
}
