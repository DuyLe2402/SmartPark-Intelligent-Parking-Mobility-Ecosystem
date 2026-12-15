"use client";

// SRS Traceability: A02 (Facility Info & Gate Config), A36-A42 (Settings & Capability Setup), V31-01, BE-04, BR31-09
import { useEffect, useState } from "react";
import { AlertBanner, CapacityBar, StatusBadge } from "@smartpark/ui";
import { CheckCircle2, History, Info, ShieldAlert, Sliders } from "lucide-react";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner, type PartnerLot } from "@/components/PartnerContext";

type CapabilityKey =
  | "MANUAL_ENTRY"
  | "QR_SCAN"
  | "PHOTO_CAPTURE"
  | "RESIDENT_MANAGEMENT"
  | "MONTHLY_PASS"
  | "GUEST_PARKING"
  | "CASH_PAYMENT"
  | "WALLET_PAYMENT"
  | "RESERVATION"
  | "SHIFT_MANAGEMENT"
  | "MULTI_GATE"
  | "ALPR"
  | "AUTO_BARRIER";

type UiPresetOption = "LITE" | "STANDARD" | "ADVANCED";

interface CapabilityMeta {
  key: CapabilityKey;
  label: string;
  description: string;
  group: "Cổng & Kiểm soát" | "Khách hàng & Cư dân" | "Thanh toán & Thiết bị";
}

interface LotGovernanceState {
  configVersion: number;
  uiPreset: UiPresetOption;
  operatingMode: PartnerLot["mode"];
  capabilities: Record<CapabilityKey, boolean>;
}

interface ConfigAuditItem {
  id: string;
  timestamp: string;
  lotName: string;
  version: number;
  actor: string;
  reason: string;
  summary: string;
}

const CAPABILITY_CATALOG: CapabilityMeta[] = [
  {
    key: "MANUAL_ENTRY",
    label: "Ghi nhận vào/ra thủ công",
    description: "Cho phép nhân viên nhập biển số trực tiếp tại cổng không cần cảm biến",
    group: "Cổng & Kiểm soát",
  },
  {
    key: "QR_SCAN",
    label: "Quét mã QR / SmartID",
    description: "Quét mã QR động từ ứng dụng khách hàng hoặc phiếu gửi xe",
    group: "Cổng & Kiểm soát",
  },
  {
    key: "PHOTO_CAPTURE",
    label: "Chụp ảnh bằng chứng vào/ra",
    description: "Lưu ảnh xe và biển số khi đối soát vào/ra và giải quyết ngoại lệ",
    group: "Cổng & Kiểm soát",
  },
  {
    key: "MULTI_GATE",
    label: "Vận hành nhiều làn cổng",
    description: "Quản lý tách biệt nhiều cổng vào/ra đồng thời cho bãi quy mô lớn",
    group: "Cổng & Kiểm soát",
  },
  {
    key: "RESIDENT_MANAGEMENT",
    label: "Quản lý cư dân & Hộ gia đình",
    description: "Duyệt liên kết căn hộ, định mức xe miễn phí và danh sách cư dân",
    group: "Khách hàng & Cư dân",
  },
  {
    key: "MONTHLY_PASS",
    label: "Vé tháng & Gia hạn định kỳ",
    description: "Phát hành gói vé tháng theo loại phương tiện và nhắc hạn tự động",
    group: "Khách hàng & Cư dân",
  },
  {
    key: "GUEST_PARKING",
    label: "Đón khách vãng lai",
    description: "Cho phép khách chưa có tài khoản gửi xe bằng mã QR giấy hoặc biển số",
    group: "Khách hàng & Cư dân",
  },
  {
    key: "RESERVATION",
    label: "Đặt chỗ trước theo sức chứa",
    description: "Giữ suất theo hạn mức đặt trước khi bãi còn chỗ trống khả dụng",
    group: "Khách hàng & Cư dân",
  },
  {
    key: "SHIFT_MANAGEMENT",
    label: "Bàn giao ca & Đối soát quỹ ca",
    description: "Mở ca, chốt tiền mặt cuối ca và kiểm tra chênh lệch giao ca",
    group: "Khách hàng & Cư dân",
  },
  {
    key: "CASH_PAYMENT",
    label: "Thu phí tiền mặt tại cổng",
    description: "Ghi nhận thu tiền mặt có làm tròn theo bước giá và sổ quỹ ca",
    group: "Thanh toán & Thiết bị",
  },
  {
    key: "WALLET_PAYMENT",
    label: "Thanh toán Ví SmartPark / QR chuyển khoản",
    description: "Trừ phí không tiền mặt tự động hoặc quét mã thanh toán nhanh",
    group: "Thanh toán & Thiết bị",
  },
  {
    key: "ALPR",
    label: "Nhận diện biển số tự động (ALPR)",
    description: "Kết nối camera đọc biển số tự động, hỗ trợ dự phòng thủ công khi lỗi",
    group: "Thanh toán & Thiết bị",
  },
  {
    key: "AUTO_BARRIER",
    label: "Điều khiển barrier tự động",
    description: "Mở cần chắn tự động sau khi hoàn tất xác thực vào hoặc thanh toán ra",
    group: "Thanh toán & Thiết bị",
  },
];

