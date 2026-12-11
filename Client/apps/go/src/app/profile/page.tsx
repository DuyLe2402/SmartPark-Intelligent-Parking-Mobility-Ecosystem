"use client";

// SRS Traceability: U23 (Family Sharing), U30-U41 (Profile, Vehicles, Monthly Pass, Residential Visitors)
import Link from "next/link";
import { LogOut } from "lucide-react";
import { StatusBadge } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";

export default function GoProfilePage() {
  return (
    <GoShell headerTitle="Cá nhân & Phương tiện" headerSubtitle="Nguyễn Minh An • SP-849201">
      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Phương tiện đã đăng ký</h2>
        <div className="flex items-center justify-between rounded-lg bg-surface-bg p-3">
          <div>
            <div className="font-mono font-semibold text-primary-navy">29-B1 123.45</div>
            <div className="text-xs text-text-secondary">Xe máy • Vé tháng Chung cư An Phát</div>
          </div>
          <StatusBadge tone="success">Đã xác minh</StatusBadge>
        </div>
      </section>

      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Nhóm gia đình &amp; Cư dân</h2>
        <div className="flex items-center justify-between text-body-sm">
          <span>Chia sẻ xe &amp; ủy quyền lấy xe</span>
          <StatusBadge tone="info">2 thành viên</StatusBadge>
        </div>
        <div className="flex items-center justify-between text-body-sm">
          <span>Đăng ký khách thăm cư dân</span>
          <StatusBadge tone="neutral">Phòng P.302</StatusBadge>
        </div>
      </section>

      <Link
        href="/login"
        className="flex min-h-[48px] items-center justify-center gap-2 rounded-xl border border-error text-label-md font-semibold text-error"
      >
        <LogOut className="h-4 w-4" aria-hidden="true" />
        <span>Đăng xuất tài khoản</span>
      </Link>
    </GoShell>
  );
}
