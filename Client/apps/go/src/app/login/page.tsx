"use client";

// SRS Traceability: U01-U04 (Go Mobile Auth & OTP Login)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { AlertBanner } from "@smartpark/ui";

export default function GoLoginPage() {
  const router = useRouter();
  const [phone, setPhone] = useState("0912345678");
  const [otp, setOtp] = useState("123456");
  const [error, setError] = useState<string | null>(null);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!/^0\d{9}$/.test(phone.trim())) {
      setError("Số điện thoại cần đủ 10 chữ số bắt đầu bằng 0.");
      return;
    }
    if (!/^\d{6}$/.test(otp.trim())) {
      setError("Mã OTP cần đúng 6 chữ số.");
      return;
    }
    setError(null);
    router.push("/");
  }

  return (
    <div className="mx-auto flex min-h-screen max-w-[430px] flex-col justify-center bg-surface-bg p-6">
      <main className="flex flex-col gap-5 rounded-2xl border border-border-default bg-surface p-6 shadow-sm">
        <div className="flex items-center gap-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src="/smartpark-logo.png"
            alt="SmartPark"
            className="h-10 w-10 rounded-lg object-contain ring-1 ring-border-default"
          />
          <div>
            <h1 className="font-title text-card-title text-primary-navy">SmartPark Go</h1>
            <p className="text-label-sm text-text-secondary">Đăng nhập tài khoản tài xế</p>
          </div>
        </div>

        {error ? <AlertBanner tone="error">{error}</AlertBanner> : null}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4" noValidate>
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Số điện thoại</span>
            <input
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              className="min-h-[48px] rounded-lg border border-border-strong px-3.5 font-mono"
            />
          </label>
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Mã xác minh OTP (6 chữ số)</span>
            <input
              type="text"
              inputMode="numeric"
              value={otp}
              onChange={(e) => setOtp(e.target.value)}
              className="min-h-[48px] rounded-lg border border-border-strong px-3.5 text-center font-mono text-mono-lg tracking-widest"
            />
          </label>
          <button
            type="submit"
            className="min-h-[48px] rounded-xl bg-primary-navy font-label text-label-md text-white hover:bg-primary-navy-hover"
          >
            Đăng nhập SmartPark Go
          </button>
        </form>
      </main>
    </div>
  );
}
