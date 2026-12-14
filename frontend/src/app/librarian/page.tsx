"use client";

import React, { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { ScanBarcode, CheckCircle2 } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime, formatINR } from "@/lib/utils";
import type { BookCopy, LoanDto, MemberSummary } from "@/types/api";

export default function LibrarianCirculationDeskPage() {
  const [memberQuery, setMemberQuery] = useState("");
  const [member, setMember] = useState<MemberSummary | null>(null);
  const [issueCopyCode, setIssueCopyCode] = useState("");
  const [returnCopyCode, setReturnCopyCode] = useState("");
  const [returnCondition, setReturnCondition] = useState("GOOD");
  const [scannedCopy, setScannedCopy] = useState<BookCopy | null>(null);
  const [receiptLoan, setReceiptLoan] = useState<LoanDto | null>(null);
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);

  const lookupMember = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      const m = await apiFetch<MemberSummary>(`/api/v1/members/lookup/${encodeURIComponent(memberQuery.trim())}`);
      setMember(m);
    } catch (err) {
      setMember(null);
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "Member not found." });
    }
  };

  const lookupCopy = async (code: string) => {
    if (!code.trim()) return;
    try {
      const c = await apiFetch<BookCopy>(`/api/v1/copies/by-code/${encodeURIComponent(code.trim())}`);
      setScannedCopy(c);
    } catch {
      setScannedCopy(null);
    }
  };

  const issueMutation = useMutation({
    mutationFn: () =>
      apiFetch<LoanDto>("/api/v1/loans/issue", {
        method: "POST",
        body: JSON.stringify({ copyCode: issueCopyCode.trim(), memberId: member?.id }),
      }),
    onSuccess: (loan) => {
      setReceiptLoan(loan);
      setIssueCopyCode("");
      setFeedback({ type: "ok", text: `Issued ${loan.accessionNumber} to ${loan.memberCode} (Receipt ${loan.receiptNumber})` });
    },
    onError: (err) => {
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "Issue failed." });
    },
  });

  const returnMutation = useMutation({
    mutationFn: () =>
      apiFetch<LoanDto>("/api/v1/loans/return", {
        method: "POST",
        body: JSON.stringify({ copyCode: returnCopyCode.trim(), condition: returnCondition }),
      }),
    onSuccess: (loan) => {
      setReceiptLoan(loan);
      setReturnCopyCode("");
      setFeedback({
        type: "ok",
        text: `Returned ${loan.accessionNumber}. Fine assessed: ${formatINR(loan.fineAssessed)}`,
      });
    },
    onError: (err) => {
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "Return failed." });
    },
  });

  return (
    <PortalShell title="Circulation Desk (Issue &amp; Return)" section="librarian">
      <div className="space-y-6">
        {feedback && (
          <div role="alert" className={`flex items-center gap-2 rounded-lg border px-4 py-3 text-sm ${feedback.type === "ok" ? "border-emerald-500/30 bg-emerald-500/10 text-success" : "border-red-500/30 bg-red-500/10 text-danger"}`}>
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{feedback.text}</span>
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          {/* Issue Pane */}
          <Card className="space-y-4">
            <div className="flex items-center gap-2">
              <ScanBarcode className="h-5 w-5 text-primary" />
              <h2 className="text-lg font-semibold">Issue Book</h2>
            </div>

            <form onSubmit={lookupMember} className="flex gap-2">
              <Input
                placeholder="Scan Member QR or enter Member Code (e.g. STU-2026-101)"
                value={memberQuery}
                onChange={(e) => setMemberQuery(e.target.value)}
                required
              />
              <Button type="submit" variant="outline">Find Member</Button>
            </form>

            {member && (
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-sm space-y-1">
                <div className="flex items-center justify-between">
                  <span className="font-semibold">{member.fullName}</span>
                  <StatusBadge status={member.status} />
                </div>
                <p className="font-mono text-xs text-secondaryText">{member.memberCode} • {member.memberType}</p>
              </div>
            )}

            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (member) issueMutation.mutate();
              }}
              className="space-y-3 border-t border-border pt-3"
            >
              <label htmlFor="issue-copy" className="block text-xs font-medium">Copy Accession / Barcode</label>
              <div className="flex gap-2">
                <Input
                  id="issue-copy"
                  placeholder="e.g. ACC-2026-0005"
                  value={issueCopyCode}
                  onChange={(e) => setIssueCopyCode(e.target.value)}
                  onBlur={() => lookupCopy(issueCopyCode)}
                  required
                />
                <Button type="submit" disabled={!member || issueMutation.isPending}>
                  {issueMutation.isPending ? "Issuing..." : "Issue Book"}
                </Button>
              </div>
              {scannedCopy && (
                <p className="text-xs text-secondaryText font-mono">
                  Scanned: {scannedCopy.accessionNumber} • Status: {scannedCopy.status} • Condition: {scannedCopy.physicalCondition}
                </p>
              )}
            </form>
          </Card>

          {/* Return Pane */}
          <Card className="space-y-4">
            <div className="flex items-center gap-2">
              <ScanBarcode className="h-5 w-5 text-primary" />
              <h2 className="text-lg font-semibold">Return Book</h2>
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                returnMutation.mutate();
              }}
              className="space-y-4"
            >
              <div>
                <label htmlFor="return-copy" className="mb-1 block text-xs font-medium">Scan / Enter Copy Accession or Barcode</label>
                <Input
                  id="return-copy"
                  placeholder="e.g. ACC-2026-0001"
                  value={returnCopyCode}
                  onChange={(e) => setReturnCopyCode(e.target.value)}
                  required
                />
              </div>

              <div>
                <label htmlFor="return-cond" className="mb-1 block text-xs font-medium">Observed Physical Condition</label>
                <Select id="return-cond" value={returnCondition} onChange={(e) => setReturnCondition(e.target.value)}>
                  <option value="NEW">NEW</option>
                  <option value="GOOD">GOOD</option>
                  <option value="FAIR">FAIR</option>
                  <option value="POOR">POOR</option>
                  <option value="DAMAGED">DAMAGED (Quarantine)</option>
                </Select>
              </div>

              <Button type="submit" className="w-full" disabled={returnMutation.isPending}>
                {returnMutation.isPending ? "Processing Return..." : "Complete Return & Allocate Queue"}
              </Button>
            </form>
          </Card>
        </div>

        {receiptLoan && (
          <Card className="space-y-2 border-primary/30">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">Transaction Receipt — {receiptLoan.receiptNumber}</h3>
              <Button size="sm" variant="outline" className="print:hidden" onClick={() => window.print()}>
                Print Receipt
              </Button>
            </div>
            <div className="grid gap-2 text-xs sm:grid-cols-4">
              <div><span className="text-secondaryText">Title:</span> <p className="font-medium">{receiptLoan.bookTitle}</p></div>
              <div><span className="text-secondaryText">Copy:</span> <p className="font-mono">{receiptLoan.accessionNumber}</p></div>
              <div><span className="text-secondaryText">Member:</span> <p className="font-mono">{receiptLoan.memberCode}</p></div>
              <div><span className="text-secondaryText">Due / Returned:</span> <p>{formatDateTime(receiptLoan.returnedAt || receiptLoan.dueAt)}</p></div>
            </div>
          </Card>
        )}
      </div>
    </PortalShell>
  );
}
