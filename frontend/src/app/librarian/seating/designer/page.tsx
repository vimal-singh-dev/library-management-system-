"use client";

import React, { useEffect, useState } from "react";
import dynamic from "next/dynamic";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  Undo2, Redo2, Copy, ClipboardPaste, RotateCw, Trash2, Grid3X3,
  Save, Rocket, Plus, Download, Upload, History, AlignLeft, AlignStartVertical
} from "lucide-react";
import { PortalShell } from "@/components/layout/PortalShell";
import { Button, Card, Input, Select, StatusBadge } from "@/components/ui/primitives";
import { apiFetch } from "@/lib/api-client";
import { useFloorPlanStore } from "@/stores/floorPlanStore";
import type { Building, Floor, FloorObjectType, FloorPlanVersion, ReadingRoom } from "@/types/seating";

const FloorPlanCanvas = dynamic(() => import("@/components/seating/FloorPlanCanvas"), { ssr: false });

const PALETTE: { type: FloorObjectType; label: string }[] = [
  { type: "SEAT", label: "Study Desk" },
  { type: "CABIN", label: "Private Cabin" },
  { type: "ACCESSIBLE_SEAT", label: "Accessible Seat" },
  { type: "SHARED_TABLE", label: "Shared Table" },
  { type: "CHAIR", label: "Chair" },
  { type: "BOOKSHELF", label: "Bookshelf" },
  { type: "RECEPTION", label: "Reception Desk" },
  { type: "LOCKER", label: "Locker Bank" },
  { type: "WALL", label: "Wall" },
  { type: "PARTITION", label: "Partition" },
  { type: "DOOR", label: "Door" },
  { type: "WINDOW", label: "Window" },
  { type: "CHARGING_SOCKET", label: "Power Socket" },
  { type: "WATER_DISPENSER", label: "Water Dispenser" },
  { type: "AC_UNIT", label: "AC Unit" },
  { type: "FAN", label: "Ceiling Fan" },
  { type: "RESTROOM", label: "Restroom" },
  { type: "EMERGENCY_EXIT", label: "Emergency Exit" },
  { type: "AISLE", label: "Walking Aisle" },
];

