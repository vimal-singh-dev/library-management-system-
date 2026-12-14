"use client";

import React from "react";
import { useQuery } from "@tanstack/react-query";
import {
  BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid,
} from "recharts";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatINR } from "@/lib/utils";
import type { AnalyticsOverview } from "@/types/api";

export default function AdminAnalyticsDashboardPage() {
  const { data } = useQuery<AnalyticsOverview>({
    queryKey: ["analytics", "overview"],
    queryFn: () => apiFetch("/api/v1/analytics/overview"),
  });

  const { data: suggestions } = useQuery<{ suggestions: string[] }>({
    queryKey: ["ai", "acquisition-suggestions"],
    queryFn: () => apiFetch("/api/v1/ai/acquisition-suggestions"),
  });

  const kpis = data?.kpis;

  return (
    <PortalShell title="Enterprise Analytics Dashboard" section="admin">
      <div className="space-y-6">
        <div className="flex flex-wrap justify-end gap-2">
          <a href="/api/v1/reports/executive.csv"><Button size="sm" variant="outline">Export Executive CSV</Button></a>
          <a href="/api/v1/reports/executive.pdf" target="_blank" rel="noreferrer"><Button size="sm" variant="outline">Executive PDF Report</Button></a>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card>
            <p className="text-xs font-medium text-secondaryText">Catalog Titles / Copies</p>
            <p className="mt-2 text-2xl font-bold">{kpis ? `${kpis.totalTitles} / ${kpis.totalCopies}` : "—"}</p>
            <p className="mt-1 text-xs text-secondaryText">{kpis ? `${kpis.availableCopies} available • ${kpis.issuedCopies} issued` : ""}</p>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Active / Overdue Loans</p>
            <p className="mt-2 text-2xl font-bold">{kpis ? `${kpis.activeLoans} / ${kpis.overdueLoans}` : "—"}</p>
            <p className="mt-1 text-xs text-secondaryText">{kpis ? `${kpis.lostAndDamagedCopies} lost/damaged copies` : ""}</p>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Active Members</p>
            <p className="mt-2 text-2xl font-bold">{kpis?.activeMembers ?? "—"}</p>
            <p className="mt-1 text-xs text-secondaryText">{kpis ? `${kpis.suspendedMembers} suspended • ${kpis.branchCount} branches` : ""}</p>
          </Card>
          <Card>
            <p className="text-xs font-medium text-secondaryText">Fine Collections / Outstanding</p>
            <p className="mt-2 text-2xl font-bold">{kpis ? formatINR(kpis.totalFinesCollected) : "—"}</p>
            <p className="mt-1 text-xs text-secondaryText">{kpis ? `${formatINR(kpis.outstandingFines)} outstanding` : ""}</p>
          </Card>
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-4">
            <h2 className="font-semibold">Branch Inventory &amp; Active Loans</h2>
            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data?.branchPerformance || []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" />
                  <XAxis dataKey="branchCode" />
                  <YAxis />
                  <Tooltip />
                  <Bar dataKey="totalCopies" name="Total Copies" fill="#3730a3" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="activeLoans" name="Active Loans" fill="#15803d" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </Card>

          <Card className="space-y-4">
            <h2 className="font-semibold">Most Borrowed Titles</h2>
            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data?.mostBorrowed || []}>
                  <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" />
                  <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                  <YAxis />
                  <Tooltip />
                  <Bar dataKey="count" name="Loans" fill="#6366f1" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </Card>
        </div>

        {suggestions && suggestions.suggestions.length > 0 && (
          <Card className="space-y-2">
            <h2 className="font-semibold">Acquisition Demand Recommendations</h2>
            <ul className="list-disc pl-5 text-sm text-secondaryText space-y-1">
              {suggestions.suggestions.map((s) => <li key={s}>{s}</li>)}
            </ul>
          </Card>
        )}
      </div>
    </PortalShell>
  );
}
