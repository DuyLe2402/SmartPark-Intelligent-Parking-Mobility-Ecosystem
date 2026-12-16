"use client";

// SRS Traceability: A00 (Partner Auth & Facility Select — Strict Per-Lot Tenant Isolation)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { ShieldCheck } from "lucide-react";
import { AlertBanner } from "@smartpark/ui";
import { usePartner } from "@/components/PartnerContext";

const DEMO_LOT_ACCOUNTS = [
  { email: "owner.alpha@smartpark.local", label: "Chủ bãi Nguyễn Văn Hùng — Cụm Alpha (Cầu Giấy, Horizon, Nghĩa Đô)" },
  { email: "manager.alpha@smartpark.local", label: "Quản lý Đỗ Quang Huy — Riêng bãi SmartPark Cầu Giấy" },
  { email: "guard.alpha@smartpark.local", label: "Bảo vệ Vũ Văn Dũng — Riêng bãi SmartPark Cầu Giấy" },
  { email: "owner.beta@smartpark.local", label: "Chủ bãi Lê Thị Mai — Cụm Beta (An Phát, Sunrise Garden, Ngõ 68)" },
  { email: "guard.beta@smartpark.local", label: "Bảo vệ Bùi Hữu Phước — Riêng Chung cư Mini An Phát" },
];

export default function PartnerLoginPage() {
  const router = useRouter();
  const { loginWithCredentials } = usePartner();
  const [identifier, setIdentifier] = useState(DEMO_LOT_ACCOUNTS[0]!.email);
  const [password, setPassword] = useState("SmartPark@2026");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!identifier.trim()) {
      setError("Vui lòng nhập email hoặc số điện thoại tài khoản bãi xe.");
      return;
    }
    if (password.trim().length < 6) {
      setError("Mật khẩu cần tối thiểu 6 ký tự.");
      return;
    }
    setError(null);
    setSubmitting(true);
    const res = await loginWithCredentials({ identifier: identifier.trim(), password });
    setSubmitting(false);
    if (!res.ok) {
      setError(res.message);
      return;
    }
    router.push("/");
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-surface-bg p-6">
      <main className="flex w-full max-w-md flex-col gap-6 rounded-2xl border border-border-default bg-surface p-8 shadow-sm">
        <div className="flex items-center gap-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src="/smartpark-logo.png"
            alt="SmartPark"
            className="h-10 w-10 rounded-lg object-contain ring-1 ring-border-default"
          />
          <div>
            <div className="font-title text-card-title text-primary-navy">SmartPark Partner</div>
            <div className="text-label-sm text-text-secondary">Đăng nhập theo phân quyền từng bãi xe</div>
          </div>
        </div>

        {error ? <AlertBanner tone="error">{error}</AlertBanner> : null}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4" noValidate>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md">Chọn nhanh tài khoản theo bãi (Dev)</span>
            <select
              value={DEMO_LOT_ACCOUNTS.some((a) => a.email === identifier) ? identifier : ""}
              onChange={(e) => {
                if (e.target.value) setIdentifier(e.target.value);
              }}
              className="min-h-[48px] rounded-md border border-border-strong bg-surface px-3 text-body-sm"
            >
              {DEMO_LOT_ACCOUNTS.map((acc) => (
                <option key={acc.email} value={acc.email}>
                  {acc.label}
                </option>
              ))}
              <option value="">Tự nhập email tài khoản khác...</option>
            </select>
          </label>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md">Email / Số điện thoại</span>
            <input
              type="text"
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              className="min-h-[48px] rounded-md border border-border-strong px-4 text-body-md"
            />
          </label>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md">Mật khẩu</span>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Nhập mật khẩu"
              className="min-h-[48px] rounded-md border border-border-strong px-4 text-body-md"
            />
          </label>
          <button
            type="submit"
            disabled={submitting}
            className="flex min-h-[48px] items-center justify-center gap-2 rounded-md bg-primary-navy px-5 font-label text-label-lg text-white hover:bg-primary-navy-hover disabled:opacity-60"
          >
            <ShieldCheck className="h-5 w-5" aria-hidden="true" />
            <span>{submitting ? "Đang xác thực..." : "Đăng nhập Partner"}</span>
          </button>
        </form>

        <p className="text-xs text-text-secondary">
          Mỗi tài khoản chỉ nhìn thấy và điều khiển đúng các bãi xe được cấp quyền trong bảng phân quyền{" "}
          <span className="font-mono">user_roles</span>; mọi truy cập chéo bãi đều bị Backend chặn (HTTP 403).
        </p>
      </main>
    </div>
  );
}
