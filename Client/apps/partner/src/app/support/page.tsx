"use client";

// SRS Traceability: A39-A42 (Partner Support & Tickets)
import { useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerSupportPage() {
  const { currentLot, liveSupportTickets, createSupportTicketLive } = usePartner();
  const [subject, setSubject] = useState("");
  const [message, setMessage] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (subject.trim().length < 5) {
      setFeedback({ tone: "error", text: "Tiêu đề yêu cầu phải có ít nhất 5 ký tự." });
      return;
    }
    setSubmitting(true);
    const res = await createSupportTicketLive({
      subject: subject.trim(),
      message: message.trim() || undefined,
    });
    setSubmitting(false);
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
    if (res.ok) {
      setSubject("");
      setMessage("");
    }
  }

  return (
    <PartnerShell title={`Hỗ trợ đối tác — ${currentLot.name}`}>
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="rounded-xl border border-border-default bg-surface p-6 lg:col-span-5">
          <h2 className="font-title text-section-title">Gửi yêu cầu hỗ trợ kỹ thuật / đối soát</h2>
          <p className="mt-1 text-body-sm text-text-secondary">
            Phiếu yêu cầu được lưu trực tiếp lên PostgreSQL và chuyển ngay tới Trung tâm CSKH SmartPark Control.
          </p>
          <form onSubmit={handleSubmit} className="mt-4 flex flex-col gap-4">
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold">Tiêu đề yêu cầu *</span>
              <input
                type="text"
                required
                minLength={5}
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                placeholder="Ví dụ: Cần hỗ trợ kiểm tra giao dịch đối soát kỳ T12"
                className="min-h-[44px] rounded-md border border-border-strong px-3"
              />
            </label>
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold">Mô tả chi tiết</span>
              <textarea
                rows={4}
                value={message}
                onChange={(e) => setMessage(e.target.value)}
                placeholder="Nhập biển số, mã giao dịch hoặc thời điểm gặp sự cố để đội ngũ CSKH xử lý nhanh hơn..."
                className="rounded-md border border-border-strong p-3 text-sm"
              />
            </label>
            <button
              type="submit"
              disabled={submitting}
              className="min-h-[48px] rounded-md bg-action-blue px-4 font-label text-label-md text-white hover:bg-action-blue-hover disabled:opacity-60"
            >
              {submitting ? "Đang gửi yêu cầu..." : "Gửi yêu cầu tới SmartPark Control"}
            </button>
          </form>
        </section>

        <section className="rounded-xl border border-border-default bg-surface p-6 lg:col-span-7">
          <h2 className="font-title text-section-title">
            Danh sách phiếu hỗ trợ của bãi ({liveSupportTickets.length})
          </h2>
          {liveSupportTickets.length === 0 ? (
            <p className="mt-3 text-sm text-text-secondary">
              Bãi xe này chưa có phiếu hỗ trợ nào. Khi gửi yêu cầu ở bên trái, tiến độ xử lý từ CSKH sẽ hiển thị tại đây.
            </p>
          ) : (
            <div className="mt-4 flex flex-col gap-3">
              {liveSupportTickets.map((t) => (
                <div
                  key={t.id}
                  className="rounded-lg border border-border-default bg-surface-bg p-4"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span className="font-mono text-xs font-bold text-primary-navy">#{t.code}</span>
                      <span className="font-semibold text-text-main">{t.subject}</span>
                    </div>
                    <StatusBadge
                      tone={
                        t.status === "RESOLVED" || t.status === "CLOSED"
                          ? "success"
                          : t.status === "IN_PROGRESS"
                            ? "info"
                            : "warning"
                      }
                    >
                      {t.status === "OPEN"
                        ? "Mới tiếp nhận"
                        : t.status === "IN_PROGRESS"
                          ? "Đang xử lý"
                          : t.status === "RESOLVED"
                            ? "Đã giải quyết"
                            : "Đã đóng"}
                    </StatusBadge>
                  </div>
                  {t.latestMessage ? (
                    <p className="mt-2 text-sm text-text-secondary">{t.latestMessage}</p>
                  ) : null}
                  <div className="mt-2 flex items-center justify-between text-xs text-text-secondary">
                    <span>Người gửi: {t.requesterName} • {t.messageCount} trao đổi</span>
                    <span className="font-mono">{formatShortVnTime(t.createdAt)}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </PartnerShell>
  );
}
