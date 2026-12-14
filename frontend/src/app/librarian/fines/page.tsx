"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { useAuth } from "@/components/providers/AppProviders";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatINR } from "@/lib/utils";
import type { Fine, PageResponse } from "@/types/api";

export default function LibrarianFinesPage() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [collectAmounts, setCollectAmounts] = useState<Record<string, string>>({});
  const [methods, setMethods] = useState<Record<string, string>>({});
  const [feedback, setFeedback] = useState<string | null>(null);

  const isAdmin = user?.roles.some((r) => ["LIBRARY_ADMIN", "SUPER_ADMIN"].includes(r));

  const { data: fines } = useQuery<PageResponse<Fine>>({
    queryKey: ["librarian", "fines"],
    queryFn: () => apiFetch("/api/v1/fines?size=50"),
  });

  const collectMutation = useMutation({
    mutationFn: ({ fine, amount, method }: { fine: Fine; amount: number; method: string }) =>
      apiFetch("/api/v1/payments", {
        method: "POST",
        headers: { "Idempotency-Key": `desk-${fine.id}-${Date.now()}` },
        body: JSON.stringify({ memberId: fine.memberId, fineId: fine.id, amount, method }),
      }),
    onSuccess: () => {
      setFeedback("Payment collected and receipt generated.");
      queryClient.invalidateQueries({ queryKey: ["librarian", "fines"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "Collection failed."),
  });

  const waiveMutation = useMutation({
    mutationFn: (fineId: string) =>
      apiFetch(`/api/v1/fines/${fineId}/waive`, {
        method: "POST",
        body: JSON.stringify({ reason: "Approved administrative waiver" }),
      }),
    onSuccess: () => {
      setFeedback("Fine waived.");
      queryClient.invalidateQueries({ queryKey: ["librarian", "fines"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "Waiver failed."),
  });

  return (
    <PortalShell title="Fine Collection &amp; Waivers" section="librarian">
      <div className="space-y-4">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Type &amp; Description</th>
                <th className="px-4 py-3">Remaining</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Collect / Waive</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(fines?.content || []).map((f) => {
                const rem = Number(f.remainingBalance ?? f.amount - f.paidAmount - f.waivedAmount);
                return (
                  <tr key={f.id}>
                    <td className="px-4 py-3">
                      <p className="font-medium">{f.fineType}</p>
                      <p className="text-xs text-secondaryText">{f.description || "—"}</p>
                    </td>
                    <td className="px-4 py-3 font-mono font-semibold">{formatINR(rem, f.currency)}</td>
                    <td className="px-4 py-3"><StatusBadge status={f.status} /></td>
                    <td className="px-4 py-3">
                      {rem > 0 && (
                        <div className="flex flex-wrap items-center gap-2">
                          <Input
                            type="number"
                            step="0.01"
                            placeholder={rem.toFixed(2)}
                            value={collectAmounts[f.id] || ""}
                            onChange={(e) => setCollectAmounts((prev) => ({ ...prev, [f.id]: e.target.value }))}
                            className="w-24 h-8 text-xs"
                          />
                          <Select
                            value={methods[f.id] || "CASH"}
                            onChange={(e) => setMethods((prev) => ({ ...prev, [f.id]: e.target.value }))}
                            className="w-24 h-8 text-xs"
                          >
                            <option value="CASH">CASH</option>
                            <option value="UPI">UPI</option>
                            <option value="CARD">CARD</option>
                          </Select>
                          <Button
                            size="sm"
                            onClick={() =>
                              collectMutation.mutate({
                                fine: f,
                                amount: Number(collectAmounts[f.id] || rem),
                                method: methods[f.id] || "CASH",
                              })
                            }
                          >
                            Collect
                          </Button>
                          {isAdmin && (
                            <Button size="sm" variant="outline" onClick={() => waiveMutation.mutate(f.id)}>
                              Waive
                            </Button>
                          )}
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </Card>
      </div>
    </PortalShell>
  );
}
