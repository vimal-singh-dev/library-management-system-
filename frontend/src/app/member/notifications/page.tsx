"use client";

import React from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { formatDateTime } from "@/lib/utils";
import type { NotificationItem, PageResponse } from "@/types/api";

interface Prefs {
  emailEnabled: boolean;
  inAppEnabled: boolean;
  smsEnabled: boolean;
  dueReminderDaysBefore: number;
}

export default function MemberNotificationsPage() {
  const queryClient = useQueryClient();

  const { data } = useQuery<PageResponse<NotificationItem>>({
    queryKey: ["notifications"],
    queryFn: () => apiFetch("/api/v1/notifications?size=40"),
  });

  const { data: prefs } = useQuery<Prefs>({
    queryKey: ["notifications", "preferences"],
    queryFn: () => apiFetch("/api/v1/notifications/preferences"),
  });

  const markRead = useMutation({
    mutationFn: (id: string) => apiFetch(`/api/v1/notifications/${id}/read`, { method: "PATCH" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const markAllRead = useMutation({
    mutationFn: () => apiFetch("/api/v1/notifications/read-all", { method: "POST" }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const togglePref = useMutation({
    mutationFn: (next: Prefs) =>
      apiFetch("/api/v1/notifications/preferences", {
        method: "PUT",
        body: JSON.stringify(next),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications", "preferences"] });
    },
  });

  return (
    <PortalShell title="Notifications &amp; Preferences" section="member">
      <div className="space-y-6">
        {prefs && (
          <Card className="flex flex-wrap items-center justify-between gap-4">
            <div className="space-y-1">
              <h2 className="font-semibold">Channel Preferences</h2>
              <p className="text-xs text-secondaryText">Control how due reminders, reservations, and announcements are delivered.</p>
            </div>
            <div className="flex flex-wrap gap-4 text-sm">
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={prefs.inAppEnabled}
                  onChange={(e) => togglePref.mutate({ ...prefs, inAppEnabled: e.target.checked })}
                />
                In-App
              </label>
              <label className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={prefs.emailEnabled}
                  onChange={(e) => togglePref.mutate({ ...prefs, emailEnabled: e.target.checked })}
                />
                Email
              </label>
            </div>
          </Card>
        )}

        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold">Inbox</h2>
          <Button size="sm" variant="outline" onClick={() => markAllRead.mutate()}>
            Mark All Read
          </Button>
        </div>

        {!data || data.content.length === 0 ? (
          <EmptyState title="All caught up" description="Loan, reservation, fine, and announcement notifications appear here." />
        ) : (
          <div className="space-y-3">
            {data.content.map((n) => (
              <Card key={n.id} className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs text-secondaryText">{n.eventType}</span>
                    {!n.read && <StatusBadge status="PENDING" />}
                  </div>
                  <p className="font-semibold text-sm">{n.title}</p>
                  <p className="text-sm text-secondaryText">{n.body}</p>
                  <p className="text-xs text-secondaryText">{formatDateTime(n.createdAt)}</p>
                </div>
                {!n.read && (
                  <Button size="sm" variant="outline" onClick={() => markRead.mutate(n.id)}>
                    Mark Read
                  </Button>
                )}
              </Card>
            ))}
          </div>
        )}
      </div>
    </PortalShell>
  );
}
