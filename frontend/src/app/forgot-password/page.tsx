"use client";

import React, { useState } from "react";
import Link from "next/link";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Input } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [token, setToken] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [step, setStep] = useState<"request" | "reset" | "done">("request");
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  const requestReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setErr(null);
    try {
      await apiFetch("/api/v1/auth/forgot-password", {
        method: "POST",
        body: JSON.stringify({ email }),
      });
      setMsg("If an account exists for that email, a reset token has been sent.");
      setStep("reset");
    } catch (e) {
      setErr(e instanceof ApiError ? e.message : "Failed to initiate reset.");
    }
  };

  const submitReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setErr(null);
    try {
      await apiFetch("/api/v1/auth/reset-password", {
        method: "POST",
        body: JSON.stringify({ token, newPassword }),
      });
      setStep("done");
    } catch (e) {
      setErr(e instanceof ApiError ? e.message : "Failed to reset password.");
    }
  };

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-md px-4 py-12">
        <Card className="space-y-4">
          <h1 className="text-xl font-bold">Password Recovery</h1>
          {err && <div role="alert" className="rounded border border-red-500/30 bg-red-500/10 p-3 text-sm text-danger">{err}</div>}
          {msg && <div className="rounded border border-emerald-500/30 bg-emerald-500/10 p-3 text-sm text-success">{msg}</div>}

          {step === "request" && (
            <form onSubmit={requestReset} className="space-y-4">
              <div>
                <label htmlFor="fp-email" className="mb-1 block text-sm font-medium">Registered Email</label>
                <Input id="fp-email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
              </div>
              <Button type="submit" className="w-full">Send Reset Instructions</Button>
            </form>
          )}

          {step === "reset" && (
            <form onSubmit={submitReset} className="space-y-4">
              <div>
                <label htmlFor="fp-token" className="mb-1 block text-sm font-medium">Reset Token</label>
                <Input id="fp-token" required value={token} onChange={(e) => setToken(e.target.value)} />
              </div>
              <div>
                <label htmlFor="fp-pass" className="mb-1 block text-sm font-medium">New Password</label>
                <Input id="fp-pass" type="password" required value={newPassword} onChange={(e) => setNewPassword(e.target.value)} />
              </div>
              <Button type="submit" className="w-full">Reset Password</Button>
            </form>
          )}

          {step === "done" && (
            <div className="space-y-3">
              <p className="text-sm text-success">Password reset successfully. All old sessions were revoked.</p>
              <Link href="/login"><Button className="w-full">Return to Sign In</Button></Link>
            </div>
          )}
        </Card>
      </main>
    </div>
  );
}
