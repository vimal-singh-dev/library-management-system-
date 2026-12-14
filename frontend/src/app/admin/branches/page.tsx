"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatINR } from "@/lib/utils";
import type { Branch } from "@/types/api";

interface BorrowingPolicy {
  id: string;
  memberType: string;
  resourceType: string;
  maxLoans: number;
  loanDurationDays: number;
  maxRenewals: number;
  dailyFineAmount: number;
  maxFineAmount: number;
}

interface Holiday {
  id: string;
  holidayDate: string;
  name: string;
  recurringAnnual: boolean;
}

export default function AdminBranchesPoliciesPage() {
  const queryClient = useQueryClient();
  const [bCode, setBCode] = useState("");
  const [bName, setBName] = useState("");
  const [bAddress, setBAddress] = useState("");
  const [hDate, setHDate] = useState("");
  const [hName, setHName] = useState("");
  const [memberType, setMemberType] = useState("STUDENT");
  const [maxLoans, setMaxLoans] = useState("5");
  const [loanDays, setLoanDays] = useState("14");
  const [dailyFine, setDailyFine] = useState("5.00");

  const { data: branches } = useQuery<Branch[]>({ queryKey: ["branches"], queryFn: () => apiFetch("/api/v1/branches") });
  const { data: policies } = useQuery<BorrowingPolicy[]>({ queryKey: ["policies"], queryFn: () => apiFetch("/api/v1/policies") });
  const { data: holidays } = useQuery<Holiday[]>({ queryKey: ["holidays"], queryFn: () => apiFetch("/api/v1/holidays") });

  const createBranch = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/branches", {
        method: "POST",
        body: JSON.stringify({ code: bCode, name: bName, address: bAddress, isMain: false }),
      }),
    onSuccess: () => {
      setBCode("");
      setBName("");
      setBAddress("");
      queryClient.invalidateQueries({ queryKey: ["branches"] });
    },
  });

  const savePolicy = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/policies", {
        method: "PUT",
        body: JSON.stringify({
          memberType,
          resourceType: "BOOK",
          maxLoans: Number(maxLoans),
          loanDurationDays: Number(loanDays),
          maxRenewals: 2,
          renewalDurationDays: 7,
          gracePeriodDays: 1,
          dailyFineAmount: Number(dailyFine),
          maxFineAmount: 500,
          maxUnpaidFineLimit: 200,
          reservationPickupHours: 48,
          allowReferenceBorrow: false,
        }),
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["policies"] }),
  });

  const addHoliday = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/holidays", {
        method: "POST",
        body: JSON.stringify({ holidayDate: hDate, name: hName, isRecurringAnnual: true }),
      }),
    onSuccess: () => {
      setHDate("");
      setHName("");
      queryClient.invalidateQueries({ queryKey: ["holidays"] });
    },
  });

  return (
    <PortalShell title="Branches, Borrowing Policies &amp; Holidays" section="admin">
      <div className="space-y-6">
        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-4">
            <h2 className="font-semibold">Library Branches</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                createBranch.mutate();
              }}
              className="grid gap-2 sm:grid-cols-3"
            >
              <Input placeholder="Code (LAW)" required value={bCode} onChange={(e) => setBCode(e.target.value)} />
              <Input placeholder="Branch Name" required value={bName} onChange={(e) => setBName(e.target.value)} />
              <Button type="submit">Add Branch</Button>
            </form>
            <div className="divide-y divide-border text-sm">
              {(branches || []).map((b) => (
                <div key={b.id} className="flex justify-between py-2">
                  <span>{b.name}</span>
                  <span className="font-mono text-xs text-secondaryText">{b.code}</span>
                </div>
              ))}
            </div>
          </Card>

          <Card className="space-y-4">
            <h2 className="font-semibold">Institutional Holiday Calendar</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                addHoliday.mutate();
              }}
              className="grid gap-2 sm:grid-cols-3"
            >
              <Input type="date" required value={hDate} onChange={(e) => setHDate(e.target.value)} />
              <Input placeholder="Holiday Name" required value={hName} onChange={(e) => setHName(e.target.value)} />
              <Button type="submit">Add Holiday</Button>
            </form>
            <div className="divide-y divide-border text-sm">
              {(holidays || []).map((h) => (
                <div key={h.id} className="flex justify-between py-2">
                  <span>{h.name}</span>
                  <span className="font-mono text-xs text-secondaryText">{h.holidayDate}</span>
                </div>
              ))}
            </div>
          </Card>
        </div>

        <Card className="space-y-4">
          <h2 className="font-semibold">Borrowing Policies</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              savePolicy.mutate();
            }}
            className="grid gap-3 sm:grid-cols-5"
          >
            <Select value={memberType} onChange={(e) => setMemberType(e.target.value)}>
              <option value="STUDENT">STUDENT</option>
              <option value="FACULTY">FACULTY</option>
              <option value="STAFF">STAFF</option>
            </Select>
            <Input type="number" placeholder="Max Loans" value={maxLoans} onChange={(e) => setMaxLoans(e.target.value)} />
            <Input type="number" placeholder="Duration Days" value={loanDays} onChange={(e) => setLoanDays(e.target.value)} />
            <Input type="number" step="0.5" placeholder="Daily Fine INR" value={dailyFine} onChange={(e) => setDailyFine(e.target.value)} />
            <Button type="submit">Save Policy</Button>
          </form>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                <tr>
                  <th className="px-3 py-2">Member Tier</th>
                  <th className="px-3 py-2">Max Loans</th>
                  <th className="px-3 py-2">Duration</th>
                  <th className="px-3 py-2">Daily Fine</th>
                  <th className="px-3 py-2">Max Cap</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {(policies || []).map((p) => (
                  <tr key={p.id}>
                    <td className="px-3 py-2 font-medium">{p.memberType}</td>
                    <td className="px-3 py-2">{p.maxLoans}</td>
                    <td className="px-3 py-2">{p.loanDurationDays} days</td>
                    <td className="px-3 py-2 font-mono">{formatINR(p.dailyFineAmount)}</td>
                    <td className="px-3 py-2 font-mono">{formatINR(p.maxFineAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      </div>
    </PortalShell>
  );
}
