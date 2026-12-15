"use client";

// SRS Traceability: S39-S41 (Marketing & Loyalty Campaigns)
import { useState, type FormEvent } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlMarketingPage() {
  const { role, liveMarketing, createCampaignLive, updateCampaignLive } = useControlRole();
  const [code, setCode] = useState("");
  const [title, setTitle] = useState("");
  const [discountType, setDiscountType] = useState<"FIXED_VND" | "PERCENT">("FIXED_VND");
  const [discountValue, setDiscountValue] = useState("20000");
  const [usageLimit, setUsageLimit] = useState("500");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const isAdmin = role === "SYS_ADMIN";
  const campaigns = liveMarketing?.campaigns ?? [];
  const members = liveMarketing?.loyaltyMembers ?? [];

  async function handleCreateCampaign(e: FormEvent) {
    e.preventDefault();
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được tạo chiến dịch khuyến mãi." });
      return;
    }
    const res = await createCampaignLive({
      code: code.trim(),
      title: title.trim(),
      discountType,
      discountValue: Number(discountValue) || 10000,
      usageLimit: Number(usageLimit) || 500,
      validDays: 30,
    });
    if (res.ok) {
      setCode("");
      setTitle("");
    }
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleToggleCampaign(id: string, currentActive: boolean) {
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được bật/tắt chiến dịch." });
      return;
    }
    const res = await updateCampaignLive(id, { active: !currentActive });
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <ControlShell
      title="Marketing, Khuyến mãi & Loyalty"
      subtitle="Quản lý chiến dịch mã ưu đãi toàn nền tảng và danh sách hạng thành viên tích điểm từ PostgreSQL"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-4">
        <KpiCard label="Chiến dịch đang chạy" value={String(liveMarketing?.activeCampaigns ?? 0)} tone="blue" />
        <KpiCard label="Thành viên Hạng Vàng+" value={String(liveMarketing?.goldPlusMembers ?? 0)} tone="success" />
        <KpiCard
          label="Tổng điểm Loyalty lưu hành"
          value={(liveMarketing?.totalLoyaltyPoints ?? 0).toLocaleString("vi-VN")}
          tone="default"
        />
        <KpiCard label="Voucher đã cấp phát" value={String(liveMarketing?.vouchersIssued ?? 0)} tone="default" />
      </section>

      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Tạo chiến dịch khuyến mãi / Mã ưu đãi mới
        </h2>
        <form onSubmit={handleCreateCampaign} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Mã ưu đãi *</span>
            <input
              type="text"
              required
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="TET2027"
              className="min-h-[40px] rounded-md border border-border-strong px-3 font-mono text-sm uppercase"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs lg:col-span-2">
            <span className="font-semibold">Tên chương trình</span>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Ưu đãi gửi xe đầu năm mới"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Hình thức giảm</span>
            <select
              value={discountType}
              onChange={(e) => setDiscountType(e.target.value as "FIXED_VND" | "PERCENT")}
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="FIXED_VND">Số tiền cố định (₫)</option>
              <option value="PERCENT">Phần trăm (%)</option>
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Giá trị ({discountType === "PERCENT" ? "%" : "₫"})</span>
            <input
              type="number"
              required
              min={1}
              value={discountValue}
              onChange={(e) => setDiscountValue(e.target.value)}
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!isAdmin}
              className="min-h-[40px] w-full rounded-md bg-action-blue px-3 text-xs font-semibold text-white disabled:opacity-50"
            >
              Phát hành mã
            </button>
          </div>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Giới hạn lượt dùng</span>
            <input
              type="number"
              min={1}
              value={usageLimit}
              onChange={(e) => setUsageLimit(e.target.value)}
              className="min-h-[38px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
        </form>
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Danh sách chiến dịch khuyến mãi ({campaigns.length})
          </h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Mã / Chương trình</th>
              <th scope="col" className="px-4 py-3 text-right">Mức ưu đãi</th>
              <th scope="col" className="px-4 py-3">Hạn dùng</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {campaigns.map((c) => (
              <tr key={c.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-mono font-bold text-primary-navy">{c.code}</div>
                  <div className="text-xs text-text-secondary">{c.partnerName}</div>
                </td>
                <td className="px-4 py-3 text-right font-mono font-semibold text-success tabular-nums">
                  {c.discountType === "PERCENT" ? `Giảm ${c.discountValue}%` : `Giảm ${formatVnd(c.discountValue)}`}
                </td>
                <td className="px-4 py-3 font-mono text-xs text-text-secondary">
                  Đến {formatShortVnTime(c.validUntil)}
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone={c.active ? "success" : "neutral"}>
                    {c.active ? "Đang kích hoạt" : "Tạm dừng"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  <button
                    type="button"
                    disabled={!isAdmin}
                    onClick={() => handleToggleCampaign(c.id, c.active)}
                    className="min-h-[34px] rounded-md border border-border-strong px-3 text-xs font-semibold hover:bg-surface-subtle disabled:opacity-50"
                  >
                    {c.active ? "Tạm dừng" : "Kích hoạt"}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Bảng xếp hạng thành viên Loyalty ({members.length})
          </h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Khách hàng</th>
              <th scope="col" className="px-4 py-3">Hạng thành viên</th>
              <th scope="col" className="px-4 py-3 text-right">Điểm khả dụng</th>
              <th scope="col" className="px-4 py-3 text-right">Điểm tích lũy trọn đời</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {members.map((m) => (
              <tr key={m.accountId} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold">{m.fullName}</div>
                  <div className="font-mono text-xs text-text-secondary">{m.smartId}</div>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone={m.tier === "PLATINUM" || m.tier === "GOLD" ? "yellow" : "info"}>
                    {m.tier}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right font-mono font-semibold tabular-nums">
                  {m.pointsBalance.toLocaleString("vi-VN")} điểm
                </td>
                <td className="px-4 py-3 text-right font-mono text-text-secondary tabular-nums">
                  {m.lifetimePoints.toLocaleString("vi-VN")} điểm
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
