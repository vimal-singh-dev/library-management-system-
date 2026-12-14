"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Input } from "@/components/ui/primitives";
import { useAuth } from "@/components/providers/AppProviders";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { AuthResult } from "@/types/api";

const loginSchema = z.object({
  email: z.string().email("Enter a valid institutional email address"),
  password: z.string().min(1, "Password is required"),
  mfaCode: z.string().optional(),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export default function LoginPage() {
  const router = useRouter();
  const { refetchUser } = useAuth();
  const [mfaRequired, setMfaRequired] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
  });

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      const result = await apiFetch<AuthResult>("/api/v1/auth/login", {
        method: "POST",
        body: JSON.stringify(values),
      });
      if (result.mfaRequired) {
        setMfaRequired(true);
        return;
      }
      await refetchUser();
      const roles = result.user?.roles || [];
      if (roles.includes("SUPER_ADMIN") || roles.includes("LIBRARY_ADMIN")) {
        router.push("/admin");
      } else if (roles.includes("LIBRARIAN")) {
        router.push("/librarian");
      } else {
        router.push("/member");
      }
    } catch (err) {
      setServerError(err instanceof ApiError ? err.message : "Sign-in failed. Please verify credentials.");
    }
  };

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto flex max-w-md flex-col justify-center px-4 py-14">
        <Card className="space-y-6">
          <div>
            <h1 className="text-2xl font-bold">Sign in to LibraryOS</h1>
            <p className="mt-1 text-sm text-secondaryText">Access your member portal, circulation desk, or admin console.</p>
          </div>

          {serverError && (
            <div role="alert" className="rounded-lg border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-danger">
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <div>
              <label htmlFor="email" className="mb-1 block text-sm font-medium">Email</label>
              <Input id="email" type="email" autoComplete="email" {...register("email")} />
              {errors.email && <p className="mt-1 text-xs text-danger">{errors.email.message}</p>}
            </div>

            <div>
              <div className="mb-1 flex items-center justify-between">
                <label htmlFor="password" className="block text-sm font-medium">Password</label>
                <Link href="/forgot-password" className="text-xs text-primary hover:underline">
                  Forgot password?
                </Link>
              </div>
              <Input id="password" type="password" autoComplete="current-password" {...register("password")} />
              {errors.password && <p className="mt-1 text-xs text-danger">{errors.password.message}</p>}
            </div>

            {mfaRequired && (
              <div>
                <label htmlFor="mfaCode" className="mb-1 block text-sm font-medium">Authenticator / Recovery Code</label>
                <Input id="mfaCode" placeholder="6-digit TOTP or 8-char recovery code" {...register("mfaCode")} />
              </div>
            )}

            <Button type="submit" className="w-full" disabled={isSubmitting}>
              {isSubmitting ? "Signing in..." : mfaRequired ? "Verify MFA & Sign In" : "Sign In"}
            </Button>
          </form>

          <p className="text-center text-sm text-secondaryText">
            New student or faculty member?{" "}
            <Link href="/register" className="font-medium text-primary hover:underline">
              Request Membership
            </Link>
          </p>
        </Card>
      </main>
    </div>
  );
}
