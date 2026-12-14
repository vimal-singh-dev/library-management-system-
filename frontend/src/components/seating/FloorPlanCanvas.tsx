"use client";

import React from "react";
import { Stage, Layer, Rect, Text, Group, Line } from "react-konva";
import type { FloorPlanObjectItem, LiveSeatView } from "@/types/seating";
import { SEAT_STATUS_META } from "./seatStatusMeta";

interface Props {
  mode: "DESIGN" | "LIVE" | "MEMBER";
  canvasWidth: number;
  canvasHeight: number;
  gridSize: number;
  zoom: number;
  objects: FloorPlanObjectItem[];
  liveSeats?: LiveSeatView[];
  selectedKeys?: string[];
  selectedSeatId?: string | null;
  highlightSeatId?: string | null;
  onSelectObject?: (objectKey: string, append: boolean) => void;
  onMoveObject?: (objectKey: string, xPos: number, yPos: number) => void;
  onSelectLiveSeat?: (seat: LiveSeatView) => void;
}

const INFRA_COLORS: Record<string, { fill: string; stroke: string; text: string }> = {
  WALL: { fill: "#334155", stroke: "#0F172A", text: "#FFFFFF" },
  PARTITION: { fill: "#94A3B8", stroke: "#475569", text: "#0F172A" },
  RECEPTION: { fill: "#E0E7FF", stroke: "#4338CA", text: "#1E1B4B" },
  DOOR: { fill: "#FEF3C7", stroke: "#B45309", text: "#78350F" },
  WINDOW: { fill: "#E0F2FE", stroke: "#0284C7", text: "#0C4A6E" },
  BOOKSHELF: { fill: "#FDE68A", stroke: "#92400E", text: "#78350F" },
  WATER_DISPENSER: { fill: "#CFFAFE", stroke: "#0891B2", text: "#164E63" },
  RESTROOM: { fill: "#F1F5F9", stroke: "#64748B", text: "#334155" },
  EMERGENCY_EXIT: { fill: "#FECACA", stroke: "#B91C1C", text: "#7F1D1D" },
  LOCKER: { fill: "#E2E8F0", stroke: "#475569", text: "#1E293B" },
  AC_UNIT: { fill: "#DBEAFE", stroke: "#1D4ED8", text: "#1E3A8A" },
  FAN: { fill: "#F3E8FF", stroke: "#7E22CE", text: "#581C87" },
  AISLE: { fill: "#F8FAFC", stroke: "#CBD5E1", text: "#64748B" },
  SHARED_TABLE: { fill: "#E2E8F0", stroke: "#334155", text: "#0F172A" },
  CHARGING_SOCKET: { fill: "#FEF08A", stroke: "#A16207", text: "#713F12" },
  CHAIR: { fill: "#F1F5F9", stroke: "#64748B", text: "#334155" },
};

