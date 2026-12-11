"use client";

// SRS Traceability: U05-U07 (Discover Nearby Parking Lots by Capacity)
import Link from "next/link";
import { useState } from "react";
import { MapPin, Search } from "lucide-react";
import { StatusBadge } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";

const NEARBY_LOTS = [
  { id: "LOT-CG01", name: "SmartPark Cầu Giấy", dist: "350m", available: 24, capacity: 120, price: "5.000 ₫/lượt", group: "Thương mại" },
  { id: "LOT-AP01", name: "Chung cư mini An Phát", dist: "650m", available: 8, capacity: 40, price: "5.000 ₫/lượt", group: "Cư dân" },
  { id: "LOT-PB01", name: "Bãi Công viên Nghĩa Đô", dist: "1,1km", available: 75, capacity: 180, price: "4.000 ₫/lượt", group: "Công cộng" },
];

export default function GoDiscoverPage() {
  const [query, setQuery] = useState("");
  const filtered = NEARBY_LOTS.filter((l) =>
    l.name.toLowerCase().includes(query.trim().toLowerCase())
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
        {filtered.map((lot) => (
          <article
            key={lot.id}
            className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4"
          >
            <div className="flex items-start justify-between gap-2">
              <div>
                <h2 className="font-title text-card-title text-text-main">{lot.name}</h2>
                <p className="flex items-center gap-1 text-body-sm text-text-secondary">
                  <MapPin className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>
                    Cách {lot.dist} • {lot.group} • {lot.price}
                  </span>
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
