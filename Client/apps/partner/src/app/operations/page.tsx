"use client";

// SRS Traceability: A05-A06 (Vehicle Entry/Exit, PAID !== EXITED), A16 (Camera Evidence), Offline Mode
import Link from "next/link";
import { useState } from "react";
import { Camera, Monitor, WifiOff } from "lucide-react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerOperationsPage() {
  const {
    sessions,
    offlineMode,
    setOfflineMode,
    markSessionPaid,
    confirmVehicleExited,
    saveEvidence,
  } = usePartner();

  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  return (
    <PartnerShell
      title="Vận hành bãi xe & Cổng vào/ra"
      actions={
        <>
          <button
            type="button"
            onClick={() => setOfflineMode(!offlineMode)}
            className={`inline-flex min-h-[44px] items-center gap-2 rounded-md border px-3.5 text-label-sm ${
              offlineMode
                ? "border-warning bg-warning-bg text-on-warning-bg"
                : "border-border-strong bg-surface text-text-main"
            }`}
          >
            <WifiOff className="h-4 w-4" aria-hidden="true" />
            <span>{offlineMode ? "Tắt chế độ Ngoại tuyến" : "Giả lập mất mạng"}</span>
          </button>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center gap-2 rounded-md bg-primary-navy px-4 text-label-sm text-white"
          >
            <Monitor className="h-4 w-4" aria-hidden="true" />
            <span>Mở giả lập cổng</span>
          </Link>
        </>
      }
    >
      <AlertBanner tone="info" title="Quy trình 2 bước an toàn tại cổng ra">
        Thanh toán thành công luôn tách biệt với xác nhận xe đã qua cổng. Chỉ trừ sức chứa khi bảo vệ
        hoặc cảm biến xác nhận xe đã ra khỏi bãi.
      </AlertBanner>

      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Biển số / Phiên</th>
              <th scope="col" className="px-4 py-3">Khách hàng</th>
              <th scope="col" className="px-4 py-3 text-right">Phí gửi xe</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác cổng</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {sessions.map((s) => (
              <tr key={s.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-mono font-semibold text-primary-navy">{s.plate}</div>
                  <div className="font-mono text-xs text-text-secondary">
                    #{s.id} • {s.evidenceSaved ? "Đã có ảnh xe" : "Chưa có ảnh"}
                  </div>
                </td>
                <td className="px-4 py-3">{s.customer}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.fee)}</td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={
                      s.state === "EXITED"
                        ? "neutral"
                        : s.state === "PAID_PENDING_EXIT"
                          ? "success"
                          : "info"
                    }
                  >
                    {s.state === "EXITED"
                      ? "Đã ra khỏi bãi"
                      : s.state === "PAID_PENDING_EXIT"
                        ? "Bước 1: Đã thanh toán"
                        : "Đang gửi"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {s.state === "EXITED" ? (
                    <span className="text-xs text-text-secondary">Phiên đã đóng</span>
                  ) : (
                    <div className="inline-flex flex-wrap justify-end gap-2">
                      {!s.evidenceSaved ? (
                        <button
                          type="button"
                          onClick={() => {
                            saveEvidence(s.id);
                            setFeedback({
                              tone: "success",
                              text: `Đã lưu ảnh bằng chứng cho xe ${s.plate}.`,
                            });
                          }}
                          className="inline-flex min-h-[40px] items-center gap-1.5 rounded-md border border-border-strong px-3 text-xs font-semibold text-text-main"
                        >
                          <Camera className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Chụp ảnh</span>
                        </button>
                      ) : null}
                      {s.state === "ACTIVE" && s.fee > 0 ? (
                        <button
                          type="button"
                          onClick={() => {
                            const r = markSessionPaid(s.id);
                            setFeedback({ tone: r.ok ? "success" : "error", text: r.message });
                          }}
                          className="min-h-[40px] rounded-md bg-brand-yellow px-3 text-xs font-semibold text-on-brand-yellow"
                        >
                          Bước 1: Thu phí
                        </button>
                      ) : null}
                      <button
                        type="button"
                        onClick={() => {
                          const r = confirmVehicleExited(s.id);
                          setFeedback({ tone: r.ok ? "success" : "error", text: r.message });
                        }}
                        className="min-h-[40px] rounded-md bg-action-blue px-3 text-xs font-semibold text-white"
                      >
                        Bước 2: Xác nhận xe ra
                      </button>
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
