"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, ConfirmDialog, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { MemberSummary, PageResponse } from "@/types/api";

export default function LibrarianMembersPage() {
  const queryClient = useQueryClient();
  const [q, setQ] = useState("");
  const [email, setEmail] = useState("");
  const [fullName, setFullName] = useState("");
  const [password, setPassword] = useState("");
  const [memberType, setMemberType] = useState("STUDENT");
  const [suspendTarget, setSuspendTarget] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data } = useQuery<PageResponse<MemberSummary>>({
    queryKey: ["librarian", "members", q],
    queryFn: () => apiFetch(`/api/v1/members?size=40${q ? `&q=${encodeURIComponent(q)}` : ""}`),
  });

  const registerMutation = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/members", {
        method: "POST",
        body: JSON.stringify({ email, fullName, password, memberType, validMonths: 12 }),
      }),
    onSuccess: () => {
      setEmail("");
      setFullName("");
      setPassword("");
      setFeedback("Member registered and activated.");
      queryClient.invalidateQueries({ queryKey: ["librarian", "members"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "Failed to register member."),
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => apiFetch(`/api/v1/members/${id}/approve`, { method: "POST", body: JSON.stringify({ validMonths: 12 }) }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["librarian", "members"] }),
  });

  const suspendMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/members/${id}/suspend`, { method: "POST", body: JSON.stringify({ reason: "Suspended by librarian" }) }),
    onSuccess: () => {
      setSuspendTarget(null);
      queryClient.invalidateQueries({ queryKey: ["librarian", "members"] });
    },
  });

  return (
    <PortalShell title="Member Management" section="librarian">
      <div className="space-y-6">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <Card className="space-y-3">
          <h2 className="font-semibold">Register New Member</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              registerMutation.mutate();
            }}
            className="grid gap-3 sm:grid-cols-5"
          >
            <Input placeholder="Full name" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
            <Input type="email" placeholder="Email" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <Input type="password" placeholder="Initial password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            <Select value={memberType} onChange={(e) => setMemberType(e.target.value)}>
              <option value="STUDENT">STUDENT</option>
              <option value="FACULTY">FACULTY</option>
              <option value="STAFF">STAFF</option>
            </Select>
            <Button type="submit" disabled={registerMutation.isPending}>Register</Button>
          </form>
        </Card>

        <div className="flex gap-2">
          <Input placeholder="Filter by member code..." value={q} onChange={(e) => setQ(e.target.value)} className="max-w-xs" />
        </div>

        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Member Code</th>
                <th className="px-4 py-3">Name &amp; Email</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(data?.content || []).map((m) => (
                <tr key={m.id}>
                  <td className="px-4 py-3 font-mono text-xs">{m.memberCode}</td>
                  <td className="px-4 py-3">
                    <p className="font-medium">{m.fullName}</p>
                    <p className="text-xs text-secondaryText">{m.email}</p>
                  </td>
                  <td className="px-4 py-3 text-xs">{m.memberType}</td>
                  <td className="px-4 py-3"><StatusBadge status={m.status} /></td>
                  <td className="px-4 py-3 text-right space-x-2">
                    {m.status !== "ACTIVE" && (
                      <Button size="sm" variant="outline" onClick={() => approveMutation.mutate(m.id)}>Approve</Button>
                    )}
                    {m.status === "ACTIVE" && (
                      <Button size="sm" variant="danger" onClick={() => setSuspendTarget(m.id)}>Suspend</Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>

        <ConfirmDialog
          open={!!suspendTarget}
          title="Suspend Member"
          message="Suspending this member immediately blocks new borrowing and loan renewals."
          confirmLabel="Suspend Member"
          onCancel={() => setSuspendTarget(null)}
          onConfirm={() => suspendTarget && suspendMutation.mutate(suspendTarget)}
        />
      </div>
    </PortalShell>
  );
}
