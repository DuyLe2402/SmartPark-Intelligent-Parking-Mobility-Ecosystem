/**
 * SmartPark V4.2 — Shared Typed Full-Stack API Client
 * Calls same-origin /api/backend/* proxy (which forwards cleanly to Spring Boot :8080).
 * Returns { ok: false, offline: true } when backend is unreachable so isolated UI E2E stays zero-error.
 */

export interface ApiResult<T> {
  ok: boolean;
  offline?: boolean;
  status: number;
  data?: T;
  etag?: string | null;
  errorMessage?: string;
}

export interface AuthLoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn?: number;
  expiresInSeconds?: number;
  userId?: string;
  smartId?: string;
  fullName?: string;
  portal?: string;
  roles?: Array<{ role: string; lotId: string | null }>;
  user?: {
    id: string;
    smartId: string;
    fullName: string;
    email: string;
    phone: string;
    portal: string;
    grants: Array<{ role: string; lotId: string | null }>;
  };
}

export interface LiveLotSummary {
  id: string;
  name: string;
  address: string;
  partnerName: string;
  lotType: "HOUSEHOLD" | "MINI_APARTMENT" | "RESIDENTIAL" | "OFFICE" | "COMMERCIAL" | "PUBLIC";
  environment: "INDOOR" | "OUTDOOR";
  operatingMode: "MANUAL" | "SEMI_AUTOMATED" | "AUTOMATED";
  uiPreset: "LITE" | "STANDARD" | "ADVANCED";
  status: string;
  configVersion: number;
  capacity: number;
  present: number;
  held: number;
  available: number;
  capabilities: Record<string, boolean>;
}

export interface LiveSystemSession {
  id: string;
  lotId: string;
  lotName: string;
  plate: string;
  vehicleType: string;
  customerName: string;
  smartId: string;
  entryAt: string;
  paidAt: string | null;
  exitAt: string | null;
  totalFee: number;
  status: "ACTIVE" | "AWAITING_PAYMENT" | "PAID" | "COMPLETED" | "EXCEPTION" | "CANCELLED";
  parkingNote: string | null;
}

export interface LivePostpaidAccount {
  userId: string;
  walletId: string;
  smartId: string;
  customerName: string;
  email: string;
  mainBalance: number;
  creditEnabled: boolean;
  creditLimit: number;
  creditUsed: number;
  overdueDays: number;
  creditStatus: "INACTIVE" | "ACTIVE" | "OVERDUE" | "SUSPENDED";
}

export interface LiveAuditLog {
  id: string;
  createdAt: string;
  actorName: string;
  actorRole: string;
  action: string;
  entityType: string;
  entityId: string | null;
  reason: string | null;
}

export interface LiveCustomerSummary {
  userId: string;
  smartId: string;
  fullName: string;
  email: string;
  phone: string;
  status: string;
  vehicleCount: number;
  mainBalance: number;
  creditUsed: number;
  creditStatus: string;
}

export interface LivePartnerSummary {
  lotId: string;
  name: string;
  ownerName: string;
  lotType: "HOUSEHOLD" | "MINI_APARTMENT" | "RESIDENTIAL" | "OFFICE" | "COMMERCIAL" | "PUBLIC";
  operatingMode: "MANUAL" | "SEMI_AUTOMATED" | "AUTOMATED";
  status: "ACTIVE" | "PENDING_APPROVAL" | "SUSPENDED";
  lotsCount: number;
  monthlyRevenue: number;
}

export interface LiveKycVehicle {
  vehicleId: string;
  smartId: string;
  ownerName: string;
  plate: string;
  vehicleType: string;
  verified: boolean;
  status: "PENDING" | "APPROVED" | "REJECTED";
}

export interface LiveMaintenanceState {
  enabled: boolean;
  version: number;
  reason: string;
  effectiveAt: string;
}

