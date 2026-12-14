"use client";

import React from "react";
import { useQuery } from "@tanstack/react-query";
import { Building2, Clock, Mail, Phone } from "lucide-react";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Card } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { Branch } from "@/types/api";

export default function LibraryInfoPage() {
  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches", "public"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-5xl px-4 py-10 sm:px-6 space-y-6">
        <div>
          <h1 className="text-2xl font-bold">Library Branches &amp; Operating Hours</h1>
          <p className="text-sm text-secondaryText">Explore branch locations, study hours, and contact desks.</p>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          {(branches || []).map((b) => (
            <Card key={b.id} className="space-y-2">
              <div className="flex items-center justify-between">
                <h2 className="font-semibold flex items-center gap-2">
                  <Building2 className="h-4 w-4 text-primary" /> {b.name}
                </h2>
                <span className="font-mono text-xs rounded bg-muted px-2 py-0.5">{b.code}</span>
              </div>
              <p className="text-sm text-secondaryText">{b.address || "Campus Library Building"}</p>
              <p className="text-xs text-secondaryText flex items-center gap-1.5">
                <Clock className="h-3.5 w-3.5" /> Mon–Sat: 08:00 AM – 09:00 PM IST
              </p>
              {b.phone && <p className="text-xs text-secondaryText flex items-center gap-1.5"><Phone className="h-3.5 w-3.5" /> {b.phone}</p>}
              {b.email && <p className="text-xs text-secondaryText flex items-center gap-1.5"><Mail className="h-3.5 w-3.5" /> {b.email}</p>}
            </Card>
          ))}
        </div>
      </main>
    </div>
  );
}
