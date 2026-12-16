"use client";

// SRS Traceability: A20-A27 (Partner Finance, Settlements, Assisted Top-Up A26)
import { useState, type FormEvent } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerFinancePage() {
  const { currentLot, liveFinance, assistedTopupLive } = usePartner();
  const [recipientId, setRecipientId] = useState("SP-DRV-0001");
  const [amount, setAmount] = useState(200000);
  const [note, setNote] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  async function handleAssistedTopup(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    const res = await assistedTopupLive({ recipientSmartId: recipientId, amount, note });
    setSubmitting(false);
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
    if (res.ok) {
      setNote("");
    }
  }

  const totalRevenue = (liveFinance?.parkingRevenueVnd ?? 0) + (liveFinance?.residentRevenueVnd ?? 0);

  return (
    <PartnerShell title={`Tài chính, Đối soát & Nạp hộ Ví — ${currentLot.name}`}>
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard
          label="Tổng doanh thu ghi nhận"
          value={formatVnd(totalRevenue)}
          hint={`Lượt: ${formatVnd(liveFinance?.parkingRevenueVnd ?? 0)} • Cư dân: ${formatVnd(liveFinance?.residentRevenueVnd ?? 0)}`}
          tone="success"
        />
        <KpiCard
          label="Tiền mặt nạp hộ tại quầy"
          value={formatVnd(liveFinance?.assistedTopupCashVnd ?? 0)}
          hint="Ghi sổ cái & gắn ca trực"
          tone="blue"
        />
        <KpiCard
          label="Ước tính chờ đối soát"
          value={formatVnd(liveFinance?.pendingSettlementVnd ?? 0)}
          hint="Sau phí nền tảng 2% (Sandbox)"
          tone="default"
        />
        <KpiCard
          label="Đã nhận chi trả đối soát"
          value={formatVnd(liveFinance?.paidSettlementVnd ?? 0)}
          hint="Đã có chứng từ ngân hàng"
          tone="success"
        />
      </section>

      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="rounded-xl border border-border-default bg-surface p-6 lg:col-span-5">
          <h2 className="font-title text-section-title text-text-main">Nạp hộ Ví Khách hàng tại quầy</h2>
          <p className="mt-1 text-body-sm text-text-secondary">
            Thu tiền mặt từ tài xế, cộng trực tiếp vào Ví chính SmartPark và ghi nhận sổ cái chống trùng lặp.
          </p>
          <form onSubmit={handleAssistedTopup} className="mt-4 flex flex-col gap-4">
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold">SmartID người nhận</span>
              <input
                type="text"
                required
                value={recipientId}
                onChange={(e) => setRecipientId(e.target.value)}
                placeholder="SP-DRV-0001"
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
                <option value={1000000}>1.000.000 ₫</option>
              </select>
            </label>
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold">Ghi chú ca trực (tùy chọn)</span>
              <input
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Ví dụ: Thu tiền mặt ca sáng tại cổng 1"
                className="min-h-[44px] rounded-md border border-border-strong px-3"
              />
            </label>
            <button
              type="submit"
              disabled={submitting}
              className="min-h-[48px] rounded-md bg-action-blue px-4 font-label text-label-md text-on-action-blue hover:bg-action-blue-hover disabled:opacity-60"
            >
              {submitting ? "Đang xử lý giao dịch..." : "Xác nhận Đã thu tiền & Cộng ví"}
            </button>
          </form>
        </section>

        <section className="rounded-xl border border-border-default bg-surface p-6 lg:col-span-7">
          <h2 className="font-title text-section-title text-text-main">Lịch sử nạp hộ tại bãi</h2>
          {!liveFinance || liveFinance.recentAssistedTopups.length === 0 ? (
            <p className="mt-3 text-sm text-text-secondary">
              Chưa có giao dịch nạp hộ tiền mặt nào được ghi nhận tại bãi này.
            </p>
          ) : (
            <div className="mt-4 overflow-x-auto">
              <table className="w-full border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-border-default text-xs font-semibold text-text-secondary">
                    <th className="py-2 pr-3">Mã đơn</th>
                    <th className="py-2 pr-3">Khách hàng</th>
                    <th className="py-2 pr-3 text-right">Số tiền</th>
                    <th className="py-2 pr-3">Thu ngân</th>
                    <th className="py-2 text-right">Thời gian</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border-default">
                  {liveFinance.recentAssistedTopups.map((item) => (
                    <tr key={item.paymentId}>
                      <td className="py-2.5 pr-3 font-mono text-xs font-semibold">{item.code}</td>
                      <td className="py-2.5 pr-3">
                        <div className="font-medium text-text-main">{item.recipientName}</div>
                        <div className="font-mono text-xs text-text-secondary">{item.recipientSmartId}</div>
                      </td>
                      <td className="py-2.5 pr-3 text-right font-mono font-semibold text-success">
                        +{formatVnd(item.amount)}
                      </td>
                      <td className="py-2.5 pr-3 text-xs text-text-secondary">{item.operatorName}</td>
                      <td className="py-2.5 text-right font-mono text-xs text-text-secondary">
                        {formatShortVnTime(item.createdAt)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>

      <section className="rounded-xl border border-border-default bg-surface p-6">
        <h2 className="font-title text-section-title text-text-main">Lịch sử kỳ đối soát với SmartPark</h2>
        {!liveFinance || liveFinance.settlements.length === 0 ? (
          <p className="mt-3 text-sm text-text-secondary">
            Chưa có kỳ đối soát nào được chốt cho bãi xe này. Doanh thu mới đang tích lũy vào kỳ chờ đối soát.
          </p>
        ) : (
          <div className="mt-4 overflow-x-auto">
            <table className="w-full border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-border-default text-xs font-semibold text-text-secondary">
                  <th className="py-2 pr-3">Kỳ đối soát</th>
                  <th className="py-2 pr-3 text-right">Doanh thu gộp</th>
                  <th className="py-2 pr-3 text-right">Phí nền tảng</th>
                  <th className="py-2 pr-3 text-right">Thực nhận</th>
                  <th className="py-2 pr-3">Chứng từ</th>
                  <th className="py-2 text-right">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-default">
                {liveFinance.settlements.map((s) => (
                  <tr key={s.settlementId}>
                    <td className="py-2.5 pr-3 font-mono text-xs">
                      {formatShortVnTime(s.periodStart)} → {formatShortVnTime(s.periodEnd)}
                    </td>
                    <td className="py-2.5 pr-3 text-right font-mono">{formatVnd(s.grossAmount)}</td>
                    <td className="py-2.5 pr-3 text-right font-mono text-text-secondary">
                      -{formatVnd(s.commissionAmount)}
                    </td>
                    <td className="py-2.5 pr-3 text-right font-mono font-semibold text-primary-navy">
                      {formatVnd(s.netPayoutAmount)}
                    </td>
                    <td className="py-2.5 pr-3 font-mono text-xs text-text-secondary">
                      {s.transferRef ?? "Chờ chi trả"}
                    </td>
                    <td className="py-2.5 text-right">
                      <StatusBadge tone={s.status === "PAID" ? "success" : "warning"}>
                        {s.status === "PAID" ? "Đã chi trả" : s.status}
                      </StatusBadge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </PartnerShell>
  );
}