export interface LiveControlStaff {
  roleGrantId: string;
  userId: string;
  smartId: string;
  fullName: string;
  email: string;
  phone: string;
  role: "SYS_ADMIN" | "SYS_ACCOUNTANT" | "SYS_SUPPORT";
  status: "ACTIVE" | "SUSPENDED" | "REVOKED";
  twoFaEnabled: boolean;
  mustChangePassword?: boolean;
  createdAt: string;
}

export interface LiveSettlementItem {
  settlementId: string | null;
  lotId: string;
  lotName: string;
  ownerName: string;
  grossAmount: number;
  refundAmount?: number;
  commissionAmount: number;
  netPayoutAmount: number;
  unsettledGrossAmount?: number;
  unsettledRefundAmount?: number;
  unsettledNetAmount?: number;
  status: string;
  transferRef: string | null;
  paidAt: string | null;
}

export interface LiveLedgerEntry {
  id: string;
  createdAt: string;
  smartId: string;
  customerName: string;
  balanceType: string;
  type: string;
  delta: number;
  balanceAfter: number;
}

export interface LiveFinanceOverview {
  commissionRatePercent: number;
  totalGrossVnd: number;
  totalRefundVnd?: number;
  totalCommissionVnd: number;
  totalNetPayoutVnd: number;
  totalPaidOutVnd: number;
  totalUnsettledNetVnd?: number;
  settlements: LiveSettlementItem[];
  recentLedger: LiveLedgerEntry[];
}

export interface LivePaymentGatewayConfig {
  code: string;
  name: string;
  enabled: boolean;
  feePercent: number;
  note: string;
}

export interface LiveTopupDenominationConfig {
  pay: number;
  main: number;
  bonus: number;
  points: number;
  label: string;
  active: boolean;
}

export interface LivePaymentConfig {
  version: number;
  effectiveAt: string;
  gateways: LivePaymentGatewayConfig[];
  denominations: LiveTopupDenominationConfig[];
}

export interface LivePostpaidHistoryItem {
  id: string;
  timestamp: string;
  category?: string;
  kind: string;
  actor: string;
  detail: string;
  amountVnd: number;
}

export interface LiveDisputeTicket {
  id: string;
  code: string;
  createdAt: string;
  userId: string;
  customerName: string;
  smartId: string;
  lotId: string | null;
  lotName: string;
  subject: string;
  status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED";
  escalated: boolean;
  latestMessage: string | null;
  messageCount: number;
  closedAt: string | null;
}

export interface LiveCampaignItem {
  id: string;
  code: string;
  title?: string;
  partnerName: string;
  scope: string;
  discountType: "FIXED_VND" | "PERCENT";
  discountValue: number;
  maxDiscount: number | null;
  usageLimit: number | null;
  redeemedCount?: number;
  validFrom: string;
  validUntil: string;
  active: boolean;
}

export interface LiveLoyaltyMember {
  accountId: string;
  smartId: string;
  fullName: string;
  tier: string;
  pointsBalance: number;
  lifetimePoints: number;
}

export interface LiveMarketingOverview {
  activeCampaigns: number;
  goldPlusMembers: number;
  totalLoyaltyPoints: number;
  vouchersIssued: number;
  campaigns: LiveCampaignItem[];
  loyaltyMembers: LiveLoyaltyMember[];
}

export interface LiveMonitoringDevice {
  id: string;
  name: string;
  lotId: string;
  lotName: string;
  gateCode: string;
  connectionType: string;
  status: "ACTIVE" | "DEGRADED" | "MAINTENANCE" | "OFFLINE";
  latencyMs: number | null;
  telemetryMode?: string;
  pendingCommand?: string | null;
  lastHeartbeatAt?: string | null;
  lastSeenAt: string | null;
}

export interface LiveMonitoringOverview {
  totalDevices: number;
  onlineDevices: number;
  warningDevices: number;
  avgLatencySec: number | null;
  openIncidents: number;
  hasLiveHardwareTelemetry?: boolean;
  devices: LiveMonitoringDevice[];
}

export interface LiveAuthSessionItem {
  id: string;
  userId: string;
  smartId: string;
  fullName: string;
  email: string;
  portal: string;
  deviceLabel: string;
  createdAt: string;
  expiresAt: string;
  active: boolean;
}

