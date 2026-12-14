"use client";

import React, { useEffect, useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { QrCode, LogIn, LogOut, UserCheck, ShieldAlert } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";

interface AttendanceItem {
  id: string;
  memberId?: string;
  seatId?: string;
  checkInAt: string;
  checkOutAt?: string;
  checkInMethod: string;
  visitor: boolean;
  visitorName?: string;
  status: string;
  durationMinutes?: number;
}

export default function LibrarianAttendancePage() {
  const qc = useQueryClient();
  const [branchId, setBranchId] = useState("");
  const [qrInput, setQrInput] = useState("");
  const [visitorName, setVisitorName] = useState("");
  const [verifiedInfo, setVerifiedInfo] = useState<Record<string, unknown> | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const { data: branches = [] } = useQuery<{ id: string; name: string }[]>({
    queryKey: ["public-branches"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });
  useEffect(() => {
    if (!branchId && branches.length > 0) setBranchId(branches[0].id);
  }, [branches, branchId]);

  const { data: history = [] } = useQuery<AttendanceItem[]>({
    queryKey: ["attendance-history", branchId],
    enabled: Boolean(branchId),
    queryFn: () => apiFetch(`/api/v1/attendance/history?branchId=${branchId}`),
  });

  const verifyMut = useMutation({
    mutationFn: () => apiFetch<Record<string, unknown>>(`/api/v1/membership-cards/verify?qrToken=${encodeURIComponent(qrInput.trim())}`, { method: "POST" }),
    onSuccess: (res) => {
      setErrorMsg(null);
      setVerifiedInfo(res);
    },
    onError: (e: Error) => {
      setVerifiedInfo(null);
      setErrorMsg(e.message);
    },
  });

  const checkInMut = useMutation({
    mutationFn: (visitor: boolean) =>
      apiFetch("/api/v1/attendance/check-in", {
        method: "POST",
        body: JSON.stringify(
          visitor
            ? { branchId, method: "KIOSK", visitor: true, visitorName }
            : { branchId, qrToken: qrInput.trim(), method: "QR", visitor: false }
        ),
      }),
    onSuccess: () => {
      setErrorMsg(null);
      setFeedback("Check-in recorded.");
      setQrInput("");
      setVisitorName("");
      setVerifiedInfo(null);
      qc.invalidateQueries({ queryKey: ["attendance-history", branchId] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const checkOutMut = useMutation({
    mutationFn: (payload: { sessionId?: string; qrToken?: string }) =>
      apiFetch("/api/v1/attendance/check-out", {
        method: "POST",
        body: JSON.stringify(payload),
      }),
    onSuccess: () => {
      setErrorMsg(null);
      setFeedback("Check-out completed.");
      qc.invalidateQueries({ queryKey: ["attendance-history", branchId] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  return (
    <PortalShell section="librarian" title="Attendance & QR Reception Kiosk">
      <div className="space-y-4">
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          <Card className="p-5 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <QrCode className="h-5 w-5 text-primary" /> QR / Membership Card Scanner
            </h2>
            <Select value={branchId} onChange={(e) => setBranchId(e.target.value)} aria-label="Branch">
              {branches.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </Select>
            <Input
              value={qrInput}
              onChange={(e) => setQrInput(e.target.value)}
              placeholder="Scan or paste QR token (e.g. SEATQR-DEMO-A01-AARAV)"
            />
            <div className="flex flex-wrap gap-2">
              <Button variant="outline" onClick={() => verifyMut.mutate()} disabled={!qrInput.trim()}>
                <UserCheck className="h-4 w-4" /> Verify Card
              </Button>
              <Button onClick={() => checkInMut.mutate(false)} disabled={!qrInput.trim()}>
                <LogIn className="h-4 w-4" /> Check In
              </Button>
              <Button variant="secondary" onClick={() => checkOutMut.mutate({ qrToken: qrInput.trim() })} disabled={!qrInput.trim()}>
                <LogOut className="h-4 w-4" /> Check Out
              </Button>
            </div>
            {verifiedInfo && (
              <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-900">
                <p className="font-semibold">Valid Pass: {String(verifiedInfo.memberName)} ({String(verifiedInfo.memberCode)})</p>
                <p>Seat: {String(verifiedInfo.seatNumber)} • Shift: {String(verifiedInfo.shiftName)} • Plan: {String(verifiedInfo.planName)}</p>
              </div>
            )}
          </Card>

          <Card className="p-5 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <ShieldAlert className="h-5 w-5 text-primary" /> Guest / Visitor Walk-In Check-In
            </h2>
            <Input
              value={visitorName}
              onChange={(e) => setVisitorName(e.target.value)}
              placeholder="Visitor full name"
            />
            <Button onClick={() => checkInMut.mutate(true)} disabled={!visitorName.trim()}>
              Record Visitor Check-In
            </Button>
            {feedback && <p className="text-sm text-emerald-700">{feedback}</p>}
            {errorMsg && <p className="text-sm text-red-600">{errorMsg}</p>}
          </Card>
        </div>

        <Card className="p-5 overflow-x-auto">
          <h2 className="mb-3 text-base font-semibold">Recent Attendance Sessions</h2>
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-border text-xs text-secondaryText">
                <th className="py-2 pr-3">Session</th>
                <th className="py-2 pr-3">Type / Method</th>
                <th className="py-2 pr-3">Check-In</th>
                <th className="py-2 pr-3">Check-Out</th>
                <th className="py-2 pr-3">Duration</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {history.map((h) => (
                <tr key={h.id}>
                  <td className="py-2 pr-3 font-mono text-xs">{h.visitor ? h.visitorName : h.memberId?.slice(0, 8)}</td>
                  <td className="py-2 pr-3 text-xs">{h.visitor ? "VISITOR" : h.checkInMethod}</td>
                  <td className="py-2 pr-3 text-xs">{new Date(h.checkInAt).toLocaleString()}</td>
                  <td className="py-2 pr-3 text-xs">{h.checkOutAt ? new Date(h.checkOutAt).toLocaleString() : "-"}</td>
                  <td className="py-2 pr-3 text-xs">{h.durationMinutes != null ? `${h.durationMinutes} min` : "In Progress"}</td>
                  <td className="py-2 pr-3"><StatusBadge status={h.status} /></td>
                  <td className="py-2">
                    {h.status === "ACTIVE" && (
                      <Button size="sm" variant="secondary" onClick={() => checkOutMut.mutate({ sessionId: h.id })}>
                        Check Out
                      </Button>
                    )}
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
