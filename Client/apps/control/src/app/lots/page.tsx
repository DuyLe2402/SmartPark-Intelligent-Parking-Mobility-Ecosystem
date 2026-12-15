"use client";

// SRS Traceability: S21-S24, S49, S50, V31-01, BE-04 (Parking Lots, Lot Capability Governance & System Sessions)
import { useEffect, useState } from "react";
import {
  AlertBanner,
  CapacityBar,
  EmptyState,
  StatusBadge,
  formatShortVnTime,
  formatVnd,
  type LotType,
  type OperatingMode,
  type SessionLifecycleState,
} from "@smartpark/ui";
import { CheckCircle2, Info, ShieldAlert, Sliders } from "lucide-react";
import { ControlShell } from "@/components/ControlShell";
import { useControlRole } from "@/components/RoleContext";
import { INITIAL_LOTS, INITIAL_SESSIONS, type ParkingLotItem } from "@/lib/mock-data";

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

interface LotGovernanceRecord {
  lotType: LotType;
  operatingMode: OperatingMode;
  uiPreset: UiPresetOption;
  configVersion: number;
  capabilities: Record<CapabilityKey, boolean>;
}

const CAPABILITY_ITEMS: { key: CapabilityKey; label: string; hint: string }[] = [
  { key: "MANUAL_ENTRY", label: "Vào/Ra thủ công", hint: "Ghi nhận biển số trực tiếp tại cổng" },
  { key: "QR_SCAN", label: "Quét QR / SmartID", hint: "Xác thực vào/ra qua mã QR động" },
  { key: "PHOTO_CAPTURE", label: "Chụp ảnh đối soát", hint: "Lưu ảnh bằng chứng vào/ra" },
  { key: "RESIDENT_MANAGEMENT", label: "Quản lý cư dân", hint: "Duyệt hộ dân và xe cư dân" },
  { key: "MONTHLY_PASS", label: "Vé tháng", hint: "Phát hành và gia hạn vé tháng" },
  { key: "GUEST_PARKING", label: "Khách vãng lai", hint: "Nhận xe chưa đăng ký tài khoản" },
  { key: "CASH_PAYMENT", label: "Thu tiền mặt", hint: "Thanh toán tiền mặt và sổ quỹ ca" },
  { key: "WALLET_PAYMENT", label: "Thanh toán Ví / QR", hint: "Thu phí không tiền mặt tự động" },
  { key: "RESERVATION", label: "Đặt chỗ trước", hint: "Giữ suất theo hạn mức sức chứa" },
  { key: "SHIFT_MANAGEMENT", label: "Bàn giao ca", hint: "Mở ca và đối soát quỹ cuối ca" },
  { key: "MULTI_GATE", label: "Đa làn cổng", hint: "Quản lý đồng thời nhiều cổng vào/ra" },
  { key: "ALPR", label: "Camera ALPR", hint: "Đọc biển số tự động qua camera" },
  { key: "AUTO_BARRIER", label: "Barrier tự động", hint: "Tự động mở cần chắn khi hợp lệ" },
];

const LOT_TYPE_LABELS: Record<LotType, string> = {
  HOUSEHOLD: "Hộ gia đình",
  MINI_APARTMENT: "Chung cư mini",
  RESIDENTIAL: "Chung cư / Khu dân cư",
  OFFICE: "Tòa nhà văn phòng",
  COMMERCIAL: "Thương mại / Trung tâm",
  PUBLIC: "Bãi công cộng",
};

const OPERATING_MODE_LABELS: Record<OperatingMode, string> = {
  MANUAL: "Thủ công",
  SEMI_AUTO: "Bán tự động",
  AUTOMATED: "Tự động",
};

const UI_PRESET_LABELS: Record<UiPresetOption, string> = {
  LITE: "Tinh gọn",
  STANDARD: "Tiêu chuẩn",
  ADVANCED: "Nâng cao",
};

