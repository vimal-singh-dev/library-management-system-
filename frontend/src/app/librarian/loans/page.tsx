"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { LoanDto, PageResponse } from "@/types/api";

export default function LibrarianLoansPage() {
  const queryClient = useQueryClient();
  const [filter, setFilter] = useState("ACTIVE,OVERDUE");
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data } = useQuery<PageResponse<LoanDto>>({
    queryKey: ["librarian", "loans", filter],
    queryFn: () => apiFetch(`/api/v1/loans?status=${filter}&size=50`),
  });

  const renewMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/loans/${id}/renew`, { method: "POST", body: JSON.stringify({ reason: "Desk renewal" }) }),
    onSuccess: () => {
      setFeedback("Loan renewed.");
      queryClient.invalidateQueries({ queryKey: ["librarian", "loans"] });
    },
    onError: (e) => setFeedback(e instanceof ApiError ? e.message : "Renewal failed."),
  });

  return (
    <PortalShell title="Active &amp; Overdue Loans" section="librarian">
      <div className="space-y-4">
        <div className="flex items-center justify-between gap-4">
          <Select aria-label="Filter loan status" value={filter} onChange={(e) => setFilter(e.target.value)} className="max-w-xs">
            <option value="ACTIVE,OVERDUE">Active &amp; Overdue</option>
            <option value="OVERDUE">Overdue Only</option>
            <option value="RETURNED">Returned</option>
          </Select>
        </div>

        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        {!data || data.content.length === 0 ? (
          <EmptyState title="No loans match this filter" description="Switch filter above to view returned or overdue items." />
        ) : (
          <Card className="overflow-x-auto p-0">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                <tr>
                  <th className="px-4 py-3">Book &amp; Copy</th>
                  <th className="px-4 py-3">Member</th>
                  <th className="px-4 py-3">Due Date</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {data.content.map((l) => (
                  <tr key={l.id}>
                    <td className="px-4 py-3">
                      <p className="font-medium">{l.bookTitle}</p>
                      <p className="font-mono text-xs text-secondaryText">{l.accessionNumber}</p>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{l.memberCode}</td>
                    <td className="px-4 py-3 text-xs">{formatDateTime(l.dueAt)}</td>
                    <td className="px-4 py-3"><StatusBadge status={l.status} /></td>
                    <td className="px-4 py-3 text-right">
                      {["ACTIVE", "OVERDUE"].includes(l.status) && (
                        <Button size="sm" variant="outline" onClick={() => renewMutation.mutate(l.id)}>Renew</Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Card>
        )}
      </div>
    </PortalShell>
  );
}
