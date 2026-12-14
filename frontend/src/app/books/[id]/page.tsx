"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Bookmark, CheckCircle2 } from "lucide-react";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Select, Skeleton, StatusBadge } from "@/components/ui/primitives";
import { useAuth } from "@/components/providers/AppProviders";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { BookDetail, Branch } from "@/types/api";

export default function BookDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [selectedBranchId, setSelectedBranchId] = useState("");
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);

  const { data: detail, isLoading } = useQuery<BookDetail>({
    queryKey: ["book", id],
    queryFn: () => apiFetch(`/api/v1/books/${id}`),
  });

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches", "public"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });

  const reserveMutation = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/reservations", {
        method: "POST",
        body: JSON.stringify({
          titleId: id,
          branchId: selectedBranchId || user?.branchId || branches?.[0]?.id,
        }),
      }),
    onSuccess: () => {
      setFeedback({ type: "ok", text: "Reservation placed! Check My Reservations for your queue position or pickup status." });
      queryClient.invalidateQueries({ queryKey: ["book", id] });
    },
    onError: (err) => {
      const msg = err instanceof ApiError ? err.message : "Failed to place reservation.";
      setFeedback({ type: "err", text: msg });
    },
  });

  const branchName = (bId: string) => branches?.find((b) => b.id === bId)?.name || bId.slice(0, 8);

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6 space-y-6">
        <Link href="/catalog" className="inline-flex items-center gap-1.5 text-sm text-secondaryText hover:text-foreground">
          <ArrowLeft className="h-4 w-4" /> Back to Catalog
        </Link>

        {isLoading || !detail ? (
          <Card className="space-y-4">
            <Skeleton className="h-8 w-2/3" />
            <Skeleton className="h-4 w-1/3" />
            <Skeleton className="h-24 w-full" />
          </Card>
        ) : (
          <>
            <Card className="space-y-4">
              <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
                <div>
                  <span className="font-mono text-xs text-secondaryText">
                    {detail.title.resourceType} {detail.title.deweyCode ? `• DDC ${detail.title.deweyCode}` : ""}
                  </span>
                  <h1 className="mt-1 text-2xl font-bold">{detail.title.title}</h1>
                  {detail.title.subtitle && <p className="text-base text-secondaryText">{detail.title.subtitle}</p>}
                  <p className="mt-2 text-sm font-medium">
                    By {detail.title.authors.map((a) => a.name).join(", ") || "Institutional Author"}
                  </p>
                </div>

                {user ? (
                  <div className="flex flex-col gap-2 sm:w-64">
                    <Select
                      aria-label="Pickup branch"
                      value={selectedBranchId}
                      onChange={(e) => setSelectedBranchId(e.target.value)}
                    >
                      <option value="">Default Branch</option>
                      {(branches || []).map((b) => (
                        <option key={b.id} value={b.id}>{b.name}</option>
                      ))}
                    </Select>
                    <Button
                      onClick={() => reserveMutation.mutate()}
                      disabled={reserveMutation.isPending}
                    >
                      <Bookmark className="h-4 w-4" />
                      {reserveMutation.isPending ? "Reserving..." : "Reserve Title"}
                    </Button>
                  </div>
                ) : (
                  <Link href="/login">
                    <Button>Sign In to Reserve</Button>
                  </Link>
                )}
              </div>

              {feedback && (
                <div
                  role="alert"
                  className={`flex items-center gap-2 rounded-lg border px-4 py-3 text-sm ${
                    feedback.type === "ok"
                      ? "border-emerald-500/30 bg-emerald-500/10 text-success"
                      : "border-red-500/30 bg-red-500/10 text-danger"
                  }`}
                >
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>{feedback.text}</span>
                </div>
              )}

              {detail.title.description && (
                <p className="text-sm leading-relaxed text-secondaryText">{detail.title.description}</p>
              )}

              <div className="grid gap-3 border-t border-border pt-4 sm:grid-cols-3 text-xs">
                <div>
                  <span className="text-secondaryText">Subject</span>
                  <p className="font-medium">{detail.title.subject || "General"}</p>
                </div>
                <div>
                  <span className="text-secondaryText">ISBN-13</span>
                  <p className="font-mono font-medium">{detail.editions[0]?.isbn13 || "—"}</p>
                </div>
                <div>
                  <span className="text-secondaryText">Language / Year</span>
                  <p className="font-medium">
                    {detail.editions[0]?.language || "English"} ({detail.editions[0]?.publicationYear || "—"})
                  </p>
                </div>
              </div>
            </Card>

            <Card className="space-y-4">
              <h2 className="text-lg font-semibold">Physical Copies &amp; Branch Availability</h2>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
                    <tr>
                      <th className="px-3 py-2.5">Accession #</th>
                      <th className="px-3 py-2.5">Branch</th>
                      <th className="px-3 py-2.5">Condition</th>
                      <th className="px-3 py-2.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {detail.copies.map((c) => (
                      <tr key={c.id}>
                        <td className="px-3 py-2.5 font-mono text-xs">{c.accessionNumber}</td>
                        <td className="px-3 py-2.5">{branchName(c.branchId)}</td>
                        <td className="px-3 py-2.5">{c.physicalCondition}</td>
                        <td className="px-3 py-2.5"><StatusBadge status={c.status} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>

            {detail.relatedBooks.length > 0 && (
              <section className="space-y-3">
                <h2 className="text-lg font-semibold">Related Books</h2>
                <div className="grid gap-4 sm:grid-cols-3">
                  {detail.relatedBooks.map((rb) => (
                    <Card key={rb.id} className="space-y-2">
                      <h3 className="font-semibold text-sm">{rb.title}</h3>
                      <p className="text-xs text-secondaryText">{rb.authors.join(", ")}</p>
                      <Link href={`/books/${rb.id}`} className="inline-block text-xs font-medium text-primary hover:underline">
                        View Book →
                      </Link>
                    </Card>
                  ))}
                </div>
              </section>
            )}
          </>
        )}
      </main>
    </div>
  );
}
