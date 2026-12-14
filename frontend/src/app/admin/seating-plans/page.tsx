"use client";

import React, { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { Clock, CreditCard, Bell, Plus } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { MembershipPlan, ShiftDefinition } from "@/types/seating";

export default function AdminSeatingPlansPage() {
  const qc = useQueryClient();
  const [shiftCode, setShiftCode] = useState("");
  const [shiftName, setShiftName] = useState("");
  const [startTime, setStartTime] = useState("06:00");
  const [endTime, setEndTime] = useState("12:00");

  const [planCode, setPlanCode] = useState("");
  const [planName, setPlanName] = useState("");
  const [planDuration, setPlanDuration] = useState("MONTHLY");
  const [planDays, setPlanDays] = useState("30");
  const [planFee, setPlanFee] = useState("1200");
  const [msg, setMsg] = useState<string | null>(null);

  const { data: shifts = [] } = useQuery<ShiftDefinition[]>({
    queryKey: ["shifts"],
    queryFn: () => apiFetch("/api/v1/shifts"),
  });
  const { data: plans = [] } = useQuery<MembershipPlan[]>({
    queryKey: ["membership-plans"],
    queryFn: () => apiFetch("/api/v1/membership-plans"),
  });
  const { data: schedules = [] } = useQuery<{ id: string; offsetDays: number; channel: string; isActive: boolean }[]>({
    queryKey: ["reminder-schedules"],
    queryFn: () => apiFetch("/api/v1/fee-reminders/schedules"),
  });

  const createShiftMut = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/shifts", {
        method: "POST",
        body: JSON.stringify({
          code: shiftCode,
          name: shiftName,
          startTime,
          endTime,
          crossesMidnight: endTime <= startTime,
          isFullDay: false,
        }),
      }),
    onSuccess: () => {
      setShiftCode("");
      setShiftName("");
      setMsg("Shift created.");
      qc.invalidateQueries({ queryKey: ["shifts"] });
    },
  });

  const createPlanMut = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/membership-plans", {
        method: "POST",
        body: JSON.stringify({
          code: planCode,
          name: planName,
          durationType: planDuration,
          durationDays: Number(planDays),
          seatMode: "FIXED",
          baseFee: Number(planFee),
          joiningFee: 100,
          securityDeposit: 500,
          taxPercent: 18,
          graceDays: 3,
          includesLocker: false,
          autoReleaseOnOverdue: false,
        }),
      }),
    onSuccess: () => {
      setPlanCode("");
      setPlanName("");
      setMsg("Membership plan created.");
      qc.invalidateQueries({ queryKey: ["membership-plans"] });
    },
  });

  const triggerRemindersMut = useMutation({
    mutationFn: () =>
      apiFetch<unknown[]>("/api/v1/fee-reminders/send", {
        method: "POST",
        body: JSON.stringify({ channel: "EMAIL" }),
      }),
    onSuccess: (res) => setMsg(`Dispatched ${res.length} open invoice reminders.`),
  });

  return (
    <PortalShell section="admin" title="Shifts, Study Membership Plans & Reminders">
      <div className="space-y-5">
        {msg && <p className="rounded bg-emerald-50 px-3 py-2 text-sm text-emerald-800">{msg}</p>}

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          <Card className="p-5 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <Clock className="h-4 w-4 text-primary" /> Configurable Study Shifts
            </h2>
            <div className="grid grid-cols-2 gap-2">
              <Input value={shiftCode} onChange={(e) => setShiftCode(e.target.value)} placeholder="Code (e.g. LATE)" />
              <Input value={shiftName} onChange={(e) => setShiftName(e.target.value)} placeholder="Display Name" />
              <Input type="time" value={startTime} onChange={(e) => setStartTime(e.target.value)} />
              <Input type="time" value={endTime} onChange={(e) => setEndTime(e.target.value)} />
            </div>
            <Button size="sm" onClick={() => createShiftMut.mutate()} disabled={!shiftCode || !shiftName}>
              <Plus className="h-4 w-4" /> Add Shift
            </Button>
            <div className="space-y-1.5 pt-2 text-xs">
              {shifts.map((s) => (
                <div key={s.id} className="flex justify-between rounded border border-border px-3 py-2">
                  <span className="font-semibold">{s.name} ({s.code})</span>
                  <span>{s.startTime} – {s.endTime} {s.crossesMidnight ? "(+1d)" : ""}</span>
                </div>
              ))}
            </div>
          </Card>

          <Card className="p-5 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <CreditCard className="h-4 w-4 text-primary" /> Study Membership Plans
            </h2>
            <div className="grid grid-cols-2 gap-2">
              <Input value={planCode} onChange={(e) => setPlanCode(e.target.value)} placeholder="Plan Code" />
              <Input value={planName} onChange={(e) => setPlanName(e.target.value)} placeholder="Plan Name" />
              <Select value={planDuration} onChange={(e) => setPlanDuration(e.target.value)}>
                <option value="HOURLY">Hourly</option>
                <option value="DAILY">Daily</option>
                <option value="WEEKLY">Weekly</option>
                <option value="MONTHLY">Monthly</option>
                <option value="QUARTERLY">Quarterly</option>
                <option value="HALF_YEARLY">Half-Yearly</option>
                <option value="ANNUAL">Annual</option>
              </Select>
              <Input type="number" value={planFee} onChange={(e) => setPlanFee(e.target.value)} placeholder="Base Fee (INR)" />
              <Input type="number" value={planDays} onChange={(e) => setPlanDays(e.target.value)} placeholder="Duration Days" />
            </div>
            <Button size="sm" onClick={() => createPlanMut.mutate()} disabled={!planCode || !planName}>
              <Plus className="h-4 w-4" /> Create Plan
            </Button>
            <div className="space-y-1.5 pt-2 text-xs">
              {plans.map((p) => (
                <div key={p.id} className="flex justify-between rounded border border-border px-3 py-2">
                  <span className="font-semibold">{p.name} ({p.durationType})</span>
                  <span>INR {p.baseFee} + {p.taxPercent}% GST</span>
                </div>
              ))}
            </div>
          </Card>
        </div>

        <Card className="p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <Bell className="h-4 w-4 text-primary" /> Automated Fee Reminder Schedule
            </h2>
            <Button size="sm" onClick={() => triggerRemindersMut.mutate()}>
              Run Manual Batch Reminders
            </Button>
          </div>
          <div className="flex flex-wrap gap-2 text-xs">
            {schedules.map((sc) => (
              <div key={sc.id} className="flex items-center gap-2 rounded border border-border px-3 py-1.5">
                <span className="font-semibold">
                  {sc.offsetDays < 0 ? `${Math.abs(sc.offsetDays)}d before due` : sc.offsetDays === 0 ? "On deadline" : `${sc.offsetDays}d overdue`}
                </span>
                <StatusBadge status={sc.isActive ? "ACTIVE" : "DISABLED"} />
              </div>
            ))}
          </div>
        </Card>
      </div>
    </PortalShell>
  );
}
