"use client";

// SRS Traceability: G02 (Driver-facing Gate Display — Auto-Pay vs VietQR)
import Link from "next/link";
import { useState } from "react";

export default function GateDisplayPage() {
  const [mode, setMode] = useState<"autopay" | "vietqr">("autopay");

  return (
    <div className="flex min-h-screen flex-col bg-primary-navy text-on-primary-navy">
      <header className="flex flex-wrap items-center justify-between gap-3 border-b border-white/10 px-6 py-4">
        <div>
          <h1 className="font-title text-xl font-bold">Màn hình Hiển thị tại Cổng</h1>
          <p className="text-sm text-white/75">SmartPark Cầu Giấy • Làn ra 01 • Hướng ra phía tài xế</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setMode("autopay")}
            className="min-h-[44px] rounded-lg bg-brand-yellow px-4 text-sm font-semibold text-on-brand-yellow"
          >
            Auto-Pay thành công
          </button>
          <button
            type="button"
            onClick={() => setMode("vietqr")}
            className="min-h-[44px] rounded-lg bg-action-blue px-4 text-sm font-semibold text-white"
          >
            Chờ thanh toán VietQR
          </button>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center rounded-lg border border-white/30 px-4 text-sm font-semibold text-white"
          >
            Về giả lập cổng
          </Link>
        </div>
      </header>

      <main className="flex flex-1 items-center justify-center p-6">
        <section className="flex w-full max-w-2xl flex-col items-center gap-5 rounded-3xl bg-surface p-8 text-center text-text-main shadow-xl">
          <span
            className={`rounded-full px-4 py-1.5 text-sm font-semibold ${
              mode === "autopay"
                ? "bg-success-bg text-on-success-bg"
                : "bg-warning-bg text-on-warning-bg"
            }`}
          >
            {mode === "autopay" ? "Đã tự động trừ ví — Mời đi qua" : "Chờ thanh toán phí gửi xe"}
          </span>
          <div className="font-mono text-4xl font-bold tracking-wider text-primary-navy">
            29-B1 123.45
          </div>
          <div className="font-mono text-2xl font-bold tabular-nums text-action-blue">25.000 ₫</div>
          <p className="max-w-md text-body-md text-text-secondary">
            {mode === "autopay"
              ? "Xin chào Nguyễn Minh An! Phí gửi xe đã được thanh toán tự động qua Ví SmartPark. Barrier sẽ mở ngay khi xác nhận xe qua cổng."
              : "Vui lòng quét mã VietQR bên dưới hoặc thanh toán ngay trên ứng dụng SmartPark Go."}
          </p>
          {mode === "vietqr" ? (
            <div className="rounded-2xl border-2 border-dashed border-action-blue bg-surface-bg p-5 font-mono text-sm text-primary-navy">
              MÃ VIETQR THANH TOÁN NHANH • 25.000 ₫ • PHIÊN #SES-901
            </div>
          ) : null}
        </section>
      </main>
    </div>
  );
}
