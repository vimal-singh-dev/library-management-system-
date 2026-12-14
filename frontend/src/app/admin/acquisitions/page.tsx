"use client";

import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch, ApiError } from "@/lib/api-client";
import { formatINR } from "@/lib/utils";

interface Supplier { id: string; name: string; email: string | null; }
interface PurchaseOrder { id: string; poNumber: string; status: string; totalAmount: number; currency: string; }

export default function AdminAcquisitionsPage() {
  const queryClient = useQueryClient();
  const [supName, setSupName] = useState("");
  const [supEmail, setSupEmail] = useState("");
  const [poTitle, setPoTitle] = useState("");
  const [poQty, setPoQty] = useState("5");
  const [poPrice, setPoPrice] = useState("650");
  const [supplierId, setSupplierId] = useState("");
  const [digFile, setDigFile] = useState<File | null>(null);
  const [digTitle, setDigTitle] = useState("");
  const [digAccess, setDigAccess] = useState("MEMBER");
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: suppliers } = useQuery<Supplier[]>({ queryKey: ["suppliers"], queryFn: () => apiFetch("/api/v1/acquisitions/suppliers") });
  const { data: pos } = useQuery<PurchaseOrder[]>({ queryKey: ["purchase-orders"], queryFn: () => apiFetch("/api/v1/acquisitions/purchase-orders") });

  const createSupplier = useMutation({
    mutationFn: () => apiFetch("/api/v1/acquisitions/suppliers", { method: "POST", body: JSON.stringify({ name: supName, email: supEmail }) }),
    onSuccess: () => {
      setSupName("");
      setSupEmail("");
      queryClient.invalidateQueries({ queryKey: ["suppliers"] });
    },
  });

  const createPo = useMutation({
    mutationFn: () =>
      apiFetch("/api/v1/acquisitions/purchase-orders", {
        method: "POST",
        body: JSON.stringify({
          supplierId: supplierId || suppliers?.[0]?.id,
          items: [{ titleText: poTitle, quantity: Number(poQty), unitPrice: Number(poPrice) }],
        }),
      }),
    onSuccess: () => {
      setPoTitle("");
      setFeedback("Purchase order created.");
      queryClient.invalidateQueries({ queryKey: ["purchase-orders"] });
    },
    onError: (e) => setFeedback(e instanceof ApiError ? e.message : "Failed to create PO."),
  });

  const uploadDigital = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!digFile) return;
    const fd = new FormData();
    fd.append("file", digFile);
    fd.append("title", digTitle);
    fd.append("accessLevel", digAccess);
    try {
      await apiFetch("/api/v1/digital-resources", { method: "POST", body: fd });
      setDigTitle("");
      setDigFile(null);
      setFeedback("Digital resource uploaded and verified.");
    } catch (err) {
      setFeedback(err instanceof ApiError ? err.message : "Upload failed.");
    }
  };

  return (
    <PortalShell title="Acquisitions, Suppliers &amp; Digital Repository" section="admin">
      <div className="space-y-6">
        {feedback && <div role="status" className="rounded-lg border border-border bg-surface px-4 py-3 text-sm">{feedback}</div>}

        <div className="grid gap-6 lg:grid-cols-2">
          <Card className="space-y-4">
            <h2 className="font-semibold">Suppliers</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                createSupplier.mutate();
              }}
              className="flex gap-2"
            >
              <Input placeholder="Supplier Name" required value={supName} onChange={(e) => setSupName(e.target.value)} />
              <Input type="email" placeholder="Email" value={supEmail} onChange={(e) => setSupEmail(e.target.value)} />
              <Button type="submit">Add</Button>
            </form>
            <div className="divide-y divide-border text-sm">
              {(suppliers || []).map((s) => (
                <div key={s.id} className="flex justify-between py-2">
                  <span>{s.name}</span>
                  <span className="text-xs text-secondaryText">{s.email || "—"}</span>
                </div>
              ))}
            </div>
          </Card>

          <Card className="space-y-4">
            <h2 className="font-semibold">Upload Digital Resource (MinIO S3)</h2>
            <form onSubmit={uploadDigital} className="space-y-3">
              <Input placeholder="Resource Title" required value={digTitle} onChange={(e) => setDigTitle(e.target.value)} />
              <div className="flex gap-2">
                <Select value={digAccess} onChange={(e) => setDigAccess(e.target.value)}>
                  <option value="PUBLIC">PUBLIC</option>
                  <option value="MEMBER">MEMBER</option>
                  <option value="FACULTY_ONLY">FACULTY_ONLY</option>
                </Select>
                <input type="file" accept=".pdf,.epub,.txt" required onChange={(e) => setDigFile(e.target.files?.[0] || null)} className="text-xs" />
              </div>
              <Button type="submit" size="sm">Upload &amp; Validate File</Button>
            </form>
          </Card>
        </div>

        <Card className="space-y-4">
          <h2 className="font-semibold">Create Purchase Order</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createPo.mutate();
            }}
            className="grid gap-2 sm:grid-cols-5"
          >
            <Select value={supplierId} onChange={(e) => setSupplierId(e.target.value)}>
              {(suppliers || []).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
            </Select>
            <Input placeholder="Book Title" required value={poTitle} onChange={(e) => setPoTitle(e.target.value)} />
            <Input type="number" min="1" placeholder="Qty" value={poQty} onChange={(e) => setPoQty(e.target.value)} />
            <Input type="number" step="0.01" placeholder="Unit Price INR" value={poPrice} onChange={(e) => setPoPrice(e.target.value)} />
            <Button type="submit">Submit PO</Button>
          </form>

          <div className="divide-y divide-border text-sm">
            {(pos || []).map((po) => (
              <div key={po.id} className="flex items-center justify-between py-2.5">
                <span className="font-mono text-xs">{po.poNumber}</span>
                <span className="font-mono">{formatINR(po.totalAmount, po.currency)}</span>
                <StatusBadge status={po.status} />
              </div>
            ))}
          </div>
        </Card>
      </div>
    </PortalShell>
  );
}
