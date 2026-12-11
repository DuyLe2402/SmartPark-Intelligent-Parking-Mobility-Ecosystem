"use client";

// SRS Traceability: U17 (Go Wallet & Auto-Pay Toggle)
import Link from "next/link";
import { PlusCircle } from "lucide-react";
import { formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoWalletPage() {
  const { mainBalance, bonusBalance, autoPay, setAutoPay, transactions } = useGo();

  return (
    <GoShell headerTitle="Ví SmartPark" headerSubtitle="Quản lý số dư & thanh toán không chạm">
      <section className="flex flex-col gap-3 rounded-2xl bg-primary-navy p-5 text-on-primary-navy">
        <div className="text-label-sm text-white/75">Số dư ví chính</div>
        <div data-testid="go-main-balance" className="font-mono text-page-title tabular-nums">
          {formatVnd(mainBalance)}
        </div>
        <div className="text-label-sm text-brand-yellow">Ví thưởng: {formatVnd(bonusBalance)}</div>
        <Link
          href="/topup"
          className="mt-2 flex min-h-[48px] items-center justify-center gap-2 rounded-xl bg-brand-yellow font-label text-label-md text-on-brand-yellow"
        >
          <PlusCircle className="h-5 w-5" aria-hidden="true" />
          <span>Nạp tiền nhanh</span>
        </Link>
      </section>

      <section className="flex items-center justify-between rounded-xl border border-border-default bg-surface p-4">
        <div>
          <div className="font-title text-card-title">Tự động trừ ví khi ra cổng (Auto-Pay)</div>
          <p className="text-body-sm text-text-secondary">
            Qua cổng không cần dừng chờ thanh toán thủ công.
          </p>
        </div>
        <button
          type="button"
          role="switch"
          aria-checked={autoPay}
          onClick={() => setAutoPay(!autoPay)}
          className={`min-h-[44px] min-w-[64px] rounded-full px-3 text-label-sm font-semibold ${
            autoPay
              ? "bg-success-bg text-on-success-bg"
              : "bg-surface-subtle text-on-surface-subtle"
          }`}
        >
          {autoPay ? "Đang bật" : "Đã tắt"}
        </button>
      </section>

      <section className="flex flex-col gap-2 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Lịch sử giao dịch gần đây</h2>
        <div className="divide-y divide-border-default">
          {transactions.map((tx) => (
            <div key={tx.id} className="flex items-center justify-between py-2.5 text-body-sm">
              <div>
                <div className="font-medium text-text-main">{tx.title}</div>
                <div className="text-xs text-text-secondary">{tx.time}</div>
              </div>
              <span
                className={`font-mono font-semibold tabular-nums ${
                  tx.type === "TOPUP" ? "text-success" : "text-text-main"
                }`}
              >
                {tx.type === "TOPUP" ? "+" : ""}
                {formatVnd(tx.amount)}
              </span>
            </div>
          ))}
        </div>
      </section>
    </GoShell>
  );
}
