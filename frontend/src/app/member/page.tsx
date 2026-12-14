"use client";

import React from "react";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatDateTime, formatINR } from "@/lib/utils";
import type { BookSummary, Fine, LoanDto, MemberSummary, PageResponse, ReservationDto } from "@/types/api";

export default function MemberDashboardPage() {
  const { data: member } = useQuery<MemberSummary>({
    queryKey: ["member", "me"],
    queryFn: () => apiFetch("/api/v1/members/me"),
  });
  const { data: loans } = useQuery<PageResponse<LoanDto>>({
    queryKey: ["loans", "me"],
    queryFn: () => apiFetch("/api/v1/loans/me?size=10"),
  });
  const { data: reservations } = useQuery<PageResponse<ReservationDto>>({
    queryKey: ["reservations", "me"],
    queryFn: () => apiFetch("/api/v1/reservations/me?size=10"),
  });
  const { data: fines } = useQuery<PageResponse<Fine>>({
    queryKey: ["fines", "me"],
    queryFn: () => apiFetch("/api/v1/fines?size=20"),
  });
  const { data: recommendations } = useQuery<BookSummary[]>({
    queryKey: ["ai", "recommendations"],
    queryFn: () => apiFetch("/api/v1/ai/recommendations"),
  });

  const activeLoans = (loans?.content || []).filter((l) => ["ACTIVE", "OVERDUE"].includes(l.status));
  const openReservations = (reservations?.content || []).filter((r) => ["WAITING", "ALLOCATED"].includes(r.status));
  const totalUnpaid = (fines?.content || [])
    .filter((f) => ["UNPAID", "PARTIALLY_PAID"].includes(f.status))
    .reduce((acc, f) => acc + Number(f.remainingBalance ?? f.amount - f.paidAmount - f.waivedAmount), 0);

  return (
    <PortalShell title="Member Dashboard" section="member">
      <div className="space-y-6">
        {member && (
          <Card className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <div className="flex items-center gap-2">
                <span className="font-mono text-xs rounded bg-muted px-2 py-0.5">{member.memberCode}</span>
                <StatusBadge status={member.status} />
              </div>
              <h2 className="mt-2 text-xl font-semibold">Welcome back, {member.fullName}</h2>
              <p className="text-sm text-secondaryText">
                {member.memberType} Membership {member.membershipEndDate ? `• Valid until ${member.membershipEndDate}` : ""}
              </p>
            </div>
            <Link href="/member/card">
              <Button variant="outline">View Digital QR Card</Button>
            </Link>
          </Card>
        )}

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card>
            <p className="text-xs font-medium text-secondaryText">Active Loans</p>
            <p className="mt-2 text-2xl font-bold">{activeLoans.length}</p>
            <Link href="/member/loans" className="mt-2 inline-block text-xs text-primary hover:underline">Manage loans →</Link>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Open Reservations</p>
            <p className="mt-2 text-2xl font-bold">{openReservations.length}</p>
            <Link href="/member/reservations" className="mt-2 inline-block text-xs text-primary hover:underline">View queue →</Link>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Outstanding Fines</p>
            <p className="mt-2 text-2xl font-bold">{formatINR(totalUnpaid)}</p>
            <Link href="/member/fines" className="mt-2 inline-block text-xs text-primary hover:underline">Pay or view ledger →</Link>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Next Due Date</p>
            <p className="mt-2 text-sm font-semibold">
              {activeLoans[0] ? formatDateTime(activeLoans[0].dueAt) : "No active loans"}
            </p>
          </Card>
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-3">
            <h3 className="font-semibold">Active Borrowings</h3>
            {activeLoans.length === 0 ? (
              <p className="text-sm text-secondaryText">You have no books checked out right now.</p>
            ) : (
              <div className="divide-y divide-border">
                {activeLoans.slice(0, 5).map((loan) => (
                  <div key={loan.id} className="flex items-center justify-between py-2.5 text-sm">
                    <div>
                      <p className="font-medium">{loan.bookTitle}</p>
                      <p className="text-xs text-secondaryText font-mono">{loan.accessionNumber} • Due {formatDateTime(loan.dueAt)}</p>
                    </div>
                    <StatusBadge status={loan.status} />
                  </div>
                ))}
              </div>
            )}
          </Card>

          <Card className="space-y-3">
            <h3 className="font-semibold">Recommended From Catalog</h3>
            <div className="divide-y divide-border">
              {(recommendations || []).slice(0, 4).map((b) => (
                <div key={b.id} className="flex items-center justify-between py-2.5 text-sm">
                  <div>
                    <p className="font-medium">{b.title}</p>
                    <p className="text-xs text-secondaryText">{b.authors.join(", ")}</p>
                  </div>
                  <Link href={`/books/${b.id}`}>
                    <Button size="sm" variant="outline">View</Button>
                  </Link>
                </div>
              ))}
            </div>
          </Card>
        </div>
      </div>
    </PortalShell>
  );
}
