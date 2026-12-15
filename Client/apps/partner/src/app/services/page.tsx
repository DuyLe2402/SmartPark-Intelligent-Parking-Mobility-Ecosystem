"use client";

// SRS Traceability: A09 (Pricing & Fee Preview), A28-A32 (Services & Business)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

interface ServiceItem {
  id: string;
  name: string;
  vehicleType: string;
  price: number;
  validDays: number;
  active: boolean;
}

const INITIAL_SERVICES: ServiceItem[] = [
  { id: "SVC-1", name: "Gửi xe máy theo lượt (06:00–18:00)", vehicleType: "MOTORBIKE", price: 5000, validDays: 1, active: true },
  { id: "SVC-2", name: "Gửi ô tô theo giờ (giờ đầu)", vehicleType: "CAR", price: 25000, validDays: 1, active: true },
  { id: "SVC-3", name: "Vé tháng xe máy cư dân", vehicleType: "MOTORBIKE", price: 120000, validDays: 30, active: true },
  { id: "SVC-4", name: "Rửa xe nhanh trong bãi", vehicleType: "MOTORBIKE", price: 45000, validDays: 30, active: true },
];

export default function PartnerServicesPage() {
  const { role, backendConnected, liveServices, createServiceLive, updateServiceLive } = usePartner();
  const [services, setServices] = useState<ServiceItem[]>(INITIAL_SERVICES);
  const [name, setName] = useState("");
  const [vehicleType, setVehicleType] = useState("MOTORBIKE");
  const [price, setPrice] = useState("150000");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!backendConnected || liveServices.length === 0) return;
    setServices(liveServices);
  }, [backendConnected, liveServices]);

  const canManage = role === "OWNER" || role === "MANAGER";

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    if (!canManage) {
      setNotice({ tone: "error", text: "Bảo vệ không có quyền tạo gói dịch vụ mới." });
      return;
    }
    const numPrice = Number(price);
    if (!name.trim() || !Number.isFinite(numPrice) || numPrice < 0) {
      setNotice({ tone: "error", text: "Vui lòng nhập tên gói dịch vụ và đơn giá hợp lệ." });
      return;
    }
    if (backendConnected) {
      const res = await createServiceLive({ name: name.trim(), vehicleType, price: numPrice, validDays: 30 });
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setName("");
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setServices((prev) => [
      { id: `SVC-${Date.now()}`, name: name.trim(), vehicleType, price: numPrice, validDays: 30, active: true },
      ...prev,
    ]);
    setName("");
    setNotice({ tone: "success", text: "Đã thêm gói dịch vụ mới." });
  }

  async function handleToggle(item: ServiceItem) {
    if (!canManage) {
      setNotice({ tone: "error", text: "Chỉ Chủ bãi hoặc Quản lý mới được bật/tắt biểu phí." });
      return;
    }
    const nextActive = !item.active;
    setServices((prev) => prev.map((s) => (s.id === item.id ? { ...s, active: nextActive } : s)));
    if (backendConnected && !item.id.startsWith("SVC-")) {
      const res = await updateServiceLive(item.id, { active: nextActive });
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setNotice({ tone: "success", text: `Đã ${nextActive ? "kích hoạt" : "tạm dừng"} gói "${item.name}".` });
  }

  async function handleBumpPrice(item: ServiceItem, delta: number) {
    if (!canManage) {
      setNotice({ tone: "error", text: "Chỉ Chủ bãi hoặc Quản lý mới được sửa giá." });
      return;
    }
    const nextPrice = Math.max(0, item.price + delta);
    setServices((prev) => prev.map((s) => (s.id === item.id ? { ...s, price: nextPrice } : s)));
    if (backendConnected && !item.id.startsWith("SVC-")) {
      const res = await updateServiceLive(item.id, { price: nextPrice });
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setNotice({ tone: "success", text: `Đã cập nhật giá gói "${item.name}" thành ${formatVnd(nextPrice)}.` });
  }

  return (
    <PartnerShell title="Dịch vụ, Biểu phí & Kinh doanh">
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-lg border border-border-default bg-surface p-4">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Thêm gói vé tháng / dịch vụ mới
        </h2>
        <form onSubmit={handleCreate} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="flex flex-col gap-1 text-xs lg:col-span-2">
            <span className="font-semibold">Tên gói dịch vụ / biểu phí</span>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="VD: Vé tháng xe điện cư dân"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Loại phương tiện</span>
            <select
              value={vehicleType}
              onChange={(e) => setVehicleType(e.target.value)}
              aria-label="Chọn loại phương tiện gói dịch vụ"
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="MOTORBIKE">Xe máy</option>
              <option value="CAR">Ô tô</option>
              <option value="EBIKE">Xe điện</option>
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Đơn giá (₫)</span>
            <input
              type="number"
              value={price}
              onChange={(e) => setPrice(e.target.value)}
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!canManage}
              className="min-h-[40px] w-full rounded-md bg-action-blue px-3 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50"
            >
              Thêm gói mới
            </button>
          </div>
        </form>
      </section>

      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Dịch vụ / Biểu phí</th>
              <th scope="col" className="px-4 py-3 text-right">Đơn giá</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {services.map((s) => (
              <tr key={s.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-medium">
                  <div>{s.name}</div>
                  <div className="text-xs text-text-secondary">
                    {s.vehicleType === "CAR" ? "Ô tô" : s.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy"} • Hiệu lực {s.validDays} ngày
                  </div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.price)}</td>
                <td className="px-4 py-3">
                  <StatusBadge tone={s.active ? "success" : "neutral"}>
                    {s.active ? "Đang áp dụng" : "Tạm dừng"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  <div className="inline-flex flex-wrap justify-end gap-2">
                    <button
                      type="button"
                      disabled={!canManage}
                      onClick={() => handleBumpPrice(s, 10000)}
                      className="min-h-[36px] rounded-md border border-border-strong px-2.5 text-xs font-semibold hover:bg-surface-subtle disabled:opacity-50"
                    >
                      +10k
                    </button>
                    <button
                      type="button"
                      disabled={!canManage}
                      onClick={() => handleToggle(s)}
                      className="min-h-[36px] rounded-md border border-action-blue px-2.5 text-xs font-semibold text-action-blue hover:bg-primary-tint disabled:opacity-50"
                    >
                      {s.active ? "Tạm dừng" : "Kích hoạt"}
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
