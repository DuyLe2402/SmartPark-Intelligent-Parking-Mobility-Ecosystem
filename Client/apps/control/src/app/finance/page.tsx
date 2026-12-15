"use client";

// SRS Traceability: S30-S37 (Finance & Reconciliation), S09 (Platform Packages & Commission)
import { useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlFinancePage() {
  const { role, liveFinance, settlePartnerLotLive } = useControlRole();
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);
  const [settlingLotId, setSettlingLotId] = useState<string | null>(null);
  const [transferRefs, setTransferRefs] = useState<Record<string, string>>({});

  const canFinance = role === "SYS_ADMIN" || role === "SYS_ACCOUNTANT";
  const settlements = liveFinance?.settlements ?? [];
  const ledger = liveFinance?.recentLedger ?? [];

  async function handleSettle(lotId: string, settlementId: string | null) {
    if (!canFinance) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống hoặc Kế toán nền tảng mới được chốt chi trả đối soát." });
      return;
    }
    const ref = (transferRefs[lotId] ?? "").trim();
    if (ref.length < 6) {
      setNotice({
        tone: "error",
        text: "Vui lòng nhập mã chứng từ chuyển khoản thật (tối thiểu 6 ký tự) trước khi xác nhận chi trả.",
      });
      return;
    }
    setSettlingLotId(lotId);
    const res = await settlePartnerLotLive(lotId, ref, undefined, settlementId);
    setSettlingLotId(null);
    if (res.ok) setTransferRefs((prev) => ({ ...prev, [lotId]: "" }));
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  function handleExportCsv() {
    if (settlements.length === 0) return;
    const header = "Bãi xe,Chủ bãi,Doanh thu gộp (VND),Hoa hồng (VND),Thực nhận (VND),Trạng thái,Mã chuyển khoản\n";
    const body = settlements
      .map(
        (s) =>
          `"${s.lotName}","${s.ownerName}",${s.grossAmount},${s.commissionAmount},${s.netPayoutAmount},"${s.status}","${s.transferRef ?? ""}"`
      )
      .join("\n");
    const blob = new Blob(["\uFEFF" + header + body], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "smartpark-doi-soat-tai-chinh.csv";
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <ControlShell
      title="Tài chính, Đối soát & Hoa hồng Nền tảng"
      subtitle="Quản lý sổ cái bất biến, chốt kỳ đối soát đối tác và theo dõi chiết khấu nền tảng"
      actions={
        <button
          type="button"
          onClick={handleExportCsv}
          disabled={!canFinance || settlements.length === 0}
          className="min-h-[40px] rounded-md border border-border-strong bg-surface px-4 text-xs font-semibold text-primary-navy hover:bg-surface-subtle disabled:opacity-50"
        >
          Xuất bảng đối soát CSV
        </button>
      }
    >
      {!canFinance ? (
        <AlertBanner tone="warning">
          Vai trò CSKH nền tảng không có quyền truy cập sổ cái tài chính &amp; đối soát chi trả đối tác.
        </AlertBanner>
      ) : null}

      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="grid grid-cols-1 gap-4 sm:grid-cols-4">
        <KpiCard label="Tổng dòng tiền qua nền tảng" value={formatVnd(liveFinance?.totalGrossVnd ?? 0)} tone="blue" />
        <KpiCard
          label={`Hoa hồng nền tảng (${liveFinance?.commissionRatePercent ?? 5}%)`}
          value={formatVnd(liveFinance?.totalCommissionVnd ?? 0)}
          tone="success"
        />
        <KpiCard label="Đã chi trả đối tác" value={formatVnd(liveFinance?.totalPaidOutVnd ?? 0)} tone="success" />
        <KpiCard
          label="Còn chờ chi trả"
          value={formatVnd(Math.max(0, (liveFinance?.totalNetPayoutVnd ?? 0) - (liveFinance?.totalPaidOutVnd ?? 0)))}
          tone="warning"
        />
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Bảng đối soát &amp; Chi trả đối tác
          </h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Bãi xe / Chủ bãi</th>
              <th scope="col" className="px-4 py-3 text-right">Doanh thu gộp</th>
              <th scope="col" className="px-4 py-3 text-right">Hoa hồng</th>
              <th scope="col" className="px-4 py-3 text-right">Thực nhận đối tác</th>
              <th scope="col" className="px-4 py-3">Trạng thái &amp; Mã CK</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {settlements.map((s) => (
              <tr key={s.lotId} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold text-text-main">{s.lotName}</div>
                  <div className="text-xs text-text-secondary">{s.ownerName}</div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.grossAmount)}</td>
                <td className="px-4 py-3 text-right font-mono text-text-secondary tabular-nums">
                  {formatVnd(s.commissionAmount)}
                </td>
                <td className="px-4 py-3 text-right font-mono font-semibold text-success tabular-nums">
                  {formatVnd(s.netPayoutAmount)}
                </td>
                <td className="px-4 py-3">
                  <div className="flex flex-col gap-1">
                    <StatusBadge tone={s.status === "PAID" ? "success" : "warning"}>
                      {s.status === "PAID" ? "Đã chi trả" : s.status === "APPROVED" ? "Đã duyệt chờ CK" : "Chờ chốt đối soát"}
                    </StatusBadge>
                    {s.transferRef ? (
                      <span className="font-mono text-[11px] text-text-secondary">{s.transferRef}</span>
                    ) : null}
                  </div>
                </td>
                <td className="px-4 py-3 text-right">
                  {s.status === "PAID" && (s.unsettledNetAmount ?? 0) <= 0 ? (
                    <span className="text-xs text-text-secondary">
                      {s.paidAt ? `Chi lúc ${formatShortVnTime(s.paidAt)}` : "Đã hoàn tất"}
                    </span>
                  ) : s.status === "NO_UNSETTLED_BALANCE" ? (
                    <span className="text-xs text-text-secondary">Chưa phát sinh online</span>
                  ) : (
                    <div className="inline-flex flex-wrap items-center justify-end gap-1.5">
                      <input
                        type="text"
                        disabled={!canFinance}
                        value={transferRefs[s.lotId] ?? ""}
                        onChange={(e) => setTransferRefs((prev) => ({ ...prev, [s.lotId]: e.target.value }))}
                        placeholder="Mã chứng từ CK..."
                        className="min-h-[34px] w-36 rounded-md border border-border-strong px-2 font-mono text-xs"
                      />
                      <button
                        type="button"
                        disabled={!canFinance || settlingLotId === s.lotId}
                        onClick={() => handleSettle(s.lotId, s.status === "PAID" ? null : s.settlementId)}
                        className="min-h-[34px] rounded-md bg-action-blue px-3 text-xs font-semibold text-white hover:bg-action-blue-hover disabled:opacity-50"
                      >
                        {settlingLotId === s.lotId ? "Đang chốt..." : "Xác nhận chi trả"}
                      </button>
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Sổ cái giao dịch ví gần nhất (Append-Only Ledger — {ledger.length} bút toán)
          </h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Thời gian</th>
              <th scope="col" className="px-4 py-3">Khách hàng</th>
              <th scope="col" className="px-4 py-3">Loại ví / Nghiệp vụ</th>
              <th scope="col" className="px-4 py-3 text-right">Biến động</th>
              <th scope="col" className="px-4 py-3 text-right">Số dư sau GD</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {ledger.map((tx) => (
              <tr key={tx.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-mono text-xs">{formatShortVnTime(tx.createdAt)}</td>
                <td className="px-4 py-3">
                  <div className="font-medium">{tx.customerName}</div>
                  <div className="font-mono text-xs text-text-secondary">{tx.smartId}</div>
                </td>
                <td className="px-4 py-3 text-xs">
                  <StatusBadge tone="info">{tx.balanceType}</StatusBadge>{" "}
                  <span className="ml-1 font-mono text-text-secondary">{tx.type}</span>
                </td>
                <td
                  className={`px-4 py-3 text-right font-mono font-semibold tabular-nums ${
                    tx.delta >= 0 ? "text-success" : "text-error"
                  }`}
                >
                  {tx.delta >= 0 ? `+${formatVnd(tx.delta)}` : formatVnd(tx.delta)}
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(tx.balanceAfter)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
