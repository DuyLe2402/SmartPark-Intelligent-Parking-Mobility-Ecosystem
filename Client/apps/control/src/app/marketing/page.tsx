"use client";

import { AlertBanner, KpiCard, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";

export default function ControlMarketingPage() {
  return (
    <ControlShell
      title="Marketing, Khuyến mãi & Loyalty"
      subtitle="Quản lý hạng thành viên, tích điểm và chiến dịch ưu đãi toàn nền tảng (S39–S41)"
      srsTag="CONTROL / S39–S41"
    >
      <AlertBanner tone="info">
        Quy tắc quy đổi điểm thưởng chính thức phụ thuộc cấu hình chủ dự án; số liệu dưới đây là dữ
        liệu mẫu sandbox.
      </AlertBanner>
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Chiến dịch đang chạy" value="3" tone="blue" />
        <KpiCard label="Thành viên Hạng Vàng+" value="1.284" tone="success" />
        <KpiCard label="Voucher đã đổi (T12)" value="412" tone="default" />
      </section>
      <section className="rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Ưu đãi nạp ví lần đầu (+15.000 ₫ bonus_balance)
            </h2>
            <p className="text-xs text-text-secondary">Áp dụng cho gói nạp từ 500.000 ₫ • Trạng thái Sandbox</p>
          </div>
          <StatusBadge tone="success">Đang kích hoạt</StatusBadge>
        </div>
      </section>
    </ControlShell>
  );
}
