"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import type { BookSummary, Branch, Category, PageResponse } from "@/types/api";

export default function LibrarianBooksPage() {
  const queryClient = useQueryClient();
  const [title, setTitle] = useState("");
  const [authors, setAuthors] = useState("");
  const [isbn13, setIsbn13] = useState("");
  const [publisher, setPublisher] = useState("");
  const [deweyCode, setDeweyCode] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [importFile, setImportFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<{ totalRows: number; validRows: number; invalidRows: number } | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: books } = useQuery<PageResponse<BookSummary>>({
    queryKey: ["librarian", "books"],
    queryFn: () => apiFetch("/api/v1/books?size=30"),
  });

  const { data: categories } = useQuery<Category[]>({
    queryKey: ["categories"],
    queryFn: () => apiFetch("/api/v1/categories"),
  });

  const { data: branches } = useQuery<Branch[]>({
    queryKey: ["branches"],
    queryFn: () => apiFetch("/api/v1/branches"),
  });

  const lookupIsbn = async () => {
    if (!isbn13.trim()) return;
    try {
      const res = await apiFetch<{ found: boolean; title: string; authors: string[]; publisher: string }>(
        `/api/v1/books/isbn-lookup/${encodeURIComponent(isbn13.trim())}`
      );
      if (res.found) {
        if (res.title) setTitle(res.title);
        if (res.authors?.length) setAuthors(res.authors.join(", "));
        if (res.publisher) setPublisher(res.publisher);
        setFeedback("ISBN metadata populated.");
      } else {
        setFeedback("No metadata found externally; please enter manually.");
      }
    } catch {
      setFeedback("ISBN lookup unavailable.");
    }
  };

  const createBookMutation = useMutation({
    mutationFn: () =>
      apiFetch<BookSummary>("/api/v1/books", {
        method: "POST",
        body: JSON.stringify({
          title,
          authorNames: authors.split(",").map((s) => s.trim()).filter(Boolean),
          isbn13: isbn13 || null,
          publisherName: publisher || null,
          deweyCode: deweyCode || null,
          categoryId: categoryId || null,
        }),
      }),
    onSuccess: (created) => {
      setTitle("");
      setAuthors("");
      setIsbn13("");
      setPublisher("");
      setFeedback(`Created title "${created.title}". Add copies in Inventory.`);
      queryClient.invalidateQueries({ queryKey: ["librarian", "books"] });
    },
    onError: (err) => setFeedback(err instanceof ApiError ? err.message : "Failed to create book."),
  });

  const previewImport = async () => {
    if (!importFile) return;
    const fd = new FormData();
    fd.append("file", importFile);
    const res = await apiFetch<{ totalRows: number; validRows: number; invalidRows: number }>("/api/v1/books/import/preview", {
      method: "POST",
      body: fd,
    });
    setPreview(res);
  };

  const commitImport = async () => {
    if (!importFile) return;
    const fd = new FormData();
    fd.append("file", importFile);
    const bId = branches?.[0]?.id ? `?branchId=${branches[0].id}` : "";
    const res = await apiFetch<{ titlesCreated: number; copiesCreated: number }>(`/api/v1/books/import/commit${bId}`, {
      method: "POST",
      body: fd,
    });
    setPreview(null);
    setImportFile(null);
    setFeedback(`Imported ${res.titlesCreated} titles and ${res.copiesCreated} physical copies.`);
    queryClient.invalidateQueries({ queryKey: ["librarian", "books"] });
  };

  return (
    <PortalShell title="Catalog &amp; Book Management" section="librarian">
      <div className="space-y-6">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-3">
            <h2 className="font-semibold">Register New Bibliographic Title</h2>
            <div className="flex gap-2">
              <Input placeholder="ISBN-13 (optional lookup)" value={isbn13} onChange={(e) => setIsbn13(e.target.value)} />
              <Button type="button" variant="outline" onClick={lookupIsbn}>Lookup ISBN</Button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                createBookMutation.mutate();
              }}
              className="space-y-3"
            >
              <Input placeholder="Book Title" required value={title} onChange={(e) => setTitle(e.target.value)} />
              <Input placeholder="Authors (comma-separated)" value={authors} onChange={(e) => setAuthors(e.target.value)} />
              <div className="grid gap-2 sm:grid-cols-3">
                <Input placeholder="Publisher" value={publisher} onChange={(e) => setPublisher(e.target.value)} />
                <Input placeholder="Dewey (e.g. 005.1)" value={deweyCode} onChange={(e) => setDeweyCode(e.target.value)} />
                <Select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
                  <option value="">Category...</option>
                  {(categories || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </Select>
              </div>
              <Button type="submit" disabled={createBookMutation.isPending}>Create Title &amp; Edition</Button>
            </form>
          </Card>

          <Card className="space-y-4">
            <h2 className="font-semibold">Bulk Import &amp; Catalog Exports</h2>
            <p className="text-xs text-secondaryText">Upload CSV/XLSX with columns: title, authors, isbn13, publisher, publication_year, category_code, copies.</p>
            <input type="file" accept=".csv,.xlsx" onChange={(e) => setImportFile(e.target.files?.[0] || null)} className="text-sm" />
            <div className="flex flex-wrap gap-2">
              <Button size="sm" variant="outline" disabled={!importFile} onClick={previewImport}>Preview Import</Button>
              {preview && (
                <Button size="sm" onClick={commitImport}>
                  Commit ({preview.validRows}/{preview.totalRows} valid)
                </Button>
              )}
            </div>
            <div className="flex flex-wrap gap-2 border-t border-border pt-3">
              <a href="/api/v1/books/export/csv"><Button size="sm" variant="outline">Export CSV</Button></a>
              <a href="/api/v1/books/export/excel"><Button size="sm" variant="outline">Export Excel</Button></a>
              <a href="/api/v1/books/export/marc21"><Button size="sm" variant="outline">Export MARC21</Button></a>
            </div>
          </Card>
        </div>

        <Card className="overflow-x-auto p-0">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border bg-muted/50 text-xs uppercase text-secondaryText">
              <tr>
                <th className="px-4 py-3">Title &amp; Authors</th>
                <th className="px-4 py-3">ISBN-13</th>
                <th className="px-4 py-3">Dewey</th>
                <th className="px-4 py-3">Copies</th>
                <th className="px-4 py-3">Availability</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {(books?.content || []).map((b) => (
                <tr key={b.id}>
                  <td className="px-4 py-3">
                    <p className="font-medium">{b.title}</p>
                    <p className="text-xs text-secondaryText">{b.authors.join(", ")}</p>
                  </td>
                  <td className="px-4 py-3 font-mono text-xs">{b.primaryIsbn13 || "—"}</td>
                  <td className="px-4 py-3 font-mono text-xs">{b.deweyCode || "—"}</td>
                  <td className="px-4 py-3 text-xs">{b.availableCopies} / {b.totalCopies}</td>
                  <td className="px-4 py-3"><StatusBadge status={b.availableCopies > 0 ? "AVAILABLE" : "RESERVED"} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      </div>
    </PortalShell>
  );
}
