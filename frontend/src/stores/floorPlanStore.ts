import { create } from "zustand";
import type { FloorObjectType, FloorPlanObjectItem } from "@/types/seating";

interface FloorPlanEditorState {
  objects: FloorPlanObjectItem[];
  selectedKeys: string[];
  clipboard: FloorPlanObjectItem[];
  past: FloorPlanObjectItem[][];
  future: FloorPlanObjectItem[][];
  canvasWidth: number;
  canvasHeight: number;
  gridSize: number;
  snapToGrid: boolean;
  zoom: number;
  panOffset: { x: number; y: number };

  setLayout: (objects: FloorPlanObjectItem[], canvasWidth?: number, canvasHeight?: number, gridSize?: number) => void;
  setZoom: (zoom: number) => void;
  setPanOffset: (offset: { x: number; y: number }) => void;
  setSnapToGrid: (snap: boolean) => void;
  setCanvasSize: (width: number, height: number, gridSize: number) => void;
  selectKeys: (keys: string[], append?: boolean) => void;
  addObject: (type: FloorObjectType, label?: string, x?: number, y?: number) => void;
  addSeatGrid: (prefix: string, startNum: number, rows: number, cols: number, startX: number, startY: number) => void;
  updateObject: (objectKey: string, patch: Partial<FloorPlanObjectItem>) => void;
  moveObject: (objectKey: string, xPos: number, yPos: number) => void;
  rotateSelected: (deltaDeg: number) => void;
  duplicateSelected: () => void;
  deleteSelected: () => void;
  alignSelected: (alignment: "LEFT" | "TOP" | "DISTRIBUTE_X") => void;
  copySelected: () => void;
  pasteClipboard: () => void;
  undo: () => void;
  redo: () => void;
}

const DEFAULT_DIMS: Record<FloorObjectType, { w: number; h: number }> = {
  SEAT: { w: 76, h: 52 },
  CHAIR: { w: 36, h: 36 },
  SHARED_TABLE: { w: 160, h: 72 },
  CABIN: { w: 110, h: 84 },
  BOOKSHELF: { w: 220, h: 42 },
  RECEPTION: { w: 180, h: 56 },
  DOOR: { w: 70, h: 18 },
  WINDOW: { w: 120, h: 14 },
  WALL: { w: 240, h: 14 },
  PARTITION: { w: 160, h: 12 },
  CHARGING_SOCKET: { w: 28, h: 28 },
  WATER_DISPENSER: { w: 56, h: 48 },
  RESTROOM: { w: 96, h: 84 },
  EMERGENCY_EXIT: { w: 84, h: 38 },
  LOCKER: { w: 180, h: 44 },
  AC_UNIT: { w: 110, h: 24 },
  FAN: { w: 48, h: 48 },
  AISLE: { w: 220, h: 48 },
  ACCESSIBLE_SEAT: { w: 86, h: 58 },
};

function snap(val: number, grid: number, enabled: boolean) {
  if (!enabled || grid <= 1) return Math.round(val);
  return Math.round(val / grid) * grid;
}

function nextSeatNumber(objects: FloorPlanObjectItem[], prefix = "S"): string {
  const existing = new Set(
    objects.filter((o) => o.seatNumber).map((o) => o.seatNumber!.toUpperCase())
  );
  let i = 1;
  while (existing.has(`${prefix}${String(i).padStart(2, "0")}`)) {
    i++;
  }
  return `${prefix}${String(i).padStart(2, "0")}`;
}

