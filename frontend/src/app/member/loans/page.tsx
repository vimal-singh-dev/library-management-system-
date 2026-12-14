"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { LoanDto, PageResponse } from "@/types/api";

export default function MemberLoansPage() {
  const queryClient = useQueryClient();
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);

  const { data, isLoading } = useQuery<PageResponse<LoanDto>>({
    queryKey: ["loans", "me", "all"],
    queryFn: () => apiFetch("/api/v1/loans/me?size=50"),
  });

  const renewMutation = useMutation({
    mutationFn: (loanId: string) =>
      apiFetch<LoanDto>(`/api/v1/loans/${loanId}/renew`, {
        method: "POST",
        body: JSON.stringify({ reason: "Self-service member renewal" }),
      }),
    onSuccess: (updated) => {
      setFeedback({ type: "ok", text: `Loan renewed! New due date: ${formatDateTime(updated.dueAt)}` });
      queryClient.invalidateQueries({ queryKey: ["loans"] });
    },
    onError: (err) => {
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "Renewal failed." });
    },
  });

  return (
    <PortalShell title="Current Loans &amp; Borrowing History" section="member">
      <div className="space-y-4">
        {feedback && (
          <div role="alert" className={`rounded-lg border px-4 py-3 text-sm ${feedback.type === "ok" ? "border-emerald-500/30 bg-emerald-500/10 text-success" : "border-red-500/30 bg-red-500/10 text-danger"}`}>
            {feedback.text}
          </div>
        )}

        {isLoading ? (
          <Card><p className="text-sm text-secondaryText">Loading borrowing history...</p></Card>
        ) : !data || data.content.length === 0 ? (
          <EmptyState title="No loans recorded" description="Books you borrow from any branch will appear here with due dates and receipts." />
        ) : (
          <Card className="overflow-x-auto p-0">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                <tr>
                  <th className="px-4 py-3">Book &amp; Accession</th>
                  <th className="px-4 py-3">Receipt</th>
                  <th className="px-4 py-3">Issued</th>
                  <th className="px-4 py-3">Due Date</th>
                  <th className="px-4 py-3">Renewals</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {data.content.map((loan) => (
                  <tr key={loan.id}>
                    <td className="px-4 py-3">
                      <p className="font-medium">{loan.bookTitle}</p>
                      <p className="font-mono text-xs text-secondaryText">{loan.accessionNumber}</p>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs">{loan.receiptNumber}</td>
                    <td className="px-4 py-3 text-xs">{formatDateTime(loan.issuedAt)}</td>
                    <td className="px-4 py-3 text-xs">{formatDateTime(loan.dueAt)}</td>
                    <td className="px-4 py-3 text-xs">{loan.renewalCount}</td>
                    <td className="px-4 py-3"><StatusBadge status={loan.status} /></td>
                    <td className="px-4 py-3 text-right">
                      {["ACTIVE", "OVERDUE"].includes(loan.status) && (
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={renewMutation.isPending}
                          onClick={() => renewMutation.mutate(loan.id)}
                        >
                          Renew
                        </Button>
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
