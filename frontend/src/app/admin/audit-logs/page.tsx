"use client";

import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Card, Input } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { PageResponse } from "@/types/api";

interface AuditEntry {
  id: string;
  actorEmail: string | null;
  action: string;
  entityType: string;
  entityId: string | null;
  correlationId: string | null;
  createdAt: string;
}

export default function AdminAuditLogsPage() {
  const [actionFilter, setActionFilter] = useState("");

  const { data } = useQuery<PageResponse<AuditEntry>>({
    queryKey: ["admin", "audit-logs", actionFilter],
    queryFn: () =>
      apiFetch(`/api/v1/audit-logs?size=40${actionFilter ? `&action=${encodeURIComponent(actionFilter)}` : ""}`),
  });

  return (
    <PortalShell title="Security &amp; Activity Audit Logs" section="admin">
      <div className="space-y-4">
        <Input
          placeholder="Filter by action (e.g. LOGIN, BOOK_ISSUED, FINE_WAIVED)..."
          value={actionFilter}
          onChange={(e) => setActionFilter(e.target.value)}
          className="max-w-sm"
        />
        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Timestamp</th>
                <th className="px-4 py-3">Action</th>
                <th className="px-4 py-3">Actor</th>
                <th className="px-4 py-3">Entity</th>
                <th className="px-4 py-3">Correlation ID</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(data?.content || []).map((a) => (
                <tr key={a.id}>
                  <td className="px-4 py-2.5 text-xs">{formatDateTime(a.createdAt)}</td>
                  <td className="px-4 py-2.5 font-mono text-xs font-semibold">{a.action}</td>
                  <td className="px-4 py-2.5 text-xs">{a.actorEmail || "SYSTEM"}</td>
                  <td className="px-4 py-2.5 font-mono text-xs">{a.entityType}:{a.entityId?.slice(0, 8)}</td>
                  <td className="px-4 py-2.5 font-mono text-xs text-secondaryText">{a.correlationId || "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      </div>
    </PortalShell>
  );
}