export const useFloorPlanStore = create<FloorPlanEditorState>((set, get) => ({
  objects: [],
  selectedKeys: [],
  clipboard: [],
  past: [],
  future: [],
  canvasWidth: 1200,
  canvasHeight: 760,
  gridSize: 20,
  snapToGrid: true,
  zoom: 1,
  panOffset: { x: 0, y: 0 },

  setLayout: (objects, canvasWidth = 1200, canvasHeight = 760, gridSize = 20) =>
    set({
      objects,
      canvasWidth,
      canvasHeight,
      gridSize,
      selectedKeys: [],
      past: [],
      future: [],
    }),

  setZoom: (zoom) => set({ zoom: Math.min(2.2, Math.max(0.4, zoom)) }),
  setPanOffset: (panOffset) => set({ panOffset }),
  setSnapToGrid: (snapToGrid) => set({ snapToGrid }),
  setCanvasSize: (canvasWidth, canvasHeight, gridSize) => set({ canvasWidth, canvasHeight, gridSize }),

  selectKeys: (keys, append = false) =>
    set((state) => ({
      selectedKeys: append
        ? Array.from(new Set([...state.selectedKeys, ...keys]))
        : keys,
    })),

  addObject: (type, label, x = 80, y = 80) =>
    set((state) => {
      const dims = DEFAULT_DIMS[type] ?? { w: 60, h: 40 };
      const isSeat = type === "SEAT" || type === "CABIN" || type === "ACCESSIBLE_SEAT";
      const seatNum = isSeat ? nextSeatNumber(state.objects, type === "CABIN" ? "C" : "A") : undefined;
      const item: FloorPlanObjectItem = {
        objectKey: `${type.toLowerCase()}-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
        objectType: type,
        seatNumber: seatNum,
        label: label ?? seatNum ?? type.replaceAll("_", " "),
        xPos: snap(x, state.gridSize, state.snapToGrid),
        yPos: snap(y, state.gridSize, state.snapToGrid),
        width: dims.w,
        height: dims.h,
        rotation: 0,
        visible: true,
        hasPower: isSeat,
        isAccessible: type === "ACCESSIBLE_SEAT",
      };
      return {
        past: [...state.past.slice(-24), state.objects],
        future: [],
        objects: [...state.objects, item],
        selectedKeys: [item.objectKey],
      };
    }),

  addSeatGrid: (prefix, startNum, rows, cols, startX, startY) =>
    set((state) => {
      const additions: FloorPlanObjectItem[] = [];
      let n = startNum;
      for (let r = 0; r < rows; r++) {
        for (let c = 0; c < cols; c++) {
          const code = `${prefix.toUpperCase()}${String(n++).padStart(2, "0")}`;
          additions.push({
            objectKey: `seat-${code}-${Date.now()}-${r}-${c}`,
            objectType: "SEAT",
            seatNumber: code,
            label: code,
            xPos: snap(startX + c * 100, state.gridSize, state.snapToGrid),
            yPos: snap(startY + r * 80, state.gridSize, state.snapToGrid),
            width: 76,
            height: 52,
            rotation: 0,
            visible: true,
            hasPower: true,
          });
        }
      }
      return {
        past: [...state.past.slice(-24), state.objects],
        future: [],
        objects: [...state.objects, ...additions],
        selectedKeys: additions.map((a) => a.objectKey),
      };
    }),

  updateObject: (objectKey, patch) =>
    set((state) => ({
      past: [...state.past.slice(-24), state.objects],
      future: [],
      objects: state.objects.map((o) => (o.objectKey === objectKey ? { ...o, ...patch } : o)),
    })),

  moveObject: (objectKey, xPos, yPos) =>
    set((state) => ({
      past: [...state.past.slice(-24), state.objects],
      future: [],
      objects: state.objects.map((o) =>
        o.objectKey === objectKey
          ? {
              ...o,
              xPos: snap(Math.max(0, xPos), state.gridSize, state.snapToGrid),
              yPos: snap(Math.max(0, yPos), state.gridSize, state.snapToGrid),
            }
          : o
      ),
    })),

  rotateSelected: (deltaDeg) =>
    set((state) => ({
      past: [...state.past.slice(-24), state.objects],
      future: [],
      objects: state.objects.map((o) =>
        state.selectedKeys.includes(o.objectKey)
          ? { ...o, rotation: (o.rotation + deltaDeg + 360) % 360 }
          : o
      ),
    })),

  duplicateSelected: () =>
    set((state) => {
      const selected = state.objects.filter((o) => state.selectedKeys.includes(o.objectKey));
      if (!selected.length) return state;
      const currentObjects = [...state.objects];
      const dupes: FloorPlanObjectItem[] = [];
      for (const item of selected) {
        const isSeat = item.objectType === "SEAT" || item.objectType === "CABIN" || item.objectType === "ACCESSIBLE_SEAT";
        const newSeatNum = isSeat ? nextSeatNumber(currentObjects, item.objectType === "CABIN" ? "C" : "A") : undefined;
        const copy: FloorPlanObjectItem = {
          ...item,
          objectKey: `${item.objectType.toLowerCase()}-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
          seatId: undefined,
          seatNumber: newSeatNum,
          label: newSeatNum ?? item.label,
          xPos: snap(item.xPos + 40, state.gridSize, state.snapToGrid),
          yPos: snap(item.yPos + 40, state.gridSize, state.snapToGrid),
        };
        currentObjects.push(copy);
        dupes.push(copy);
      }
      return {
        past: [...state.past.slice(-24), state.objects],
        future: [],
        objects: currentObjects,
        selectedKeys: dupes.map((d) => d.objectKey),
      };
    }),

  deleteSelected: () =>
    set((state) => ({
      past: [...state.past.slice(-24), state.objects],
      future: [],
      objects: state.objects.filter((o) => !state.selectedKeys.includes(o.objectKey)),
      selectedKeys: [],
    })),

  alignSelected: (alignment) =>
    set((state) => {
      const sel = state.objects.filter((o) => state.selectedKeys.includes(o.objectKey));
      if (sel.length < 2) return state;
      const minX = Math.min(...sel.map((o) => o.xPos));
      const minY = Math.min(...sel.map((o) => o.yPos));
      return {
        past: [...state.past.slice(-24), state.objects],
        future: [],
        objects: state.objects.map((o) => {
          if (!state.selectedKeys.includes(o.objectKey)) return o;
          if (alignment === "LEFT") return { ...o, xPos: minX };
          if (alignment === "TOP") return { ...o, yPos: minY };
          return o;
        }),
      };
    }),

  copySelected: () => {
    const { objects, selectedKeys } = get();
    set({ clipboard: objects.filter((o) => selectedKeys.includes(o.objectKey)) });
  },

  pasteClipboard: () =>
    set((state) => {
      if (!state.clipboard.length) return state;
      const currentObjects = [...state.objects];
      const pasted: FloorPlanObjectItem[] = [];
      for (const item of state.clipboard) {
        const isSeat = item.objectType === "SEAT" || item.objectType === "CABIN" || item.objectType === "ACCESSIBLE_SEAT";
        const newSeatNum = isSeat ? nextSeatNumber(currentObjects, item.objectType === "CABIN" ? "C" : "A") : undefined;
        const copy: FloorPlanObjectItem = {
          ...item,
          objectKey: `${item.objectType.toLowerCase()}-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
          seatId: undefined,
          seatNumber: newSeatNum,
          label: newSeatNum ?? item.label,
          xPos: snap(item.xPos + 60, state.gridSize, state.snapToGrid),
          yPos: snap(item.yPos + 60, state.gridSize, state.snapToGrid),
        };
        currentObjects.push(copy);
        pasted.push(copy);
      }
      return {
        past: [...state.past.slice(-24), state.objects],
        future: [],
        objects: currentObjects,
        selectedKeys: pasted.map((p) => p.objectKey),
      };
    }),

  undo: () =>
    set((state) => {
      if (!state.past.length) return state;
      const prev = state.past[state.past.length - 1];
      return {
        objects: prev,
        past: state.past.slice(0, -1),
        future: [state.objects, ...state.future.slice(0, 24)],
        selectedKeys: [],
      };
    }),

  redo: () =>
    set((state) => {
      if (!state.future.length) return state;
      const next = state.future[0];
      return {
        objects: next,
        past: [...state.past.slice(-24), state.objects],
        future: state.future.slice(1),
        selectedKeys: [],
      };
    }),
}));
