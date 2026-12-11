"use client";

// SRS Traceability: U10 (Session Payment & Receipt — PAID !== EXITED invariant)
import Link from "next/link";
import { useState } from "react";
import { AlertBanner, formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoPaymentPage() {
  const { mainBalance, sessionPaid, payCurrentSession } = useGo();
  const [feedback, setFeedback] = useState<{ ok: boolean; message: string } | null>(null);

  function handlePay() {
    setFeedback(payCurrentSession(25000));
  }

  return (
    <GoShell
      headerTitle="Thanh toán phiên gửi xe"
      headerSubtitle="Phiên #SES-901 • SmartPark Cầu Giấy"
      backHref="/smartpass"
      showBottomNav={false}
    >
      {feedback ? (
        <AlertBanner tone={feedback.ok ? "success" : "error"}>{feedback.message}</AlertBanner>
      ) : null}

      <section className="flex flex-col gap-3 rounded-2xl border border-border-default bg-surface p-5">
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Biển số xe</span>
          <strong className="font-mono">29-B1 123.45</strong>
        </div>
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Thời lượng gửi</span>
          <strong>02 giờ 30 phút</strong>
        </div>
        <div className="flex justify-between text-body-sm">
          <span className="text-text-secondary">Số dư ví chính</span>
          <strong className="font-mono tabular-nums">{formatVnd(mainBalance)}</strong>
        </div>
        <div className="flex justify-between border-t border-border-default pt-3 text-body-md">
          <span className="font-semibold">Tổng tiền thanh toán</span>
          <strong className="font-mono text-mono-lg tabular-nums text-action-blue">25.000 ₫</strong>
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
          onClick={handlePay}
          className="min-h-[52px] rounded-xl bg-action-blue font-title text-card-title text-on-action-blue"
        >
          Thanh toán 25.000 ₫ bằng Ví SmartPark
        </button>
      )}
    </GoShell>
  );
}