function buildDefaultCapabilities(lot: ParkingLotItem): Record<CapabilityKey, boolean> {
  const isAuto = lot.operatingMode === "AUTOMATED";
  const isSemi = lot.operatingMode === "SEMI_AUTO";
  const isResidential = lot.lotType === "MINI_APARTMENT" || lot.lotType === "RESIDENTIAL";
  return {
    MANUAL_ENTRY: true,
    QR_SCAN: true,
    PHOTO_CAPTURE: true,
    RESIDENT_MANAGEMENT: isResidential,
    MONTHLY_PASS: true,
    GUEST_PARKING: true,
    CASH_PAYMENT: true,
    WALLET_PAYMENT: true,
    RESERVATION: isAuto || isSemi,
    SHIFT_MANAGEMENT: lot.lotType !== "HOUSEHOLD",
    MULTI_GATE: isAuto || isSemi,
    ALPR: isAuto,
    AUTO_BARRIER: isAuto,
  };
}

function buildInitialGovernance(): Record<string, LotGovernanceRecord> {
  const map: Record<string, LotGovernanceRecord> = {};
  for (const lot of INITIAL_LOTS) {
    map[lot.id] = {
      lotType: lot.lotType,
      operatingMode: lot.operatingMode,
      uiPreset: lot.operatingMode === "MANUAL" ? "LITE" : lot.operatingMode === "AUTOMATED" ? "ADVANCED" : "STANDARD",
      configVersion: 1,
      capabilities: buildDefaultCapabilities(lot),
    };
  }
  return map;
}

const STATE_LABELS: Record<
  SessionLifecycleState,
  { label: string; tone: "info" | "warning" | "success" | "error" | "neutral" }
> = {
  ENTRY_PENDING: { label: "Chờ vào cổng", tone: "neutral" },
  ACTIVE: { label: "Đang gửi", tone: "info" },
  AWAITING_PAYMENT: { label: "Chờ thanh toán", tone: "warning" },
  PAID_PENDING_EXIT: { label: "Đã thanh toán (Chờ ra cổng)", tone: "success" },
  EXIT_AUTHORIZED: { label: "Được phép ra", tone: "success" },
  EXITED: { label: "Đã ra khỏi bãi", tone: "neutral" },
  EXCEPTION: { label: "Ngoại lệ", tone: "error" },
};

