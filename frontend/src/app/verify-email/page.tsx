"use client";

import React, { Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Input } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";

function VerifyEmailForm() {
  const params = useSearchParams();
  const [token, setToken] = useState(params.get("token") || "");
  const [verified, setVerified] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErr(null);
    try {
      await apiFetch("/api/v1/auth/verify-email", {
        method: "POST",
        body: JSON.stringify({ token }),
      });
      setVerified(true);
    } catch (e) {
      setErr(e instanceof ApiError ? e.message : "Verification failed.");
    }
  };

  return (
    <Card className="space-y-4">
      <h1 className="text-xl font-bold">Verify Email Address</h1>
      {err && <div role="alert" className="rounded border border-red-500/30 bg-red-500/10 p-3 text-sm text-danger">{err}</div>}
      {verified ? (
        <div className="space-y-3">
          <p className="text-sm text-success">Your email has been verified and your account is now active.</p>
          <Link href="/login"><Button className="w-full">Proceed to Sign In</Button></Link>
        </div>
      ) : (
        <form onSubmit={submit} className="space-y-4">
          <div>
            <label htmlFor="ver-token" className="mb-1 block text-sm font-medium">Verification Token</label>
            <Input id="ver-token" required value={token} onChange={(e) => setToken(e.target.value)} />
          </div>
          <Button type="submit" className="w-full">Verify Email</Button>
        </form>
      )}
    </Card>
  );
}

export default function VerifyEmailPage() {
  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-md px-4 py-12">
        <Suspense fallback={<p className="text-sm text-secondaryText">Loading...</p>}>
          <VerifyEmailForm />
        </Suspense>
      </main>
    </div>
  );
}
