import type {
  CapacitySnapshot,
  LotType,
  OperatingMode,
  PlatformRole,
  SessionLifecycleState,
} from "@smartpark/ui";

export interface PartnerItem {
  id: string;
  name: string;
  ownerName: string;
  lotType: LotType;
  operatingMode: OperatingMode;
  status: "ACTIVE" | "PENDING_APPROVAL" | "SUSPENDED";
  lotsCount: number;
  monthlyRevenue: number;
}

export interface ParkingLotItem {
  id: string;
  name: string;
  partnerName: string;
  lotType: LotType;
  operatingMode: OperatingMode;
  indoor: boolean;
  snapshot: CapacitySnapshot;
  status: "ONLINE" | "DEGRADED" | "MAINTENANCE";
}

export interface SystemSessionItem {
  id: string;
  plate: string;
  customer: string;
  smartId: string;
  lotName: string;
  entryTime: string;
  fee: number;
  state: SessionLifecycleState;
}

export interface PostpaidAccountItem {
  smartId: string;
  customerName: string;
  tier: string;
  limit: number;
  currentDebt: number;
  overdueDays: number;
  status: "ACTIVE" | "POSTPAID_LOCKED" | "ACCOUNT_SUSPENDED";
}

export interface AuditLogItem {
  id: string;
  timestamp: string;
  actorRole: PlatformRole;
  screenCode: string;
  action: string;
  target: string;
}

export const TOPUP_DENOMINATIONS_SANDBOX: ReadonlyArray<{
  pay: number;
  main: number;
  bonus: number;
  points: number;
  label: string;
}> = [
  { pay: 50000, main: 50000, bonus: 0, points: 50, label: "—" },
  { pay: 100000, main: 100000, bonus: 5000, points: 100, label: "Phổ biến" },
  { pay: 200000, main: 200000, bonus: 20000, points: 220, label: "Khuyên dùng" },
  { pay: 500000, main: 500000, bonus: 60000, points: 600, label: "VIP" },
];
