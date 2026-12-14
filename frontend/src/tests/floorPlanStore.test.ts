import { describe, it, expect, beforeEach } from "vitest";
import { useFloorPlanStore } from "@/stores/floorPlanStore";

describe("FloorPlanStore (Zustand 2D Designer)", () => {
  beforeEach(() => {
    useFloorPlanStore.getState().setLayout([], 1200, 760, 20);
  });

  it("adds seats, snaps coordinates to grid, and supports undo/redo", () => {
    const store = useFloorPlanStore.getState();
    store.addObject("SEAT", "A01", 83, 107);
    let objs = useFloorPlanStore.getState().objects;
    expect(objs).toHaveLength(1);
    expect(objs[0].xPos).toBe(80);
    expect(objs[0].yPos).toBe(100);
    expect(objs[0].seatNumber).toBe("A01");

    useFloorPlanStore.getState().undo();
    expect(useFloorPlanStore.getState().objects).toHaveLength(0);

    useFloorPlanStore.getState().redo();
    objs = useFloorPlanStore.getState().objects;
    expect(objs).toHaveLength(1);
  });

  it("bulk generates seat grids with unique sequential numbering and copy/paste", () => {
    useFloorPlanStore.getState().addSeatGrid("B", 1, 2, 3, 100, 120);
    const objs = useFloorPlanStore.getState().objects;
    expect(objs).toHaveLength(6);
    expect(objs.map((o) => o.seatNumber)).toEqual(["B01", "B02", "B03", "B04", "B05", "B06"]);

    useFloorPlanStore.getState().selectKeys([objs[0].objectKey]);
    useFloorPlanStore.getState().copySelected();
    useFloorPlanStore.getState().pasteClipboard();
    expect(useFloorPlanStore.getState().objects).toHaveLength(7);
  });

  it("rotates and deletes selected objects cleanly", () => {
    useFloorPlanStore.getState().addObject("CABIN", "C01", 200, 200);
    useFloorPlanStore.getState().rotateSelected(90);
    expect(useFloorPlanStore.getState().objects[0].rotation).toBe(90);

    useFloorPlanStore.getState().deleteSelected();
    expect(useFloorPlanStore.getState().objects).toHaveLength(0);
  });
});
