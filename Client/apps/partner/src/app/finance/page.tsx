"use client";

// SRS Traceability: A20-A27 (Partner Finance, Settlements, Assisted Top-Up A26)
import { useState, type FormEvent } from "react";
import { AlertBanner, KpiCard, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

export default function PartnerFinancePage() {
  const [recipientId, setRecipientId] = useState("SP-DRV-0001");
  const [amount, setAmount] = useState(200000);
  const [cashCollected, setCashCollected] = useState(1450000);
  const [topupMsg, setTopupMsg] = useState<string | null>(null);

  function handleAssistedTopup(e: FormEvent) {
    e.preventDefault();
    setCashCollected((prev) => prev + amount);
    setTopupMsg(
      `Đã cộng ${formatVnd(amount)} vào Ví chính ${recipientId} và ghi nhận công nợ tiền mặt ca trực.`
    );
  }

  return (
    <PartnerShell title="Tài chính, Giao ca & Nạp hộ Ví Khách hàng">
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Doanh thu qua ví hôm nay" value="2.450.000 ₫" tone="success" />
        <KpiCard label="Tiền mặt tại quầy ca sáng" value={formatVnd(cashCollected)} tone="blue" />
        <KpiCard label="Chờ đối soát kỳ T12" value="18.600.000 ₫" tone="default" />
      </section>

      {topupMsg ? <AlertBanner tone="success">{topupMsg}</AlertBanner> : null}

      <section className="max-w-xl rounded-xl border border-border-default bg-surface p-6">
        <h2 className="font-title text-section-title text-text-main">Nạp hộ Ví Khách hàng tại quầy</h2>
        <p className="mt-1 text-body-sm text-text-secondary">
          Thu tiền mặt từ tài xế và cộng trực tiếp vào Ví chính SmartPark của người nhận.
        </p>
        <form onSubmit={handleAssistedTopup} className="mt-4 flex flex-col gap-4">
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">SmartID người nhận</span>
            <input
              type="text"
              required
              value={recipientId}
              onChange={(e) => setRecipientId(e.target.value)}
              className="min-h-[44px] rounded-md border border-border-strong px-3 font-mono"
            />
          </label>
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Mệnh giá nạp hộ</span>
            <select
              value={amount}
              onChange={(e) => setAmount(Number(e.target.value))}
              className="min-h-[44px] rounded-md border border-border-strong bg-surface px-3 font-mono"
            >
              <option value={50000}>50.000 ₫</option>
              <option value={100000}>100.000 ₫</option>
              <option value={200000}>200.000 ₫</option>
              <option value={500000}>500.000 ₫</option>
            </select>
          </label>
          <button
            type="submit"
            className="min-h-[48px] rounded-md bg-action-blue px-4 font-label text-label-md text-on-action-blue hover:bg-action-blue-hover"
          >
            Xác nhận Đã thu tiền &amp; Cộng ví
          </button>
        </form>
      </section>
    </PartnerShell>
  );
}
