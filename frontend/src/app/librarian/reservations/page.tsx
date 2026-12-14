"use client";

import React from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { PageResponse, ReservationDto } from "@/types/api";

export default function LibrarianReservationsPage() {
  const queryClient = useQueryClient();

  const { data } = useQuery<PageResponse<ReservationDto>>({
    queryKey: ["librarian", "reservations"],
    queryFn: () => apiFetch("/api/v1/reservations?size=50"),
  });

  const cancelMutation = useMutation({
    mutationFn: (id: string) => apiFetch(`/api/v1/reservations/${id}/cancel`, { method: "POST" }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["librarian", "reservations"] }),
  });

  return (
    <PortalShell title="Reservations Queue" section="librarian">
      {!data || data.content.length === 0 ? (
        <EmptyState title="No reservations in queue" description="Member title holds and allocations appear here." />
      ) : (
        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Book Title</th>
                <th className="px-4 py-3">Queue</th>
                <th className="px-4 py-3">Queued At</th>
                <th className="px-4 py-3">Pickup Deadline</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {data.content.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-3 font-medium">{r.bookTitle}</td>
                  <td className="px-4 py-3 font-mono text-xs">{r.queuePosition > 0 ? `#${r.queuePosition}` : "—"}</td>
                  <td className="px-4 py-3 text-xs">{formatDateTime(r.queuedAt)}</td>
                  <td className="px-4 py-3 text-xs">{formatDateTime(r.expiresAt)}</td>
                  <td className="px-4 py-3"><StatusBadge status={r.status} /></td>
                  <td className="px-4 py-3 text-right">
                    {["WAITING", "ALLOCATED"].includes(r.status) && (
                      <Button size="sm" variant="outline" onClick={() => cancelMutation.mutate(r.id)}>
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
    </PortalShell>
  );
}
