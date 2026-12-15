"use client";

// SRS Traceability: S03 (Partner Approval), S18-S20 (Partner 360 & Suspend)
import { useEffect, useState } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";
import { INITIAL_PARTNERS, type PartnerItem } from "@/lib/mock-data";

export default function ControlPartnersPage() {
  const { role, backendConnected, livePartners, appendAuditLog, updatePartnerStatusLive } = useControlRole();
  const [partners, setPartners] = useState<PartnerItem[]>(INITIAL_PARTNERS);
  const [confirmSuspendId, setConfirmSuspendId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!backendConnected || livePartners.length === 0) return;
    setPartners(
      livePartners.map((p) => ({
        id: p.lotId,
        name: p.name,
        ownerName: p.ownerName,
        lotType: p.lotType,
        operatingMode: p.operatingMode === "SEMI_AUTOMATED" ? "SEMI_AUTO" : p.operatingMode,
        status: p.status,
        lotsCount: p.lotsCount,
        monthlyRevenue: p.monthlyRevenue,
      }))
    );
  }, [backendConnected, livePartners]);

  async function approvePartner(id: string) {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được phê duyệt đối tác mới.",
      });
      return;
    }
    setPartners((prev) => prev.map((p) => (p.id === id ? { ...p, status: "ACTIVE" } : p)));
    if (backendConnected && !id.startsWith("PTN-")) {
      const res = await updatePartnerStatusLive(id, "ACTIVE");
      if (!res.ok) {
        setFeedback({ tone: "error", text: res.message });
        return;
      }
      setFeedback({ tone: "success", text: res.message });
      return;
    }
    appendAuditLog("Đối tác", "Phê duyệt đối tác mới", id);
    setFeedback({ tone: "success", text: `Đã phê duyệt đối tác ${id} và lưu vào nhật ký hệ thống.` });
  }

  async function confirmSuspend() {
    if (!confirmSuspendId) return;
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được tạm ngưng đối tác.",
      });
      setConfirmSuspendId(null);
      return;
    }
    const targetId = confirmSuspendId;
    setPartners((prev) => prev.map((p) => (p.id === targetId ? { ...p, status: "SUSPENDED" } : p)));
    setConfirmSuspendId(null);
    if (backendConnected && !targetId.startsWith("PTN-")) {
      const res = await updatePartnerStatusLive(targetId, "SUSPENDED");
      if (!res.ok) {
        setFeedback({ tone: "error", text: res.message });
        return;
      }
      setFeedback({ tone: "success", text: res.message });
      return;
    }
    appendAuditLog("Đối tác", "Tạm ngưng đối tác", targetId);
    setFeedback({
      tone: "success",
      text: `Đã tạm ngưng đối tác ${targetId} và dừng nhận đặt chỗ mới.`,
    });
  }

  return (
    <ControlShell
      title="Quản lý đối tác & Phê duyệt bãi xe"
      subtitle="Theo dõi hồ sơ đăng ký mới, hoạt động đối tác và trạng thái hợp tác"
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Đối tác / Chủ bãi</th>
              <th scope="col" className="px-4 py-3">Loại bãi &amp; Vận hành</th>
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
                        ? "Chờ duyệt"
                        : "Tạm ngưng"}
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
                      Tạm ngưng
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => approvePartner(p.id)}
                      className="min-h-[40px] rounded-md border border-action-blue px-3 py-1.5 text-xs font-semibold text-action-blue hover:bg-primary-tint"
                    >
                      Kích hoạt lại
                    </button>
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
          aria-labelledby="suspend-confirm-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
        >
          <div className="w-full max-w-md rounded-2xl border border-border-default bg-surface p-6 shadow-xl">
            <h2 id="suspend-confirm-title" className="font-title text-lg font-bold text-error">
              Xác nhận tạm ngưng đối tác
            </h2>
            <p className="mt-2 text-sm text-text-secondary">
              Đối tác <strong className="font-mono text-text-main">{confirmSuspendId}</strong> sẽ ngừng nhận
              đặt chỗ mới và thao tác được lưu vào nhật ký kiểm toán hệ thống.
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
