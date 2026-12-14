import React from "react";
import { PublicNavbar } from "@/components/layout/PortalShell";
import { Card } from "@/components/ui/primitives";

const FAQS = [
  {
    q: "How do I reserve a book when all copies are checked out?",
    a: "Open any title in the Public Catalog, select your preferred pickup branch, and click Reserve Title. When a copy is returned, the queue allocates it automatically and notifies you.",
  },
  {
    q: "Why was my loan renewal blocked?",
    a: "Renewals are blocked if another member has an active waiting reservation on the title, if you have reached the maximum renewal limit, or if unpaid fines exceed the policy threshold.",
  },
  {
    q: "How are overdue fines calculated across holidays?",
    a: "LibraryOS automatically skips institutional holidays and configured library closures when counting billable overdue days, and caps fines at the configured policy maximum.",
  },
  {
    q: "How do I access my Digital Membership Card?",
    a: "Sign in to the Member Portal and open Digital ID Card to present your QR code at any branch circulation desk.",
  },
];

export default function HelpFaqPage() {
  return (
    <div className="min-h-screen bg-canvas">
      <PublicNavbar />
      <main className="mx-auto max-w-4xl px-4 py-10 sm:px-6 space-y-6">
        <div>
          <h1 className="text-2xl font-bold">Help &amp; Frequently Asked Questions</h1>
          <p className="text-sm text-secondaryText">Guidance on borrowing rules, renewals, reservations, and digital resources.</p>
        </div>
        <div className="space-y-4">
          {FAQS.map((item) => (
            <Card key={item.q} className="space-y-1.5">
              <h2 className="font-semibold text-base">{item.q}</h2>
              <p className="text-sm text-secondaryText">{item.a}</p>
            </Card>
          ))}
        </div>
      </main>
    </div>
  );
}
