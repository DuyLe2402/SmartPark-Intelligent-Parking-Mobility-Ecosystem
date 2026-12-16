"use client";

// SRS Traceability: U01-U04 (Go Mobile Auth)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { AlertBanner } from "@smartpark/ui";
import { useGo } from "@/components/GoContext";

const DEV_GO_ACCOUNTS = [
  { email: "driver.dev@smartpark.local", label: "Nguyễn Minh An (SP-DRV-0001 • Ví chính + Đang gửi xe)" },
  { email: "driver.lan@smartpark.local", label: "Vũ Thị Lan (SP-DRV-0002 • Hạng Vàng + Trả sau)" },
  { email: "driver.binh@smartpark.local", label: "Trần Thị Bình (SP-DRV-0003 • Tiêu chuẩn)" },
  { email: "driver.tuan@smartpark.local", label: "Phạm Minh Tuấn (SP-DRV-0004 • Ví trả sau quá hạn)" },
];

export default function GoLoginPage() {
  const router = useRouter();
  const { loginWithCredentials } = useGo();
  const [identifier, setIdentifier] = useState("driver.dev@smartpark.local");
  const [password, setPassword] = useState("SmartPark@2026");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!identifier.trim()) {
      setError("Vui lòng nhập email hoặc số điện thoại.");
      return;
    }
    if (password.length < 6) {
      setError("Mật khẩu phải có ít nhất 6 ký tự.");
      return;
    }
    setError(null);
    setSubmitting(true);
    const res = await loginWithCredentials({ identifier, password });
    setSubmitting(false);
    if (!res.ok) {
      setError(res.message);
      return;
    }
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
            <p className="text-label-sm text-text-secondary">Đăng nhập tài khoản tài xế (xác thực thật)</p>
          </div>
        </div>

        {error ? <AlertBanner tone="error">{error}</AlertBanner> : null}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4" noValidate>
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Chọn nhanh tài khoản kiểm thử</span>
            <select
              value={DEV_GO_ACCOUNTS.some((a) => a.email === identifier) ? identifier : ""}
              onChange={(e) => {
                if (e.target.value) setIdentifier(e.target.value);
              }}
              className="min-h-[44px] rounded-lg border border-border-strong bg-surface-bg px-3 text-xs"
            >
              <option value="">-- Nhập thủ công bên dưới --</option>
              {DEV_GO_ACCOUNTS.map((acc) => (
                <option key={acc.email} value={acc.email}>
                  {acc.label}
                </option>
              ))}
            </select>
          </label>

          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Email hoặc Số điện thoại</span>
            <input
              type="text"
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              placeholder="driver.dev@smartpark.local"
              className="min-h-[48px] rounded-lg border border-border-strong px-3.5"
            />
          </label>

          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold">Mật khẩu</span>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="min-h-[48px] rounded-lg border border-border-strong px-3.5"
            />
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="min-h-[48px] rounded-xl bg-primary-navy font-label text-label-md text-white hover:bg-primary-navy-hover disabled:opacity-60"
          >
            {submitting ? "Đang xác thực..." : "Đăng nhập SmartPark Go"}
          </button>
        </form>
      </main>
    </div>
  );
}
