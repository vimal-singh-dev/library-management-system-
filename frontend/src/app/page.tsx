"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { BookOpen, Building2, ShieldCheck, Search, ArrowRight, FileText, QrCode } from "lucide-react";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, Input, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { BookSummary, PageResponse } from "@/types/api";

export default function LandingPage() {
  const router = useRouter();
  const [query, setQuery] = useState("");

  const { data: featured } = useQuery<PageResponse<BookSummary>>({
    queryKey: ["public", "featured-books"],
    queryFn: () => apiFetch("/api/v1/books?size=6"),
  });

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    router.push(`/catalog${query.trim() ? `?q=${encodeURIComponent(query.trim())}` : ""}`);
  };

  return (
    <div className="min-h-screen flex flex-col bg-canvas">
      <PublicNavbar />

      <main className="flex-1">
        {/* Hero */}
        <section className="border-b border-border bg-surface py-14 sm:py-20">
          <div className="mx-auto max-w-5xl px-4 text-center sm:px-6">
            <span className="inline-flex items-center gap-2 rounded-full border border-border bg-muted px-3 py-1 text-xs font-medium text-secondaryText">
              Multi-Branch Enterprise Library Platform
            </span>
            <h1 className="mt-4 text-3xl font-bold tracking-tight text-foreground sm:text-5xl">
              Discover, Borrow &amp; Manage Knowledge Across Every Campus
            </h1>
            <p className="mx-auto mt-4 max-w-2xl text-base text-secondaryText sm:text-lg">
              Real-time copy availability, instant waitlist reservations, digital institutional repositories, and QR-enabled circulation desks.
            </p>

            <form action="/catalog" method="GET" onSubmit={handleSearch} className="mx-auto mt-8 flex max-w-2xl gap-2" role="search">
              <label htmlFor="hero-search" className="sr-only">Search catalog by title, author, ISBN or subject</label>
              <Input
                id="hero-search"
                name="q"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Search by book title, author, ISBN-13, or subject..."
                className="h-12 text-base"
              />
              <Button type="submit" size="lg" className="h-12 px-6 shrink-0">
                <Search className="h-4 w-4" aria-hidden="true" />
                Search
              </Button>
            </form>
          </div>
        </section>

        {/* Capabilities */}
        <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card className="space-y-2">
              <BookOpen className="h-6 w-6 text-primary" aria-hidden="true" />
              <h2 className="font-semibold">Normalized Catalog</h2>
              <p className="text-sm text-secondaryText">Full-text &amp; fuzzy search across titles, editions, and barcoded physical copies.</p>
            </Card>
            <Card className="space-y-2">
              <Building2 className="h-6 w-6 text-primary" aria-hidden="true" />
              <h2 className="font-semibold">Multi-Branch Inventory</h2>
              <p className="text-sm text-secondaryText">Real-time branch availability, inter-branch transfers, and rack/shelf precision.</p>
            </Card>
            <Card className="space-y-2">
              <FileText className="h-6 w-6 text-primary" aria-hidden="true" />
              <h2 className="font-semibold">Digital Repository</h2>
              <p className="text-sm text-secondaryText">Authorized access to e-books, journals, and past examination papers via signed URLs.</p>
            </Card>
            <Card className="space-y-2">
              <QrCode className="h-6 w-6 text-primary" aria-hidden="true" />
              <h2 className="font-semibold">Digital QR Cards</h2>
              <p className="text-sm text-secondaryText">Instant QR membership verification, self-renewals, and holiday-aware fine ledgers.</p>
            </Card>
          </div>
        </section>

        {/* Featured Catalog */}
        <section className="mx-auto max-w-7xl px-4 pb-16 sm:px-6">
          <div className="mb-6 flex items-center justify-between">
            <h2 className="text-xl font-semibold">Recent Catalog Titles</h2>
            <Link href="/catalog" className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline">
              Browse Full Catalog <ArrowRight className="h-4 w-4" />
            </Link>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {(featured?.content || []).map((book) => (
              <Card key={book.id} className="flex flex-col justify-between gap-4">
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <span className="font-mono text-xs text-secondaryText">{book.deweyCode || book.resourceType}</span>
                    <StatusBadge status={book.availableCopies > 0 ? "AVAILABLE" : "RESERVED"} />
                  </div>
                  <h3 className="mt-2 font-semibold text-foreground line-clamp-2">{book.title}</h3>
                  <p className="mt-1 text-sm text-secondaryText">{book.authors.join(", ") || "Institutional Author"}</p>
                  {book.primaryIsbn13 && (
                    <p className="mt-2 font-mono text-xs text-secondaryText">ISBN-13: {book.primaryIsbn13}</p>
                  )}
                </div>
                <div className="flex items-center justify-between border-t border-border pt-3">
                  <span className="text-xs text-secondaryText">
                    {book.availableCopies} of {book.totalCopies} copies available
                  </span>
                  <Link href={`/books/${book.id}`}>
                    <Button variant="outline" size="sm">View Details</Button>
                  </Link>
                </div>
              </Card>
            ))}
          </div>
        </section>
      </main>

      <footer className="border-t border-border bg-surface py-6 text-center text-xs text-secondaryText">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 sm:flex-row">
          <p className="flex items-center gap-1.5">
            <ShieldCheck className="h-4 w-4 text-primary" aria-hidden="true" />
            LibraryOS Enterprise Platform — WCAG 2.2 AA &amp; DPDP-Aligned Architecture
          </p>
          <div className="flex gap-4">
            <Link href="/info" className="hover:underline">Libraries</Link>
            <Link href="/help" className="hover:underline">Help &amp; FAQ</Link>
            <Link href="/catalog" className="hover:underline">Catalog</Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
