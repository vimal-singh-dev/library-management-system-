"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import dynamic from "next/dynamic";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Wifi, WifiOff, UserPlus, ArrowRightLeft, CreditCard, RefreshCw, QrCode,
  PauseCircle, Unlock, Wrench, Bell, LogIn, LogOut, Search, Table, LayoutGrid
} from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { SEAT_STATUS_META } from "@/components/seating/seatStatusMeta";
import { useSeatingSocket } from "@/hooks/useSeatingSocket";
import type {
  Building, Floor, FloorPlanVersion, LiveSeatView, MembershipPlan, ReadingRoom, ShiftDefinition
} from "@/types/seating";

const FloorPlanCanvas = dynamic(() => import("@/components/seating/FloorPlanCanvas"), { ssr: false });

export default function LiveSeatingDashboardPage() {
  const qc = useQueryClient();
  const [branchId, setBranchId] = useState("");
  const [buildingId, setBuildingId] = useState("");
  const [floorId, setFloorId] = useState("");
  const [roomId, setRoomId] = useState("");
  const [shiftFilter, setShiftFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [atTimeInput, setAtTimeInput] = useState("");
  const [viewMode, setViewMode] = useState<"CANVAS" | "TABLE">("CANVAS");
  const [selectedSeat, setSelectedSeat] = useState<LiveSeatView | null>(null);
  const [activeAction, setActiveAction] = useState<string>("NONE");
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Quick form states
  const [regName, setRegName] = useState("");
  const [regEmail, setRegEmail] = useState("");
  const [regPhone, setRegPhone] = useState("");
  const [regPlanId, setRegPlanId] = useState("");
  const [regShiftId, setRegShiftId] = useState("");
  const [regPaid, setRegPaid] = useState("1500");
  const [transferToSeatId, setTransferToSeatId] = useState("");
  const [swapWithMembershipId, setSwapWithMembershipId] = useState("");
  const [payAmount, setPayAmount] = useState("500");
  const [payMethod, setPayMethod] = useState("CASH");

  const { data: branches = [] } = useQuery<{ id: string; name: string }[]>({
    queryKey: ["public-branches"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });
  useEffect(() => {
    if (!branchId && branches.length > 0) setBranchId(branches[0].id);
  }, [branches, branchId]);

  const { data: buildings = [] } = useQuery<Building[]>({
    queryKey: ["seating-buildings", branchId],
    enabled: Boolean(branchId),
    queryFn: () => apiFetch(`/api/v1/buildings?branchId=${branchId}`),
  });
  useEffect(() => {
    if (buildings.length > 0 && !buildings.some((b) => b.id === buildingId)) setBuildingId(buildings[0].id);
  }, [buildings, buildingId]);

  const { data: floors = [] } = useQuery<Floor[]>({
    queryKey: ["seating-floors", buildingId],
    enabled: Boolean(buildingId),
    queryFn: () => apiFetch(`/api/v1/floors?buildingId=${buildingId}`),
  });
  useEffect(() => {
    if (floors.length > 0 && !floors.some((f) => f.id === floorId)) setFloorId(floors[0].id);
  }, [floors, floorId]);

  const { data: rooms = [] } = useQuery<ReadingRoom[]>({
    queryKey: ["seating-rooms", floorId],
    enabled: Boolean(floorId),
    queryFn: () => apiFetch(`/api/v1/rooms?floorId=${floorId}`),
  });
  useEffect(() => {
    if (rooms.length > 0 && !rooms.some((r) => r.id === roomId)) setRoomId(rooms[0].id);
  }, [rooms, roomId]);

  const { data: shifts = [] } = useQuery<ShiftDefinition[]>({
    queryKey: ["shifts"],
    queryFn: () => apiFetch("/api/v1/shifts"),
  });
  const { data: plans = [] } = useQuery<MembershipPlan[]>({
    queryKey: ["membership-plans"],
    queryFn: () => apiFetch("/api/v1/membership-plans"),
  });
  useEffect(() => {
    if (!regPlanId && plans.length > 0) setRegPlanId(plans[0].id);
  }, [plans, regPlanId]);

  const liveQueryParams = new URLSearchParams();
  if (branchId) liveQueryParams.set("branchId", branchId);
  if (roomId) liveQueryParams.set("readingRoomId", roomId);
  if (shiftFilter) liveQueryParams.set("shiftId", shiftFilter);
  if (atTimeInput) liveQueryParams.set("atTime", new Date(atTimeInput).toISOString());

  const { data: dashboard } = useQuery<{
    seats: LiveSeatView[];
    publishedVersion?: FloorPlanVersion;
  }>({
    queryKey: ["live-seating", branchId, roomId, shiftFilter, atTimeInput],
    enabled: Boolean(roomId),
    queryFn: () => apiFetch(`/api/v1/seats?${liveQueryParams.toString()}`),
  });

  const { data: invoices = [] } = useQuery<
    { id: string; seatMembershipId: string; invoiceNumber: string; totalAmount: number; paidAmount: number; status: string }[]
  >({
    queryKey: ["membership-invoices", branchId],
    enabled: Boolean(branchId),
    queryFn: () => apiFetch(`/api/v1/membership-invoices?branchId=${branchId}`),
  });

  const { data: cards = [] } = useQuery<{ id: string; seatMembershipId: string; cardNumber: string; qrToken: string; status: string }[]>({
    queryKey: ["membership-cards"],
    queryFn: () => apiFetch("/api/v1/membership-cards"),
  });

  const refreshLive = useCallback(() => {
    qc.invalidateQueries({ queryKey: ["live-seating"] });
    qc.invalidateQueries({ queryKey: ["membership-invoices"] });
    qc.invalidateQueries({ queryKey: ["membership-cards"] });
  }, [qc]);

  const onWsEvent = useCallback(() => {
    refreshLive();
  }, [refreshLive]);

  const { connected: wsConnected } = useSeatingSocket(branchId || undefined, onWsEvent);

  const seats = useMemo(() => dashboard?.seats || [], [dashboard?.seats]);
  useEffect(() => {
    if (selectedSeat) {
      const updated = seats.find((s) => s.seatId === selectedSeat.seatId);
      if (updated) setSelectedSeat(updated);
    }
  }, [seats, selectedSeat]);

  const filteredSeats = seats.filter((s) => {
    if (statusFilter && s.visualStatus !== statusFilter) return false;
    if (searchQuery) {
      const q = searchQuery.toLowerCase();
      const hay = `${s.seatNumber} ${s.memberName || ""} ${s.memberCode || ""} ${s.zoneName || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  const runAction = async (fn: () => Promise<unknown>, successText: string) => {
    setErrorMsg(null);
    setFeedback(null);
    try {
      await fn();
      setFeedback(successText);
      setActiveAction("NONE");
      refreshLive();
    } catch (e) {
      setErrorMsg(e instanceof Error ? e.message : "Operation failed");
    }
  };

  const registerMut = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/seat-memberships/register-and-assign", {
        method: "POST",
        body: JSON.stringify({
          branchId,
          fullName: regName,
          email: regEmail,
          phone: regPhone,
          planId: regPlanId,
          seatId: selectedSeat?.seatId,
          shiftId: regShiftId || undefined,
          initialPaymentAmount: Number(regPaid || 0),
          paymentMethod: payMethod,
          idempotencyKey: `ui-reg-${Date.now()}`,
        }),
      }),
    onSuccess: () => {
      setRegName("");
      setRegEmail("");
      setRegPhone("");
      setActiveAction("NONE");
      setFeedback(`Registered member and assigned seat ${selectedSeat?.seatNumber}.`);
      refreshLive();
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const openInvoiceForSelected = invoices.find(
    (i) =>
      selectedSeat?.currentMembershipId &&
      i.seatMembershipId === selectedSeat.currentMembershipId &&
      (i.status === "UNPAID" || i.status === "PARTIALLY_PAID")
  );
  const activeCardForSelected = cards.find(
    (c) => selectedSeat?.currentMembershipId && c.seatMembershipId === selectedSeat.currentMembershipId && c.status === "ACTIVE"
  );

  const counts = seats.reduce(
    (acc, s) => {
      acc[s.visualStatus] = (acc[s.visualStatus] || 0) + 1;
      return acc;
    },
    {} as Record<string, number>
  );

  return (
    <PortalShell section="librarian" title="Live Floor Plan & Space Operations">
      <div className="space-y-4">
        {/* Top Filters & Sync Status */}
        <Card className="p-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span
                className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 font-medium ${
                  wsConnected ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"
                }`}
              >
                {wsConnected ? <Wifi className="h-3.5 w-3.5" /> : <WifiOff className="h-3.5 w-3.5" />}
                {wsConnected ? "Live Sync Connected" : "Reconnecting..."}
              </span>
              {Object.entries(SEAT_STATUS_META).map(([key, meta]) => (
                <button
                  key={key}
                  type="button"
                  onClick={() => setStatusFilter(statusFilter === key ? "" : key)}
                  className={`inline-flex items-center gap-1 rounded border px-2 py-0.5 font-medium transition ${meta.badgeClass} ${
                    statusFilter === key ? "ring-2 ring-primary" : ""
                  }`}
                >
                  <span className="font-bold">{meta.code}</span>
                  <span>{meta.label}</span>
                  <span>({counts[key] || 0})</span>
                </button>
              ))}
            </div>

            <div className="flex items-center gap-1.5">
              <Button
                variant={viewMode === "CANVAS" ? "primary" : "outline"}
                size="sm"
                onClick={() => setViewMode("CANVAS")}
              >
                <LayoutGrid className="h-4 w-4" /> 2D Plan
              </Button>
              <Button
                variant={viewMode === "TABLE" ? "primary" : "outline"}
                size="sm"
                onClick={() => setViewMode("TABLE")}
              >
                <Table className="h-4 w-4" /> Accessible Grid
              </Button>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-6">
            <Select value={branchId} onChange={(e) => setBranchId(e.target.value)} aria-label="Branch">
              {branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </Select>
            <Select value={buildingId} onChange={(e) => setBuildingId(e.target.value)} aria-label="Building">
              {buildings.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </Select>
            <Select value={floorId} onChange={(e) => setFloorId(e.target.value)} aria-label="Floor">
              {floors.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
            </Select>
            <Select value={roomId} onChange={(e) => setRoomId(e.target.value)} aria-label="Reading Room">
              {rooms.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
            </Select>
            <Select value={shiftFilter} onChange={(e) => setShiftFilter(e.target.value)} aria-label="Shift Filter">
              <option value="">All Shifts</option>
              {shifts.map((sh) => <option key={sh.id} value={sh.id}>{sh.name}</option>)}
            </Select>
            <div className="relative">
              <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-secondaryText" />
              <Input
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search seat/member"
                className="pl-8"
              />
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3 text-xs text-secondaryText">
            <label className="flex items-center gap-2">
              <span>Inspect Timeline At:</span>
              <Input
                type="datetime-local"
                value={atTimeInput}
                onChange={(e) => setAtTimeInput(e.target.value)}
                className="w-auto h-8 text-xs"
              />
            </label>
            {atTimeInput && (
              <Button variant="ghost" size="sm" onClick={() => setAtTimeInput("")}>
                Reset to Live Now
              </Button>
            )}
          </div>

          {feedback && <p className="rounded bg-emerald-50 px-3 py-2 text-sm text-emerald-800">{feedback}</p>}
          {errorMsg && <p className="rounded bg-red-50 px-3 py-2 text-sm text-red-700">{errorMsg}</p>}
        </Card>

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
          {/* Left: Interactive Canvas OR Keyboard-Accessible Table */}
          <div className="xl:col-span-8">
            {viewMode === "CANVAS" ? (
              <FloorPlanCanvas
                mode="LIVE"
                canvasWidth={dashboard?.publishedVersion?.canvasWidth || 1200}
                canvasHeight={dashboard?.publishedVersion?.canvasHeight || 760}
                gridSize={dashboard?.publishedVersion?.gridSize || 20}
                zoom={0.92}
                objects={dashboard?.publishedVersion?.layoutJson || []}
                liveSeats={filteredSeats}
                selectedSeatId={selectedSeat?.seatId}
                onSelectLiveSeat={(s) => {
                  setSelectedSeat(s);
                  setActiveAction("NONE");
                }}
              />
            ) : (
              <Card className="overflow-x-auto p-4">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-border text-xs text-secondaryText">
                      <th className="py-2 pr-3">Seat</th>
                      <th className="py-2 pr-3">Zone / Type</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 pr-3">Assigned Member</th>
                      <th className="py-2 pr-3">Attendance</th>
                      <th className="py-2 pr-3">Due Balance</th>
                      <th className="py-2">Manage</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {filteredSeats.map((s) => {
                      const meta = SEAT_STATUS_META[s.visualStatus];
                      return (
                        <tr key={s.seatId} className={selectedSeat?.seatId === s.seatId ? "bg-primary/5" : ""}>
                          <td className="py-2.5 pr-3 font-semibold">{s.seatNumber}</td>
                          <td className="py-2.5 pr-3 text-xs text-secondaryText">{s.zoneName || "-"} / {s.seatTypeName || "-"}</td>
                          <td className="py-2.5 pr-3">
                            <span className={`inline-block rounded border px-2 py-0.5 text-xs font-medium ${meta.badgeClass}`}>
                              {meta.code} — {meta.label}
                            </span>
                          </td>
                          <td className="py-2.5 pr-3">{s.memberName ? `${s.memberName} (${s.memberCode})` : "Unassigned"}</td>
                          <td className="py-2.5 pr-3 text-xs">{s.attendanceStatus}</td>
                          <td className="py-2.5 pr-3 text-xs font-medium">INR {Number(s.outstandingBalance || 0).toFixed(2)}</td>
                          <td className="py-2.5">
                            <Button size="sm" variant="secondary" onClick={() => setSelectedSeat(s)}>
                              Select
                            </Button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </Card>
            )}
          </div>

          {/* Right: Contextual Seat Management Panel */}
          <Card className="p-4 xl:col-span-4 space-y-4">
            {!selectedSeat ? (
              <div className="py-12 text-center text-sm text-secondaryText">
                Select any seat on the floor plan or accessible table to view member details, fee status, attendance, or perform instant actions.
              </div>
            ) : (
              <>
                <div className="flex items-start justify-between border-b border-border pb-3">
                  <div>
                    <h2 className="text-lg font-bold">Seat {selectedSeat.seatNumber}</h2>
                    <p className="text-xs text-secondaryText">
                      {selectedSeat.zoneName || "General"} • {selectedSeat.seatTypeName || "Standard"}
                      {selectedSeat.isAccessible ? " • Accessible" : ""}
                      {selectedSeat.hasPower ? " • Power Socket" : ""}
                    </p>
                  </div>
                  <span className={`rounded border px-2 py-0.5 text-xs font-semibold ${SEAT_STATUS_META[selectedSeat.visualStatus].badgeClass}`}>
                    {SEAT_STATUS_META[selectedSeat.visualStatus].label}
                  </span>
                </div>

                {selectedSeat.assignedMemberId ? (
                  <div className="space-y-1.5 rounded-lg bg-muted/40 p-3 text-xs">
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Member</span>
                      <span className="font-semibold">{selectedSeat.memberName} ({selectedSeat.memberCode})</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Contact</span>
                      <span>{selectedSeat.memberPhone || selectedSeat.memberEmail}</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Plan & Shift</span>
                      <span>{selectedSeat.planName} • {selectedSeat.shiftName}</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Validity</span>
                      <span>{selectedSeat.membershipEndAt ? selectedSeat.membershipEndAt.slice(0, 10) : "-"}</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Attendance</span>
                      <span className="font-semibold">{selectedSeat.attendanceStatus}</span>
                    </div>
                    <div className="flex justify-between">
                      <span className="text-secondaryText">Outstanding Fee</span>
                      <span className="font-bold text-red-600">INR {Number(selectedSeat.outstandingBalance || 0).toFixed(2)}</span>
                    </div>
                  </div>
                ) : (
                  <p className="text-xs text-secondaryText">No active member currently assigned to this seat.</p>
                )}

                {/* Direct Contextual Actions */}
                <div className="grid grid-cols-2 gap-2">
                  {!selectedSeat.assignedMemberId && selectedSeat.physicalCondition === "GOOD" && (
                    <Button size="sm" onClick={() => setActiveAction("REGISTER")}>
                      <UserPlus className="h-3.5 w-3.5" /> Register Member
                    </Button>
                  )}

                  {selectedSeat.assignedMemberId && selectedSeat.attendanceStatus !== "CHECKED_IN" && (
                    <Button
                      size="sm"
                      onClick={() =>
                        runAction(
                          () =>
                            apiFetch("/api/v1/attendance/check-in", {
                              method: "POST",
                              body: JSON.stringify({
                                branchId,
                                memberId: selectedSeat.assignedMemberId,
                                seatId: selectedSeat.seatId,
                                method: "MANUAL",
                              }),
                            }),
                          `Checked in ${selectedSeat.memberName}`
                        )
                      }
                    >
                      <LogIn className="h-3.5 w-3.5" /> Check In
                    </Button>
                  )}

                  {selectedSeat.assignedMemberId && selectedSeat.attendanceStatus === "CHECKED_IN" && (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() =>
                        runAction(
                          () =>
                            apiFetch("/api/v1/attendance/check-out", {
                              method: "POST",
                              body: JSON.stringify({ memberId: selectedSeat.assignedMemberId }),
                            }),
                          `Checked out ${selectedSeat.memberName}`
                        )
                      }
                    >
                      <LogOut className="h-3.5 w-3.5" /> Check Out
                    </Button>
                  )}

                  {openInvoiceForSelected && (
                    <Button size="sm" onClick={() => setActiveAction("COLLECT_FEE")}>
                      <CreditCard className="h-3.5 w-3.5" /> Collect Fee
                    </Button>
                  )}

                  {selectedSeat.currentMembershipId && (
                    <>
                      <Button size="sm" variant="outline" onClick={() => setActiveAction("TRANSFER")}>
                        <ArrowRightLeft className="h-3.5 w-3.5" /> Transfer / Swap
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() =>
                          runAction(
                            () =>
                              apiFetch(`/api/v1/seat-memberships/${selectedSeat.currentMembershipId}/renew`, {
                                method: "POST",
                                body: JSON.stringify({ cycles: 1 }),
                              }),
                            "Membership renewed for 1 cycle"
                          )
                        }
                      >
                        <RefreshCw className="h-3.5 w-3.5" /> Renew
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() =>
                          runAction(
                            () =>
                              apiFetch(`/api/v1/seat-memberships/${selectedSeat.currentMembershipId}/lifecycle`, {
                                method: "POST",
                                body: JSON.stringify({
                                  action: selectedSeat.membershipStatus === "FROZEN" ? "UNFREEZE" : "FREEZE",
                                  extendDays: selectedSeat.membershipStatus === "FROZEN" ? 7 : 0,
                                  reason: "Manager desk action",
                                }),
                              }),
                            "Updated freeze state"
                          )
                        }
                      >
                        <PauseCircle className="h-3.5 w-3.5" />{" "}
                        {selectedSeat.membershipStatus === "FROZEN" ? "Unfreeze" : "Freeze"}
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() =>
                          runAction(
                            () =>
                              apiFetch(`/api/v1/seats/${selectedSeat.seatId}/release?reason=Manager+release`, {
                                method: "POST",
                              }),
                            `Released seat ${selectedSeat.seatNumber}`
                          )
                        }
                      >
                        <Unlock className="h-3.5 w-3.5" /> Release Seat
                      </Button>
                    </>
                  )}

                  {activeCardForSelected && (
                    <a
                      href={`/api/v1/membership-cards/${activeCardForSelected.id}/pdf`}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex h-8 items-center justify-center gap-1.5 rounded-md border border-border px-3 text-xs font-medium hover:bg-muted"
                    >
                      <QrCode className="h-3.5 w-3.5" /> CR80 Card PDF
                    </a>
                  )}

                  {openInvoiceForSelected && (
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() =>
                        runAction(
                          () =>
                            apiFetch("/api/v1/fee-reminders/send", {
                              method: "POST",
                              body: JSON.stringify({ invoiceIds: [openInvoiceForSelected.id], channel: "EMAIL" }),
                            }),
                          "Sent fee deadline reminder"
                        )
                      }
                    >
                      <Bell className="h-3.5 w-3.5" /> Send Reminder
                    </Button>
                  )}

                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() =>
                      runAction(
                        () =>
                          apiFetch(`/api/v1/seat-maintenance/${selectedSeat.seatId}`, {
                            method: "POST",
                            body: JSON.stringify({
                              issueType: "INSPECTION",
                              description: "Desk condition update",
                              resolve: selectedSeat.physicalCondition === "MAINTENANCE",
                            }),
                          }),
                        selectedSeat.physicalCondition === "MAINTENANCE"
                          ? "Seat restored from maintenance"
                          : "Seat marked under maintenance"
                      )
                    }
                  >
                    <Wrench className="h-3.5 w-3.5" />{" "}
                    {selectedSeat.physicalCondition === "MAINTENANCE" ? "Resolve Maint." : "Maintenance"}
                  </Button>
                </div>

                {/* Contextual Action Sub-Forms */}
                {activeAction === "REGISTER" && (
                  <div className="space-y-2 border-t border-border pt-3 text-xs">
                    <h3 className="font-semibold">Register & Assign to {selectedSeat.seatNumber}</h3>
                    <Input value={regName} onChange={(e) => setRegName(e.target.value)} placeholder="Full Name" />
                    <Input value={regEmail} onChange={(e) => setRegEmail(e.target.value)} placeholder="Email Address" type="email" />
                    <Input value={regPhone} onChange={(e) => setRegPhone(e.target.value)} placeholder="Mobile Number" />
                    <Select value={regPlanId} onChange={(e) => setRegPlanId(e.target.value)}>
                      {plans.map((p) => <option key={p.id} value={p.id}>{p.name} (INR {p.baseFee})</option>)}
                    </Select>
                    <Select value={regShiftId} onChange={(e) => setRegShiftId(e.target.value)}>
                      <option value="">Use Plan Default Shift</option>
                      {shifts.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
                    </Select>
                    <div className="grid grid-cols-2 gap-2">
                      <Input type="number" value={regPaid} onChange={(e) => setRegPaid(e.target.value)} placeholder="Paid Now (INR)" />
                      <Select value={payMethod} onChange={(e) => setPayMethod(e.target.value)}>
                        <option value="CASH">Cash</option>
                        <option value="UPI">UPI</option>
                        <option value="BANK_TRANSFER">Bank Transfer</option>
                      </Select>
                    </div>
                    <Button size="sm" className="w-full" onClick={() => registerMut.mutate()} disabled={registerMut.isPending}>
                      Confirm Registration & Assign Seat
                    </Button>
                  </div>
                )}

                {activeAction === "COLLECT_FEE" && openInvoiceForSelected && (
                  <div className="space-y-2 border-t border-border pt-3 text-xs">
                    <h3 className="font-semibold">Collect Payment ({openInvoiceForSelected.invoiceNumber})</h3>
                    <Input type="number" value={payAmount} onChange={(e) => setPayAmount(e.target.value)} placeholder="Amount (INR)" />
                    <Select value={payMethod} onChange={(e) => setPayMethod(e.target.value)}>
                      <option value="CASH">Cash</option>
                      <option value="UPI">UPI</option>
                      <option value="BANK_TRANSFER">Bank Transfer</option>
                    </Select>
                    <Button
                      size="sm"
                      className="w-full"
                      onClick={() =>
                        runAction(
                          () =>
                            apiFetch("/api/v1/membership-payments", {
                              method: "POST",
                              body: JSON.stringify({
                                invoiceId: openInvoiceForSelected.id,
                                amount: Number(payAmount),
                                method: payMethod,
                                idempotencyKey: `ui-pay-${Date.now()}`,
                              }),
                            }),
                          "Payment recorded"
                        )
                      }
                    >
                      Record Payment
                    </Button>
                  </div>
                )}

                {activeAction === "TRANSFER" && selectedSeat.currentMembershipId && (
                  <div className="space-y-3 border-t border-border pt-3 text-xs">
                    <div className="space-y-1.5">
                      <h3 className="font-semibold">Transfer to Available Seat</h3>
                      <Select value={transferToSeatId} onChange={(e) => setTransferToSeatId(e.target.value)}>
                        <option value="">Choose destination seat...</option>
                        {seats
                          .filter((s) => s.seatId !== selectedSeat.seatId && s.visualStatus === "AVAILABLE")
                          .map((s) => <option key={s.seatId} value={s.seatId}>{s.seatNumber}</option>)}
                      </Select>
                      <Button
                        size="sm"
                        className="w-full"
                        disabled={!transferToSeatId}
                        onClick={() =>
                          runAction(
                            () =>
                              apiFetch("/api/v1/seats/transfer", {
                                method: "POST",
                                body: JSON.stringify({
                                  seatMembershipId: selectedSeat.currentMembershipId,
                                  toSeatId: transferToSeatId,
                                  feeAdjustment: 0,
                                  reason: "Visual dashboard transfer",
                                }),
                              }),
                            "Seat transferred atomically"
                          )
                        }
                      >
                        Confirm Transfer
                      </Button>
                    </div>

                    <div className="space-y-1.5 border-t border-border pt-2">
                      <h3 className="font-semibold">Atomic Two-Member Swap</h3>
                      <Select value={swapWithMembershipId} onChange={(e) => setSwapWithMembershipId(e.target.value)}>
                        <option value="">Choose occupied seat to swap with...</option>
                        {seats
                          .filter((s) => s.currentMembershipId && s.currentMembershipId !== selectedSeat.currentMembershipId)
                          .map((s) => (
                            <option key={s.currentMembershipId} value={s.currentMembershipId}>
                              {s.seatNumber} — {s.memberName}
                            </option>
                          ))}
                      </Select>
                      <Button
                        size="sm"
                        variant="secondary"
                        className="w-full"
                        disabled={!swapWithMembershipId}
                        onClick={() =>
                          runAction(
                            () =>
                              apiFetch("/api/v1/seats/swap", {
                                method: "POST",
                                body: JSON.stringify({
                                  firstMembershipId: selectedSeat.currentMembershipId,
                                  secondMembershipId: swapWithMembershipId,
                                  reason: "Manager atomic seat swap",
                                }),
                              }),
                            "Seats swapped atomically"
                          )
                        }
                      >
                        Swap Seats
                      </Button>
                    </div>
                  </div>
                )}
              </>
            )}
          </Card>
        </div>
      </div>
    </PortalShell>
  );
}