const CAPABILITY_GROUPS: CapabilityMeta["group"][] = [
  "Cổng & Kiểm soát",
  "Khách hàng & Cư dân",
  "Thanh toán & Thiết bị",
];

const INITIAL_GOVERNANCE_BY_LOT: Record<string, LotGovernanceState> = {
  "LOT-CG01": {
    configVersion: 3,
    uiPreset: "STANDARD",
    operatingMode: "Tự động",
    capabilities: {
      MANUAL_ENTRY: true,
      QR_SCAN: true,
      PHOTO_CAPTURE: true,
      RESIDENT_MANAGEMENT: false,
      MONTHLY_PASS: true,
      GUEST_PARKING: true,
      CASH_PAYMENT: true,
      WALLET_PAYMENT: true,
      RESERVATION: true,
      SHIFT_MANAGEMENT: true,
      MULTI_GATE: true,
      ALPR: true,
      AUTO_BARRIER: true,
    },
  },
  "LOT-AP01": {
    configVersion: 2,
    uiPreset: "LITE",
    operatingMode: "Thủ công",
    capabilities: {
      MANUAL_ENTRY: true,
      QR_SCAN: true,
      PHOTO_CAPTURE: true,
      RESIDENT_MANAGEMENT: true,
      MONTHLY_PASS: true,
      GUEST_PARKING: true,
      CASH_PAYMENT: true,
      WALLET_PAYMENT: true,
      RESERVATION: false,
      SHIFT_MANAGEMENT: false,
      MULTI_GATE: false,
      ALPR: false,
      AUTO_BARRIER: false,
    },
  },
};

const INITIAL_HISTORY: ConfigAuditItem[] = [
  {
    id: "CFG-102",
    timestamp: "10/12 08:05",
    lotName: "SmartPark Cầu Giấy",
    version: 3,
    actor: "Chủ bãi",
    reason: "Bật đặt chỗ trước và chụp ảnh bằng chứng cho giờ cao điểm",
    summary: "Chế độ: Tự động • Giao diện: Tiêu chuẩn • 12/13 khả năng bật",
  },
  {
    id: "CFG-101",
    timestamp: "09/12 17:30",
    lotName: "Chung cư mini An Phát",
    version: 2,
    actor: "Chủ bãi",
    reason: "Bật quản lý cư dân và giữ giao diện tinh gọn cho bảo vệ trực ca",
    summary: "Chế độ: Thủ công • Giao diện: Tinh gọn • 8/13 khả năng bật",
  },
];

