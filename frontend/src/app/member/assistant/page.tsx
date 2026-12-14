"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useMutation } from "@tanstack/react-query";
import { Bot, Send } from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import type { BookSummary } from "@/types/api";

interface AssistantResponse {
  aiEnabled: boolean;
  mode: string;
  answer: string;
  groundedMatches: BookSummary[];
}

export default function CatalogAssistantPage() {
  const [prompt, setPrompt] = useState("");
  const [result, setResult] = useState<AssistantResponse | null>(null);

  const askMutation = useMutation({
    mutationFn: (text: string) =>
      apiFetch<AssistantResponse>("/api/v1/ai/assistant", {
        method: "POST",
        body: JSON.stringify({ prompt: text }),
      }),
    onSuccess: setResult,
  });

  return (
    <PortalShell title="Catalog-Grounded Library Assistant" section="member">
      <div className="mx-auto max-w-3xl space-y-6">
        <Card className="space-y-3">
          <div className="flex items-center gap-2">
            <Bot className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">Natural Language Catalog Discovery</h2>
          </div>
          <p className="text-xs text-secondaryText">
            Answers are strictly retrieved from live PostgreSQL catalog records. No private member data is shared externally, and availability is never fabricated.
          </p>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (prompt.trim()) askMutation.mutate(prompt);
            }}
            className="flex gap-2"
          >
            <Input
              value={prompt}
              onChange={(e) => setPrompt(e.target.value)}
              placeholder="e.g. Find available books on distributed systems or Java..."
            />
            <Button type="submit" disabled={askMutation.isPending}>
              <Send className="h-4 w-4" /> Ask
            </Button>
          </form>
        </Card>

        {result && (
          <Card className="space-y-4">
            <div className="flex items-center justify-between">
              <span className="text-xs font-mono text-secondaryText">Mode: {result.mode}</span>
              <StatusBadge status={result.aiEnabled ? "ACTIVE" : "PENDING"} />
            </div>
            <p className="text-sm leading-relaxed">{result.answer}</p>

            {result.groundedMatches.length > 0 && (
              <div className="space-y-2 border-t border-border pt-3">
                <h3 className="text-xs font-semibold uppercase text-secondaryText">Grounded Catalog Citations</h3>
                {result.groundedMatches.map((book) => (
                  <div key={book.id} className="flex items-center justify-between rounded-lg border border-border p-3 text-sm">
                    <div>
                      <p className="font-medium">{book.title}</p>
                      <p className="text-xs text-secondaryText">{book.authors.join(", ")} • {book.availableCopies}/{book.totalCopies} available</p>
                    </div>
                    <Link href={`/books/${book.id}`}>
                      <Button size="sm" variant="outline">Open</Button>
                    </Link>
                  </div>
                ))}
              </div>
            )}
          </Card>
        )}
      </div>
    </PortalShell>
  );
}
