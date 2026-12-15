"use client";

// SRS Traceability: S05 (Payment Gateways & Napthe.vn-style Top-up Denominations)
import { useEffect, useState, type FormEvent } from "react";
import {
  AlertBanner,
  StatusBadge,
  formatVnd,
  type LivePaymentGatewayConfig,
  type LiveTopupDenominationConfig,
} from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlPaymentsPage() {
  const { role, livePaymentConfig, updatePaymentConfigLive } = useControlRole();
  const [gateways, setGateways] = useState<LivePaymentGatewayConfig[]>([]);
  const [denominations, setDenominations] = useState<LiveTopupDenominationConfig[]>([]);
  const [reason, setReason] = useState("");
  const [newPay, setNewPay] = useState("1000000");
  const [newBonus, setNewBonus] = useState("150000");
  const [newPoints, setNewPoints] = useState("1500");
  const [newLabel, setNewLabel] = useState("Siêu VIP");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!livePaymentConfig) return;
    setGateways(livePaymentConfig.gateways);
    setDenominations(livePaymentConfig.denominations);
  }, [livePaymentConfig]);

  const isAdmin = role === "SYS_ADMIN";

  function toggleGateway(code: string) {
    if (!isAdmin) return;
    setGateways((prev) => prev.map((g) => (g.code === code ? { ...g, enabled: !g.enabled } : g)));
  }

  function toggleDenom(pay: number) {
    if (!isAdmin) return;
    setDenominations((prev) => prev.map((d) => (d.pay === pay ? { ...d, active: !d.active } : d)));
  }

  function removeDenom(pay: number) {
    if (!isAdmin) return;
    setDenominations((prev) => prev.filter((d) => d.pay !== pay));
  }

  function addDenomination(e: FormEvent) {
    e.preventDefault();
    if (!isAdmin) return;
    const payVal = Number(newPay);
    const bonusVal = Math.max(0, Number(newBonus) || 0);
    const ptsVal = Math.max(0, Number(newPoints) || 0);
    if (!Number.isFinite(payVal) || payVal < 10000) {
      setNotice({ tone: "error", text: "Mệnh giá nạp tối thiểu 10.000 ₫." });
      return;
    }
    if (denominations.some((d) => d.pay === payVal)) {
      setNotice({ tone: "error", text: `Mệnh giá ${formatVnd(payVal)} đã tồn tại.` });
      return;
    }
    setDenominations((prev) =>
      [...prev, { pay: payVal, main: payVal, bonus: bonusVal, points: ptsVal, label: newLabel.trim() || "—", active: true }].sort(
        (a, b) => a.pay - b.pay
      )
    );
    setNotice({ tone: "success", text: `Đã thêm mệnh giá ${formatVnd(payVal)} vào bản nháp. Bấm "Lưu cấu hình" để ghi PostgreSQL.` });
  }

  async function handleSaveAll() {
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được lưu cấu hình cổng thanh toán & mệnh giá." });
      return;
    }
    const res = await updatePaymentConfigLive({
      gateways,
      denominations,
      expectedVersion: livePaymentConfig?.version,
      reason: reason.trim() || "Cập nhật cấu hình cổng thanh toán & bảng mệnh giá nạp nhanh",
    });
    if (res.ok) setReason("");
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <ControlShell
      title="Cấu hình Cổng thanh toán & Bảng Mệnh giá Nạp"
      subtitle="Quản lý trạng thái kênh VietQR, ví điện tử và các gói mệnh giá nạp nhanh lưu theo phiên bản trên PostgreSQL"
      actions={
        <div className="flex items-center gap-2">
          <StatusBadge tone="info">Phiên bản v{livePaymentConfig?.version ?? 1}</StatusBadge>
          <button
            type="button"
            disabled={!isAdmin}
            onClick={handleSaveAll}
            className="min-h-[40px] rounded-md bg-action-blue px-4 text-xs font-semibold text-white hover:bg-action-blue-hover disabled:opacity-50"
          >
            Lưu toàn bộ cấu hình
          </button>
        </div>
      }
    >
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            1. Kênh thanh toán &amp; Đối tác thu hộ ({gateways.length})
          </h2>
          <input
            type="text"
            disabled={!isAdmin}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Lý do điều chỉnh cấu hình (ghi audit log)..."
            className="min-h-[36px] w-80 rounded-md border border-border-strong px-3 text-xs disabled:opacity-60"
          />
        </div>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          {gateways.map((g) => (
            <div
              key={g.code}
              className="flex items-center justify-between gap-3 rounded-lg border border-border-default bg-surface-bg p-4"
            >
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs font-bold text-primary-navy">{g.code}</span>
                  <span className="font-semibold text-text-main">{g.name}</span>
                </div>
                <p className="mt-1 text-xs text-text-secondary">
                  Phí cổng: <strong>{g.feePercent}%</strong> • {g.note}
                </p>
              </div>
              <button
                type="button"
                disabled={!isAdmin}
                onClick={() => toggleGateway(g.code)}
                className={`min-h-[36px] shrink-0 rounded-full px-3.5 text-xs font-semibold disabled:opacity-50 ${
                  g.enabled ? "bg-success-bg text-on-success-bg" : "bg-surface-subtle text-on-surface-subtle"
                }`}
              >
                {g.enabled ? "Đang bật" : "Đang tắt"}
              </button>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          2. Bảng mệnh giá nạp nhanh (Napthe.vn style)
        </h2>
        <form onSubmit={addDenomination} className="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Mệnh giá (₫)</span>
            <input
              type="number"
              disabled={!isAdmin}
              value={newPay}
              onChange={(e) => setNewPay(e.target.value)}
              className="min-h-[38px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Thưởng ví KM (₫)</span>
            <input
              type="number"
              disabled={!isAdmin}
              value={newBonus}
              onChange={(e) => setNewBonus(e.target.value)}
              className="min-h-[38px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Điểm Loyalty</span>
            <input
              type="number"
              disabled={!isAdmin}
              value={newPoints}
              onChange={(e) => setNewPoints(e.target.value)}
              className="min-h-[38px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Nhãn hiển thị</span>
            <input
              type="text"
              disabled={!isAdmin}
              value={newLabel}
              onChange={(e) => setNewLabel(e.target.value)}
              className="min-h-[38px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!isAdmin}
              className="min-h-[38px] w-full rounded-md bg-primary-navy px-3 text-xs font-semibold text-white disabled:opacity-50"
            >
              + Thêm mệnh giá
            </button>
          </div>
        </form>

        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                <th scope="col" className="px-4 py-3 text-right">Mệnh giá thanh toán</th>
                <th scope="col" className="px-4 py-3 text-right">Số dư chính</th>
                <th scope="col" className="px-4 py-3 text-right">Thưởng khuyến mãi</th>
                <th scope="col" className="px-4 py-3 text-right">Điểm thành viên</th>
                <th scope="col" className="px-4 py-3">Nhãn &amp; Trạng thái</th>
                <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {denominations.map((row) => (
                <tr key={row.pay} className="hover:bg-surface-bg">
                  <td className="px-4 py-3 text-right font-mono font-semibold tabular-nums">{formatVnd(row.pay)}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(row.main)}</td>
                  <td className="px-4 py-3 text-right font-mono text-success tabular-nums">{formatVnd(row.bonus)}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">+{row.points} điểm</td>
                  <td className="px-4 py-3">
                    <div className="flex flex-wrap items-center gap-1.5">
                      {row.label !== "—" ? <StatusBadge tone="yellow">{row.label}</StatusBadge> : null}
                      <StatusBadge tone={row.active ? "success" : "neutral"}>
                        {row.active ? "Đang mở" : "Ẩn"}
                      </StatusBadge>
                    </div>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <div className="inline-flex gap-2">
                      <button
                        type="button"
                        disabled={!isAdmin}
                        onClick={() => toggleDenom(row.pay)}
                        className="min-h-[32px] rounded-md border border-border-strong px-2.5 text-xs font-semibold disabled:opacity-50"
                      >
                        {row.active ? "Ẩn" : "Mở"}
                      </button>
                      <button
                        type="button"
                        disabled={!isAdmin || denominations.length <= 1}
                        onClick={() => removeDenom(row.pay)}
                        className="min-h-[32px] rounded-md border border-error px-2.5 text-xs font-semibold text-error disabled:opacity-50"
                      >
                        Xóa
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </ControlShell>
  );
}
