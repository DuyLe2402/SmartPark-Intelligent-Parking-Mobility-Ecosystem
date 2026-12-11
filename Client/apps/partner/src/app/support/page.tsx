"use client";

// SRS Traceability: A39-A42 (Partner Support & Tickets)
import { useState, type FormEvent } from "react";
import { AlertBanner } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";

export default function PartnerSupportPage() {
  const [title, setTitle] = useState("");
  const [sent, setSent] = useState(false);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!title.trim()) return;
    setSent(true);
    setTitle("");
  }

  return (
    <PartnerShell title="Hỗ trợ đối tác">
      {sent ? (
        <AlertBanner tone="success">
          Đã gửi yêu cầu hỗ trợ tới bộ phận CSKH nền tảng SmartPark.
        </AlertBanner>
      ) : null}
      <section className="max-w-xl rounded-xl border border-border-default bg-surface p-6">
        <h2 className="font-title text-section-title">Gửi yêu cầu hỗ trợ kỹ thuật / đối soát</h2>
        <form onSubmit={handleSubmit} className="mt-4 flex flex-col gap-4">
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Nội dung yêu cầu</span>
            <input
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Ví dụ: Cần hỗ trợ kiểm tra giao dịch đối soát kỳ T12"
              className="min-h-[44px] rounded-md border border-border-strong px-3"
            />
          </label>
          <button
            type="submit"
            className="min-h-[48px] rounded-md bg-action-blue px-4 font-label text-label-md text-white"
          >
            Gửi yêu cầu
          </button>
        </form>
      </section>
    </PartnerShell>
  );
}
