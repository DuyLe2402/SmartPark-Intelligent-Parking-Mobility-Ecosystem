"use client";

// SRS Traceability: S03 (Partner Approval), S18-S20 (Partner 360, Onboarding & Suspend)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";
import type { PartnerItem } from "@/lib/mock-data";

export default function ControlPartnersPage() {
  const { role, backendConnected, livePartners, updatePartnerStatusLive, createPartnerLotLive } = useControlRole();
  const [partners, setPartners] = useState<PartnerItem[]>([]);
  const [statusFilter, setStatusFilter] = useState<"ALL" | "ACTIVE" | "PENDING_APPROVAL" | "SUSPENDED">("ALL");
  const [search, setSearch] = useState("");
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [confirmSuspendId, setConfirmSuspendId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  // Create form state
  const [lotName, setLotName] = useState("");
  const [address, setAddress] = useState("");
  const [ownerFullName, setOwnerFullName] = useState("");
  const [ownerEmail, setOwnerEmail] = useState("");
  const [ownerPhone, setOwnerPhone] = useState("");
  const [lotType, setLotType] = useState("COMMERCIAL");
  const [operatingMode, setOperatingMode] = useState("MANUAL");
  const [environment, setEnvironment] = useState("OUTDOOR");
  const [motorbikeCapacity, setMotorbikeCapacity] = useState("80");
  const [carCapacity, setCarCapacity] = useState("20");

  useEffect(() => {
    if (!backendConnected) return;
    setPartners(
      livePartners.map((p) => ({
        id: p.lotId,
        name: p.name,
        ownerName: p.ownerName,
        lotType: p.lotType,
        operatingMode: p.operatingMode === "SEMI_AUTOMATED" ? "SEMI_AUTO" : p.operatingMode,
        status: p.status,
        lotsCount: p.lotsCount,
        monthlyRevenue: p.monthlyRevenue,
      }))
    );
  }, [backendConnected, livePartners]);

  const isAdmin = role === "SYS_ADMIN";

  async function handleCreatePartner(e: FormEvent) {
    e.preventDefault();
    if (!isAdmin) {
      setFeedback({ tone: "error", text: "Chỉ Quản trị hệ thống mới có quyền thêm đối tác & bãi xe mới." });
      return;
    }
    const res = await createPartnerLotLive({
      lotName: lotName.trim(),
      address: address.trim(),
      ownerFullName: ownerFullName.trim(),
      ownerEmail: ownerEmail.trim(),
      ownerPhone: ownerPhone.trim(),
      lotType,
      operatingMode,
      environment,
      motorbikeCapacity: Number(motorbikeCapacity) || 50,
      carCapacity: Number(carCapacity) || 0,
    });
    if (res.ok) {
      setLotName("");
      setAddress("");
      setOwnerFullName("");
      setOwnerEmail("");
      setOwnerPhone("");
      setShowCreateForm(false);
    }
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function approvePartner(id: string) {
    if (!isAdmin) {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được phê duyệt đối tác mới.",
      });
      return;
    }
    const res = await updatePartnerStatusLive(id, "ACTIVE");
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function confirmSuspend() {
    if (!confirmSuspendId) return;
    if (!isAdmin) {
      setFeedback({
        tone: "error",
        text: "Không có quyền thực hiện: Chỉ Quản trị hệ thống mới được tạm ngưng đối tác.",
      });
      setConfirmSuspendId(null);
      return;
    }
    const targetId = confirmSuspendId;
    setConfirmSuspendId(null);
    const res = await updatePartnerStatusLive(targetId, "SUSPENDED");
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  const q = search.trim().toLowerCase();
  const filtered = partners.filter((p) => {
    const matchStatus = statusFilter === "ALL" || p.status === statusFilter;
    const matchQ = !q || p.name.toLowerCase().includes(q) || p.ownerName.toLowerCase().includes(q);
    return matchStatus && matchQ;
  });

  return (
    <ControlShell
      title="Quản lý đối tác & Phê duyệt bãi xe"
      subtitle="Tiếp nhận đối tác mới, phê duyệt hồ sơ đăng ký và quản trị trạng thái hợp tác"
      actions={
        <button
          type="button"
          disabled={!isAdmin}
          onClick={() => setShowCreateForm((v) => !v)}
          className="min-h-[40px] rounded-md bg-action-blue px-4 text-xs font-semibold text-white hover:bg-action-blue-hover disabled:opacity-50"
        >
          {showCreateForm ? "Đóng biểu mẫu" : "+ Thêm đối tác / Bãi xe"}
        </button>
      }
    >
      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      {showCreateForm ? (
        <section className="rounded-xl border border-border-default bg-surface p-5">
          <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
            Đăng ký đối tác &amp; Khởi tạo bãi xe mới
          </h2>
          <form onSubmit={handleCreatePartner} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Tên bãi xe *</span>
              <input
                type="text"
                required
                value={lotName}
                onChange={(e) => setLotName(e.target.value)}
                placeholder="Bãi xe SmartPark Mỹ Đình"
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs lg:col-span-2">
              <span className="font-semibold">Địa chỉ</span>
              <input
                type="text"
                value={address}
                onChange={(e) => setAddress(e.target.value)}
                placeholder="Số 18 Lê Đức Thọ, Nam Từ Liêm, Hà Nội"
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Loại hình bãi</span>
              <select
                value={lotType}
                onChange={(e) => setLotType(e.target.value)}
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="COMMERCIAL">Thương mại</option>
                <option value="HOUSEHOLD">Hộ gia đình</option>
                <option value="MINI_APARTMENT">Chung cư mini</option>
                <option value="RESIDENTIAL">Chung cư / Cư dân</option>
                <option value="OFFICE">Văn phòng</option>
                <option value="PUBLIC">Công cộng</option>
              </select>
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Tên chủ bãi</span>
              <input
                type="text"
                value={ownerFullName}
                onChange={(e) => setOwnerFullName(e.target.value)}
                placeholder="Nguyễn Văn Mới"
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Email chủ bãi *</span>
              <input
                type="email"
                required
                value={ownerEmail}
                onChange={(e) => setOwnerEmail(e.target.value)}
                placeholder="owner.new@smartpark.local"
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Số điện thoại *</span>
              <input
                type="text"
                required
                value={ownerPhone}
                onChange={(e) => setOwnerPhone(e.target.value)}
                placeholder="0912345678"
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Chế độ vận hành</span>
              <select
                value={operatingMode}
                onChange={(e) => setOperatingMode(e.target.value)}
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="MANUAL">Thủ công</option>
                <option value="SEMI_AUTOMATED">Bán tự động</option>
                <option value="AUTOMATED">Tự động</option>
              </select>
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Môi trường bãi</span>
              <select
                value={environment}
                onChange={(e) => setEnvironment(e.target.value)}
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="OUTDOOR">Ngoài trời</option>
                <option value="INDOOR">Trong nhà / Hầm</option>
              </select>
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Sức chứa xe máy</span>
              <input
                type="number"
                min={10}
                value={motorbikeCapacity}
                onChange={(e) => setMotorbikeCapacity(e.target.value)}
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="flex flex-col gap-1 text-xs">
              <span className="font-semibold">Sức chứa ô tô</span>
              <input
                type="number"
                min={0}
                value={carCapacity}
                onChange={(e) => setCarCapacity(e.target.value)}
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <div className="flex items-end">
              <button
                type="submit"
                className="min-h-[40px] w-full rounded-md bg-primary-navy px-4 text-xs font-semibold text-white"
              >
                Lưu &amp; Kích hoạt bãi mới
              </button>
            </div>
          </form>
        </section>
      ) : null}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex flex-wrap gap-1 rounded-lg border border-border-default bg-surface p-1">
          {(
            [
              ["ALL", `Tất cả (${partners.length})`],
              ["ACTIVE", "Đang hoạt động"],
              ["PENDING_APPROVAL", "Chờ duyệt"],
              ["SUSPENDED", "Tạm ngưng"],
            ] as const
          ).map(([val, label]) => (
            <button
              key={val}
              type="button"
              onClick={() => setStatusFilter(val)}
              className={`min-h-[36px] rounded-md px-3 text-xs font-semibold ${
                statusFilter === val ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Tìm theo tên bãi xe hoặc chủ bãi..."
          className="min-h-[40px] w-72 rounded-md border border-border-strong bg-surface px-3 text-sm"
        />
      </div>

      <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Đối tác / Chủ bãi</th>
              <th scope="col" className="px-4 py-3">Loại bãi &amp; Vận hành</th>
              <th scope="col" className="px-4 py-3 text-right">Số bãi</th>
              <th scope="col" className="px-4 py-3 text-right">Doanh thu tháng</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {filtered.map((p) => (
              <tr key={p.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3">
                  <div className="font-semibold text-text-main">{p.name}</div>
                  <div className="font-mono text-xs text-text-secondary">
                    {p.id.slice(0, 8).toUpperCase()} • {p.ownerName}
                  </div>
                </td>
                <td className="px-4 py-3 text-xs">
                  <div className="font-semibold">{p.lotType}</div>
                  <div className="text-text-secondary">{p.operatingMode}</div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{p.lotsCount}</td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(p.monthlyRevenue)}</td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={
                      p.status === "ACTIVE"
                        ? "success"
                        : p.status === "PENDING_APPROVAL"
                          ? "warning"
                          : "error"
                    }
                  >
                    {p.status === "ACTIVE"
                      ? "Đang hoạt động"
                      : p.status === "PENDING_APPROVAL"
                        ? "Chờ duyệt"
                        : "Tạm ngưng"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {p.status === "PENDING_APPROVAL" ? (
                    <button
                      type="button"
                      onClick={() => approvePartner(p.id)}
                      className="min-h-[38px] rounded-md bg-action-blue px-3 py-1.5 text-xs font-semibold text-white hover:bg-action-blue-hover"
                    >
                      Phê duyệt
                    </button>
                  ) : p.status === "ACTIVE" ? (
                    <button
                      type="button"
                      onClick={() => setConfirmSuspendId(p.id)}
                      className="min-h-[38px] rounded-md border border-error px-3 py-1.5 text-xs font-semibold text-error hover:bg-error-bg"
                    >
                      Tạm ngưng
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => approvePartner(p.id)}
                      className="min-h-[38px] rounded-md border border-action-blue px-3 py-1.5 text-xs font-semibold text-action-blue hover:bg-primary-tint"
                    >
                      Kích hoạt lại
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      {confirmSuspendId ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="suspend-confirm-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
        >
          <div className="w-full max-w-md rounded-2xl border border-border-default bg-surface p-6 shadow-xl">
            <h2 id="suspend-confirm-title" className="font-title text-lg font-bold text-error">
              Xác nhận tạm ngưng đối tác
            </h2>
            <p className="mt-2 text-sm text-text-secondary">
              Đối tác <strong className="font-mono text-text-main">{confirmSuspendId}</strong> sẽ ngừng nhận
              đặt chỗ mới và thao tác được lưu vào nhật ký kiểm toán hệ thống.
            </p>
            <div className="mt-5 flex justify-end gap-3">
              <button
                type="button"
                onClick={() => setConfirmSuspendId(null)}
                className="min-h-[44px] rounded-md border border-border-strong px-4 text-sm font-semibold text-text-main"
              >
                Hủy
              </button>
              <button
                type="button"
                onClick={confirmSuspend}
                className="min-h-[44px] rounded-md bg-error px-4 text-sm font-semibold text-white"
              >
                Xác nhận tạm ngưng
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </ControlShell>
  );
}
