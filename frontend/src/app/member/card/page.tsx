"use client";

import React from "react";
import { useQuery } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";

interface DigitalCard {
  memberId: string;
  memberCode: string;
  fullName: string;
  email: string;
  memberType: string;
  status: string;
  validUntil: string | null;
  qrToken: string;
  qrPngBase64: string;
}

export default function DigitalMembershipCardPage() {
  const { data: card, isLoading } = useQuery<DigitalCard>({
    queryKey: ["member", "card"],
    queryFn: () => apiFetch("/api/v1/members/me/card"),
  });

  return (
    <PortalShell title="Digital Membership Card" section="member">
      {isLoading || !card ? (
        <Card><p className="text-sm text-secondaryText">Generating QR membership card...</p></Card>
      ) : (
        <div className="mx-auto max-w-md space-y-4">
          <Card className="space-y-5 border-2 border-primary/20">
            <div className="flex items-center justify-between border-b border-border pb-3">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-primary">LibraryOS Digital Pass</p>
                <h2 className="text-lg font-bold">{card.fullName}</h2>
                <p className="text-xs text-secondaryText">{card.email}</p>
              </div>
              <StatusBadge status={card.status} />
            </div>

            <div className="flex flex-col items-center gap-3 py-2">
              <img
                src={`data:image/png;base64,${card.qrPngBase64}`}
                alt={`Membership QR code for ${card.memberCode}`}
                className="h-48 w-48 rounded-lg border border-border bg-white p-2"
              />
              <p className="font-mono text-sm font-bold tracking-wider">{card.memberCode}</p>
            </div>

            <div className="grid grid-cols-2 gap-3 border-t border-border pt-3 text-xs">
              <div>
                <span className="text-secondaryText">Category</span>
                <p className="font-semibold">{card.memberType}</p>
              </div>
              <div>
                <span className="text-secondaryText">Valid Until</span>
                <p className="font-semibold">{card.validUntil || "Active"}</p>
              </div>
            </div>
          </Card>

          <Button variant="outline" className="w-full print:hidden" onClick={() => window.print()}>
            Print Membership Card
          </Button>
        </div>
      )}
    </PortalShell>
  );
}
