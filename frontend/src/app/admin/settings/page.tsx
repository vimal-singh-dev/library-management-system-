"use client";

import React, { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";

export default function AdminSettingsPage() {
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: health } = useQuery<{ status: string }>({
    queryKey: ["system", "health"],
    queryFn: () => apiFetch("/actuator/health"),
  });

  const broadcastMutation = useMutation({
    mutationFn: () =>
      apiFetch<{ sentCount: number }>("/api/v1/notifications/announcements", {
        method: "POST",
        body: JSON.stringify({ title, body }),
      }),
    onSuccess: (res) => {
      setTitle("");
      setBody("");
      setFeedback(`Announcement broadcast to ${res.sentCount} users.`);
    },
    onError: (e) => setFeedback(e instanceof ApiError ? e.message : "Broadcast failed."),
  });

  return (
    <PortalShell title="System Health, Announcements &amp; Backups" section="admin">
      <div className="space-y-6">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold">Backend Service Health</h2>
              <StatusBadge status={health?.status === "UP" ? "ACTIVE" : "PENDING"} />
            </div>
            <p className="text-xs text-secondaryText">
              Health Status: <span className="font-mono font-semibold">{health?.status || "CHECKING"}</span> • Metrics exposed on <span className="font-mono">/actuator/prometheus</span>
            </p>
          </Card>

          <Card className="space-y-3">
            <h2 className="font-semibold">Automated Backups &amp; Recovery</h2>
            <p className="text-xs text-secondaryText">
              PostgreSQL &amp; MinIO backups are managed via <span className="font-mono">scripts/backup/backup.sh</span> and verified with <span className="font-mono">scripts/restore/restore-verify.sh</span> (RPO 15m / RTO 2h target).
            </p>
          </Card>
        </div>

        <Card className="space-y-3">
          <h2 className="font-semibold">Broadcast Library Announcement</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              broadcastMutation.mutate();
            }}
            className="space-y-3"
          >
            <Input placeholder="Announcement Title" required value={title} onChange={(e) => setTitle(e.target.value)} />
            <Input placeholder="Message body..." required value={body} onChange={(e) => setBody(e.target.value)} />
            <Button type="submit" disabled={broadcastMutation.isPending}>Send Announcement</Button>
          </form>
        </Card>
      </div>
    </PortalShell>
  );
}
