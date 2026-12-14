"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { Branch, PageResponse, UserProfile } from "@/types/api";

export default function AdminUsersPage() {
  const queryClient = useQueryClient();
  const [email, setEmail] = useState("");
  const [fullName, setFullName] = useState("");
  const [password, setPassword] = useState("");
  const [roleCode, setRoleCode] = useState("LIBRARIAN");
  const [branchId, setBranchId] = useState("");
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: users } = useQuery<PageResponse<UserProfile>>({
    queryKey: ["admin", "users"],
    queryFn: () => apiFetch("/api/v1/users?size=50"),
  });

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches"],
    queryFn: () => apiFetch("/api/v1/branches"),
  });

  const createStaff = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/users", {
        method: "POST",
        body: JSON.stringify({ email, fullName, password, roleCode, branchId: branchId || branches?.[0]?.id }),
      }),
    onSuccess: () => {
      setEmail("");
      setFullName("");
      setPassword("");
      setFeedback("Staff/Admin account provisioned.");
      queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
    },
    onError: (e) => setFeedback(e instanceof ApiError ? e.message : "Failed to provision user."),
  });

  const toggleStatus = useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) =>
      apiFetch(`/api/v1/users/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }) }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["admin", "users"] }),
  });

  return (
    <PortalShell title="Users, Staff &amp; Role Management" section="admin">
      <div className="space-y-6">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <Card className="space-y-3">
          <h2 className="font-semibold">Provision Staff or Administrator</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createStaff.mutate();
            }}
            className="grid gap-3 sm:grid-cols-6"
          >
            <Input placeholder="Full Name" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
            <Input type="email" placeholder="Email" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <Input type="password" placeholder="Strong Password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            <Select aria-label="Role" value={roleCode} onChange={(e) => setRoleCode(e.target.value)}>
              <option value="LIBRARIAN">LIBRARIAN</option>
              <option value="LIBRARY_ADMIN">LIBRARY_ADMIN</option>
              <option value="SUPER_ADMIN">SUPER_ADMIN</option>
            </Select>
            <Select aria-label="Primary Branch" value={branchId} onChange={(e) => setBranchId(e.target.value)}>
              <option value="">Default Branch</option>
              {(branches || []).map((b) => (
                <option key={b.id} value={b.id}>{b.code}</option>
              ))}
            </Select>
            <Button type="submit" disabled={createStaff.isPending}>Provision User</Button>
          </form>
        </Card>

        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">User</th>
                <th className="px-4 py-3">Roles</th>
                <th className="px-4 py-3">MFA</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(users?.content || []).map((u) => (
                <tr key={u.id}>
                  <td className="px-4 py-3">
                    <p className="font-medium">{u.fullName}</p>
                    <p className="text-xs text-secondaryText">{u.email}</p>
                  </td>
                  <td className="px-4 py-3 font-mono text-xs">{u.roles.join(", ")}</td>
                  <td className="px-4 py-3 text-xs">{u.mfaEnabled ? "Enabled" : "Off"}</td>
                  <td className="px-4 py-3"><StatusBadge status={u.status} /></td>
                  <td className="px-4 py-3 text-right">
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => toggleStatus.mutate({ id: u.id, status: u.status === "ACTIVE" ? "DEACTIVATED" : "ACTIVE" })}
                    >
                      {u.status === "ACTIVE" ? "Deactivate" : "Activate"}
                    </Button>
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
