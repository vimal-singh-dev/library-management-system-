"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, ConfirmDialog, Input, StatusBadge } from "@/components/ui/primitives";
import { useAuth } from "@/components/providers/AppProviders";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";

interface SessionItem {
  id: string;
  ipAddress: string | null;
  userAgent: string | null;
  createdAt: string;
  expiresAt: string;
}

interface LoginHistoryItem {
  id: string;
  success: boolean;
  failureReason: string | null;
  ipAddress: string | null;
  suspicious: boolean;
  createdAt: string;
}

export default function ProfileSecurityPage() {
  const { user, refetchUser } = useAuth();
  const queryClient = useQueryClient();
  const [fullName, setFullName] = useState(user?.fullName || "");
  const [phone, setPhone] = useState(user?.phone || "");
  const [curPass, setCurPass] = useState("");
  const [newPass, setNewPass] = useState("");
  const [mfaSetup, setMfaSetup] = useState<{ secret: string; otpAuthUri: string } | null>(null);
  const [totpCode, setTotpCode] = useState("");
  const [recoveryCodes, setRecoveryCodes] = useState<string[] | null>(null);
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);
  const [confirmErasure, setConfirmErasure] = useState(false);

  const { data: sessions } = useQuery<SessionItem[]>({
    queryKey: ["auth", "sessions"],
    queryFn: () => apiFetch("/api/v1/auth/sessions"),
  });

  const { data: loginHistory } = useQuery<{ content: LoginHistoryItem[] }>({
    queryKey: ["auth", "login-history"],
    queryFn: () => apiFetch("/api/v1/auth/login-history?size=10"),
  });

  const updateProfile = useMutation({
    mutationFn: () => apiFetch("/api/v1/users/me", { method: "PATCH", body: JSON.stringify({ fullName, phone }) }),
    onSuccess: () => {
      refetchUser();
      setFeedback({ type: "ok", text: "Profile updated." });
    },
    onError: (e) => setFeedback({ type: "err", text: e instanceof ApiError ? e.message : "Update failed." }),
  });

  const changePass = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/auth/change-password", {
        method: "POST",
        body: JSON.stringify({ currentPassword: curPass, newPassword: newPass }),
      }),
    onSuccess: () => {
      setCurPass("");
      setNewPass("");
      setFeedback({ type: "ok", text: "Password changed and old sessions invalidated." });
    },
    onError: (e) => setFeedback({ type: "err", text: e instanceof ApiError ? e.message : "Password update failed." }),
  });

  const setupMfa = async () => {
    const res = await apiFetch<{ secret: string; otpAuthUri: string }>("/api/v1/auth/mfa/setup", { method: "POST" });
    setMfaSetup(res);
  };

  const enableMfa = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!mfaSetup) return;
    try {
      const res = await apiFetch<{ recoveryCodes: string[] }>("/api/v1/auth/mfa/enable", {
        method: "POST",
        body: JSON.stringify({ secret: mfaSetup.secret, code: totpCode }),
      });
      setRecoveryCodes(res.recoveryCodes);
      setMfaSetup(null);
      setTotpCode("");
      refetchUser();
    } catch (err) {
      setFeedback({ type: "err", text: err instanceof ApiError ? err.message : "MFA verification failed." });
    }
  };

  const exportDpdpData = async () => {
    const data = await apiFetch<Record<string, unknown>>("/api/v1/users/me/data-export");
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "libraryos-personal-data-export.json";
    a.click();
    URL.revokeObjectURL(url);
  };

  const requestErasure = async () => {
    await apiFetch("/api/v1/users/me/erasure-request", {
      method: "POST",
      body: JSON.stringify({ notes: "Requested via Member Profile DPDP settings" }),
    });
    setConfirmErasure(false);
    setFeedback({ type: "ok", text: "DPDP data erasure request submitted for compliance review." });
  };

  return (
    <PortalShell title="Profile, Security &amp; Privacy" section="member">
      <div className="space-y-6">
        {feedback && (
          <div role="alert" className={`rounded-lg border px-4 py-3 text-sm ${feedback.type === "ok" ? "border-emerald-500/30 bg-emerald-500/10 text-success" : "border-red-500/30 bg-red-500/10 text-danger"}`}>
            {feedback.text}
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-4">
            <h2 className="font-semibold">Personal Details</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                updateProfile.mutate();
              }}
              className="space-y-3"
            >
              <div>
                <label className="mb-1 block text-xs font-medium">Full Name</label>
                <Input value={fullName} onChange={(e) => setFullName(e.target.value)} required />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium">Phone</label>
                <Input value={phone} onChange={(e) => setPhone(e.target.value)} />
              </div>
              <Button type="submit" size="sm">Save Profile</Button>
            </form>
          </Card>

          <Card className="space-y-4">
            <h2 className="font-semibold">Change Password</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                changePass.mutate();
              }}
              className="space-y-3"
            >
              <Input type="password" placeholder="Current password" value={curPass} onChange={(e) => setCurPass(e.target.value)} required />
              <Input type="password" placeholder="New strong password (min 10 chars)" value={newPass} onChange={(e) => setNewPass(e.target.value)} required />
              <Button type="submit" size="sm">Update Password</Button>
            </form>
          </Card>
        </div>

        <Card className="space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="font-semibold">Two-Factor Authentication (TOTP MFA)</h2>
              <p className="text-xs text-secondaryText">Protect your account with an authenticator app and recovery codes.</p>
            </div>
            <StatusBadge status={user?.mfaEnabled ? "ACTIVE" : "PENDING"} />
          </div>
          {!user?.mfaEnabled && !mfaSetup && (
            <Button size="sm" variant="outline" onClick={setupMfa}>Configure Authenticator MFA</Button>
          )}
          {mfaSetup && (
            <form onSubmit={enableMfa} className="space-y-3 rounded-lg border border-border bg-muted/40 p-4">
              <p className="text-xs font-mono break-all">Secret: {mfaSetup.secret}</p>
              <p className="text-xs font-mono break-all text-secondaryText">URI: {mfaSetup.otpAuthUri}</p>
              <div className="flex gap-2">
                <Input placeholder="Enter 6-digit TOTP code" value={totpCode} onChange={(e) => setTotpCode(e.target.value)} required />
                <Button type="submit" size="sm">Verify &amp; Enable</Button>
              </div>
            </form>
          )}
          {recoveryCodes && (
            <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 p-4 text-xs space-y-1">
              <p className="font-semibold">Save these single-use recovery codes securely:</p>
              <p className="font-mono">{recoveryCodes.join("  •  ")}</p>
            </div>
          )}
        </Card>

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold">Active Sessions</h2>
              <Button
                size="sm"
                variant="outline"
                onClick={async () => {
                  await apiFetch("/api/v1/auth/logout-all", { method: "POST" });
                  window.location.href = "/login";
                }}
              >
                Logout All Devices
              </Button>
            </div>
            <div className="divide-y divide-border text-xs">
              {(sessions || []).map((s) => (
                <div key={s.id} className="flex items-center justify-between py-2">
                  <div>
                    <p className="font-mono">{s.ipAddress || "Unknown IP"}</p>
                    <p className="text-secondaryText truncate max-w-xs">{s.userAgent || "Browser session"}</p>
                  </div>
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={async () => {
                      await apiFetch(`/api/v1/auth/sessions/${s.id}`, { method: "DELETE" });
                      queryClient.invalidateQueries({ queryKey: ["auth", "sessions"] });
                    }}
                  >
                    Revoke
                  </Button>
                </div>
              ))}
            </div>
          </Card>

          <Card className="space-y-3">
            <h2 className="font-semibold">Recent Login History</h2>
            <div className="divide-y divide-border text-xs">
              {(loginHistory?.content || []).map((h) => (
                <div key={h.id} className="flex items-center justify-between py-2">
                  <div>
                    <p className="font-mono">{h.ipAddress || "—"} {h.suspicious ? "• New IP Alert" : ""}</p>
                    <p className="text-secondaryText">{formatDateTime(h.createdAt)}</p>
                  </div>
                  <StatusBadge status={h.success ? "ACTIVE" : "FAILED"} />
                </div>
              ))}
            </div>
          </Card>
        </div>

        <Card className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="font-semibold">Data Privacy &amp; DPDP Act Controls</h2>
            <p className="text-xs text-secondaryText">Export your personal profile and reading lists, or request account data erasure.</p>
          </div>
          <div className="flex gap-2">
            <Button size="sm" variant="outline" onClick={exportDpdpData}>Download My Data (JSON)</Button>
            <Button size="sm" variant="danger" onClick={() => setConfirmErasure(true)}>Request Data Erasure</Button>
          </div>
        </Card>

        <ConfirmDialog
          open={confirmErasure}
          title="Request Personal Data Erasure"
          message="This submits an official DPDP Act erasure/anonymization request. Active loans and unpaid fines must be settled first."
          confirmLabel="Submit Erasure Request"
          onCancel={() => setConfirmErasure(false)}
          onConfirm={requestErasure}
        />
      </div>
    </PortalShell>
  );
}