export interface LivePlatformPolicies {
  version: number;
  effectiveAt: string;
  commissionRatePercent: number;
  defaultHoldMinutes: number;
  defaultPostpaidLimitVnd: number;
  overdueLockDays: number;
  announcementActive: boolean;
  systemAnnouncement: string;
}

export interface LiveResidentRoom {
  billingItemId: string;
  unitId: string;
  roomCode: string;
  residentName: string;
  plate: string;
  vehicleType: string;
  monthlyFee: number;
  paid: boolean;
  status: string;
}

export interface LiveServicePlan {
  id: string;
  name: string;
  vehicleType: string;
  price: number;
  validDays: number;
  active: boolean;
}

export interface LiveStaffMember {
  roleGrantId: string;
  userId: string;
  smartId: string;
  fullName: string;
  email: string;
  phone: string;
  role: "OWNER" | "MANAGER" | "GUARD";
  status: "ACTIVE" | "SUSPENDED" | "REVOKED";
  mustChangePassword?: boolean;
}

export interface LivePartnerSettlementSummary {
  settlementId: string;
  periodStart: string;
  periodEnd: string;
  grossAmount: number;
  commissionAmount: number;
  netPayoutAmount: number;
  status: string;
  transferRef: string | null;
  paidAt: string | null;
}

export interface LiveAssistedTopupHistoryItem {
  paymentId: string;
  createdAt: string;
  recipientSmartId: string;
  recipientName: string;
  amount: number;
  operatorName: string;
  code: string;
}

export interface LiveAssistedTopupResponse {
  paymentId: string;
  topupOrderId: string;
  orderCode: string;
  recipientSmartId: string;
  recipientName: string;
  amount: number;
  newMainBalance: number;
  idempotentReplay: boolean;
}

export interface LivePartnerFinanceOverview {
  lotId: string;
  parkingRevenueVnd: number;
  residentRevenueVnd: number;
  assistedTopupCashVnd: number;
  pendingSettlementVnd: number;
  paidSettlementVnd: number;
  settlements: LivePartnerSettlementSummary[];
  recentAssistedTopups: LiveAssistedTopupHistoryItem[];
}

export interface LivePartnerDevice {
  id: string;
  name: string;
  gateCode: string;
  connectionType: string;
  status: "ACTIVE" | "DEGRADED" | "MAINTENANCE" | "OFFLINE";
  latencyMs: number | null;
  telemetryMode: string;
  pendingCommand: string | null;
  lastHeartbeatAt: string | null;
  lastSeenAt: string | null;
}

export interface LivePartnerDevicesOverview {
  lotId: string;
  totalDevices: number;
  onlineDevices: number;
  warningDevices: number;
  openIncidents: number;
  hasLiveHardwareTelemetry: boolean;
  devices: LivePartnerDevice[];
}

export interface LivePartnerSupportTicket {
  id: string;
  code: string;
  createdAt: string;
  requesterName: string;
  subject: string;
  status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED";
  latestMessage: string | null;
  messageCount: number;
  closedAt: string | null;
}

export interface LivePartnerLot {
  id: string;
  name: string;
  address: string;
  lotType: string;
  operatingMode: "MANUAL" | "SEMI_AUTOMATED" | "AUTOMATED";
  uiPreset: "LITE" | "STANDARD" | "ADVANCED";
  configVersion: number;
  capacity: number;
  present: number;
  held: number;
  available: number;
}

export interface LivePartnerSession {
  id: string;
  lotId: string;
  plate: string;
  vehicleType: string;
  customerName: string;
  smartId: string;
  entryAt: string;
  paidAt: string | null;
  exitAt: string | null;
  totalFee: number;
  status: "ACTIVE" | "AWAITING_PAYMENT" | "PAID" | "COMPLETED" | "EXCEPTION" | "CANCELLED";
  parkingNote: string | null;
  ticketQrCode?: string | null;
  theftLocked?: boolean;
  requiresSmartPassQr?: boolean;
  exitQrVerified?: boolean;
}

