"use client";

// SRS Traceability: A00 (Partner Auth & Facility Select)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { ShieldCheck } from "lucide-react";
import type { PartnerRole } from "@smartpark/ui";
import { AlertBanner } from "@smartpark/ui";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerLoginPage() {
  const router = useRouter();
  const { setRole } = usePartner();
  const [selectedRole, setSelectedRole] = useState<PartnerRole>("OWNER");
  const [phone, setPhone] = useState("0912345678");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (password.trim().length < 6) {
      setError("Mật khẩu cần tối thiểu 6 ký tự.");
      return;
    }
    setError(null);
    setRole(selectedRole);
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
            <div className="text-label-sm text-text-secondary">Đăng nhập Quản trị &amp; Vận hành bãi</div>
          </div>
        </div>

        {error ? <AlertBanner tone="error">{error}</AlertBanner> : null}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4" noValidate>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md">Vai trò làm việc</span>
            <select
              value={selectedRole}
              onChange={(e) => setSelectedRole(e.target.value as PartnerRole)}
              className="min-h-[48px] rounded-md border border-border-strong bg-surface px-4 text-body-sm"
            >
              <option value="OWNER">Chủ bãi xe — Lê Văn Hùng</option>
              <option value="MANAGER">Quản lý bãi — Nguyễn Thị Lan</option>
              <option value="GUARD">Bảo vệ trực cổng — Phạm Tuấn Kiệt</option>
            </select>
          </label>
          <label className="flex flex-col gap-2">
            <span className="font-label text-label-md">Số điện thoại / Email</span>
            <input
              type="text"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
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
            className="flex min-h-[48px] items-center justify-center gap-2 rounded-md bg-primary-navy px-5 font-label text-label-lg text-white hover:bg-primary-navy-hover"
          >
            <ShieldCheck className="h-5 w-5" aria-hidden="true" />
            <span>Đăng nhập Partner</span>
          </button>
        </form>
      </main>
    </div>
  );
}
