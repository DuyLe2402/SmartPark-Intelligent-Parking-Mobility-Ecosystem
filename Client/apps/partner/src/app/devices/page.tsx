"use client";

// SRS Traceability: A36-A40 (Devices & Security), G01/G02 Links
import Link from "next/link";
import { StatusBadge } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

export default function PartnerDevicesPage() {
  return (
    <PartnerShell
      title="Thiết bị cổng & Bảo mật"
      actions={
        <>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center rounded-md border border-border-strong bg-surface px-4 text-label-sm font-semibold text-text-main"
          >
            Trình giả lập cổng
          </Link>
          <Link
            href="/gate/display"
            className="inline-flex min-h-[44px] items-center rounded-md bg-primary-navy px-4 text-label-sm font-semibold text-white"
          >
            Màn hình hiển thị tại cổng
          </Link>
        </>
      }
    >
      <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
        <div className="flex items-center justify-between rounded-xl border border-border-default bg-surface p-5">
          <div>
            <div className="font-semibold">Camera ALPR Làn vào 01</div>
            <div className="font-mono text-xs text-text-secondary">CAM-CG-IN01 • Độ trễ 1,1s</div>
          </div>
          <StatusBadge tone="success">Trực tuyến</StatusBadge>
        </div>
        <div className="flex items-center justify-between rounded-xl border border-border-default bg-surface p-5">
          <div>
            <div className="font-semibold">Barrier Làn ra 01</div>
            <div className="font-mono text-xs text-text-secondary">BAR-CG-OUT01 • Chế độ tùy chọn</div>
          </div>
          <StatusBadge tone="success">Trực tuyến</StatusBadge>
        </div>
      </section>
    </PartnerShell>
  );
}