export default function FloorPlanCanvas({
  mode,
  canvasWidth,
  canvasHeight,
  gridSize,
  zoom,
  objects,
  liveSeats = [],
  selectedKeys = [],
  selectedSeatId,
  highlightSeatId,
  onSelectObject,
  onMoveObject,
  onSelectLiveSeat,
}: Props) {
  const liveById = new Map(liveSeats.map((s) => [s.seatId, s]));
  const liveByNumber = new Map(liveSeats.map((s) => [s.seatNumber.toUpperCase(), s]));

  const gridLines: number[][] = [];
  if (mode === "DESIGN") {
    for (let x = 0; x <= canvasWidth; x += gridSize) {
      gridLines.push([x, 0, x, canvasHeight]);
    }
    for (let y = 0; y <= canvasHeight; y += gridSize) {
      gridLines.push([0, y, canvasWidth, y]);
    }
  }

  return (
    <div className="overflow-auto rounded-lg border border-border bg-slate-50 dark:bg-slate-950 p-2">
      <Stage
        width={Math.round(canvasWidth * zoom)}
        height={Math.round(canvasHeight * zoom)}
        scaleX={zoom}
        scaleY={zoom}
      >
        <Layer>
          <Rect x={0} y={0} width={canvasWidth} height={canvasHeight} fill="#FFFFFF" stroke="#CBD5E1" strokeWidth={2} />
          {gridLines.map((pts, idx) => (
            <Line key={idx} points={pts} stroke="#F1F5F9" strokeWidth={1} />
          ))}

          {objects.map((obj) => {
            const isSeatObj =
              obj.objectType === "SEAT" ||
              obj.objectType === "CABIN" ||
              obj.objectType === "ACCESSIBLE_SEAT";

            if (isSeatObj) {
              const live =
                (obj.seatId && liveById.get(obj.seatId)) ||
                (obj.seatNumber && liveByNumber.get(obj.seatNumber.toUpperCase())) ||
                undefined;

              const statusMeta = live ? SEAT_STATUS_META[live.visualStatus] : SEAT_STATUS_META.AVAILABLE;
              const isSelected =
                mode === "DESIGN"
                  ? selectedKeys.includes(obj.objectKey)
                  : Boolean(live && (selectedSeatId === live.seatId || highlightSeatId === live.seatId));

              const fill = mode === "DESIGN" ? "#E0E7FF" : statusMeta.fillHex;
              const stroke = isSelected
                ? "#312E81"
                : mode === "DESIGN"
                ? "#4F46E5"
                : statusMeta.borderHex;

              return (
                <Group
                  key={obj.objectKey}
                  x={obj.xPos}
                  y={obj.yPos}
                  rotation={obj.rotation || 0}
                  draggable={mode === "DESIGN"}
                  onClick={(e) => {
                    if (mode === "DESIGN") {
                      onSelectObject?.(obj.objectKey, e.evt.shiftKey);
                    } else if (live) {
                      onSelectLiveSeat?.(live);
                    }
                  }}
                  onTap={() => {
                    if (mode === "DESIGN") {
                      onSelectObject?.(obj.objectKey, false);
                    } else if (live) {
                      onSelectLiveSeat?.(live);
                    }
                  }}
                  onDragEnd={(e) => {
                    if (mode === "DESIGN") {
                      onMoveObject?.(obj.objectKey, e.target.x(), e.target.y());
                    }
                  }}
                >
                  <Rect
                    width={obj.width}
                    height={obj.height}
                    fill={fill}
                    stroke={stroke}
                    strokeWidth={isSelected ? 3 : 1.5}
                    cornerRadius={6}
                  />
                  <Text
                    x={4}
                    y={6}
                    width={obj.width - 8}
                    text={obj.seatNumber || obj.label || "SEAT"}
                    fontSize={12}
                    fontStyle="bold"
                    fill="#0F172A"
                    align="center"
                  />
                  {mode !== "DESIGN" && live ? (
                    <Text
                      x={4}
                      y={Math.max(22, obj.height - 20)}
                      width={obj.width - 8}
                      text={
                        mode === "MEMBER"
                          ? highlightSeatId === live.seatId
                            ? "YOUR SEAT"
                            : statusMeta.code
                          : live.memberName
                          ? `${statusMeta.code} • ${live.memberName.split(" ")[0]}`
                          : statusMeta.code
                      }
                      fontSize={9}
                      fill="#1E293B"
                      align="center"
                    />
                  ) : (
                    <Text
                      x={4}
                      y={Math.max(22, obj.height - 18)}
                      width={obj.width - 8}
                      text={obj.isAccessible ? "ADA" : obj.hasPower ? "PWR" : ""}
                      fontSize={9}
                      fill="#4338CA"
                      align="center"
                    />
                  )}
                </Group>
              );
            }

            const style = INFRA_COLORS[obj.objectType] ?? {
              fill: "#F1F5F9",
              stroke: "#64748B",
              text: "#0F172A",
            };
            const isSelected = mode === "DESIGN" && selectedKeys.includes(obj.objectKey);

            return (
              <Group
                key={obj.objectKey}
                x={obj.xPos}
                y={obj.yPos}
                rotation={obj.rotation || 0}
                draggable={mode === "DESIGN"}
                onClick={(e) => {
                  if (mode === "DESIGN") onSelectObject?.(obj.objectKey, e.evt.shiftKey);
                }}
                onDragEnd={(e) => {
                  if (mode === "DESIGN") onMoveObject?.(obj.objectKey, e.target.x(), e.target.y());
                }}
              >
                <Rect
                  width={obj.width}
                  height={obj.height}
                  fill={style.fill}
                  stroke={isSelected ? "#312E81" : style.stroke}
                  strokeWidth={isSelected ? 3 : 1}
                  cornerRadius={4}
                />
                {obj.height >= 16 && (
                  <Text
                    x={4}
                    y={Math.max(2, obj.height / 2 - 6)}
                    width={Math.max(20, obj.width - 8)}
                    text={obj.label || obj.objectType}
                    fontSize={10}
                    fill={style.text}
                    align="center"
                  />
                )}
              </Group>
            );
          })}
        </Layer>
      </Stage>
    </div>
  );
}
