"use client";

// SRS Traceability: S39-S41 (Marketing & Loyalty Campaigns)
import { KpiCard, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";

export default function ControlMarketingPage() {
  return (
    <ControlShell
      title="Marketing, Khuyến mãi & Loyalty"
      subtitle="Quản lý hạng thành viên, tích điểm và chiến dịch ưu đãi toàn nền tảng"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Chiến dịch đang chạy" value="3" tone="blue" />
        <KpiCard label="Thành viên Hạng Vàng+" value="1.284" tone="success" />
        <KpiCard label="Voucher đã đổi (T12)" value="412" tone="default" />
      </section>
      <section className="rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Ưu đãi nạp ví lần đầu (+15.000 ₫ thưởng khuyến mãi)
            </h2>
            <p className="text-xs text-text-secondary">Áp dụng cho gói nạp từ 500.000 ₫</p>
          </div>
          <StatusBadge tone="success">Đang kích hoạt</StatusBadge>
        </div>
      </section>
    </ControlShell>
  );
}
