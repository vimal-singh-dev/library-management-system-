"use client";

import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Download, FileText } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { DigitalResource, PageResponse } from "@/types/api";

export default function MemberDigitalLibraryPage() {
  const [error, setError] = useState<string | null>(null);

  const { data, isLoading } = useQuery<PageResponse<DigitalResource>>({
    queryKey: ["digital-resources"],
    queryFn: () => apiFetch("/api/v1/digital-resources?size=30"),
  });

  const handleAccess = async (id: string) => {
    setError(null);
    try {
      const res = await apiFetch<{ signedUrl: string }>(`/api/v1/digital-resources/${id}/access?action=DOWNLOAD`);
      window.open(res.signedUrl, "_blank", "noopener,noreferrer");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Unable to generate authorized download URL.");
    }
  };

  return (
    <PortalShell title="Digital Library" section="member">
      <div className="space-y-4">
        {error && <div role="alert" className="rounded-lg border border-red-500/30 bg-red-500/10 p-3 text-sm text-danger">{error}</div>}

        {isLoading ? (
          <Card><p className="text-sm text-secondaryText">Loading digital collection...</p></Card>
        ) : !data || data.content.length === 0 ? (
          <EmptyState title="No digital assets uploaded yet" description="E-books, academic journals, research papers, and course PDFs uploaded by staff appear here." />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {data.content.map((res) => (
              <Card key={res.id} className="flex flex-col justify-between gap-4">
                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <span className="inline-flex items-center gap-1 text-xs font-mono text-secondaryText">
                      <FileText className="h-3.5 w-3.5" /> {res.resourceType}
                    </span>
                    <StatusBadge status={res.accessLevel} />
                  </div>
                  <h2 className="font-semibold">{res.title}</h2>
                  {res.description && <p className="text-xs text-secondaryText line-clamp-2">{res.description}</p>}
                  <p className="text-xs text-secondaryText">
                    {(res.fileSizeBytes / 1024).toFixed(1)} KB • {res.licenseInfo || "Institutional License"}
                  </p>
                </div>
                <Button size="sm" variant="outline" onClick={() => handleAccess(res.id)}>
                  <Download className="h-4 w-4" /> Authorized Access
                </Button>
              </Card>
            ))}
          </div>
        )}
      </div>
    </PortalShell>
  );
}
