"use client";

import React, { Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { Search, Filter } from "lucide-react";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, Input, Select, Skeleton, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { BookSummary, Branch, Category, PageResponse } from "@/types/api";

function CatalogContent() {
  const params = useSearchParams();
  const [q, setQ] = useState(params.get("q") || "");
  const [submittedQ, setSubmittedQ] = useState(params.get("q") || "");
  const [branchId, setBranchId] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [language, setLanguage] = useState("");
  const [availableOnly, setAvailableOnly] = useState(false);
  const [page, setPage] = useState(0);

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches", "public"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });

  const { data: categories } = useQuery<Category[]>({
    queryKey: ["categories"],
    queryFn: () => apiFetch("/api/v1/categories"),
  });

  const { data: suggestions } = useQuery<{ popular: string[]; recent: string[] }>({
    queryKey: ["books", "suggestions"],
    queryFn: () => apiFetch("/api/v1/books/suggestions"),
  });

  const { data: autocomplete } = useQuery<string[]>({
    queryKey: ["books", "autocomplete", q],
    queryFn: () => apiFetch(`/api/v1/books/autocomplete?q=${encodeURIComponent(q)}`),
    enabled: q.trim().length >= 2,
  });

  const searchUrl = `/api/v1/books?page=${page}&size=12&availableOnly=${availableOnly}${
    submittedQ ? `&q=${encodeURIComponent(submittedQ)}` : ""
  }${branchId ? `&branchId=${branchId}` : ""}${categoryId ? `&categoryId=${categoryId}` : ""}${
    language ? `&language=${encodeURIComponent(language)}` : ""
  }`;

  const { data: results, isLoading } = useQuery<PageResponse<BookSummary>>({
    queryKey: ["catalog", submittedQ, branchId, categoryId, language, availableOnly, page],
    queryFn: () => apiFetch(searchUrl),
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setSubmittedQ(q.trim());
  };

  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 space-y-6">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Library Catalog</h1>
          <p className="text-sm text-secondaryText">Search across titles, authors, ISBNs, subjects, and branch availability.</p>
        </div>

        <Card className="space-y-4">
          <form onSubmit={handleSubmit} className="flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <label htmlFor="catalog-query" className="sr-only">Search catalog</label>
              <Input
                id="catalog-query"
                value={q}
                onChange={(e) => setQ(e.target.value)}
                list="catalog-autocomplete"
                placeholder="Search title, author, ISBN-13, Dewey code, or keywords..."
              />
              <datalist id="catalog-autocomplete">
                {(autocomplete || []).map((item) => (
                  <option key={item} value={item} />
                ))}
              </datalist>
            </div>
            <Button type="submit">
              <Search className="h-4 w-4" aria-hidden="true" />
              Search Catalog
            </Button>
          </form>

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label htmlFor="branch-filter" className="mb-1 block text-xs font-medium text-secondaryText">Branch</label>
              <Select id="branch-filter" value={branchId} onChange={(e) => { setBranchId(e.target.value); setPage(0); }}>
                <option value="">All Branches</option>
                {(branches || []).map((b) => (
                  <option key={b.id} value={b.id}>{b.name}</option>
                ))}
              </Select>
            </div>
            <div>
              <label htmlFor="category-filter" className="mb-1 block text-xs font-medium text-secondaryText">Category</label>
              <Select id="category-filter" value={categoryId} onChange={(e) => { setCategoryId(e.target.value); setPage(0); }}>
                <option value="">All Categories</option>
                {(categories || []).map((c) => (
                  <option key={c.id} value={c.id}>{c.name}</option>
                ))}
              </Select>
            </div>
            <div>
              <label htmlFor="lang-filter" className="mb-1 block text-xs font-medium text-secondaryText">Language</label>
              <Select id="lang-filter" value={language} onChange={(e) => { setLanguage(e.target.value); setPage(0); }}>
                <option value="">Any Language</option>
                <option value="English">English</option>
                <option value="Hindi">Hindi</option>
              </Select>
            </div>
            <div className="flex items-end pb-2">
              <label className="inline-flex items-center gap-2 text-sm cursor-pointer">
                <input
                  type="checkbox"
                  checked={availableOnly}
                  onChange={(e) => { setAvailableOnly(e.target.checked); setPage(0); }}
                  className="h-4 w-4 rounded border-border text-primary"
                />
                <span>Available copies only</span>
              </label>
            </div>
          </div>

          {(suggestions?.popular?.length || 0) > 0 && (
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span className="inline-flex items-center gap-1 text-secondaryText">
                <Filter className="h-3 w-3" /> Popular searches:
              </span>
              {suggestions?.popular.map((term) => (
                <button
                  key={term}
                  type="button"
                  onClick={() => { setQ(term); setSubmittedQ(term); setPage(0); }}
                  className="rounded-full border border-border bg-muted px-2.5 py-1 hover:border-primary"
                >
                  {term}
                </button>
              ))}
            </div>
          )}
        </Card>

        {isLoading ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[1, 2, 3, 4, 5, 6].map((i) => (
              <Card key={i} className="space-y-3">
                <Skeleton className="h-4 w-24" />
                <Skeleton className="h-6 w-3/4" />
                <Skeleton className="h-4 w-1/2" />
                <Skeleton className="h-9 w-full" />
              </Card>
            ))}
          </div>
        ) : !results || results.content.length === 0 ? (
          <EmptyState
            title="No matching books found"
            description="Try broadening your keywords, clearing branch/category filters, or unchecking 'Available copies only'."
            action={
              <Button variant="outline" onClick={() => { setQ(""); setSubmittedQ(""); setBranchId(""); setCategoryId(""); setLanguage(""); setAvailableOnly(false); }}>
                Reset Filters
              </Button>
            }
          />
        ) : (
          <>
            <p className="text-xs text-secondaryText">
              Showing {results.content.length} of {results.totalElements} bibliographic titles
            </p>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {results.content.map((book) => (
                <Card key={book.id} className="flex flex-col justify-between gap-4">
                  <div>
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono text-xs text-secondaryText">
                        {book.deweyCode ? `DDC ${book.deweyCode}` : book.resourceType}
                      </span>
                      <StatusBadge status={book.availableCopies > 0 ? "AVAILABLE" : "RESERVED"} />
                    </div>
                    <h2 className="mt-2 font-semibold text-foreground">{book.title}</h2>
                    {book.subtitle && <p className="mt-0.5 text-xs text-secondaryText line-clamp-1">{book.subtitle}</p>}
                    <p className="mt-1 text-sm text-secondaryText">{book.authors.join(", ") || "Unknown Author"}</p>
                    <div className="mt-2 flex flex-wrap gap-2 text-xs text-secondaryText font-mono">
                      {book.primaryIsbn13 && <span>ISBN {book.primaryIsbn13}</span>}
                      {book.publicationYear && <span>• {book.publicationYear}</span>}
                    </div>
                  </div>
                  <div className="flex items-center justify-between border-t border-border pt-3">
                    <span className="text-xs font-medium">
                      {book.availableCopies} / {book.totalCopies} available
                    </span>
                    <Link
                      href={`/books/${book.id}`}
                      className="inline-flex h-9 items-center justify-center rounded-md border border-border bg-surface px-3 text-xs font-medium text-foreground hover:bg-muted"
                    >
                      View Copies
                    </Link>
                  </div>
                </Card>
              ))}
            </div>

            {results.totalPages > 1 && (
              <div className="flex items-center justify-center gap-2 pt-4">
                <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                  Previous
                </Button>
                <span className="text-sm text-secondaryText">
                  Page {results.number + 1} of {results.totalPages}
                </span>
                <Button variant="outline" size="sm" disabled={page + 1 >= results.totalPages} onClick={() => setPage((p) => p + 1)}>
                  Next
                </Button>
              </div>
            )}
          </>
        )}
      </main>
    </div>
  );
}

export default function CatalogPage() {
  return (
    <Suspense fallback={<div className="p-8 text-center text-sm text-secondaryText">Loading catalog...</div>}>
      <CatalogContent />
    </Suspense>
  );
}
