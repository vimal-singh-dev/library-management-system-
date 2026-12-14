"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { Branch } from "@/types/api";

const registerSchema = z.object({
  fullName: z.string().min(2, "Full name is required"),
  email: z.string().email("Valid email required"),
  phone: z.string().optional(),
  branchId: z.string().optional(),
  memberType: z.enum(["STUDENT", "FACULTY"]),
  password: z
    .string()
    .min(10, "Password must be at least 10 characters")
    .regex(/[A-Z]/, "Must include an uppercase letter")
    .regex(/[a-z]/, "Must include a lowercase letter")
    .regex(/[0-9]/, "Must include a digit")
    .regex(/[^A-Za-z0-9]/, "Must include a special character"),
});

type RegisterValues = z.infer<typeof registerSchema>;

export default function RegisterPage() {
  const [done, setDone] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches", "public"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { memberType: "STUDENT" },
  });

  const onSubmit = async (values: RegisterValues) => {
    setServerError(null);
    try {
      await apiFetch("/api/v1/auth/register", {
        method: "POST",
        body: JSON.stringify({
          ...values,
          branchId: values.branchId || undefined,
        }),
      });
      setDone(true);
    } catch (err) {
      setServerError(err instanceof ApiError ? err.message : "Registration failed.");
    }
  };

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-md px-4 py-12">
        <Card className="space-y-6">
          <div>
            <h1 className="text-2xl font-bold">Request Library Membership</h1>
            <p className="mt-1 text-sm text-secondaryText">Register with your institutional email to browse, reserve, and borrow.</p>
          </div>

          {done ? (
            <div className="space-y-4">
              <div className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-success">
                Account created! Please check your email inbox (or Mailpit in local dev) for your verification token, then verify your email before signing in.
              </div>
              <Link href="/verify-email">
                <Button className="w-full">Verify Email Token</Button>
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              {serverError && (
                <div role="alert" className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-danger">
                  {serverError}
                </div>
              )}

              <div>
                <label htmlFor="fullName" className="mb-1 block text-sm font-medium">Full Name</label>
                <Input id="fullName" {...register("fullName")} />
                {errors.fullName && <p className="mt-1 text-xs text-danger">{errors.fullName.message}</p>}
              </div>

              <div>
                <label htmlFor="reg-email" className="mb-1 block text-sm font-medium">Email</label>
                <Input id="reg-email" type="email" {...register("email")} />
                {errors.email && <p className="mt-1 text-xs text-danger">{errors.email.message}</p>}
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label htmlFor="memberType" className="mb-1 block text-sm font-medium">Membership Type</label>
                  <Select id="memberType" {...register("memberType")}>
                    <option value="STUDENT">Student</option>
                    <option value="FACULTY">Faculty</option>
                  </Select>
                </div>
                <div>
                  <label htmlFor="branchId" className="mb-1 block text-sm font-medium">Home Branch</label>
                  <Select id="branchId" {...register("branchId")}>
                    <option value="">Main Branch</option>
                    {(branches || []).map((b) => (
                      <option key={b.id} value={b.id}>{b.name}</option>
                    ))}
                  </Select>
                </div>
              </div>

              <div>
                <label htmlFor="reg-password" className="mb-1 block text-sm font-medium">Password</label>
                <Input id="reg-password" type="password" {...register("password")} />
                <p className="mt-1 text-xs text-secondaryText">Min 10 chars with uppercase, lowercase, number, and symbol.</p>
                {errors.password && <p className="mt-1 text-xs text-danger">{errors.password.message}</p>}
              </div>

              <Button type="submit" className="w-full" disabled={isSubmitting}>
                {isSubmitting ? "Creating Account..." : "Register Account"}
              </Button>
            </form>
          )}

          <p className="text-center text-sm text-secondaryText">
            Already registered? <Link href="/login" className="font-medium text-primary hover:underline">Sign In</Link>
          </p>
        </Card>
      </main>
    </div>
  );
}
