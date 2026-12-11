"use client";

import { useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";
import { INITIAL_POSTPAID_ACCOUNTS, type PostpaidAccountItem } from "@/lib/mock-data";

export default function ControlPostpaidPage() {
  const { role, appendAuditLog } = useControlRole();
  const [accounts, setAccounts] = useState<PostpaidAccountItem[]>(INITIAL_POSTPAID_ACCOUNTS);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const totalDebt = accounts.reduce((acc, a) => acc + a.currentDebt, 0);
  const overdue30 = accounts.filter((a) => a.overdueDays > 30).length;

  function adjustLimit(smartId: string, delta: number) {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được duyệt, tăng, giảm hoặc khóa hạn mức (FR-M6-14). Không thay đổi dữ liệu.",
      });
      return;
    }
    const target = accounts.find((a) => a.smartId === smartId);
    if (!target || target.status !== "ACTIVE") {
      setFeedback({
        tone: "error",
        text: "Tài khoản đang ở trạng thái khóa; không thay đổi hạn mức (FR-M6-14).",
      });
      return;
    }
    const nextLimit = Math.max(0, target.limit + delta);
    setAccounts((prev) => prev.map((a) => (a.smartId === smartId ? { ...a, limit: nextLimit } : a)));
    appendAuditLog("S15", `Cập nhật hạn mức trả sau thành ${formatVnd(nextLimit)}`, smartId);
    setFeedback({
      tone: "success",
      text: `Đã cập nhật hạn mức ${smartId} thành ${formatVnd(nextLimit)} và ghi nhật ký S14 [SANDBOX_D01].`,
    });
  }

  function lockPostpaid(smartId: string) {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được khóa tính năng ví trả sau.",
      });
      return;
    }
    setAccounts((prev) =>
      prev.map((a) => (a.smartId === smartId ? { ...a, status: "POSTPAID_LOCKED" } : a))
    );
    appendAuditLog("S15", "Khóa tính năng ví trả sau", smartId);
    setFeedback({ tone: "success", text: `Đã khóa ví trả sau cho ${smartId} và ghi nhật ký S14.` });
  }

  function sendReminder(smartId: string) {
    if (role === "SYS_SUPPORT") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Vai trò SYS_SUPPORT không có quyền thao tác công nợ S15.",
      });
      return;
    }
    appendAuditLog("S15", "Gửi nhắc nợ tự động", smartId);
    setFeedback({ tone: "success", text: `Đã gửi thông báo nhắc nợ tới ${smartId} [SANDBOX_D01].` });
  }

  function suspendOverdueAccount(smartId: string) {
    if (role !== "SYS_ADMIN") {
      setFeedback({
        tone: "error",
        text: "Từ chối (403 UX): Chỉ SYS_ADMIN được tạm khóa tài khoản nợ quá 30 ngày (FR-M6-13).",
      });
      return;
    }
    setAccounts((prev) =>
      prev.map((a) => (a.smartId === smartId ? { ...a, status: "ACCOUNT_SUSPENDED" } : a))
    );
    appendAuditLog("S15", "Tạm khóa tài khoản nợ quá 30 ngày (FR-M6-13)", smartId);
    setFeedback({
      tone: "success",
      text: `Đã tạm khóa tài khoản ${smartId} do nợ quá 30 ngày theo FR-M6-13 [SANDBOX_D01].`,
    });
  }

  return (
    <ControlShell
      title="Quản lý Ví trả sau & Công nợ"
      subtitle="FR-M6-13 / FR-M6-14 • Theo dõi tổng dư nợ, hạn mức và khóa tài khoản quá hạn > 30 ngày"
      srsTag="CONTROL / S15 · SANDBOX D01"
    >
      <AlertBanner tone="warning" title="Chính sách chờ duyệt (SRS VII.2 — D01)">
        Ví trả sau và hạn mức tín dụng chỉ hoạt động ở chế độ <strong>sandbox cho đồ án</strong>; vận hành
        thực tế cần thẩm định pháp lý. Chủ bãi vẫn được đối soát doanh thu đủ (S08/A25).
      </AlertBanner>

      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      <section aria-label="Tổng quan công nợ" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard label="Tổng dư nợ toàn nền tảng" value={formatVnd(totalDebt)} tone="default" />
        <KpiCard label="Tỷ lệ nợ quá hạn" value="4,2%" tone="warning" />
        <KpiCard label="Tài khoản quá hạn > 30 ngày" value={String(overdue30)} tone="error" />
        <KpiCard label="Chủ bãi đã đối soát đủ" value="100%" tone="success" />
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Khách hàng / SmartID</th>
              <th scope="col" className="px-4 py-3 text-right">Hạn mức</th>
              <th scope="col" className="px-4 py-3 text-right">Dư nợ hiện tại</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác (FR-M6-13 / 14)</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {accounts.map((acc) => (
              <tr key={acc.smartId} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold text-text-main">{acc.customerName}</div>
                  <div className="font-mono text-xs text-text-secondary">
                    {acc.smartId} • {acc.tier}
                    {acc.overdueDays > 0 ? ` • Quá hạn ${acc.overdueDays} ngày` : ""}
                  </div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums" data-testid={`limit-${acc.smartId}`}>
                  {formatVnd(acc.limit)}
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(acc.currentDebt)}</td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={
                      acc.status === "ACCOUNT_SUSPENDED"
                        ? "error"
                        : acc.status === "POSTPAID_LOCKED"
                          ? "warning"
                          : acc.overdueDays > 30
                            ? "error"
                            : "success"
                    }
                  >
                    {acc.status === "ACCOUNT_SUSPENDED"
                      ? "Tạm khóa (Nợ > 30 ngày)"
                      : acc.status === "POSTPAID_LOCKED"
                        ? "Đã khóa trả sau"
                        : acc.overdueDays > 30
                          ? "Quá hạn > 30 ngày"
                          : "Trong hạn"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  <div className="inline-flex flex-wrap justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => adjustLimit(acc.smartId, 100000)}
                      className="min-h-[40px] rounded-md bg-action-blue px-3 py-1.5 text-xs font-semibold text-white hover:bg-action-blue-hover"
                    >
                      +100k hạn mức
                    </button>
                    <button
                      type="button"
                      onClick={() => lockPostpaid(acc.smartId)}
                      className="min-h-[40px] rounded-md border border-warning px-3 py-1.5 text-xs font-semibold text-warning-text"
                    >
                      Khóa trả sau
                    </button>
                    {acc.overdueDays > 0 ? (
                      <button
                        type="button"
                        onClick={() => sendReminder(acc.smartId)}
                        className="min-h-[40px] rounded-md border border-border-strong px-3 py-1.5 text-xs font-semibold text-text-main"
                      >
                        Nhắc nợ
                      </button>
                    ) : null}
                    {acc.overdueDays > 30 ? (
                      <button
                        type="button"
                        onClick={() => suspendOverdueAccount(acc.smartId)}
                        className="min-h-[40px] rounded-md bg-error px-3 py-1.5 text-xs font-semibold text-white"
                      >
                        Tạm khóa tài khoản
                      </button>
                    ) : null}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
