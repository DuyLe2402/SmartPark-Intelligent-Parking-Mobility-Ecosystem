"use client";

// SRS Traceability: S01 (Control Auth & 2FA), Shell F
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Lock, ShieldCheck, X } from "lucide-react";
import type { PlatformRole } from "@smartpark/ui";
import { AlertBanner } from "@smartpark/ui";
import { useControlRole } from "@/components/RoleContext";

const ROLE_EMAILS: Record<PlatformRole, string> = {
  SYS_ADMIN: "admin.dev@smartpark.local",
  SYS_ACCOUNTANT: "accountant.dev@smartpark.local",
  SYS_SUPPORT: "support.dev@smartpark.local",
};

export default function ControlLoginPage() {
  const router = useRouter();
  const { loginWithCredentials } = useControlRole();
  const [selectedRole, setSelectedRole] = useState<PlatformRole>("SYS_ADMIN");
  const [email, setEmail] = useState("admin.dev@smartpark.local");
  const [password, setPassword] = useState("SmartPark@2026");
  const [otp, setOtp] = useState("123456");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [forgotOpen, setForgotOpen] = useState(false);
  const [forgotEmail, setForgotEmail] = useState("");
  const [forgotSent, setForgotSent] = useState(false);

  function handleRoleChange(nextRole: PlatformRole) {
    setSelectedRole(nextRole);
    setEmail(ROLE_EMAILS[nextRole]);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!email.trim() || !email.includes("@")) {
      setError("Vui lòng nhập email công vụ hợp lệ.");
      return;
    }
    if (password.trim().length < 6) {
      setError("Mật khẩu cần tối thiểu 6 ký tự.");
      return;
    }
    const cleanOtp = otp.replace(/\s+/g, "");
    if (!/^\d{6}$/.test(cleanOtp)) {
      setError("Mã xác thực 2FA phải gồm đúng 6 chữ số.");
      return;
    }
    setError(null);
    setSubmitting(true);
    const res = await loginWithCredentials({
      identifier: email.trim(),
      password,
      totpCode: cleanOtp,
    });
    setSubmitting(false);
    if (!res.ok) {
      setError(res.message);
      return;
    }
    const targetRole = res.role ?? selectedRole;
    if (targetRole === "SYS_ACCOUNTANT") router.push("/finance");
    else if (targetRole === "SYS_SUPPORT") router.push("/support");
    else router.push("/");
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-surface-bg p-6">
      <main className="flex w-full max-w-md flex-col gap-6 rounded-2xl border border-border-default bg-surface p-8 shadow-sm">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src="/smartpark-logo.png"
              alt="SmartPark"
              className="h-10 w-10 shrink-0 rounded-lg object-contain ring-1 ring-border-default"
            />
            <div>
              <div className="font-title text-card-title text-primary-navy">SmartPark Control</div>
              <div className="text-label-sm text-text-secondary">Cổng quản trị nội bộ</div>
            </div>
          </div>
          <span className="rounded-sm bg-primary-tint px-2 py-1 text-label-sm text-on-primary-tint">
            2FA
          </span>
        </div>

        <div>
          <h1 className="mb-1 font-title text-page-title-mobile text-text-main">Đăng nhập hệ thống</h1>
          <p className="text-body-sm text-text-secondary">
            Dành cho Quản trị viên, Kế toán và Chăm sóc khách hàng được phân quyền.
          </p>
        </div>

        {error ? <AlertBanner tone="error">{error}</AlertBanner> : null}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4" noValidate>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md text-text-main">Phiên làm việc được phân quyền</span>
            <select
              value={selectedRole}
              onChange={(e) => handleRoleChange(e.target.value as PlatformRole)}
              className="min-h-[48px] w-full rounded-md border border-border-strong bg-surface px-4 text-body-sm text-text-main focus:border-action-blue focus:outline-none focus:ring-2 focus:ring-action-blue/20"
            >
              <option value="SYS_ADMIN">Quản trị hệ thống — Trần Hoàng Nam (Toàn quyền 13 nhóm)</option>
              <option value="SYS_ACCOUNTANT">Kế toán nền tảng — Phạm Thu Hà (Kế toán &amp; Sổ cái)</option>
              <option value="SYS_SUPPORT">CSKH nền tảng — Nguyễn Minh Tâm (CSKH &amp; Loyalty)</option>
            </select>
          </label>

          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md text-text-main">Email công vụ</span>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="min-h-[48px] w-full rounded-md border border-border-strong bg-surface px-4 text-body-md text-text-main focus:border-action-blue focus:outline-none focus:ring-2 focus:ring-action-blue/20"
            />
          </label>

          <label className="flex flex-col gap-2">
            <div className="flex items-center justify-between">
              <span className="font-label text-label-md text-text-main">Mật khẩu</span>
              <button
                type="button"
                onClick={() => {
                  setForgotSent(false);
                  setForgotOpen(true);
                }}
                className="text-label-sm text-action-blue hover:underline"
              >
                Quên mật khẩu?
              </button>
            </div>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Nhập mật khẩu quản trị"
              className="min-h-[48px] w-full rounded-md border border-border-strong bg-surface px-4 text-body-md text-text-main focus:border-action-blue focus:outline-none focus:ring-2 focus:ring-action-blue/20"
            />
          </label>

          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md text-text-main">
              Mã xác thực 2 lớp (OTP / Authenticator)
            </span>
            <input
              type="text"
              inputMode="numeric"
              value={otp}
              onChange={(e) => setOtp(e.target.value)}
              placeholder="Nhập 6 chữ số"
              className="min-h-[48px] w-full rounded-md border border-border-strong bg-surface-bg px-4 text-center font-mono text-mono-lg tracking-widest text-text-main focus:border-action-blue focus:outline-none focus:ring-2 focus:ring-action-blue/20"
            />
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-md bg-primary-navy px-5 py-3 font-label text-label-lg text-on-primary-navy hover:bg-primary-navy-hover disabled:opacity-60"
          >
            <ShieldCheck className="h-5 w-5" aria-hidden="true" />
            <span>{submitting ? "Đang xác thực..." : "Đăng nhập Control"}</span>
          </button>
        </form>

        <div className="flex items-start gap-2 rounded-md border border-border-default bg-surface-bg p-3 text-body-sm text-on-surface-subtle">
          <Lock className="mt-0.5 h-4 w-4 shrink-0 text-primary-navy" aria-hidden="true" />
          <span>Mọi phiên đăng nhập và thao tác quản trị đều được ghi nhận vào nhật ký kiểm toán bất biến.</span>
        </div>
      </main>

      {/* Forgot Password Dialog — Exact 1:1 Stitch V22 S01 */}
      {forgotOpen ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="forgot-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-text-main/50 p-4"
        >
          <div className="flex w-full max-w-md flex-col gap-4 rounded-2xl border border-border-default bg-surface p-6 shadow-lg">
            <div className="flex items-center justify-between">
              <h2 id="forgot-title" className="font-title text-card-title text-text-main">
                Khôi phục mật khẩu nội bộ
              </h2>
              <button
                type="button"
                onClick={() => setForgotOpen(false)}
                aria-label="Đóng"
                className="rounded-sm p-2 hover:bg-surface-subtle"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                setForgotSent(true);
              }}
              className="flex flex-col gap-4"
            >
              <label className="flex flex-col gap-2">
                <span className="font-label text-label-md text-text-main">Email công vụ (@smartpark.vn)</span>
                <input
                  type="email"
                  required
                  value={forgotEmail}
                  onChange={(e) => setForgotEmail(e.target.value)}
                  placeholder="ten.nhanvien@smartpark.vn"
                  className="min-h-[44px] w-full rounded-md border border-border-strong bg-surface px-3 text-body-sm"
                />
              </label>
              {forgotSent ? (
                <div className="rounded-md bg-success-bg p-3 text-body-sm text-on-success-bg">
                  Đã gửi liên kết đặt lại mật khẩu và yêu cầu xác nhận 2FA tới email công vụ.
                </div>
              ) : null}
              <div className="flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setForgotOpen(false)}
                  className="min-h-[44px] rounded-md border border-border-strong px-4 py-2 text-label-sm"
                >
                  Đóng
                </button>
                <button
                  type="submit"
                  className="min-h-[44px] rounded-md bg-action-blue px-4 py-2 font-label text-label-sm text-on-action-blue"
                >
                  Gửi yêu cầu
                </button>
              </div>
            </form>
          </div>
        </div>
      ) : null}
    </div>
  );
}
