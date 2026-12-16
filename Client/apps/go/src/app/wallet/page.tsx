"use client";

// SRS Traceability: U17 (Go Wallet, Postpaid Summary & Persistent Auto-Pay Toggle)
import Link from "next/link";
import { useState } from "react";
import { PlusCircle } from "lucide-react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

const CREDIT_STATUS_VI: Record<string, { label: string; tone: "success" | "warning" | "error" | "neutral" }> = {
  ACTIVE: { label: "Đang hoạt động", tone: "success" },
  OVERDUE: { label: "Quá hạn thanh toán", tone: "warning" },
  SUSPENDED: { label: "Đang tạm khóa", tone: "error" },
  INACTIVE: { label: "Chưa kích hoạt", tone: "neutral" },
};

export default function GoWalletPage() {
  const { mainBalance, bonusBalance, creditSummary, autoPay, toggleAutoPayLive, transactions } = useGo();
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  async function handleToggleAutoPay() {
    setBusy(true);
    const res = await toggleAutoPayLive(!autoPay);
    setBusy(false);
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  const creditMeta = CREDIT_STATUS_VI[creditSummary.creditStatus] ?? CREDIT_STATUS_VI.INACTIVE!;

  return (
    <GoShell headerTitle="Ví SmartPark" headerSubtitle="Quản lý số dư & thanh toán không chạm">
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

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

      <section className="flex flex-col gap-2 rounded-xl border border-border-default bg-surface p-4">
        <div className="flex items-center justify-between">
          <h2 className="font-title text-card-title">Ví trả sau SmartPark</h2>
          <StatusBadge tone={creditMeta.tone}>{creditMeta.label}</StatusBadge>
        </div>
        <div className="grid grid-cols-2 gap-2 pt-1 text-body-sm">
          <div className="rounded-lg bg-surface-bg p-2.5">
            <div className="text-xs text-text-secondary">Hạn mức được cấp</div>
            <div className="font-mono font-semibold tabular-nums">{formatVnd(creditSummary.creditLimit)}</div>
          </div>
          <div className="rounded-lg bg-surface-bg p-2.5">
            <div className="text-xs text-text-secondary">Dư nợ hiện tại</div>
            <div className="font-mono font-semibold tabular-nums text-error">
              {formatVnd(creditSummary.creditUsed)}
            </div>
          </div>
        </div>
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
          disabled={busy}
          onClick={() => void handleToggleAutoPay()}
          className={`min-h-[44px] min-w-[76px] rounded-full px-3 text-label-sm font-semibold disabled:opacity-50 ${
            autoPay
              ? "bg-success-bg text-on-success-bg"
              : "bg-surface-subtle text-on-surface-subtle"
          }`}
        >
          {busy ? "..." : autoPay ? "Đang bật" : "Đã tắt"}
        </button>
      </section>

      <section className="flex flex-col gap-2 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Lịch sử giao dịch gần đây</h2>
        <div className="divide-y divide-border-default">
          {transactions.length === 0 ? (
            <p className="py-3 text-center text-body-sm text-text-secondary">Chưa có giao dịch ví nào.</p>
          ) : null}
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
