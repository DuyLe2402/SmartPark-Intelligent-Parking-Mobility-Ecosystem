"use client";

// SRS Traceability: S11 (High-level Disputes), S38 (Customer Support Queue)
import { useState, type FormEvent } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

export default function ControlSupportPage() {
  const { role, liveDisputes, liveLots, createDisputeLive, updateDisputeLive } = useControlRole();
  const [statusFilter, setStatusFilter] = useState<"ALL" | "OPEN" | "IN_PROGRESS" | "RESOLVED">("ALL");
  const [smartId, setSmartId] = useState("SP-DRV-0001");
  const [lotId, setLotId] = useState("");
  const [subject, setSubject] = useState("");
  const [message, setMessage] = useState("");
  const [resolutionNotes, setResolutionNotes] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const canHandle = role === "SYS_ADMIN" || role === "SYS_SUPPORT";

  const filtered = liveDisputes.filter((d) => {
    if (statusFilter === "ALL") return true;
    if (statusFilter === "RESOLVED") return d.status === "RESOLVED" || d.status === "CLOSED";
    return d.status === statusFilter;
  });

  async function handleCreateDispute(e: FormEvent) {
    e.preventDefault();
    if (!canHandle) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống hoặc CSKH mới được tạo phiếu tranh chấp." });
      return;
    }
    const res = await createDisputeLive({
      smartId: smartId.trim(),
      lotId: lotId || null,
      subject: subject.trim(),
      message: message.trim(),
    });
    if (res.ok) {
      setSubject("");
      setMessage("");
    }
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleUpdateStatus(ticketId: string, nextStatus: "IN_PROGRESS" | "RESOLVED" | "CLOSED") {
    if (!canHandle) {
      setNotice({ tone: "error", text: "Kế toán nền tảng không có quyền xử lý tranh chấp CSKH." });
      return;
    }
    const note =
      resolutionNotes[ticketId]?.trim() ||
      (nextStatus === "RESOLVED"
        ? "Đã đối soát ảnh cổng và hoàn tất xử lý tranh chấp cho khách hàng."
        : "Đã tiếp nhận và đang phối hợp bãi xe xác minh bằng chứng.");
    const res = await updateDisputeLive(ticketId, { status: nextStatus, resolutionNote: note });
    if (res.ok) {
      setResolutionNotes((prev) => ({ ...prev, [ticketId]: "" }));
    }
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  const openCount = liveDisputes.filter((d) => d.status === "OPEN").length;
  const inProgressCount = liveDisputes.filter((d) => d.status === "IN_PROGRESS").length;
  const resolvedCount = liveDisputes.filter((d) => d.status === "RESOLVED" || d.status === "CLOSED").length;

  return (
    <ControlShell
      title="Chăm sóc khách hàng & Xử lý Tranh chấp"
      subtitle="Tiếp nhận khiếu nại phiên gửi xe, lưu lịch sử trao đổi và phối hợp đối soát với bãi xe trên PostgreSQL"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCard label="Phiếu mới đang mở" value={String(openCount)} tone={openCount > 0 ? "warning" : "success"} />
        <KpiCard label="Đang xác minh" value={String(inProgressCount)} tone="blue" />
        <KpiCard label="Đã giải quyết" value={String(resolvedCount)} tone="success" />
      </section>

      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Tiếp nhận phiếu khiếu nại / tranh chấp mới
        </h2>
        <form onSubmit={handleCreateDispute} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">SmartID khách hàng</span>
            <input
              type="text"
              required
              value={smartId}
              onChange={(e) => setSmartId(e.target.value)}
              placeholder="SP-DRV-0001"
              className="min-h-[40px] rounded-md border border-border-strong px-3 font-mono text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Bãi xe liên quan</span>
            <select
              value={lotId}
              onChange={(e) => setLotId(e.target.value)}
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="">Toàn nền tảng</option>
              {liveLots.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs lg:col-span-2">
            <span className="font-semibold">Tiêu đề khiếu nại *</span>
            <input
              type="text"
              required
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              placeholder="VD: Yêu cầu đối soát phí gửi xe làn ra cổng 01"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs lg:col-span-3">
            <span className="font-semibold">Nội dung chi tiết</span>
            <input
              type="text"
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Mô tả sự cố, thời gian ra/vào, mã giao dịch..."
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!canHandle}
              className="min-h-[40px] w-full rounded-md bg-action-blue px-4 text-xs font-semibold text-white disabled:opacity-50"
            >
              Tạo phiếu CSKH
            </button>
          </div>
        </form>
      </section>

      <div className="inline-flex flex-wrap gap-1 rounded-lg border border-border-default bg-surface p-1 self-start">
        {(
          [
            ["ALL", `Tất cả (${liveDisputes.length})`],
            ["OPEN", `Đang mở (${openCount})`],
            ["IN_PROGRESS", `Đang xử lý (${inProgressCount})`],
            ["RESOLVED", `Đã giải quyết (${resolvedCount})`],
          ] as const
        ).map(([val, label]) => (
          <button
            key={val}
            type="button"
            onClick={() => setStatusFilter(val)}
            className={`min-h-[36px] rounded-md px-3 text-xs font-semibold ${
              statusFilter === val ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <div className="flex flex-col gap-3">
        {filtered.map((t) => {
          const isClosed = t.status === "CLOSED";
          const isResolved = t.status === "RESOLVED";
          return (
            <section key={t.id} className="rounded-xl border border-border-default bg-surface p-5">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-xs font-bold text-primary-navy">#{t.code}</span>
                    <h3 className="font-title text-base font-semibold text-text-main">{t.subject}</h3>
                    <StatusBadge
                      tone={isClosed || isResolved ? "success" : t.status === "IN_PROGRESS" ? "info" : "warning"}
                    >
                      {isClosed
                        ? "Đã đóng vĩnh viễn"
                        : isResolved
                          ? "Đã giải quyết (chờ đóng)"
                          : t.status === "IN_PROGRESS"
                            ? "Đang xác minh"
                            : "Đang mở"}
                    </StatusBadge>
                  </div>
                  <p className="mt-1 text-xs text-text-secondary">
                    Khách hàng: <strong>{t.customerName}</strong> ({t.smartId}) • Bãi: <strong>{t.lotName}</strong> •
                    Tạo lúc {formatShortVnTime(t.createdAt)} • {t.messageCount} phản hồi
                  </p>
                  {t.latestMessage ? (
                    <p className="mt-2 rounded-lg bg-surface-bg p-3 text-sm text-text-main">{t.latestMessage}</p>
                  ) : null}
                </div>
              </div>

              {!isClosed ? (
                <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-border-default pt-3">
                  <input
                    type="text"
                    disabled={!canHandle}
                    value={resolutionNotes[t.id] ?? ""}
                    onChange={(e) => setResolutionNotes((prev) => ({ ...prev, [t.id]: e.target.value }))}
                    placeholder="Nhập kết luận xác minh / lý do đóng phiếu (tối thiểu 5 ký tự)..."
                    className="min-h-[38px] min-w-[240px] flex-1 rounded-md border border-border-strong px-3 text-xs"
                  />
                  {t.status === "OPEN" ? (
                    <button
                      type="button"
                      disabled={!canHandle}
                      onClick={() => handleUpdateStatus(t.id, "IN_PROGRESS")}
                      className="min-h-[38px] rounded-md border border-action-blue px-3 text-xs font-semibold text-action-blue disabled:opacity-50"
                    >
                      Nhận xác minh
                    </button>
                  ) : null}
                  {!isResolved ? (
                    <button
                      type="button"
                      disabled={!canHandle}
                      onClick={() => handleUpdateStatus(t.id, "RESOLVED")}
                      className="min-h-[38px] rounded-md bg-action-blue px-4 text-xs font-semibold text-white hover:bg-action-blue-hover disabled:opacity-50"
                    >
                      Xác nhận giải quyết
                    </button>
                  ) : (
                    <button
                      type="button"
                      disabled={!canHandle}
                      onClick={() => handleUpdateStatus(t.id, "CLOSED")}
                      className="min-h-[38px] rounded-md bg-primary-navy px-4 text-xs font-semibold text-white disabled:opacity-50"
                    >
                      Đóng phiếu vĩnh viễn
                    </button>
                  )}
                </div>
              ) : null}
            </section>
          );
        })}
      </div>
    </ControlShell>
  );
}
