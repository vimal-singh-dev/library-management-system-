"use client";

import React, { useState } from "react";
import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, EmptyState, Input } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";

interface ReadingList {
  id: string;
  name: string;
  description: string | null;
  public: boolean;
  courseList: boolean;
}

export default function ReadingListsPage() {
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [isPublic, setIsPublic] = useState(false);

  const { data: lists } = useQuery<ReadingList[]>({
    queryKey: ["reading-lists"],
    queryFn: () => apiFetch("/api/v1/reading-lists"),
  });

  const createMutation = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/reading-lists", {
        method: "POST",
        body: JSON.stringify({ name, description, isPublic, isCourseList: false }),
      }),
    onSuccess: () => {
      setName("");
      setDescription("");
      queryClient.invalidateQueries({ queryKey: ["reading-lists"] });
    },
  });

  return (
    <PortalShell title="Reading Lists" section="member">
      <div className="space-y-6">
        <Card>
          <h2 className="font-semibold mb-3">Create New Reading List</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (name.trim()) createMutation.mutate();
            }}
            className="grid gap-3 sm:grid-cols-3"
          >
            <Input placeholder="List name (e.g. Distributed Systems Prep)" value={name} onChange={(e) => setName(e.target.value)} required />
            <Input placeholder="Description (optional)" value={description} onChange={(e) => setDescription(e.target.value)} />
            <div className="flex items-center gap-3">
              <label className="inline-flex items-center gap-2 text-sm">
                <input type="checkbox" checked={isPublic} onChange={(e) => setIsPublic(e.target.checked)} />
                Public
              </label>
              <Button type="submit" disabled={createMutation.isPending}>Create List</Button>
            </div>
          </form>
        </Card>

        {!lists || lists.length === 0 ? (
          <EmptyState
            title="No reading lists yet"
            description="Create a reading list above and browse the catalog to bookmark titles."
            action={<Link href="/catalog"><Button variant="outline">Browse Catalog</Button></Link>}
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {lists.map((rl) => (
              <Card key={rl.id} className="space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="font-semibold">{rl.name}</h3>
                  <span className="rounded bg-muted px-2 py-0.5 text-xs">{rl.public ? "Public" : "Private"}</span>
                </div>
                <p className="text-xs text-secondaryText">{rl.description || "No description"}</p>
              </Card>
            ))}
          </div>
        )}
      </div>
    </PortalShell>
  );
}
