"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { BookCopy, Branch, PageResponse } from "@/types/api";

interface InventoryAudit {
  id: string;
  auditName: string;
  status: string;
  totalExpected: number;
  totalVerified: number;
  totalMissing: number;
}

export default function LibrarianInventoryPage() {
  const queryClient = useQueryClient();
  const [auditName, setAuditName] = useState("");
  const [activeAuditId, setActiveAuditId] = useState<string | null>(null);
  const [scanCode, setScanCode] = useState("");
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: copies } = useQuery<PageResponse<BookCopy>>({
    queryKey: ["inventory", "copies"],
    queryFn: () => apiFetch("/api/v1/copies?size=40"),
  });

  const { data: audits } = useQuery<InventoryAudit[]>({
    queryKey: ["inventory", "audits"],
    queryFn: () => apiFetch("/api/v1/inventory/audits"),
  });

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches"],
    queryFn: () => apiFetch("/api/v1/branches"),
  });

  const stateMutation = useMutation({
    mutationFn: ({ copyId, status }: { copyId: string; status: string }) =>
      apiFetch(`/api/v1/copies/${copyId}/state`, {
        method: "PATCH",
        body: JSON.stringify({ status, reason: "Updated from Librarian Inventory Console" }),
      }),
    onSuccess: () => {
      setFeedback("Copy state updated.");
      queryClient.invalidateQueries({ queryKey: ["inventory", "copies"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "State transition rejected."),
  });

  const startAudit = useMutation({
    mutationFn: () =>
      apiFetch<InventoryAudit>("/api/v1/inventory/audits", {
        method: "POST",
        body: JSON.stringify({ branchId: branches?.[0]?.id, auditName: auditName || "Quarterly Verification" }),
      }),
    onSuccess: (audit) => {
      setActiveAuditId(audit.id);
      setAuditName("");
      queryClient.invalidateQueries({ queryKey: ["inventory", "audits"] });
    },
  });

  const scanAudit = useMutation({
    mutationFn: () =>
      apiFetch(`/api/v1/inventory/audits/${activeAuditId}/scan`, {
        method: "POST",
        body: JSON.stringify({ code: scanCode, observedCondition: "GOOD" }),
      }),
    onSuccess: () => {
      setScanCode("");
      setFeedback("Audit scan recorded.");
      queryClient.invalidateQueries({ queryKey: ["inventory", "audits"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "Scan failed."),
  });

  return (
    <PortalShell title="Inventory, Copy States &amp; Stock Audits" section="librarian">
      <div className="space-y-6">
        {feedback && <div role="alert" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <Card className="space-y-4">
          <h2 className="font-semibold">Stock Verification Audit</h2>
          <div className="flex flex-wrap gap-2">
            <Input placeholder="Audit title (e.g. Dec 2026 Stock Check)" value={auditName} onChange={(e) => setAuditName(e.target.value)} className="max-w-sm" />
            <Button onClick={() => startAudit.mutate()} disabled={startAudit.isPending}>Start Branch Audit</Button>
          </div>
          {(audits || []).length > 0 && (
            <div className="space-y-2 border-t border-border pt-3">
              {audits?.slice(0, 3).map((a) => (
                <div key={a.id} className="flex flex-wrap items-center justify-between gap-2 rounded border border-border p-3 text-xs">
                  <div>
                    <p className="font-semibold text-sm">{a.auditName}</p>
                    <p>Verified {a.totalVerified} / {a.totalExpected} • Missing: {a.totalMissing}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <StatusBadge status={a.status} />
                    {a.status === "IN_PROGRESS" && (
                      <Button size="sm" variant="outline" onClick={() => setActiveAuditId(a.id)}>Scan Copies</Button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
          {activeAuditId && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                scanAudit.mutate();
              }}
              className="flex gap-2"
            >
              <Input placeholder="Scan copy barcode/accession to verify..." value={scanCode} onChange={(e) => setScanCode(e.target.value)} required />
              <Button type="submit">Verify Copy</Button>
            </form>
          )}
        </Card>

        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Accession #</th>
                <th className="px-4 py-3">Condition</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Barcode PNG</th>
                <th className="px-4 py-3">Transition State</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(copies?.content || []).map((c) => (
                <tr key={c.id}>
                  <td className="px-4 py-3 font-mono text-xs">{c.accessionNumber}</td>
                  <td className="px-4 py-3 text-xs">{c.physicalCondition}</td>
                  <td className="px-4 py-3"><StatusBadge status={c.status} /></td>
                  <td className="px-4 py-3">
                    <a href={`/api/v1/books/barcode/${encodeURIComponent(c.barcode)}.png`} target="_blank" rel="noreferrer" className="text-xs text-primary hover:underline">
                      Barcode
                    </a>
                  </td>
                  <td className="px-4 py-3">
                    <Select
                      aria-label={`Change state for ${c.accessionNumber}`}
                      value={c.status}
                      onChange={(e) => stateMutation.mutate({ copyId: c.id, status: e.target.value })}
                      className="h-8 text-xs"
                    >
                      <option value="AVAILABLE">AVAILABLE</option>
                      <option value="UNDER_REPAIR">UNDER_REPAIR</option>
                      <option value="DAMAGED">DAMAGED</option>
                      <option value="LOST">LOST</option>
                      <option value="WITHDRAWN">WITHDRAWN</option>
                    </Select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      </div>
    </PortalShell>
  );
}
