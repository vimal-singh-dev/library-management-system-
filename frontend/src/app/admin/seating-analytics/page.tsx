"use client";

import React from "react";
import { useQuery } from "@tanstack/react-query";
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from "recharts";
import { Download } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";

export default function AdminSeatingAnalyticsPage() {
  const { data: occ } = useQuery<{
    totalSeats: number;
    availableSeats: number;
    assignedSeats: number;
    physicallyOccupiedSeats: number;
    reservedSeats: number;
    maintenanceSeats: number;
    occupancyRatePercent: number;
    averageAttendanceMinutes: number;
    byShift: { shiftName: string; activeMembers: number }[];
    hourlyCheckins: { hour: string; checkIns: number }[];
  }>({
    queryKey: ["analytics-occupancy"],
    queryFn: () => apiFetch("/api/v1/analytics/occupancy"),
  });

  const { data: rev } = useQuery<{
    actualCollectedRevenue: number;
    invoicedRevenue: number;
    forecastRevenue30Days: number;
    outstandingFees: number;
    overdueFees: number;
    activeStudyMemberships: number;
    expiringSoonMemberships: number;
    revenueByPlan: { plan: string; amount: number }[];
  }>({
    queryKey: ["analytics-membership-revenue"],
    queryFn: () => apiFetch("/api/v1/analytics/membership-revenue"),
  });

  const exportCsv = () => {
    const rows = [
      ["Metric", "Value"],
      ["Total Seats", occ?.totalSeats ?? 0],
      ["Assigned Seats", occ?.assignedSeats ?? 0],
      ["Physically Occupied", occ?.physicallyOccupiedSeats ?? 0],
      ["Occupancy Rate %", occ?.occupancyRatePercent ?? 0],
      ["Actual Collected Revenue INR", rev?.actualCollectedRevenue ?? 0],
      ["Invoiced Revenue INR", rev?.invoicedRevenue ?? 0],
      ["30d Forecast Revenue INR", rev?.forecastRevenue30Days ?? 0],
      ["Outstanding Fees INR", rev?.outstandingFees ?? 0],
    ];
    const csv = rows.map((r) => r.join(",")).join("\n");
    const blob = new Blob([csv], { type: "text/csv" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "libraryos-seating-analytics.csv";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <PortalShell section="admin" title="Seating Occupancy & Revenue BI">
      <div className="space-y-5">
        <div className="flex justify-end">
          <Button variant="secondary" size="sm" onClick={exportCsv}>
            <Download className="h-4 w-4" /> Export CSV Report
          </Button>
        </div>

        <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
          <Card className="p-4">
            <p className="text-xs text-secondaryText">Total / Assigned / Occupied</p>
            <p className="mt-1 text-2xl font-bold">
              {occ?.totalSeats ?? 0} / {occ?.assignedSeats ?? 0} / {occ?.physicallyOccupiedSeats ?? 0}
            </p>
            <p className="text-xs text-primary">{occ?.occupancyRatePercent ?? 0}% utilization</p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-secondaryText">Actual Collected Revenue</p>
            <p className="mt-1 text-2xl font-bold text-emerald-700">INR {Number(rev?.actualCollectedRevenue || 0).toFixed(2)}</p>
            <p className="text-xs text-secondaryText">Invoiced: INR {Number(rev?.invoicedRevenue || 0).toFixed(2)}</p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-secondaryText">30-Day Renewal Forecast</p>
            <p className="mt-1 text-2xl font-bold text-primary">INR {Number(rev?.forecastRevenue30Days || 0).toFixed(2)}</p>
            <p className="text-xs text-secondaryText">{rev?.expiringSoonMemberships ?? 0} expiring soon</p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-secondaryText">Outstanding / Overdue Fees</p>
            <p className="mt-1 text-2xl font-bold text-red-600">INR {Number(rev?.outstandingFees || 0).toFixed(2)}</p>
            <p className="text-xs text-secondaryText">Overdue: INR {Number(rev?.overdueFees || 0).toFixed(2)}</p>
          </Card>
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          <Card className="p-5">
            <h2 className="mb-4 text-sm font-semibold">Active Members by Shift</h2>
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={occ?.byShift || []}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="shiftName" />
                  <YAxis allowDecimals={false} />
                  <Tooltip />
                  <Bar dataKey="activeMembers" fill="#4338CA" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </Card>

          <Card className="p-5">
            <h2 className="mb-4 text-sm font-semibold">Revenue by Membership Plan (INR)</h2>
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={rev?.revenueByPlan || []}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="plan" />
                  <YAxis />
                  <Tooltip />
                  <Bar dataKey="amount" fill="#0F766E" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </Card>
        </div>
      </div>
    </PortalShell>
  );
}
