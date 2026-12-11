"use client";

import { useState } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSupportPage() {
  const { appendAuditLog } = useControlRole();
  const [resolved, setResolved] = useState(false);

  function resolveDispute() {
    setResolved(true);
    appendAuditLog("S11", "Đóng khiếu nại #DISP-408", "SP-849201 • #SES-889");
  }

  return (
    <ControlShell
      title="Chăm sóc khách hàng & Xử lý Tranh chấp"
      subtitle="Hàng đợi khiếu nại cấp cao (S11) và hỗ trợ phiên gửi xe (S38)"
      srsTag="CONTROL / S11 · S38"
    >
      {resolved ? (
        <AlertBanner tone="success">
          Đã đánh dấu hoàn tất khiếu nại #DISP-408 và lưu nhật ký kiểm toán S14.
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
              Khách hàng: Nguyễn Minh An (SP-849201) • Phiên #SES-889 • Ảnh bằng chứng cổng đã đính kèm.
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
