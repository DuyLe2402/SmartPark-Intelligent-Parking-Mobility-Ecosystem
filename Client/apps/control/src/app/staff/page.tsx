"use client";

// SRS Traceability: S28 (Internal Staff & RBAC Permission Matrix, D-V3-01)
import { useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, type PlatformRole } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

const ROLE_LABELS: Record<PlatformRole, string> = {
  SYS_ADMIN: "Quản trị hệ thống",
  SYS_ACCOUNTANT: "Kế toán nền tảng",
  SYS_SUPPORT: "CSKH nền tảng",
};

const PERMISSION_MATRIX = [
  { capability: "Phê duyệt / Tạo mới / Tạm ngưng đối tác bãi xe", admin: true, accountant: false, support: false },
  { capability: "Đối soát doanh thu & chốt chi trả chủ bãi", admin: true, accountant: true, support: false },
  { capability: "Tăng / Giảm / Khóa hạn mức Ví trả sau", admin: true, accountant: false, support: false },
  { capability: "Xem công nợ & gửi nhắc nợ tự động", admin: true, accountant: true, support: false },
  { capability: "Duyệt giấy đăng ký xe, khóa khách hàng & xử lý tranh chấp", admin: true, accountant: false, support: true },
  { capability: "Quản lý nhân sự nội bộ, thanh toán, marketing & chính sách", admin: true, accountant: false, support: false },
];

export default function ControlStaffPage() {
  const { role, liveControlStaff, createControlStaffLive, updateControlStaffLive } = useControlRole();
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [staffRole, setStaffRole] = useState<PlatformRole>("SYS_SUPPORT");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const isAdmin = role === "SYS_ADMIN";

  async function handleCreateStaff(e: FormEvent) {
    e.preventDefault();
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới có quyền thêm nhân sự nội bộ." });
      return;
    }
    const res = await createControlStaffLive({
      fullName: fullName.trim(),
      email: email.trim(),
      phone: phone.trim(),
      role: staffRole,
    });
    if (res.ok) {
      setFullName("");
      setEmail("");
      setPhone("");
    }
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleToggleStatus(grantId: string, currentStatus: string) {
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được thay đổi trạng thái nhân sự nội bộ." });
      return;
    }
    const res = await updateControlStaffLive(grantId, {
      status: currentStatus === "ACTIVE" ? "SUSPENDED" : "ACTIVE",
    });
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleChangeRole(grantId: string, nextRole: PlatformRole) {
    if (!isAdmin) {
      setNotice({ tone: "error", text: "Chỉ Quản trị hệ thống mới được đổi vai trò nhân sự nội bộ." });
      return;
    }
    const res = await updateControlStaffLive(grantId, { role: nextRole });
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  return (
    <ControlShell
      title="Nhân sự nội bộ & Ma trận Phân quyền"
      subtitle="Quản trị tài khoản vận hành Control (bắt buộc 2FA) và phân quyền theo nguyên tắc từ chối mặc định"
    >
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-xl border border-border-default bg-surface p-5">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Thêm nhân sự nội bộ SmartPark Control
        </h2>
        <form onSubmit={handleCreateStaff} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Họ và tên</span>
            <input
              type="text"
              required
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Nguyễn Văn Quản Trị"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Email công vụ</span>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="staff@smartpark.local"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Số điện thoại</span>
            <input
              type="text"
              required
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="0901234567"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Vai trò nội bộ</span>
            <select
              value={staffRole}
              onChange={(e) => setStaffRole(e.target.value as PlatformRole)}
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="SYS_SUPPORT">CSKH nền tảng</option>
              <option value="SYS_ACCOUNTANT">Kế toán nền tảng</option>
              <option value="SYS_ADMIN">Quản trị hệ thống</option>
            </select>
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!isAdmin}
              className="min-h-[40px] w-full rounded-md bg-action-blue px-3 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50"
            >
              Thêm nhân sự
            </button>
          </div>
        </form>
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Danh sách nhân sự nội bộ ({liveControlStaff.length})
          </h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Họ tên / SmartID</th>
              <th scope="col" className="px-4 py-3">Liên hệ</th>
              <th scope="col" className="px-4 py-3">Vai trò</th>
              <th scope="col" className="px-4 py-3">2FA</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {liveControlStaff.map((s) => (
              <tr key={s.roleGrantId} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold text-text-main">{s.fullName}</div>
                  <div className="font-mono text-xs text-text-secondary">{s.smartId}</div>
                </td>
                <td className="px-4 py-3 text-xs text-text-secondary">
                  <div>{s.email}</div>
                  <div className="font-mono">{s.phone}</div>
                </td>
                <td className="px-4 py-3">
                  <select
                    aria-label={`Đổi vai trò cho ${s.fullName}`}
                    disabled={!isAdmin}
                    value={s.role}
                    onChange={(e) => handleChangeRole(s.roleGrantId, e.target.value as PlatformRole)}
                    className="min-h-[34px] rounded-md border border-border-strong bg-surface px-2 text-xs font-semibold disabled:opacity-60"
                  >
                    {(Object.keys(ROLE_LABELS) as PlatformRole[]).map((r) => (
                      <option key={r} value={r}>
                        {ROLE_LABELS[r]}
                      </option>
                    ))}
                  </select>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone={s.twoFaEnabled ? "success" : "warning"}>
                    {s.twoFaEnabled ? "Bắt buộc 2FA" : "Chưa bật"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone={s.status === "ACTIVE" ? "success" : "error"}>
                    {s.status === "ACTIVE" ? "Đang hoạt động" : "Tạm khóa"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  <button
                    type="button"
                    disabled={!isAdmin}
                    onClick={() => handleToggleStatus(s.roleGrantId, s.status)}
                    className="min-h-[34px] rounded-md border border-border-strong px-3 text-xs font-semibold hover:bg-surface-subtle disabled:opacity-50"
                  >
                    {s.status === "ACTIVE" ? "Tạm khóa" : "Mở lại"}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <div className="border-b border-border-default px-4 py-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">Ma trận phân quyền RBAC</h2>
        </div>
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Nhóm chức năng</th>
              <th scope="col" className="px-4 py-3 text-center">Quản trị hệ thống</th>
              <th scope="col" className="px-4 py-3 text-center">Kế toán nền tảng</th>
              <th scope="col" className="px-4 py-3 text-center">CSKH nền tảng</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {PERMISSION_MATRIX.map((row) => (
              <tr key={row.capability} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-medium text-text-main">{row.capability}</td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.admin ? "success" : "neutral"}>{row.admin ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.accountant ? "success" : "neutral"}>{row.accountant ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
                <td className="px-4 py-3 text-center">
                  <StatusBadge tone={row.support ? "success" : "neutral"}>{row.support ? "Cho phép" : "Từ chối"}</StatusBadge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </ControlShell>
  );
}