const PRESET_LABELS: Record<UiPresetOption, string> = {
  LITE: "Tinh gọn (ưu tiên thao tác nhanh)",
  STANDARD: "Tiêu chuẩn (đầy đủ nghiệp vụ bãi)",
  ADVANCED: "Nâng cao (nhiều cổng & thiết bị tự động)",
};

export default function PartnerSettingsPage() {
  const {
    currentLot,
    role,
    backendConnected,
    liveCapabilities,
    updateLotOperatingMode,
    updateCapabilitiesLive,
  } = usePartner();
  const [governanceByLot, setGovernanceByLot] = useState<Record<string, LotGovernanceState>>(
    INITIAL_GOVERNANCE_BY_LOT
  );

  useEffect(() => {
    if (!backendConnected || !liveCapabilities) return;
    const capMap = {} as Record<CapabilityKey, boolean>;
    for (const item of CAPABILITY_CATALOG) {
      const found = liveCapabilities.capabilities.find((c) => c.capability === item.key);
      capMap[item.key] = Boolean(found?.enabled);
    }
    const modeVi: PartnerLot["mode"] =
      liveCapabilities.operatingMode === "AUTOMATED"
        ? "Tự động"
        : liveCapabilities.operatingMode === "SEMI_AUTOMATED"
          ? "Bán tự động"
          : "Thủ công";
    setGovernanceByLot((prev) => ({
      ...prev,
      [liveCapabilities.lotId]: {
        configVersion: liveCapabilities.configVersion,
        uiPreset: liveCapabilities.uiPreset,
        operatingMode: modeVi,
        capabilities: capMap,
      },
    }));
  }, [backendConnected, liveCapabilities]);

  const savedConfig = governanceByLot[currentLot.id] ?? INITIAL_GOVERNANCE_BY_LOT["LOT-CG01"]!;

  const [draftMode, setDraftMode] = useState<PartnerLot["mode"]>(savedConfig.operatingMode);
  const [draftPreset, setDraftPreset] = useState<UiPresetOption>(savedConfig.uiPreset);
  const [draftCapabilities, setDraftCapabilities] = useState<Record<CapabilityKey, boolean>>(
    savedConfig.capabilities
  );
  const [reason, setReason] = useState("");
  const [feedback, setFeedback] = useState<{ tone: "success" | "error" | "info"; text: string } | null>(
    null
  );
  const [history, setHistory] = useState<ConfigAuditItem[]>(INITIAL_HISTORY);

  useEffect(() => {
    const latest = governanceByLot[currentLot.id] ?? INITIAL_GOVERNANCE_BY_LOT["LOT-CG01"]!;
    setDraftMode(latest.operatingMode);
    setDraftPreset(latest.uiPreset);
    setDraftCapabilities(latest.capabilities);
    setReason("");
    setFeedback(null);
  }, [currentLot.id, governanceByLot]);

  const canEdit = role === "OWNER";
  const enabledCount = CAPABILITY_CATALOG.filter((item) => draftCapabilities[item.key]).length;

  function toggleCapability(key: CapabilityKey) {
    if (!canEdit) return;
    setDraftCapabilities((prev) => ({
      ...prev,
      [key]: !prev[key],
    }));
    setFeedback(null);
  }

  function handleResetDraft() {
    setDraftMode(savedConfig.operatingMode);
    setDraftPreset(savedConfig.uiPreset);
    setDraftCapabilities(savedConfig.capabilities);
    setReason("");
    setFeedback({
      tone: "info",
      text: `Đã tải lại cấu hình mới nhất của bãi (phiên bản v${savedConfig.configVersion}).`,
    });
  }

  async function handleSaveConfiguration() {
    if (!canEdit) {
      setFeedback({
        tone: "error",
        text: "Chỉ Chủ bãi mới có quyền lưu thay đổi mô hình và khả năng vận hành.",
      });
      return;
    }

    const trimmedReason = reason.trim();
    if (trimmedReason.length < 5) {
      setFeedback({
        tone: "error",
        text: "Vui lòng nhập lý do thay đổi cấu hình tối thiểu 5 ký tự để ghi nhật ký kiểm toán.",
      });
      return;
    }

    if (backendConnected && liveCapabilities) {
      const liveRes = await updateCapabilitiesLive({
        operatingMode: draftMode,
        uiPreset: draftPreset,
        capabilities: { ...draftCapabilities },
        reason: trimmedReason,
      });
      if (!liveRes.ok) {
        setFeedback({ tone: "error", text: liveRes.message });
        return;
      }
      const nextVersion = liveRes.newVersion ?? savedConfig.configVersion + 1;
      const nextEnabledCount = CAPABILITY_CATALOG.filter((c) => draftCapabilities[c.key]).length;
      setHistory((prev) => [
        {
          id: `CFG-${103 + prev.length}`,
          timestamp: "Hôm nay • Vừa lưu",
          lotName: currentLot.name,
          version: nextVersion,
          actor: "Chủ bãi",
          reason: trimmedReason,
          summary: `Chế độ: ${draftMode} • Giao diện: ${
            draftPreset === "LITE" ? "Tinh gọn" : draftPreset === "STANDARD" ? "Tiêu chuẩn" : "Nâng cao"
          } • ${nextEnabledCount}/${CAPABILITY_CATALOG.length} khả năng bật`,
        },
        ...prev,
      ]);
      setReason("");
      setFeedback({ tone: "success", text: liveRes.message });
      return;
    }

    const nextVersion = savedConfig.configVersion + 1;
    const nextState: LotGovernanceState = {
      configVersion: nextVersion,
      uiPreset: draftPreset,
      operatingMode: draftMode,
      capabilities: { ...draftCapabilities },
    };

    setGovernanceByLot((prev) => ({
      ...prev,
      [currentLot.id]: nextState,
    }));
    updateLotOperatingMode(currentLot.id, draftMode);

    const nextEnabledCount = CAPABILITY_CATALOG.filter((c) => nextState.capabilities[c.key]).length;
    setHistory((prev) => [
      {
        id: `CFG-${103 + prev.length}`,
        timestamp: "Hôm nay • Vừa lưu",
        lotName: currentLot.name,
        version: nextVersion,
        actor: "Chủ bãi",
        reason: trimmedReason,
        summary: `Chế độ: ${draftMode} • Giao diện: ${
          draftPreset === "LITE" ? "Tinh gọn" : draftPreset === "STANDARD" ? "Tiêu chuẩn" : "Nâng cao"
        } • ${nextEnabledCount}/${CAPABILITY_CATALOG.length} khả năng bật`,
      },
      ...prev,
    ]);
    setReason("");
    setFeedback({
      tone: "success",
      text: `Đã lưu cấu hình khả năng vận hành thành công (phiên bản mới v${nextVersion}) và ghi nhật ký kiểm toán.`,
    });
  }

  return (
    <PartnerShell title="Thiết lập bãi xe & Khả năng vận hành">
      {role === "GUARD" ? (
        <AlertBanner tone="warning">
          Vai trò Bảo vệ trực cổng không có quyền chỉnh sửa cấu hình bãi xe hoặc bật/tắt khả năng vận
          hành; chỉ Chủ bãi được phép lưu thay đổi.
        </AlertBanner>
      ) : null}

      {role === "MANAGER" ? (
        <AlertBanner tone="info">
          Vai trò Quản lý chỉ được xem cấu hình khả năng vận hành hiện tại của bãi; chỉ Chủ bãi được
          quyền lưu thay đổi cấu hình mô hình và năng lực bãi xe.
        </AlertBanner>
      ) : null}

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-6">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="font-title text-section-title text-text-main">{currentLot.name}</h2>
            <p className="text-sm text-text-secondary">
              Cấu hình sức chứa tổng và kiểm soát đồng thời theo phiên bản cấu hình
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge tone="info">Phiên bản cấu hình v{savedConfig.configVersion}</StatusBadge>
            <StatusBadge tone="success">
              {enabledCount}/{CAPABILITY_CATALOG.length} khả năng bật
            </StatusBadge>
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-3">
          <div className="rounded-lg bg-surface-subtle p-3">
            <div className="text-text-secondary">Loại hình bãi</div>
            <div className="mt-0.5 font-semibold text-text-main">{currentLot.lotType}</div>
            <div className="mt-1 text-xs text-text-secondary">
              Thay đổi loại hình bãi do Quản trị hệ thống phê duyệt
            </div>
          </div>
          <div className="rounded-lg bg-surface-subtle p-3">
            <div className="text-text-secondary">Chế độ vận hành hiện tại</div>
            <div className="mt-0.5 font-semibold text-text-main">{currentLot.mode}</div>
            <div className="mt-1 text-xs text-text-secondary">
              Tách biệt vai trò nhân sự và năng lực bãi
            </div>
          </div>
          <div className="rounded-lg bg-surface-subtle p-3">
            <div className="text-text-secondary">Cơ chế quản lý chỗ</div>
            <div className="mt-0.5 font-semibold text-text-main">
              Theo sức chứa tổng (không chia ô đỗ)
            </div>
            <div className="mt-1 text-xs text-text-secondary">
              Còn trống = Sức chứa − Đang gửi − Đang giữ chỗ
            </div>
          </div>
        </div>
        <CapacityBar snapshot={currentLot} />
      </section>

      <section className="flex flex-col gap-5 rounded-xl border border-border-default bg-surface p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Sliders className="h-5 w-5 text-primary" aria-hidden="true" />
            <div>
              <h2 className="font-title text-section-title text-text-main">
                Cấu hình chế độ & Khả năng vận hành bãi xe
              </h2>
              <p className="text-sm text-text-secondary">
                Điều chỉnh chế độ vận hành, giao diện làm việc và các khả năng được bật cho bãi
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={handleResetDraft}
            className="min-h-[40px] rounded-lg border border-border-strong bg-surface px-3.5 text-sm font-semibold text-text-main hover:bg-surface-subtle"
          >
            Tải lại phiên bản v{savedConfig.configVersion}
          </button>
        </div>

        <div className="flex items-start gap-2.5 rounded-lg border border-primary/20 bg-primary/5 p-3.5 text-sm text-text-main">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-primary" aria-hidden="true" />
          <p>
            <strong>Cam kết an toàn vận hành:</strong> Tắt một khả năng vận hành không xóa dữ liệu
            lịch sử và không chặn các phương tiện đang gửi trong bãi hoàn tất thanh toán và xuất bãi.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold text-text-main">Chế độ vận hành cổng</span>
            <select
              value={draftMode}
              disabled={!canEdit}
              onChange={(e) => setDraftMode(e.target.value as PartnerLot["mode"])}
              aria-label="Chọn chế độ vận hành cổng"
              className="min-h-[42px] rounded-lg border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle disabled:text-text-secondary"
            >
              <option value="Thủ công">Thủ công (không cần phần cứng barrier/camera)</option>
              <option value="Bán tự động">Bán tự động (kết hợp QR/camera hỗ trợ)</option>
              <option value="Tự động">Tự động (ALPR & barrier điều khiển tự động)</option>
            </select>
          </label>

          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold text-text-main">Mức giao diện làm việc</span>
            <select
              value={draftPreset}
              disabled={!canEdit}
              onChange={(e) => setDraftPreset(e.target.value as UiPresetOption)}
              aria-label="Chọn mức giao diện làm việc"
              className="min-h-[42px] rounded-lg border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle disabled:text-text-secondary"
            >
              {(Object.keys(PRESET_LABELS) as UiPresetOption[]).map((preset) => (
                <option key={preset} value={preset}>
                  {PRESET_LABELS[preset]}
                </option>
              ))}
            </select>
          </label>
        </div>

        <div className="flex flex-col gap-5">
          {CAPABILITY_GROUPS.map((groupName) => {
            const items = CAPABILITY_CATALOG.filter((item) => item.group === groupName);
            return (
              <div key={groupName} className="flex flex-col gap-2.5">
                <h3 className="text-xs font-bold uppercase tracking-wider text-text-secondary">
                  {groupName}
                </h3>
                <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                  {items.map((item) => {
                    const checked = draftCapabilities[item.key];
                    return (
                      <label
                        key={item.key}
                        className={`flex cursor-pointer items-start justify-between gap-3 rounded-xl border p-3.5 transition-colors ${
                          checked
                            ? "border-primary/40 bg-primary/5"
                            : "border-border-default bg-surface"
                        } ${!canEdit ? "cursor-not-allowed opacity-75" : "hover:border-primary/60"}`}
                      >
                        <div className="min-w-0 flex-1">
                          <div className="text-sm font-semibold text-text-main">{item.label}</div>
                          <p className="mt-0.5 text-xs text-text-secondary">{item.description}</p>
                        </div>
                        <input
                          type="checkbox"
                          checked={checked}
                          disabled={!canEdit}
                          onChange={() => toggleCapability(item.key)}
                          aria-label={item.label}
                          className="mt-0.5 h-5 w-5 shrink-0 accent-primary"
                        />
                      </label>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </div>

        <div className="flex flex-col gap-3 border-t border-border-default pt-4">
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold text-text-main">
              Lý do thay đổi cấu hình <span className="text-danger">*</span>
            </span>
            <input
              type="text"
              value={reason}
              disabled={!canEdit}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Ví dụ: Bật đặt chỗ trước cho cuối tuần hoặc tạm tắt thu tiền mặt tại cổng chính..."
              className="min-h-[42px] rounded-lg border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle"
            />
          </label>

          {feedback ? (
            <div
              role="status"
              className={`flex items-start gap-2 rounded-lg border p-3 text-sm ${
                feedback.tone === "success"
                  ? "border-success/30 bg-success/10 text-text-main"
                  : feedback.tone === "error"
                    ? "border-danger/30 bg-danger/10 text-danger"
                    : "border-primary/30 bg-primary/5 text-text-main"
              }`}
            >
              {feedback.tone === "success" ? (
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-success" aria-hidden="true" />
              ) : (
                <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              )}
              <span>{feedback.text}</span>
            </div>
          ) : null}

          <div className="flex flex-wrap items-center justify-between gap-3">
            <span className="text-xs text-text-secondary">
              Kiểm soát xung đột phiên bản: xác thực phiên bản hiện tại v{savedConfig.configVersion}{" "}
              trước khi lưu
            </span>
            <button
              type="button"
              disabled={!canEdit}
              onClick={handleSaveConfiguration}
              className="min-h-[44px] rounded-lg bg-primary px-5 text-sm font-semibold text-white transition-colors hover:bg-primary/90 disabled:cursor-not-allowed disabled:bg-border-strong disabled:text-text-secondary"
            >
              Lưu cấu hình khả năng vận hành
            </button>
          </div>
        </div>
      </section>

      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-6">
        <div className="flex items-center gap-2">
          <History className="h-5 w-5 text-primary" aria-hidden="true" />
          <h2 className="font-title text-section-title text-text-main">
            Lịch sử thay đổi cấu hình bãi
          </h2>
        </div>
        <div className="flex flex-col gap-2.5">
          {history.map((item) => (
            <div
              key={item.id}
              className="flex flex-col gap-1 rounded-lg border border-border-default bg-surface-subtle p-3.5 text-sm"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="font-semibold text-text-main">
                  {item.lotName} • Phiên bản v{item.version}
                </div>
                <span className="text-xs text-text-secondary">
                  {item.timestamp} • {item.actor}
                </span>
              </div>
              <p className="text-text-main">Lý do: {item.reason}</p>
              <p className="text-xs text-text-secondary">{item.summary}</p>
            </div>
          ))}
        </div>
      </section>
    </PartnerShell>
  );
}
