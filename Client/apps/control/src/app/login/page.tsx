"use client";

// SRS Traceability: S01 (Control Auth & 2FA)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { ShieldCheck } from "lucide-react";
import { AlertBanner } from "@smartpark/ui";

export default function ControlLoginPage() {
  const router = useRouter();
  const [email, setEmail] = useState("admin@smartpark.vn");
  const [password, setPassword] = useState("");
  const [otp, setOtp] = useState("");
  const [step, setStep] = useState<"CREDENTIALS" | "OTP">("CREDENTIALS");
  const [error, setError] = useState<string | null>(null);

  function handleCredentials(e: FormEvent) {
    e.preventDefault();
    if (!email.trim() || !email.includes("@")) {
      setError("Vui lòng nhập email quản trị hợp lệ.");
      return;
    }
    if (password.trim().length < 6) {
      setError("Mật khẩu cần tối thiểu 6 ký tự.");
      return;
    }
    setError(null);
    setStep("OTP");
  }

  function handleOtp(e: FormEvent) {
    e.preventDefault();
    if (!/^\d{6}$/.test(otp.trim())) {
      setError("Mã xác thực 2FA phải gồm đúng 6 chữ số.");
      return;
    }
    setError(null);
    router.push("/");
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-surface-bg p-4">
      <main className="w-full max-w-md rounded-2xl border border-border-default bg-surface p-6 shadow-sm md:p-8">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-primary-navy text-brand-yellow">
            <ShieldCheck className="h-6 w-6" aria-hidden="true" />
          </div>
          <div>
            <h1 className="font-title text-xl font-bold text-primary-navy">SmartPark Control</h1>
            <p className="text-xs text-text-secondary">Đăng nhập Quản trị Nền tảng • Bảo mật 2 lớp</p>
          </div>
        </div>

        {error ? (
          <div className="mb-4">
            <AlertBanner tone="error">{error}</AlertBanner>
          </div>
        ) : null}

        {step === "CREDENTIALS" ? (
          <form onSubmit={handleCredentials} className="flex flex-col gap-4" noValidate>
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold text-text-main">Email nội bộ</span>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="min-h-[48px] rounded-md border border-border-strong px-3.5 text-sm focus:border-action-blue focus:outline-none"
                placeholder="admin@smartpark.vn"
              />
            </label>
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold text-text-main">Mật khẩu</span>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="min-h-[48px] rounded-md border border-border-strong px-3.5 text-sm focus:border-action-blue focus:outline-none"
                placeholder="Nhập mật khẩu quản trị"
              />
            </label>
            <button
              type="submit"
              className="mt-2 min-h-[48px] rounded-md bg-action-blue px-4 py-2.5 text-sm font-semibold text-on-action-blue hover:bg-action-blue-hover"
            >
              Tiếp tục xác thực 2FA
            </button>
          </form>
        ) : (
          <form onSubmit={handleOtp} className="flex flex-col gap-4" noValidate>
            <AlertBanner tone="info">
              Nhập mã xác thực gồm 6 chữ số từ ứng dụng bảo mật (bản thử nghiệm chấp nhận 6 chữ số bất kỳ, ví dụ{" "}
              <span className="font-mono">123456</span>).
            </AlertBanner>
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold text-text-main">Mã OTP 2FA (6 chữ số)</span>
              <input
                type="text"
                inputMode="numeric"
                maxLength={6}
                value={otp}
                onChange={(e) => setOtp(e.target.value)}
                className="min-h-[48px] rounded-md border border-border-strong px-3.5 font-mono text-lg tracking-widest focus:border-action-blue focus:outline-none"
                placeholder="123456"
              />
            </label>
            <div className="flex gap-3">
              <button
                type="button"
                onClick={() => setStep("CREDENTIALS")}
                className="min-h-[48px] flex-1 rounded-md border border-border-strong px-4 text-sm font-semibold text-text-main"
              >
                Quay lại
              </button>
              <button
                type="submit"
                className="min-h-[48px] flex-1 rounded-md bg-primary-navy px-4 text-sm font-semibold text-white hover:bg-primary-navy-hover"
              >
                Xác nhận đăng nhập
              </button>
            </div>
          </form>
        )}
      </main>
    </div>
  );
}
