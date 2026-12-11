"use client";

import { useState } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";
import { INITIAL_PARTNERS, type PartnerItem } from "@/lib/mock-data";

export default function ControlPartnersPage() {
  const { role, appendAuditLog } = useControlRole();
  const [partners, setPartners] = useState<PartnerItem[]>(INITIAL_PARTNERS);
  const [confirmSuspendId, setConfirmSuspendId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  function approvePartner(id: string) {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được phê duyệt hồ sơ đối tác (S03). Không thay đổi dữ liệu.",
      });
      return;
    }
    setPartners((prev) => prev.map((p) => (p.id === id ? { ...p, status: "ACTIVE" } : p)));
    appendAuditLog("S03", "Phê duyệt đối tác mới", id);
    setFeedback({ tone: "success", text: `Đã phê duyệt đối tác ${id} và ghi nhật ký kiểm toán S14.` });
  }

  function confirmSuspend() {
    if (!confirmSuspendId) return;
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được tạm ngưng đối tác (S20).",
      });
      setConfirmSuspendId(null);
      return;
    }
    const targetId = confirmSuspendId;
    setPartners((prev) => prev.map((p) => (p.id === targetId ? { ...p, status: "SUSPENDED" } : p)));
    appendAuditLog("S20", "Tạm ngưng đối tác", targetId);
    setFeedback({
      tone: "success",
      text: `Đã tạm ngưng đối tác ${targetId}; ngừng nhận đặt chỗ mới và ghi nhật ký S14.`,
    });
    setConfirmSuspendId(null);
  }

  return (
    <ControlShell
      title="Quản lý đối tác & Phê duyệt bãi xe"
      subtitle="Hồ sơ đăng ký (S03), hồ sơ đối tác 360° (S18–S19) và tạm ngưng có kiểm toán (S20)"
      srsTag="CONTROL / S03 · S18–S20"
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Đối tác / Chủ bãi</th>
              <th scope="col" className="px-4 py-3">Loại bãi &amp; Chế độ</th>
              <th scope="col" className="px-4 py-3 text-right">Số bãi</th>
              <th scope="col" className="px-4 py-3 text-right">Doanh thu tháng</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {partners.map((p) => (
              <tr key={p.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold text-text-main">{p.name}</div>
                  <div className="font-mono text-xs text-text-secondary">
                    {p.id} • {p.ownerName}
                  </div>
                </td>
                <td className="px-4 py-3 text-xs">
                  <div className="font-semibold">{p.lotType}</div>
                  <div className="text-text-secondary">{p.operatingMode}</div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{p.lotsCount}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(p.monthlyRevenue)}</td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={
                      p.status === "ACTIVE"
                        ? "success"
                        : p.status === "PENDING_APPROVAL"
                          ? "warning"
                          : "error"
                    }
                  >
                    {p.status === "ACTIVE"
                      ? "Đang hoạt động"
                      : p.status === "PENDING_APPROVAL"
                        ? "Chờ duyệt (S03)"
                        : "Tạm ngưng (S20)"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {p.status === "PENDING_APPROVAL" ? (
                    <button
                      type="button"
                      onClick={() => approvePartner(p.id)}
                      className="min-h-[40px] rounded-md bg-action-blue px-3 py-1.5 text-xs font-semibold text-white hover:bg-action-blue-hover"
                    >
                      Phê duyệt
                    </button>
                  ) : p.status === "ACTIVE" ? (
                    <button
                      type="button"
                      onClick={() => setConfirmSuspendId(p.id)}
                      className="min-h-[40px] rounded-md border border-error px-3 py-1.5 text-xs font-semibold text-error hover:bg-error-bg"
                    >
                      Tạm ngưng (S20)
                    </button>
                  ) : (
                    <span className="text-xs text-text-secondary">Đã tạm ngưng</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      {confirmSuspendId ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="s20-confirm-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
        >
          <div className="w-full max-w-md rounded-2xl border border-border-default bg-surface p-6 shadow-xl">
            <h2 id="s20-confirm-title" className="font-title text-lg font-bold text-error">
              Xác nhận tạm ngưng đối tác (S20)
            </h2>
            <p className="mt-2 text-sm text-text-secondary">
              Đối tác <strong className="font-mono text-text-main">{confirmSuspendId}</strong> sẽ ngừng nhận
              đặt chỗ mới và thao tác được lưu vào nhật ký kiểm toán bất biến (S14).
            </p>
            <div className="mt-5 flex justify-end gap-3">
              <button
                type="button"
                onClick={() => setConfirmSuspendId(null)}
                className="min-h-[44px] rounded-md border border-border-strong px-4 text-sm font-semibold text-text-main"
              >
                Hủy
              </button>
              <button
                type="button"
                onClick={confirmSuspend}
                className="min-h-[44px] rounded-md bg-error px-4 text-sm font-semibold text-white"
              >
                Xác nhận tạm ngưng
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </ControlShell>
  );
}
