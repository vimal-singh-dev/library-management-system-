import React from "react";
import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { axe } from "vitest-axe";
import { Button, Card, ConfirmDialog, EmptyState, StatusBadge } from "@/components/ui/primitives";

describe("UI Primitives & WCAG 2.2 AA Accessibility", () => {
  it("renders accessible status badges with text labels", async () => {
    const { container } = render(
      <main>
        <Card>
          <h1>Inventory Status</h1>
          <StatusBadge status="AVAILABLE" />
          <StatusBadge status="OVERDUE" />
          <StatusBadge status="RESERVED" />
          <Button type="button">Issue Book</Button>
        </Card>
      </main>
    );
    expect(screen.getByText("AVAILABLE")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Issue Book" })).toBeInTheDocument();
    const results = await axe(container);
    expect(results.violations).toEqual([]);
  });

  it("renders EmptyState and ConfirmDialog with modal semantics", async () => {
    const { container } = render(
      <main>
        <EmptyState title="No books" description="Try another query." />
        <ConfirmDialog
          open={true}
          title="Suspend Member"
          message="Confirm suspension."
          onCancel={() => {}}
          onConfirm={() => {}}
        />
      </main>
    );
    expect(screen.getByRole("dialog")).toHaveAttribute("aria-modal", "true");
    const results = await axe(container);
    expect(results.violations).toEqual([]);
  });
});
