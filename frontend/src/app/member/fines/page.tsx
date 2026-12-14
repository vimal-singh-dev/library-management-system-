"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, Input, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime, formatINR } from "@/lib/utils";
import type { Fine, PageResponse, Payment } from "@/types/api";

export default function MemberFinesPage() {
  const queryClient = useQueryClient();
  const [payAmount, setPayAmount] = useState("");
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);

  const { data: fines } = useQuery<PageResponse<Fine>>({
    queryKey: ["fines", "me"],
    queryFn: () => apiFetch("/api/v1/fines?size=50"),
  });

  const { data: payments } = useQuery<PageResponse<Payment>>({
    queryKey: ["payments", "me"],
    queryFn: () => apiFetch("/api/v1/payments?size=50"),
  });

  const totalOutstanding = (fines?.content || [])
    .filter((f) => ["UNPAID", "PARTIALLY_PAID"].includes(f.status))
    .reduce((acc, f) => acc + Number(f.remainingBalance ?? f.amount - f.paidAmount - f.waivedAmount), 0);

  const sandboxPayMutation = useMutation({
    mutationFn: async (amountNum: number) => {
      const idemp = `sbx-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
      const checkout = await apiFetch<{
        payment: Payment;
        providerOrderId: string;
        sampleWebhookSignature: string;
      }>("/api/v1/payments/sandbox/checkout", {
        method: "POST",
        headers: { "Idempotency-Key": idemp },
        body: JSON.stringify({ amount: amountNum }),
      });

      const payloadObj = {
        eventId: `evt_${checkout.payment.id.slice(0, 8)}`,
        orderId: checkout.providerOrderId,
        status: "SUCCEEDED",
        providerPaymentId: `pay_sbx_${checkout.payment.id.slice(0, 8)}`,
      };

      return apiFetch<{ status: string; receiptNumber: string }>("/api/v1/payments/webhooks/sandbox", {
        method: "POST",
        headers: { "X-LibraryOS-Signature": checkout.sampleWebhookSignature },
        body: JSON.stringify(payloadObj),
      });
    },
    onSuccess: (res) => {
      setPayAmount("");
      setFeedback({ type: "ok", text: `Sandbox payment settled! Receipt: ${res.receiptNumber}` });
      queryClient.invalidateQueries({ queryKey: ["fines"] });
      queryClient.invalidateQueries({ queryKey: ["payments"] });
    },
    onError: (err) => {
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "Payment failed." });
    },
  });

  const handlePaySubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const num = Number(payAmount || totalOutstanding);
    if (!Number.isFinite(num) || num <= 0) {
      setFeedback({ type: "err", text: "Enter a valid positive INR amount." });
      return;
    }
    sandboxPayMutation.mutate(num);
  };

  return (
    <PortalShell title="Fines &amp; Payments" section="member">
      <div className="space-y-6">
        <Card className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <p className="text-xs font-medium text-secondaryText">Total Outstanding Balance</p>
            <p className="mt-1 text-3xl font-bold">{formatINR(totalOutstanding)}</p>
            <p className="mt-1 text-xs text-secondaryText">Sandbox payment mode enabled (no real funds charged).</p>
          </div>

          {totalOutstanding > 0 && (
            <form onSubmit={handlePaySubmit} className="flex items-center gap-2">
              <label htmlFor="pay-amount" className="sr-only">Payment amount in INR</label>
              <Input
                id="pay-amount"
                type="number"
                step="0.01"
                min="0.01"
                max={totalOutstanding}
                placeholder={totalOutstanding.toFixed(2)}
                value={payAmount}
                onChange={(e) => setPayAmount(e.target.value)}
                className="w-36"
              />
              <Button type="submit" disabled={sandboxPayMutation.isPending}>
                {sandboxPayMutation.isPending ? "Processing..." : "Pay (Sandbox)"}
              </Button>
            </form>
          )}
        </Card>

        {feedback && (
          <div role="alert" className={`rounded-lg border px-4 py-3 text-sm ${feedback.type === "ok" ? "border-emerald-500/30 bg-emerald-500/10 text-success" : "border-red-500/30 bg-red-500/10 text-danger"}`}>
            {feedback.text}
          </div>
        )}

        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Fine Assessments</h2>
          {!fines || fines.content.length === 0 ? (
            <EmptyState title="No fines on your account" description="All returned items were on time or settled." />
          ) : (
            <Card className="overflow-x-auto p-0">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                  <tr>
                    <th className="px-4 py-3">Type &amp; Reason</th>
                    <th className="px-4 py-3">Assessed</th>
                    <th className="px-4 py-3">Paid</th>
                    <th className="px-4 py-3">Waived</th>
                    <th className="px-4 py-3">Remaining</th>
                    <th className="px-4 py-3">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {fines.content.map((f) => (
                    <tr key={f.id}>
                      <td className="px-4 py-3">
                        <p className="font-medium">{f.fineType}</p>
                        <p className="text-xs text-secondaryText">{f.description || "—"}</p>
                      </td>
                      <td className="px-4 py-3 font-mono">{formatINR(f.amount, f.currency)}</td>
                      <td className="px-4 py-3 font-mono">{formatINR(f.paidAmount, f.currency)}</td>
                      <td className="px-4 py-3 font-mono">{formatINR(f.waivedAmount, f.currency)}</td>
                      <td className="px-4 py-3 font-mono font-semibold">{formatINR(f.remainingBalance, f.currency)}</td>
                      <td className="px-4 py-3"><StatusBadge status={f.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </Card>
          )}
        </div>

        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Payment Receipts</h2>
          {!payments || payments.content.length === 0 ? (
            <p className="text-sm text-secondaryText">No payment transactions recorded yet.</p>
          ) : (
            <Card className="overflow-x-auto p-0">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                  <tr>
                    <th className="px-4 py-3">Receipt #</th>
                    <th className="px-4 py-3">Method</th>
                    <th className="px-4 py-3">Amount</th>
                    <th className="px-4 py-3">Date</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">PDF</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {payments.content.map((p) => (
                    <tr key={p.id}>
                      <td className="px-4 py-3 font-mono text-xs">{p.receiptNumber}</td>
                      <td className="px-4 py-3">{p.method}</td>
                      <td className="px-4 py-3 font-mono">{formatINR(p.amount, p.currency)}</td>
                      <td className="px-4 py-3 text-xs">{formatDateTime(p.paidAt || p.createdAt)}</td>
                      <td className="px-4 py-3"><StatusBadge status={p.status} /></td>
                      <td className="px-4 py-3 text-right">
                        <a href={`/api/v1/payments/${p.id}/receipt.pdf`} target="_blank" rel="noreferrer">
                          <Button size="sm" variant="outline">Receipt PDF</Button>
                        </a>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </Card>
          )}
        </div>
      </div>
    </PortalShell>
  );
}
