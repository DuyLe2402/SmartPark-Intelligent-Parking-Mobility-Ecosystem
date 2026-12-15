"use client";

// SRS Traceability: S11 (High-level Disputes), S38 (Customer Support Queue)
import { useState } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSupportPage() {
  const { appendAuditLog } = useControlRole();
  const [resolved, setResolved] = useState(false);

  function resolveDispute() {
    setResolved(true);
    appendAuditLog("CSKH", "Đóng khiếu nại #DISP-408", "SP-DRV-0001 • SmartPark Cầu Giấy");
  }

  return (
    <ControlShell
      title="Chăm sóc khách hàng & Xử lý Tranh chấp"
      subtitle="Tiếp nhận khiếu nại phiên gửi xe và phối hợp đối soát với bãi xe"
    >
      {resolved ? (
        <AlertBanner tone="success">
          Đã hoàn tất xử lý khiếu nại #DISP-408 và ghi nhận vào nhật ký hệ thống.
        </AlertBanner>
      ) : null}

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="font-title text-base font-semibold text-primary-navy">
                #DISP-408 — Khiếu nại tính phí sai giờ ra tại SmartPark Cầu Giấy
              </h2>
              <StatusBadge tone={resolved ? "success" : "warning"}>
                {resolved ? "Đã xử lý" : "Đang mở"}
              </StatusBadge>
            </div>
            <p className="mt-1 text-sm text-text-secondary">
              Khách hàng: Nguyễn Minh An (SP-DRV-0001) • Bãi SmartPark Cầu Giấy • Ảnh bằng chứng cổng đã đính kèm.
            </p>
          </div>
          {!resolved ? (
            <button
              type="button"
              onClick={resolveDispute}
              className="min-h-[44px] rounded-md bg-action-blue px-4 py-2 text-sm font-semibold text-white hover:bg-action-blue-hover"
            >
              Xác nhận giải quyết tranh chấp
            </button>
          ) : null}
        </div>
      </section>
    </ControlShell>
  );
}
