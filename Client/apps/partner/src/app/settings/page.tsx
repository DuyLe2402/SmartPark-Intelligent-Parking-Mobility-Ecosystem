"use client";

// SRS Traceability: A02 (Facility Info & Gate Config), A36-A42 (Settings)
import { AlertBanner, CapacityBar } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerSettingsPage() {
  const { currentLot, role } = usePartner();

  return (
    <PartnerShell title="Thiết lập bãi xe & Sức chứa">
      {role === "GUARD" ? (
        <AlertBanner tone="warning">
          Vai trò Bảo vệ trực cổng chỉ được xem cấu hình bãi xe; chỉ Chủ bãi hoặc Quản lý được thay
          đổi thông số sức chứa.
        </AlertBanner>
      ) : null}

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-6">
        <h2 className="font-title text-section-title text-text-main">{currentLot.name}</h2>
        <div className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-3">
          <div>
            <div className="text-text-secondary">Loại hình bãi</div>
            <div className="font-semibold">{currentLot.lotType}</div>
          </div>
          <div>
            <div className="text-text-secondary">Chế độ vận hành</div>
            <div className="font-semibold">{currentLot.mode}</div>
          </div>
          <div>
            <div className="text-text-secondary">Cơ chế quản lý</div>
            <div className="font-semibold">Theo sức chứa tổng (không chia ô đỗ)</div>
          </div>
        </div>
        <CapacityBar snapshot={currentLot} />
      </section>
    </PartnerShell>
  );
}
