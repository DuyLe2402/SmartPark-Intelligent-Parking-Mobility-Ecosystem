"use client";

// SRS Traceability: G01 (Gate Simulator — ALPR, QR, Auto-Pay, Offline Emergency)
import Link from "next/link";
import { useState } from "react";
import { ArrowLeft, Monitor } from "lucide-react";
import { computeAvailableCapacity } from "@smartpark/ui";
import { usePartner } from "@/components/PartnerContext";

export default function GateSimulatorPage() {
  const { currentLot, offlineMode, setOfflineMode, recordVehicleEntry } = usePartner();
  const [plate, setPlate] = useState("29-B1 678.90");
  const [log, setLog] = useState(
    "Sẵn sàng mô phỏng làn cổng. Thanh toán luôn tách biệt với xác nhận xe qua barrier."
  );

  const available = computeAvailableCapacity(currentLot);

  function handleSimEntry() {
    const res = recordVehicleEntry(plate, "Xe máy");
    setLog(res.message);
  }

  return (
    <div className="flex min-h-screen flex-col bg-surface-bg text-text-main">
      <header className="flex flex-wrap items-center justify-between gap-4 bg-primary-navy px-6 py-4 text-on-primary-navy">
        <div className="flex items-center gap-3">
          <Link
            href="/operations"
            aria-label="Quay lại Vận hành"
            className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-lg bg-primary-navy-hover"
          >
            <ArrowLeft className="h-5 w-5" aria-hidden="true" />
          </Link>
          <div>
            <h1 className="font-title text-xl font-bold">Trình giả lập Cổng</h1>
            <p className="text-sm text-white/80">
              {currentLot.name} • Mô phỏng ALPR, QR, Auto-Pay và chế độ khẩn cấp ngoại tuyến
            </p>
          </div>
        </div>
        <Link
          href="/gate/display"
          className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-brand-yellow px-4 font-label text-label-md text-on-brand-yellow"
        >
          <Monitor className="h-4 w-4" aria-hidden="true" />
          <span>Mở Màn hình Cổng</span>
        </Link>
      </header>

      <main className="mx-auto grid w-full max-w-6xl grid-cols-1 gap-6 p-6 lg:grid-cols-2">
        <section className="flex flex-col gap-4 rounded-2xl border border-border-default bg-surface p-6">
          <h2 className="font-title text-section-title">Cấu hình mô phỏng làn cổng</h2>
          <label className="flex flex-col gap-1 text-sm">
            <span className="font-semibold">Biển số nhận diện</span>
            <input
              type="text"
              value={plate}
              onChange={(e) => setPlate(e.target.value)}
              className="min-h-[44px] rounded-lg border border-border-strong px-3 font-mono"
            />
          </label>
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={handleSimEntry}
              className="min-h-[48px] rounded-xl bg-action-blue px-4 font-semibold text-sm text-white"
            >
              Mô phỏng Xe vào
            </button>
            <button
              type="button"
              onClick={() => {
                setOfflineMode(!offlineMode);
                setLog(
                  !offlineMode
                    ? "Đã bật chế độ khẩn cấp Ngoại tuyến: lưu hàng đợi đồng bộ khi có mạng."
                    : "Đã kết nối lại mạng và đồng bộ hàng đợi."
                );
              }}
              className="min-h-[48px] rounded-xl border border-border-strong px-4 font-semibold text-sm"
            >
              {offlineMode ? "Kết nối lại mạng" : "Giả lập mất mạng"}
            </button>
          </div>
        </section>

        <section className="flex flex-col gap-4 rounded-2xl border border-border-default bg-surface p-6">
          <div className="flex items-center justify-between">
            <h2 className="font-title text-section-title">Sức chứa &amp; Kết quả cổng</h2>
            <span
              className={`rounded-full px-3 py-1 text-xs font-semibold ${
                offlineMode
                  ? "bg-warning-bg text-on-warning-bg"
                  : "bg-success-bg text-on-success-bg"
              }`}
            >
              {offlineMode ? "Ngoại tuyến" : "Trực tuyến"}
            </span>
          </div>
          <div className="rounded-xl border border-border-default bg-surface-bg p-4 font-mono text-sm">
            Sức chứa: <strong>{currentLot.capacity}</strong> | Hiện diện:{" "}
            <strong>{currentLot.present}</strong> | Giữ chỗ: <strong>{currentLot.held}</strong> | Còn
            trống: <strong className="text-action-blue">{available}</strong>
          </div>
          <div role="status" className="rounded-xl bg-surface-subtle p-4 text-sm text-text-main">
            {log}
          </div>
        </section>
      </main>
    </div>
  );
}