export default function FloorPlanDesignerPage() {
  const qc = useQueryClient();
  const [branchId, setBranchId] = useState("");
  const [buildingId, setBuildingId] = useState("");
  const [floorId, setFloorId] = useState("");
  const [roomId, setRoomId] = useState("");
  const [bulkPrefix, setBulkPrefix] = useState("B");
  const [bulkRows, setBulkRows] = useState(2);
  const [bulkCols, setBulkCols] = useState(4);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const store = useFloorPlanStore();

  const { data: branches = [] } = useQuery<{ id: string; name: string }[]>({
    queryKey: ["public-branches"],
    queryFn: () => apiFetch("/api/v1/branches/public"),
  });

  useEffect(() => {
    if (!branchId && branches.length > 0) setBranchId(branches[0].id);
  }, [branches, branchId]);

  const { data: buildings = [] } = useQuery<Building[]>({
    queryKey: ["seating-buildings", branchId],
    enabled: Boolean(branchId),
    queryFn: () => apiFetch(`/api/v1/buildings?branchId=${branchId}`),
  });

  useEffect(() => {
    if (buildings.length > 0 && !buildings.some((b) => b.id === buildingId)) {
      setBuildingId(buildings[0].id);
    }
  }, [buildings, buildingId]);

  const { data: floors = [] } = useQuery<Floor[]>({
    queryKey: ["seating-floors", buildingId],
    enabled: Boolean(buildingId),
    queryFn: () => apiFetch(`/api/v1/floors?buildingId=${buildingId}`),
  });

  useEffect(() => {
    if (floors.length > 0 && !floors.some((f) => f.id === floorId)) {
      setFloorId(floors[0].id);
    }
  }, [floors, floorId]);

  const { data: rooms = [] } = useQuery<ReadingRoom[]>({
    queryKey: ["seating-rooms", floorId],
    enabled: Boolean(floorId),
    queryFn: () => apiFetch(`/api/v1/rooms?floorId=${floorId}`),
  });

  useEffect(() => {
    if (rooms.length > 0 && !rooms.some((r) => r.id === roomId)) {
      setRoomId(rooms[0].id);
    }
  }, [rooms, roomId]);

  const { data: roomPlan } = useQuery<{
    floorPlan: { id: string; name: string; activePublishedVersionId?: string };
    versions: FloorPlanVersion[];
  }>({
    queryKey: ["room-floor-plan", roomId],
    enabled: Boolean(roomId),
    queryFn: () => apiFetch(`/api/v1/floor-plans/room/${roomId}`),
  });

  useEffect(() => {
    if (!roomPlan?.versions?.length) return;
    const latest =
      roomPlan.versions.find((v) => v.status === "DRAFT") ||
      roomPlan.versions.find((v) => v.status === "PUBLISHED") ||
      roomPlan.versions[0];
    if (latest) {
      store.setLayout(
        latest.layoutJson || [],
        latest.canvasWidth || 1200,
        latest.canvasHeight || 760,
        latest.gridSize || 20
      );
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [roomPlan?.floorPlan?.id]);

  const saveDraftMut = useMutation({
    mutationFn: async () => {
      if (!roomPlan?.floorPlan?.id) throw new Error("Select a room first");
      return apiFetch<FloorPlanVersion>(`/api/v1/floor-plans/${roomPlan.floorPlan.id}/draft`, {
        method: "PUT",
        body: JSON.stringify({
          canvasWidth: store.canvasWidth,
          canvasHeight: store.canvasHeight,
          gridSize: store.gridSize,
          objects: store.objects,
          notes: `Updated at ${new Date().toLocaleTimeString()}`,
        }),
      });
    },
    onSuccess: () => {
      setErrorMsg(null);
      setFeedback("Draft saved successfully.");
      qc.invalidateQueries({ queryKey: ["room-floor-plan", roomId] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const publishMut = useMutation({
    mutationFn: async () => {
      const draft = await saveDraftMut.mutateAsync();
      return apiFetch<FloorPlanVersion>(
        `/api/v1/floor-plans/${roomPlan!.floorPlan.id}/publish?versionId=${draft.id}`,
        { method: "POST" }
      );
    },
    onSuccess: (ver) => {
      setErrorMsg(null);
      setFeedback(`Published Floor Plan v${ver.versionNumber} and synced live seats.`);
      qc.invalidateQueries({ queryKey: ["room-floor-plan", roomId] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const restoreMut = useMutation({
    mutationFn: (versionId: string) =>
      apiFetch<FloorPlanVersion>(`/api/v1/floor-plans/${roomPlan!.floorPlan.id}/restore/${versionId}`, {
        method: "POST",
      }),
    onSuccess: (ver) => {
      store.setLayout(ver.layoutJson || [], ver.canvasWidth, ver.canvasHeight, ver.gridSize);
      setFeedback(`Restored layout into Draft v${ver.versionNumber}.`);
      qc.invalidateQueries({ queryKey: ["room-floor-plan", roomId] });
    },
    onError: (e: Error) => setErrorMsg(e.message),
  });

  const selectedObj = store.objects.find((o) => store.selectedKeys.includes(o.objectKey));

  const exportJson = () => {
    const blob = new Blob([JSON.stringify(store.objects, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `floor-plan-${roomId || "layout"}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleImportJson = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const parsed = JSON.parse(await file.text());
      if (Array.isArray(parsed)) {
        store.setLayout(parsed, store.canvasWidth, store.canvasHeight, store.gridSize);
        setFeedback(`Imported ${parsed.length} layout objects.`);
      }
    } catch {
      setErrorMsg("Invalid layout JSON file.");
    }
  };

  return (
    <PortalShell section="librarian" title="2D Floor Plan Designer">
      <div className="space-y-4">
        <Card className="p-4">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div>
                <label className="mb-1 block text-xs font-medium text-secondaryText">Branch</label>
                <Select value={branchId} onChange={(e) => setBranchId(e.target.value)} aria-label="Branch selector">
                  {branches.map((b) => (
                    <option key={b.id} value={b.id}>{b.name}</option>
                  ))}
                </Select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-secondaryText">Building</label>
                <Select value={buildingId} onChange={(e) => setBuildingId(e.target.value)} aria-label="Building selector">
                  {buildings.map((b) => (
                    <option key={b.id} value={b.id}>{b.name}</option>
                  ))}
                </Select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-secondaryText">Floor</label>
                <Select value={floorId} onChange={(e) => setFloorId(e.target.value)} aria-label="Floor selector">
                  {floors.map((f) => (
                    <option key={f.id} value={f.id}>{f.name}</option>
                  ))}
                </Select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-secondaryText">Reading Room</label>
                <Select value={roomId} onChange={(e) => setRoomId(e.target.value)} aria-label="Reading room selector">
                  {rooms.map((r) => (
                    <option key={r.id} value={r.id}>{r.name}</option>
                  ))}
                </Select>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button variant="secondary" size="sm" onClick={() => saveDraftMut.mutate()} disabled={saveDraftMut.isPending}>
                <Save className="h-4 w-4" /> Save Draft
              </Button>
              <Button size="sm" onClick={() => publishMut.mutate()} disabled={publishMut.isPending}>
                <Rocket className="h-4 w-4" /> Publish Live
              </Button>
              <Button variant="outline" size="sm" onClick={exportJson}>
                <Download className="h-4 w-4" /> Export
              </Button>
              <label className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-md border border-border bg-surface px-3 text-xs font-medium hover:bg-muted">
                <Upload className="h-3.5 w-3.5" /> Import
                <input type="file" accept=".json" className="hidden" onChange={handleImportJson} />
              </label>
            </div>
          </div>

          {feedback && (
            <p className="mt-3 rounded-md bg-emerald-50 px-3 py-2 text-sm text-emerald-800 dark:bg-emerald-950/40 dark:text-emerald-300">
              {feedback}
            </p>
          )}
          {errorMsg && (
            <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-950/40 dark:text-red-300">
              {errorMsg}
            </p>
          )}
        </Card>

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
          {/* Furniture & Component Palette */}
          <Card className="p-4 xl:col-span-3 space-y-4">
            <div>
              <h2 className="text-sm font-semibold">Furniture & Infrastructure Palette</h2>
              <p className="text-xs text-secondaryText">Click to place objects onto the 2D floor plan.</p>
              <div className="mt-2 grid grid-cols-2 gap-1.5">
                {PALETTE.map((item) => (
                  <button
                    key={item.type}
                    type="button"
                    onClick={() => store.addObject(item.type)}
                    className="flex items-center gap-1.5 rounded-md border border-border bg-surface px-2.5 py-2 text-left text-xs font-medium hover:bg-muted"
                  >
                    <Plus className="h-3.5 w-3.5 text-primary shrink-0" />
                    <span className="truncate">{item.label}</span>
                  </button>
                ))}
              </div>
            </div>

            <div className="border-t border-border pt-3 space-y-2">
              <h3 className="text-xs font-semibold uppercase tracking-wide text-secondaryText">
                Bulk Seat Grid Generator
              </h3>
              <div className="grid grid-cols-3 gap-2">
                <Input value={bulkPrefix} onChange={(e) => setBulkPrefix(e.target.value)} aria-label="Seat Prefix" placeholder="Prefix" />
                <Input type="number" min={1} max={10} value={bulkRows} onChange={(e) => setBulkRows(Number(e.target.value))} aria-label="Rows" />
                <Input type="number" min={1} max={12} value={bulkCols} onChange={(e) => setBulkCols(Number(e.target.value))} aria-label="Columns" />
              </div>
              <Button
                variant="secondary"
                size="sm"
                className="w-full"
                onClick={() => store.addSeatGrid(bulkPrefix, 1, bulkRows, bulkCols, 100, 140)}
              >
                Generate {bulkRows * bulkCols} Seats ({bulkPrefix}01..)
              </Button>
            </div>

            {selectedObj && (
              <div className="border-t border-border pt-3 space-y-2">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-secondaryText">
                  Selected Object Properties
                </h3>
                <Input
                  value={selectedObj.label || ""}
                  onChange={(e) => store.updateObject(selectedObj.objectKey, { label: e.target.value })}
                  aria-label="Object Label"
                  placeholder="Label"
                />
                {(selectedObj.objectType === "SEAT" || selectedObj.objectType === "CABIN" || selectedObj.objectType === "ACCESSIBLE_SEAT") && (
                  <Input
                    value={selectedObj.seatNumber || ""}
                    onChange={(e) => store.updateObject(selectedObj.objectKey, { seatNumber: e.target.value })}
                    aria-label="Seat Number"
                    placeholder="Seat Number"
                  />
                )}
                <div className="grid grid-cols-2 gap-2 text-xs">
                  <div>
                    <label className="text-secondaryText">X Pos</label>
                    <Input
                      type="number"
                      value={selectedObj.xPos}
                      onChange={(e) => store.updateObject(selectedObj.objectKey, { xPos: Number(e.target.value) })}
                    />
                  </div>
                  <div>
                    <label className="text-secondaryText">Y Pos</label>
                    <Input
                      type="number"
                      value={selectedObj.yPos}
                      onChange={(e) => store.updateObject(selectedObj.objectKey, { yPos: Number(e.target.value) })}
                    />
                  </div>
                  <div>
                    <label className="text-secondaryText">Width</label>
                    <Input
                      type="number"
                      value={selectedObj.width}
                      onChange={(e) => store.updateObject(selectedObj.objectKey, { width: Math.max(12, Number(e.target.value)) })}
                    />
                  </div>
                  <div>
                    <label className="text-secondaryText">Height</label>
                    <Input
                      type="number"
                      value={selectedObj.height}
                      onChange={(e) => store.updateObject(selectedObj.objectKey, { height: Math.max(12, Number(e.target.value)) })}
                    />
                  </div>
                </div>
              </div>
            )}
          </Card>

          {/* 2D Canvas Toolbar & Stage */}
          <div className="xl:col-span-9 space-y-3">
            <Card className="p-2.5 flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-1.5">
                <Button variant="outline" size="sm" onClick={store.undo} disabled={!store.past.length} aria-label="Undo">
                  <Undo2 className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={store.redo} disabled={!store.future.length} aria-label="Redo">
                  <Redo2 className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={store.copySelected} aria-label="Copy">
                  <Copy className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={store.pasteClipboard} aria-label="Paste">
                  <ClipboardPaste className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={store.duplicateSelected} aria-label="Duplicate">
                  Dup
                </Button>
                <Button variant="outline" size="sm" onClick={() => store.rotateSelected(90)} aria-label="Rotate 90 degrees">
                  <RotateCw className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={() => store.alignSelected("LEFT")} aria-label="Align Left">
                  <AlignLeft className="h-4 w-4" />
                </Button>
                <Button variant="outline" size="sm" onClick={() => store.alignSelected("TOP")} aria-label="Align Top">
                  <AlignStartVertical className="h-4 w-4" />
                </Button>
                <Button variant="danger" size="sm" onClick={store.deleteSelected} disabled={!store.selectedKeys.length} aria-label="Delete Selected">
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>

              <div className="flex items-center gap-2 text-xs">
                <button
                  type="button"
                  onClick={() => store.setSnapToGrid(!store.snapToGrid)}
                  className={`inline-flex items-center gap-1 rounded border px-2 py-1 ${store.snapToGrid ? "border-primary bg-primary/10 text-primary" : "border-border"}`}
                >
                  <Grid3X3 className="h-3.5 w-3.5" /> Snap ({store.gridSize}px)
                </button>
                <Button variant="outline" size="sm" onClick={() => store.setZoom(store.zoom - 0.1)}>-</Button>
                <span className="w-12 text-center font-medium">{Math.round(store.zoom * 100)}%</span>
                <Button variant="outline" size="sm" onClick={() => store.setZoom(store.zoom + 0.1)}>+</Button>
              </div>
            </Card>

            <FloorPlanCanvas
              mode="DESIGN"
              canvasWidth={store.canvasWidth}
              canvasHeight={store.canvasHeight}
              gridSize={store.gridSize}
              zoom={store.zoom}
              objects={store.objects}
              selectedKeys={store.selectedKeys}
              onSelectObject={(key, append) => store.selectKeys([key], append)}
              onMoveObject={store.moveObject}
            />

            {/* Version History & Keyboard Accessible Table */}
            <Card className="p-4">
              <div className="flex items-center justify-between mb-2">
                <h3 className="flex items-center gap-1.5 text-sm font-semibold">
                  <History className="h-4 w-4 text-primary" /> Version History & Accessible Object List
                </h3>
                <span className="text-xs text-secondaryText">{store.objects.length} objects placed</span>
              </div>
              <div className="flex flex-wrap gap-2">
                {(roomPlan?.versions || []).map((v) => (
                  <div key={v.id} className="flex items-center gap-2 rounded-md border border-border px-3 py-1.5 text-xs">
                    <span className="font-semibold">v{v.versionNumber}</span>
                    <StatusBadge status={v.status} />
                    {v.status !== "DRAFT" && (
                      <Button variant="ghost" size="sm" onClick={() => restoreMut.mutate(v.id)}>
                        Restore
                      </Button>
                    )}
                  </div>
                ))}
              </div>
            </Card>
          </div>
        </div>
      </div>
    </PortalShell>
  );
}
