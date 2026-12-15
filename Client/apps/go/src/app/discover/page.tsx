"use client";

// SRS Traceability: U05-U07 (Discover Nearby Parking Lots by Capacity)
import Link from "next/link";
import { useState } from "react";
import { MapPin, Search } from "lucide-react";
import { StatusBadge } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

const LOT_TYPE_VI: Record<string, string> = {
  COMMERCIAL: "Thương mại",
  MINI_APARTMENT: "Chung cư mini",
  RESIDENTIAL: "Khu cư dân",
  OFFICE: "Văn phòng",
  PUBLIC: "Công cộng",
  HOUSEHOLD: "Hộ gia đình",
};

export default function GoDiscoverPage() {
  const { publicLots } = useGo();
  const [query, setQuery] = useState("");

  const lots = publicLots.map((l) => ({
    id: l.id,
    name: l.name,
    sub: `${l.address} • ${LOT_TYPE_VI[l.lotType] ?? l.lotType} • Đang gửi ${l.present} / Giữ chỗ ${l.held}`,
    available: l.available,
    capacity: l.capacity,
  }));

  const filtered = lots.filter(
    (l) =>
      l.name.toLowerCase().includes(query.trim().toLowerCase()) ||
      l.sub.toLowerCase().includes(query.trim().toLowerCase())
  );

  return (
    <GoShell headerTitle="Tìm bãi gửi xe" headerSubtitle="Hiển thị sức chứa còn trống thực tế">
      <label className="relative flex items-center">
        <span className="sr-only">Tìm bãi xe theo tên hoặc khu vực</span>
        <Search className="pointer-events-none absolute left-3 h-4 w-4 text-text-secondary" aria-hidden="true" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Tìm bãi xe quanh Cầu Giấy..."
          className="min-h-[48px] w-full rounded-xl border border-border-strong bg-surface pl-10 pr-4 text-body-sm"
        />
      </label>

      <div className="flex flex-col gap-3">
        {filtered.length === 0 ? (
          <p className="rounded-xl border border-border-default bg-surface p-5 text-center text-sm text-text-secondary">
            {publicLots.length === 0
              ? "Đang tải danh sách bãi xe từ PostgreSQL..."
              : "Không tìm thấy bãi xe phù hợp với từ khóa của bạn."}
          </p>
        ) : null}
        {filtered.map((lot) => (
          <article
            key={lot.id}
            className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4"
          >
            <div className="flex items-start justify-between gap-2">
              <div>
                <h2 className="font-title text-card-title text-text-main">{lot.name}</h2>
                <p className="flex items-center gap-1 text-body-sm text-text-secondary">
                  <MapPin className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                  <span>{lot.sub}</span>
                </p>
              </div>
              <StatusBadge tone={lot.available > 10 ? "success" : "warning"}>
                Còn {lot.available}/{lot.capacity}
              </StatusBadge>
            </div>
            <Link
              href="/booking"
              className="flex min-h-[44px] items-center justify-center rounded-lg bg-action-blue font-label text-label-sm text-on-action-blue"
            >
              Đặt chỗ giữ suất
            </Link>
          </article>
        ))}
      </div>
    </GoShell>
  );
}