export default function ControlLotsAndSessionsPage() {
  const {
    role,
    backendConnected,
    liveLots,
    liveSessions,
    appendAuditLog,
    updateLotCapabilitiesLive,
  } = useControlRole();
  const [lots, setLots] = useState<ParkingLotItem[]>(INITIAL_LOTS);
  const [governanceByLot, setGovernanceByLot] = useState<Record<string, LotGovernanceRecord>>(
    buildInitialGovernance
  );
  const [selectedLotId, setSelectedLotId] = useState<string>(INITIAL_LOTS[0]!.id);
  const [reason, setReason] = useState("");
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const [filterState, setFilterState] = useState<string>("ALL");
  const [plateQuery, setPlateQuery] = useState("");

  useEffect(() => {
    if (!backendConnected || liveLots.length === 0) return;
    const mappedLots: ParkingLotItem[] = liveLots.map((l) => ({
      id: l.id,
      name: l.name,
      partnerName: l.partnerName,
      lotType: l.lotType,
      operatingMode: l.operatingMode === "SEMI_AUTOMATED" ? "SEMI_AUTO" : l.operatingMode,
      indoor: l.environment === "INDOOR",
      snapshot: { capacity: l.capacity, present: l.present, held: l.held },
      status: l.status === "ACTIVE" ? "ONLINE" : "DEGRADED",
    }));
    const mappedGov: Record<string, LotGovernanceRecord> = {};
    for (const l of liveLots) {
      const caps = {} as Record<CapabilityKey, boolean>;
      for (const item of CAPABILITY_ITEMS) {
        caps[item.key] = Boolean(l.capabilities[item.key]);
      }
      mappedGov[l.id] = {
        lotType: l.lotType,
        operatingMode: l.operatingMode === "SEMI_AUTOMATED" ? "SEMI_AUTO" : l.operatingMode,
        uiPreset: l.uiPreset,
        configVersion: l.configVersion,
        capabilities: caps,
      };
    }
    setLots(mappedLots);
    setGovernanceByLot(mappedGov);
    setSelectedLotId((prev) => (mappedLots.some((m) => m.id === prev) ? prev : mappedLots[0]!.id));
  }, [backendConnected, liveLots]);

  const selectedLot = lots.find((l) => l.id === selectedLotId) ?? lots[0]!;
  const currentConfig = governanceByLot[selectedLot.id] ?? buildInitialGovernance()[INITIAL_LOTS[0]!.id]!;

  const [draftLotType, setDraftLotType] = useState<LotType>(currentConfig.lotType);
  const [draftMode, setDraftMode] = useState<OperatingMode>(currentConfig.operatingMode);
  const [draftPreset, setDraftPreset] = useState<UiPresetOption>(currentConfig.uiPreset);
  const [draftCaps, setDraftCaps] = useState<Record<CapabilityKey, boolean>>(
    currentConfig.capabilities
  );

  useEffect(() => {
    const cfg = governanceByLot[selectedLot.id];
    if (!cfg) return;
    setDraftLotType(cfg.lotType);
    setDraftMode(cfg.operatingMode);
    setDraftPreset(cfg.uiPreset);
    setDraftCaps({ ...cfg.capabilities });
  }, [selectedLot.id, governanceByLot]);

  const canModifyGovernance = role === "SYS_ADMIN";
  const canViewGovernance = role === "SYS_ADMIN" || role === "SYS_SUPPORT";

  function handleSelectLot(lotId: string) {
    setSelectedLotId(lotId);
    const nextCfg = governanceByLot[lotId];
    if (nextCfg) {
      setDraftLotType(nextCfg.lotType);
      setDraftMode(nextCfg.operatingMode);
      setDraftPreset(nextCfg.uiPreset);
      setDraftCaps({ ...nextCfg.capabilities });
    }
    setReason("");
    setFeedback(null);
  }

  function handleToggleCapability(key: CapabilityKey) {
    if (!canModifyGovernance) return;
    setDraftCaps((prev) => ({
      ...prev,
      [key]: !prev[key],
    }));
    setFeedback(null);
  }

  async function handleSaveLotGovernance() {
    if (!canModifyGovernance) {
      setFeedback({
        tone: "error",
        text: "Chỉ Quản trị hệ thống mới có quyền cập nhật mô hình và khả năng vận hành của bãi xe.",
      });
      return;
    }

    const trimmedReason = reason.trim();
    if (trimmedReason.length < 5) {
      setFeedback({
        tone: "error",
        text: "Vui lòng nhập lý do thay đổi tối thiểu 5 ký tự để lưu vào nhật ký kiểm toán.",
      });
      return;
    }

    if (backendConnected) {
      const apiMode = draftMode === "SEMI_AUTO" ? "SEMI_AUTOMATED" : draftMode;
      const result = await updateLotCapabilitiesLive(selectedLot.id, currentConfig.configVersion, {
        lotType: draftLotType,
        operatingMode: apiMode,
        uiPreset: draftPreset,
        capabilities: { ...draftCaps },
        reason: trimmedReason,
      });
      if (!result.ok) {
        setFeedback({ tone: "error", text: result.message });
        return;
      }
      setReason("");
      setFeedback({ tone: "success", text: result.message });
      return;
    }

    const nextVersion = currentConfig.configVersion + 1;
    const nextRecord: LotGovernanceRecord = {
      lotType: draftLotType,
      operatingMode: draftMode,
      uiPreset: draftPreset,
      configVersion: nextVersion,
      capabilities: { ...draftCaps },
    };

    setGovernanceByLot((prev) => ({
      ...prev,
      [selectedLot.id]: nextRecord,
    }));
    setLots((prev) =>
      prev.map((lot) =>
        lot.id === selectedLot.id
          ? { ...lot, lotType: draftLotType, operatingMode: draftMode }
          : lot
      )
    );

    const enabledTotal = CAPABILITY_ITEMS.filter((item) => draftCaps[item.key]).length;
    appendAuditLog(
      "S49",
      `Cập nhật cấu hình mô hình & khả năng bãi (v${nextVersion})`,
      `${selectedLot.name}: ${LOT_TYPE_LABELS[draftLotType]} / ${OPERATING_MODE_LABELS[draftMode]} (${enabledTotal}/13 khả năng) — ${trimmedReason}`
    );

    setReason("");
    setFeedback({
      tone: "success",
      text: `Đã cập nhật cấu hình bãi ${selectedLot.name} lên phiên bản v${nextVersion} và ghi nhật ký kiểm toán hệ thống.`,
    });
  }

  const effectiveSessions =
    backendConnected && liveSessions.length > 0
      ? liveSessions.map((s) => ({
          id: s.id.slice(0, 8).toUpperCase(),
          plate: s.plate,
          customer: s.customerName,
          smartId: s.smartId,
          lotName: s.lotName,
          entryTime: formatShortVnTime(s.entryAt),
          fee: s.totalFee,
          state: (s.status === "PAID"
            ? "PAID_PENDING_EXIT"
            : s.status === "COMPLETED"
              ? "EXITED"
              : s.status === "AWAITING_PAYMENT"
                ? "AWAITING_PAYMENT"
                : s.status === "EXCEPTION"
                  ? "EXCEPTION"
                  : "ACTIVE") as SessionLifecycleState,
        }))
      : INITIAL_SESSIONS;

  const filteredSessions = effectiveSessions.filter((s) => {
    const matchState = filterState === "ALL" || s.state === filterState;
    const matchPlate =
      !plateQuery.trim() ||
      s.plate.toLowerCase().includes(plateQuery.trim().toLowerCase()) ||
      s.smartId.toLowerCase().includes(plateQuery.trim().toLowerCase());
    return matchState && matchPlate;
  });

  const enabledCount = CAPABILITY_ITEMS.filter((item) => draftCaps[item.key]).length;

  return (
    <ControlShell
      title="Mạng lưới bãi xe & Phiên gửi toàn hệ thống"
      subtitle="Giám sát sức chứa từng bãi xe, quản trị khả năng vận hành và lịch sử phiên gửi xe theo thời gian thực"
    >
      <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {lots.map((lot) => {
          const cfg = governanceByLot[lot.id];
          const isSelected = lot.id === selectedLot.id;
          return (
            <div
              key={lot.id}
              className={`rounded-xl border bg-surface p-5 transition-colors ${
                isSelected ? "border-primary-blue ring-1 ring-primary-blue/20" : "border-border-default"
              }`}
            >
              <div className="mb-3 flex items-start justify-between gap-2">
                <div>
                  <h2 className="font-title text-base font-semibold text-primary-navy">{lot.name}</h2>
                  <p className="text-xs text-text-secondary">
                    {lot.partnerName} • {lot.indoor ? "Trong nhà" : "Ngoài trời"} •{" "}
                    {LOT_TYPE_LABELS[lot.lotType]} ({OPERATING_MODE_LABELS[lot.operatingMode]})
                  </p>
                </div>
                <div className="flex flex-wrap items-center justify-end gap-1.5">
                  {cfg ? <StatusBadge tone="info">v{cfg.configVersion}</StatusBadge> : null}
                  <StatusBadge tone={lot.status === "ONLINE" ? "success" : "warning"}>
                    {lot.status === "ONLINE" ? "Trực tuyến" : "Cảnh báo"}
                  </StatusBadge>
                </div>
              </div>
              <CapacityBar snapshot={lot.snapshot} />
              <div className="mt-3 flex justify-end">
                <button
                  type="button"
                  onClick={() => handleSelectLot(lot.id)}
                  className="min-h-[36px] rounded-md border border-border-strong px-3 text-xs font-semibold text-primary-navy hover:bg-surface-subtle"
                >
                  {isSelected ? "Đang chọn cấu hình" : "Cấu hình khả năng bãi"}
                </button>
              </div>
            </div>
          );
        })}
      </section>

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <Sliders className="mt-0.5 h-5 w-5 shrink-0 text-primary-blue" aria-hidden="true" />
            <div>
              <h2 className="font-title text-base font-semibold text-primary-navy">
                Quản trị mô hình bãi & Khả năng vận hành
              </h2>
              <p className="text-xs text-text-secondary">
                Phê duyệt loại hình bãi, chế độ vận hành và bật/tắt khả năng có kiểm soát phiên bản
                và nhật ký kiểm toán
              </p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge tone="info">Phiên bản v{currentConfig.configVersion}</StatusBadge>
            <StatusBadge tone="success">
              {enabledCount}/{CAPABILITY_ITEMS.length} khả năng bật
            </StatusBadge>
          </div>
        </div>

        {role === "SYS_SUPPORT" ? (
          <AlertBanner tone="info">
            Vai trò CSKH chỉ được kiểm tra cấu hình bãi xe ở chế độ chỉ đọc; chỉ Quản trị hệ thống
            được phép lưu thay đổi.
          </AlertBanner>
        ) : null}

        {role === "SYS_ACCOUNTANT" ? (
          <AlertBanner tone="warning">
            Vai trò Kế toán nền tảng không có quyền xem chi tiết vận hành kỹ thuật hoặc chỉnh sửa
            cấu hình bãi xe.
          </AlertBanner>
        ) : null}

        {canViewGovernance ? (
          <>
            <div className="flex items-start gap-2 rounded-lg border border-primary-blue/20 bg-primary-blue/5 p-3 text-xs text-text-main">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-primary-blue" aria-hidden="true" />
              <span>
                Tắt khả năng vận hành của bãi xe không xóa dữ liệu phiên cũ và không làm gián đoạn
                luồng thanh toán hoặc xuất bãi của các xe đang ở trong bãi.
              </span>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold text-primary-navy">Bãi xe đang cấu hình</span>
                <select
                  value={selectedLot.id}
                  onChange={(e) => handleSelectLot(e.target.value)}
                  aria-label="Chọn bãi xe cần cấu hình"
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm text-text-main"
                >
                  {lots.map((lot) => (
                    <option key={lot.id} value={lot.id}>
                      {lot.name}
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold text-primary-navy">Loại hình bãi</span>
                <select
                  value={draftLotType}
                  disabled={!canModifyGovernance}
                  onChange={(e) => setDraftLotType(e.target.value as LotType)}
                  aria-label="Chọn loại hình bãi xe"
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle"
                >
                  {(Object.keys(LOT_TYPE_LABELS) as LotType[]).map((type) => (
                    <option key={type} value={type}>
                      {LOT_TYPE_LABELS[type]}
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold text-primary-navy">Chế độ vận hành</span>
                <select
                  value={draftMode}
                  disabled={!canModifyGovernance}
                  onChange={(e) => setDraftMode(e.target.value as OperatingMode)}
                  aria-label="Chọn chế độ vận hành bãi xe"
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle"
                >
                  {(Object.keys(OPERATING_MODE_LABELS) as OperatingMode[]).map((mode) => (
                    <option key={mode} value={mode}>
                      {OPERATING_MODE_LABELS[mode]}
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold text-primary-navy">Mức giao diện</span>
                <select
                  value={draftPreset}
                  disabled={!canModifyGovernance}
                  onChange={(e) => setDraftPreset(e.target.value as UiPresetOption)}
                  aria-label="Chọn mức giao diện vận hành"
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle"
                >
                  {(Object.keys(UI_PRESET_LABELS) as UiPresetOption[]).map((preset) => (
                    <option key={preset} value={preset}>
                      {UI_PRESET_LABELS[preset]}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
              {CAPABILITY_ITEMS.map((item) => {
                const enabled = draftCaps[item.key];
                return (
                  <label
                    key={item.key}
                    className={`flex items-start justify-between gap-2.5 rounded-lg border p-3 ${
                      enabled
                        ? "border-primary-blue/40 bg-primary-blue/5"
                        : "border-border-default bg-surface"
                    } ${canModifyGovernance ? "cursor-pointer" : "cursor-not-allowed opacity-75"}`}
                  >
                    <div className="min-w-0 flex-1">
                      <div className="text-sm font-semibold text-primary-navy">{item.label}</div>
                      <div className="text-xs text-text-secondary">{item.hint}</div>
                    </div>
                    <input
                      type="checkbox"
                      checked={enabled}
                      disabled={!canModifyGovernance}
                      onChange={() => handleToggleCapability(item.key)}
                      aria-label={`Khả năng ${item.label}`}
                      className="mt-0.5 h-4 w-4 shrink-0 accent-primary-blue"
                    />
                  </label>
                );
              })}
            </div>

            <div className="flex flex-col gap-3 border-t border-border-default pt-4 sm:flex-row sm:items-end">
              <label className="flex flex-1 flex-col gap-1 text-xs">
                <span className="font-semibold text-primary-navy">
                  Lý do phê duyệt / điều chỉnh cấu hình *
                </span>
                <input
                  type="text"
                  value={reason}
                  disabled={!canModifyGovernance}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Nhập lý do cập nhật cấu hình để lưu vào nhật ký kiểm toán..."
                  className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm text-text-main disabled:cursor-not-allowed disabled:bg-surface-subtle"
                />
              </label>
              <button
                type="button"
                disabled={!canModifyGovernance}
                onClick={handleSaveLotGovernance}
                className="min-h-[40px] shrink-0 rounded-md bg-primary-navy px-4 text-sm font-semibold text-white hover:bg-primary-navy/90 disabled:cursor-not-allowed disabled:bg-border-strong disabled:text-text-secondary"
              >
                Lưu cấu hình bãi xe
              </button>
            </div>

            {feedback ? (
              <div
                role="status"
                className={`flex items-start gap-2 rounded-lg border p-3 text-sm ${
                  feedback.tone === "success"
                    ? "border-emerald-200 bg-emerald-50 text-emerald-900"
                    : "border-rose-200 bg-rose-50 text-rose-800"
                }`}
              >
                {feedback.tone === "success" ? (
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                ) : (
                  <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                )}
                <span>{feedback.text}</span>
              </div>
            ) : null}
          </>
        ) : null}
      </section>

      <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Danh sách phiên gửi xe
          </h2>
          <div className="flex flex-wrap items-center gap-3">
            <label className="text-sm">
              <span className="sr-only">Tìm biển số hoặc SmartID</span>
              <input
                type="search"
                value={plateQuery}
                onChange={(e) => setPlateQuery(e.target.value)}
                placeholder="Lọc biển số / SmartID..."
                className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
              />
            </label>
            <label className="text-sm">
              <span className="sr-only">Lọc trạng thái phiên</span>
              <select
                value={filterState}
                onChange={(e) => setFilterState(e.target.value)}
                aria-label="Lọc theo trạng thái phiên gửi xe"
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Đang gửi</option>
                <option value="AWAITING_PAYMENT">Chờ thanh toán</option>
                <option value="PAID_PENDING_EXIT">Đã thanh toán (Chờ ra cổng)</option>
                <option value="EXITED">Đã ra khỏi bãi</option>
                <option value="EXCEPTION">Ngoại lệ</option>
              </select>
            </label>
          </div>
        </div>

        {filteredSessions.length === 0 ? (
          <EmptyState
            title="Không tìm thấy phiên gửi xe phù hợp"
            description="Thử xóa từ khóa biển số hoặc chọn lại bộ lọc 'Tất cả trạng thái'."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-border-default bg-surface-subtle text-xs font-semibold text-on-surface-subtle">
                  <th scope="col" className="px-4 py-3">Mã phiên / Biển số</th>
                  <th scope="col" className="px-4 py-3">Khách hàng</th>
                  <th scope="col" className="px-4 py-3">Bãi xe</th>
                  <th scope="col" className="px-4 py-3">Giờ vào</th>
                  <th scope="col" className="px-4 py-3 text-right">Phí</th>
                  <th scope="col" className="px-4 py-3">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-default">
                {filteredSessions.map((s) => {
                  const meta = STATE_LABELS[s.state];
                  return (
                    <tr key={s.id} className="hover:bg-surface-bg">
                      <td className="px-4 py-3">
                        <div className="font-mono font-semibold text-primary-navy">{s.plate}</div>
                        <div className="font-mono text-xs text-text-secondary">#{s.id}</div>
                      </td>
                      <td className="px-4 py-3">
                        <div>{s.customer}</div>
                        <div className="font-mono text-xs text-text-secondary">{s.smartId}</div>
                      </td>
                      <td className="px-4 py-3">{s.lotName}</td>
                      <td className="px-4 py-3 font-mono text-xs tabular-nums">{s.entryTime}</td>
                      <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.fee)}</td>
                      <td className="px-4 py-3">
                        <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </ControlShell>
  );
}
