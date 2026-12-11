"use client";

import { createContext, useContext, useState, type ReactNode } from "react";
import type { PlatformRole } from "@smartpark/ui";
import { INITIAL_AUDIT_LOGS, type AuditLogItem } from "@/lib/mock-data";

interface RoleContextValue {
  role: PlatformRole;
  setRole: (role: PlatformRole) => void;
  auditLogs: AuditLogItem[];
  appendAuditLog: (screenCode: string, action: string, target: string) => void;
}

const RoleContext = createContext<RoleContextValue | null>(null);

export function RoleProvider({ children }: { children: ReactNode }) {
  const [role, setRole] = useState<PlatformRole>("SYS_ADMIN");
  const [auditLogs, setAuditLogs] = useState<AuditLogItem[]>(INITIAL_AUDIT_LOGS);

  function appendAuditLog(screenCode: string, action: string, target: string) {
    const now = new Date().toISOString().replace("T", " ").slice(0, 19);
    setAuditLogs((prev) => [
      {
        id: `AUD-${1043 + prev.length}`,
        timestamp: now,
        actorRole: role,
        screenCode,
        action,
        target,
      },
      ...prev,
    ]);
  }

  return (
    <RoleContext.Provider value={{ role, setRole, auditLogs, appendAuditLog }}>
      {children}
    </RoleContext.Provider>
  );
}

export function useControlRole(): RoleContextValue {
  const ctx = useContext(RoleContext);
  if (!ctx) {
    throw new Error("useControlRole must be used within RoleProvider");
  }
  return ctx;
}
