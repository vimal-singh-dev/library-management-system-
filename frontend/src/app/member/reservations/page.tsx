"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, ConfirmDialog, EmptyState, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { PageResponse, ReservationDto } from "@/types/api";

export default function MemberReservationsPage() {
  const queryClient = useQueryClient();
  const [cancelTarget, setCancelTarget] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data, isLoading } = useQuery<PageResponse<ReservationDto>>({
    queryKey: ["reservations", "me"],
    queryFn: () => apiFetch("/api/v1/reservations/me?size=50"),
  });

  const cancelMutation = useMutation({
    mutationFn: (id: string) => apiFetch(`/api/v1/reservations/${id}/cancel`, { method: "POST" }),
    onSuccess: () => {
      setCancelTarget(null);
      setFeedback("Reservation cancelled.");
      queryClient.invalidateQueries({ queryKey: ["reservations"] });
    },
    onError: (err) => {
      setCancelTarget(null);
      setFeedback(err instanceof ApiError ? err.message : "Failed to cancel reservation.");
    },
  });

  return (
    <PortalShell title="My Reservations" section="member">
      <div className="space-y-4">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        {isLoading ? (
          <Card><p className="text-sm text-secondaryText">Loading reservations...</p></Card>
        ) : !data || data.content.length === 0 ? (
          <EmptyState title="No reservations yet" description="Reserve unavailable books from the catalog to join the FIFO waiting queue." />
        ) : (
          <Card className="overflow-x-auto p-0">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                <tr>
                  <th className="px-4 py-3">Book Title</th>
                  <th className="px-4 py-3">Queue Position</th>
                  <th className="px-4 py-3">Queued At</th>
                  <th className="px-4 py-3">Pickup Deadline</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {data.content.map((res) => (
                  <tr key={res.id}>
                    <td className="px-4 py-3 font-medium">{res.bookTitle}</td>
                    <td className="px-4 py-3 font-mono text-xs">{res.queuePosition > 0 ? `#${res.queuePosition}` : "—"}</td>
                    <td className="px-4 py-3 text-xs">{formatDateTime(res.queuedAt)}</td>
                    <td className="px-4 py-3 text-xs">{formatDateTime(res.expiresAt)}</td>
                    <td className="px-4 py-3"><StatusBadge status={res.status} /></td>
                    <td className="px-4 py-3 text-right">
                      {["WAITING", "ALLOCATED"].includes(res.status) && (
                        <Button size="sm" variant="outline" onClick={() => setCancelTarget(res.id)}>
                          Cancel
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Card>
        )}

        <ConfirmDialog
          open={!!cancelTarget}
          title="Cancel Reservation"
          message="Are you sure you want to cancel this reservation? If a copy was allocated to you, it will be released to the next member in queue."
          confirmLabel="Cancel Reservation"
          onCancel={() => setCancelTarget(null)}
          onConfirm={() => cancelTarget && cancelMutation.mutate(cancelTarget)}
        />
      </div>
    </PortalShell>
  );
}