export interface LiveSmartPassQrResponse {
  qrToken: string;
  smartId: string;
  issuedAt: string;
  expiresAt: string;
  ttlSeconds: number;
}

export interface LiveCapabilitiesResponse {
  lotId: string;
  lotName: string;
  lotStatus: string;
  lotType: string;
  environment: string;
  operatingMode: "MANUAL" | "SEMI_AUTOMATED" | "AUTOMATED";
  uiPreset: "LITE" | "STANDARD" | "ADVANCED";
  configVersion: number;
  capabilities: Array<{ capability: string; enabled: boolean; version: number }>;
  updatedAtUtc: string;
}

export interface LiveGoDashboard {
  userId: string;
  smartId: string;
  fullName: string;
  email: string;
  phone: string;
  wallet: {
    walletId: string | null;
    mainBalance: number;
    bonusBalance: number;
    oneTapEnabled: boolean;
    creditEnabled: boolean;
    creditLimit: number;
    creditUsed: number;
    creditStatus: string;
  };
  vehicles: Array<{
    id: string;
    plate: string;
    vehicleType: string;
    verified: boolean;
    theftLocked: boolean;
  }>;
  sessions: Array<{
    id: string;
    lotId: string;
    lotName: string;
    plate: string;
    vehicleType: string;
    entryAt: string;
    paidAt: string | null;
    exitAt: string | null;
    totalFee: number;
    status: string;
    parkingNote: string | null;
  }>;
  reservations: Array<{
    id: string;
    lotId: string;
    lotName: string;
    plate: string;
    vehicleType: string;
    arrivalAt: string;
    holdUntil: string;
    status: string;
  }>;
  transactions: Array<{
    id: string;
    createdAt: string;
    balanceType: string;
    type: string;
    delta: number;
    balanceAfter: number;
  }>;
}

export async function smartParkFetch<T>(
  path: string,
  options: {
    method?: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
    token?: string | null;
    ifMatch?: string | null;
    idempotencyKey?: string | null;
    body?: unknown;
  } = {}
): Promise<ApiResult<T>> {
  const headers: Record<string, string> = {};
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (options.token) {
    headers["Authorization"] = `Bearer ${options.token}`;
  }
  if (options.ifMatch) {
    headers["If-Match"] = options.ifMatch;
  }
  if (options.idempotencyKey) {
    headers["Idempotency-Key"] = options.idempotencyKey;
  }

  try {
    const cleanPath = path.startsWith("/") ? path.slice(1) : path;
    const response = await fetch(`/api/backend/${cleanPath}`, {
      method: options.method ?? "GET",
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      credentials: "include",
      cache: "no-store",
    });

    if (response.headers.get("X-SmartPark-Backend") === "offline") {
      return { ok: false, offline: true, status: 503, errorMessage: "Backend chưa kết nối" };
    }

    const etag = response.headers.get("ETag");
    const text = await response.text();
    let parsed: unknown = undefined;
    if (text) {
      try {
        parsed = JSON.parse(text);
      } catch {
        parsed = undefined;
      }
    }

    if (!response.ok) {
      const msg =
        parsed && typeof parsed === "object" && "message" in parsed && typeof (parsed as { message?: unknown }).message === "string"
          ? (parsed as { message: string }).message
          : `Yêu cầu thất bại (HTTP ${response.status})`;
      return { ok: false, status: response.status, etag, errorMessage: msg };
    }

    return { ok: true, status: response.status, etag, data: parsed as T };
  } catch {
    return { ok: false, offline: true, status: 0, errorMessage: "Không thể kết nối tới máy chủ" };
  }
}

export function formatShortVnTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const dd = String(d.getDate()).padStart(2, "0");
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  const hh = String(d.getHours()).padStart(2, "0");
  const mi = String(d.getMinutes()).padStart(2, "0");
  return `${dd}/${mm} ${hh}:${mi}`;
}
