"use client";

// SRS Traceability: S04 (Customer Directory), S10 (Vehicle KYC Approval)
import { useEffect, useState } from "react";
import { AlertBanner, KpiCard, StatusBadge, formatVnd } from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";

interface KycVehicleItem {
  id: string;
  smartId: string;
  owner: string;
  plate: string;
  vehicleType: string;
  status: "PENDING" | "APPROVED" | "REJECTED";
}

export default function ControlCustomersPage() {
  const {
    role,
    backendConnected,
    liveCustomers,
    liveKycVehicles,
    reviewKycVehicleLive,
    updateCustomerStatusLive,
  } = useControlRole();

  const [tab, setTab] = useState<"customers" | "kyc">("customers");
  const [search, setSearch] = useState("");
  const [kycFilter, setKycFilter] = useState<"ALL" | "PENDING" | "APPROVED" | "REJECTED">("ALL");
  const [items, setItems] = useState<KycVehicleItem[]>([]);
  const [msg, setMsg] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!backendConnected) return;
    setItems(
      liveKycVehicles.map((v) => ({
        id: v.vehicleId,
        smartId: v.smartId,
        owner: v.ownerName,
        plate: v.plate,
        vehicleType: v.vehicleType === "CAR" ? "Ô tô" : v.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy",
        status: v.status,
      }))
    );
  }, [backendConnected, liveKycVehicles]);

  const canManage = role === "SYS_ADMIN" || role === "SYS_SUPPORT";
  const q = search.trim().toLowerCase();

  const filteredCustomers = liveCustomers.filter(
    (c) =>
      !q ||
      c.fullName.toLowerCase().includes(q) ||
      c.smartId.toLowerCase().includes(q) ||
      c.email.toLowerCase().includes(q) ||
      c.phone.toLowerCase().includes(q)
  );

  const filteredKyc = items.filter((item) => {
    const matchStatus = kycFilter === "ALL" || item.status === kycFilter;
    const matchQ =
      !q ||
      item.plate.toLowerCase().includes(q) ||
      item.owner.toLowerCase().includes(q) ||
      item.smartId.toLowerCase().includes(q);
    return matchStatus && matchQ;
  });

  async function decideKyc(id: string, next: "APPROVED" | "REJECTED") {
    if (!canManage) {
      setMsg({ tone: "error", text: "Không có quyền thực hiện: Kế toán nền tảng không được duyệt hồ sơ phương tiện." });
      return;
    }
    const res = await reviewKycVehicleLive(id, next);
    setMsg({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function toggleCustomerStatus(userId: string, currentStatus: string) {
    if (!canManage) {
      setMsg({ tone: "error", text: "Chỉ Quản trị hệ thống hoặc CSKH mới được khóa/mở tài khoản khách hàng." });
      return;
    }
    const next = currentStatus === "ACTIVE" ? "SUSPENDED" : "ACTIVE";
    const res = await updateCustomerStatusLive(userId, next);
    setMsg({ tone: res.ok ? "success" : "error", text: res.message });
  }

  const pendingCount = items.filter((i) => i.status === "PENDING").length;
  const suspendedUsers = liveCustomers.filter((c) => c.status !== "ACTIVE").length;

  return (
    <ControlShell
      title="Người dùng & Duyệt hồ sơ phương tiện"
      subtitle="Quản lý danh bạ khách hàng, trạng thái tài khoản và phê duyệt giấy đăng ký xe tập trung"
    >
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-4">
        <KpiCard label="Tổng tài khoản khách hàng" value={String(liveCustomers.length)} tone="blue" />
        <KpiCard label="Tài khoản đang tạm khóa" value={String(suspendedUsers)} tone={suspendedUsers > 0 ? "warning" : "success"} />
        <KpiCard label="Tổng phương tiện đã đăng ký" value={String(items.length)} tone="default" />
        <KpiCard label="Hồ sơ KYC chờ duyệt" value={String(pendingCount)} tone={pendingCount > 0 ? "warning" : "success"} />
      </section>

      {msg ? <AlertBanner tone={msg.tone}>{msg.text}</AlertBanner> : null}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-lg border border-border-default bg-surface p-1">
          <button
            type="button"
            onClick={() => setTab("customers")}
            className={`min-h-[38px] rounded-md px-4 text-xs font-semibold ${
              tab === "customers" ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
            }`}
          >
            Danh bạ người dùng ({liveCustomers.length})
          </button>
          <button
            type="button"
            onClick={() => setTab("kyc")}
            className={`min-h-[38px] rounded-md px-4 text-xs font-semibold ${
              tab === "kyc" ? "bg-primary-navy text-white" : "text-text-secondary hover:bg-surface-bg"
            }`}
          >
            Duyệt KYC phương tiện ({pendingCount} chờ)
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {tab === "kyc" ? (
            <select
              aria-label="Lọc trạng thái KYC"
              value={kycFilter}
              onChange={(e) => setKycFilter(e.target.value as typeof kycFilter)}
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-xs font-semibold"
            >
              <option value="ALL">Tất cả trạng thái</option>
              <option value="PENDING">Chờ duyệt</option>
              <option value="APPROVED">Đã duyệt</option>
              <option value="REJECTED">Từ chối</option>
            </select>
          ) : null}
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Tìm theo SmartID, tên, biển số, email..."
            className="min-h-[40px] w-72 rounded-md border border-border-strong bg-surface px-3 text-sm"
          />
        </div>
      </div>

      {tab === "customers" ? (
        <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                <th scope="col" className="px-4 py-3">Khách hàng / SmartID</th>
                <th scope="col" className="px-4 py-3">Liên hệ</th>
                <th scope="col" className="px-4 py-3 text-center">Số xe</th>
                <th scope="col" className="px-4 py-3 text-right">Ví chính</th>
                <th scope="col" className="px-4 py-3 text-right">Dư nợ trả sau</th>
                <th scope="col" className="px-4 py-3">Trạng thái</th>
                <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {filteredCustomers.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-4 py-8 text-center text-sm text-text-secondary">
                    Không có khách hàng nào khớp điều kiện lọc.
                  </td>
                </tr>
              ) : null}
              {filteredCustomers.map((c) => (
                <tr key={c.userId} className="hover:bg-surface-bg">
                  <td className="px-4 py-3">
                    <div className="font-semibold text-text-main">{c.fullName}</div>
                    <div className="font-mono text-xs text-text-secondary">{c.smartId}</div>
                  </td>
                  <td className="px-4 py-3 text-xs text-text-secondary">
                    <div>{c.email}</div>
                    <div className="font-mono">{c.phone}</div>
                  </td>
                  <td className="px-4 py-3 text-center font-mono font-semibold">{c.vehicleCount}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(c.mainBalance)}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">
                    <span className={c.creditUsed > 0 ? "font-semibold text-warning-text" : "text-text-secondary"}>
                      {formatVnd(c.creditUsed)}
                    </span>
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge tone={c.status === "ACTIVE" ? "success" : "error"}>
                      {c.status === "ACTIVE" ? "Đang hoạt động" : "Tạm khóa"}
                    </StatusBadge>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      disabled={!canManage}
                      onClick={() => toggleCustomerStatus(c.userId, c.status)}
                      className={`min-h-[36px] rounded-md px-3 text-xs font-semibold disabled:opacity-50 ${
                        c.status === "ACTIVE"
                          ? "border border-error text-error hover:bg-error-bg"
                          : "bg-success text-white"
                      }`}
                    >
                      {c.status === "ACTIVE" ? "Tạm khóa" : "Mở khóa"}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      ) : (
        <section className="overflow-x-auto rounded-xl border border-border-default bg-surface">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                <th scope="col" className="px-4 py-3">Mã hồ sơ / SmartID</th>
                <th scope="col" className="px-4 py-3">Chủ xe</th>
                <th scope="col" className="px-4 py-3">Biển số &amp; Loại xe</th>
                <th scope="col" className="px-4 py-3">Trạng thái</th>
                <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-default">
              {filteredKyc.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-sm text-text-secondary">
                    Không có hồ sơ phương tiện nào khớp bộ lọc.
                  </td>
                </tr>
              ) : null}
              {filteredKyc.map((item) => (
                <tr key={item.id} className="hover:bg-surface-bg">
                  <td className="px-4 py-3 font-mono text-xs">
                    <div className="font-semibold text-primary-navy">{item.id.slice(0, 8).toUpperCase()}</div>
                    <div className="text-text-secondary">{item.smartId}</div>
                  </td>
                  <td className="px-4 py-3 font-medium">{item.owner}</td>
                  <td className="px-4 py-3">
                    <div className="font-mono font-semibold">{item.plate}</div>
                    <div className="text-xs text-text-secondary">{item.vehicleType}</div>
                  </td>
                  <td className="px-4 py-3">
                    <StatusBadge
                      tone={item.status === "APPROVED" ? "success" : item.status === "REJECTED" ? "error" : "warning"}
                    >
                      {item.status === "APPROVED" ? "Đã duyệt" : item.status === "REJECTED" ? "Từ chối" : "Chờ duyệt"}
                    </StatusBadge>
                  </td>
                  <td className="px-4 py-3 text-right">
                    {item.status === "PENDING" ? (
                      <div className="inline-flex gap-2">
                        <button
                          type="button"
                          onClick={() => decideKyc(item.id, "APPROVED")}
                          className="min-h-[38px] rounded-md bg-action-blue px-3 py-1.5 text-xs font-semibold text-white"
                        >
                          Duyệt hồ sơ
                        </button>
                        <button
                          type="button"
                          onClick={() => decideKyc(item.id, "REJECTED")}
                          className="min-h-[38px] rounded-md border border-error px-3 py-1.5 text-xs font-semibold text-error"
                        >
                          Từ chối
                        </button>
                      </div>
                    ) : (
                      <span className="text-xs text-text-secondary">Hoàn tất</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </ControlShell>
  );
}
