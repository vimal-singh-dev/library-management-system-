"use client";

import React, { useEffect, useState } from "react";
import dynamic from "next/dynamic";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { QrCode, Download, CalendarClock, CreditCard, MapPin } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Card, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { FloorPlanVersion, LiveSeatView, ReadingRoom } from "@/types/seating";

const FloorPlanCanvas = dynamic(() => import("@/components/seating/FloorPlanCanvas"), { ssr: false });

export default function MemberSeatingPortalPage() {
  const qc = useQueryClient();
  const [selectedRoomId, setSelectedRoomId] = useState("");
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const { data: portal } = useQuery<{
    member: { id: string; branchId: string; memberCode: string };
    memberships: { id: string; seatId?: string; status: string; endAt: string; lockerNumber?: string; agreedTotalFee: number }[];
    invoices: { id: string; invoiceNumber: string; totalAmount: number; paidAmount: number; status: string; dueAt: string }[];
    cards: { id: string; cardNumber: string; qrToken: string; status: string; expiresAt?: string }[];
    attendance: { id: string; checkInAt: string; checkOutAt?: string; durationMinutes?: number; status: string }[];
  }>({
    queryKey: ["my-study-portal"],
    queryFn: () => apiFetch("/api/v1/seat-memberships/my"),
  });

  const branchId = portal?.member?.branchId;
  const { data: buildings = [] } = useQuery<{ id: string }[]>({
    queryKey: ["my-buildings", branchId],
    enabled: Boolean(branchId),
    queryFn: () => apiFetch(`/api/v1/buildings?branchId=${branchId}`),
  });
  const { data: floors = [] } = useQuery<{ id: string }[]>({
    queryKey: ["my-floors", buildings[0]?.id],
    enabled: Boolean(buildings[0]?.id),
    queryFn: () => apiFetch(`/api/v1/floors?buildingId=${buildings[0].id}`),
  });
  const { data: rooms = [] } = useQuery<ReadingRoom[]>({
    queryKey: ["my-rooms", floors[0]?.id],
    enabled: Boolean(floors[0]?.id),
    queryFn: () => apiFetch(`/api/v1/rooms?floorId=${floors[0].id}`),
  });

  useEffect(() => {
    if (!selectedRoomId && rooms.length > 0) setSelectedRoomId(rooms[0].id);
  }, [rooms, selectedRoomId]);

  const { data: availability } = useQuery<{ seats: LiveSeatView[]; publishedVersion?: FloorPlanVersion }>({
    queryKey: ["member-seat-map", selectedRoomId],
    enabled: Boolean(selectedRoomId),
    queryFn: () => apiFetch(`/api/v1/seats/availability?readingRoomId=${selectedRoomId}`),
  });

  const reserveMut = useMutation({
    mutationFn: (seatId: string) => {
      const start = new Date(Date.now() + 3600_000).toISOString();
      const end = new Date(Date.now() + 4 * 3600_000).toISOString();
      return apiFetch("/api/v1/seat-reservations", {
        method: "POST",
        body: JSON.stringify({
          branchId,
          seatId,
          desiredStartAt: start,
          desiredEndAt: end,
          holdOnly: false,
          notes: "Member portal booking",
        }),
      });
    },
    onSuccess: () => {
      setErrorMsg(null);
      setFeedback("Seat reservation confirmed.");
      qc.invalidateQueries({ queryKey: ["member-seat-map"] });
      qc.invalidateQueries({ queryKey: ["my-study-portal"] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const activeMs = portal?.memberships?.[0];
  const activeCard = portal?.cards?.find((c) => c.status === "ACTIVE") || portal?.cards?.[0];

  return (
    <PortalShell section="member" title="My Study Seat & Membership Pass">
      <div className="space-y-5">
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <Card className="p-5 space-y-2">
            <h2 className="flex items-center gap-2 text-sm font-semibold text-secondaryText">
              <MapPin className="h-4 w-4 text-primary" /> Assigned Study Seat
            </h2>
            {activeMs ? (
              <>
                <p className="text-2xl font-bold">
                  {availability?.seats?.find((s) => s.seatId === activeMs.seatId)?.seatNumber || "Flexible Seat"}
                </p>
                <div className="flex items-center gap-2 text-xs">
                  <StatusBadge status={activeMs.status} />
                  <span>Valid until {activeMs.endAt.slice(0, 10)}</span>
                </div>
                {activeMs.lockerNumber && <p className="text-xs text-secondaryText">Locker: {activeMs.lockerNumber}</p>}
              </>
            ) : (
              <p className="text-sm text-secondaryText">No active study membership yet. Select an available seat below to reserve.</p>
            )}
          </Card>

          <Card className="p-5 space-y-2">
            <h2 className="flex items-center gap-2 text-sm font-semibold text-secondaryText">
              <QrCode className="h-4 w-4 text-primary" /> Digital QR Study Pass
            </h2>
            {activeCard ? (
              <div className="flex items-center gap-4">
                <img
                  src={`/api/v1/membership-cards/${activeCard.id}/qr.png`}
                  alt="Study membership QR code"
                  className="h-20 w-20 rounded border border-border bg-white p-1"
                />
                <div className="space-y-1.5 text-xs">
                  <p className="font-mono font-semibold">{activeCard.cardNumber}</p>
                  <StatusBadge status={activeCard.status} />
                  <div>
                    <a
                      href={`/api/v1/membership-cards/${activeCard.id}/pdf`}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1 text-primary font-medium hover:underline"
                    >
                      <Download className="h-3.5 w-3.5" /> Download CR80 PDF
                    </a>
                  </div>
                </div>
              </div>
            ) : (
              <p className="text-sm text-secondaryText">Card will appear here once issued.</p>
            )}
          </Card>

          <Card className="p-5 space-y-2">
            <h2 className="flex items-center gap-2 text-sm font-semibold text-secondaryText">
              <CreditCard className="h-4 w-4 text-primary" /> Membership Invoices
            </h2>
            {(portal?.invoices || []).slice(0, 3).map((inv) => (
              <div key={inv.id} className="flex items-center justify-between text-xs border-b border-border pb-1.5 last:border-0">
                <div>
                  <p className="font-medium">{inv.invoiceNumber}</p>
                  <p className="text-secondaryText">Due {inv.dueAt.slice(0, 10)}</p>
                </div>
                <div className="text-right">
                  <p className="font-semibold">INR {Number(inv.totalAmount).toFixed(2)}</p>
                  <StatusBadge status={inv.status} />
                </div>
              </div>
            ))}
          </Card>
        </div>

        {/* Simplified Privacy-Safe Member Floor Plan */}
        <Card className="p-5 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-base font-semibold">Reading Hall Floor Plan (Privacy-Safe View)</h2>
              <p className="text-xs text-secondaryText">Click any green (AVL) seat to place a 3-hour advance booking.</p>
            </div>
            <Select value={selectedRoomId} onChange={(e) => setSelectedRoomId(e.target.value)} className="w-64">
              {rooms.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
            </Select>
          </div>
          {feedback && <p className="rounded bg-emerald-50 px-3 py-2 text-sm text-emerald-800">{feedback}</p>}
          {errorMsg && <p className="rounded bg-red-50 px-3 py-2 text-sm text-red-700">{errorMsg}</p>}
          <FloorPlanCanvas
            mode="MEMBER"
            canvasWidth={availability?.publishedVersion?.canvasWidth || 1200}
            canvasHeight={availability?.publishedVersion?.canvasHeight || 760}
            gridSize={availability?.publishedVersion?.gridSize || 20}
            zoom={0.85}
            objects={availability?.publishedVersion?.layoutJson || []}
            liveSeats={availability?.seats || []}
            highlightSeatId={activeMs?.seatId}
            onSelectLiveSeat={(s) => {
              if (s.visualStatus === "AVAILABLE") {
                reserveMut.mutate(s.seatId);
              }
            }}
          />
        </Card>

        <Card className="p-5">
          <h2 className="mb-3 flex items-center gap-2 text-base font-semibold">
            <CalendarClock className="h-4 w-4 text-primary" /> My Attendance Log
          </h2>
          <div className="space-y-2 text-xs">
            {(portal?.attendance || []).slice(0, 8).map((a) => (
              <div key={a.id} className="flex items-center justify-between rounded border border-border px-3 py-2">
                <span>Check-in: {new Date(a.checkInAt).toLocaleString()}</span>
                <span>{a.durationMinutes != null ? `${a.durationMinutes} min` : "Currently Checked In"}</span>
                <StatusBadge status={a.status} />
              </div>
            ))}
          </div>
        </Card>
      </div>
    </PortalShell>
  );
}
