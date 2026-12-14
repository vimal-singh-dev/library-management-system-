"use client";

import { useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";

export interface SeatingRealtimeEvent {
  eventType: string;
  branchId: string;
  seatId: string;
  readingRoomId: string;
  statusHint: string;
  eventVersion: number;
  occurredAt: string;
}

export function useSeatingSocket(
  branchId: string | undefined,
  onEvent: (evt: SeatingRealtimeEvent) => void
) {
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!branchId || typeof window === "undefined") return;

    const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
    const brokerURL =
      process.env.NEXT_PUBLIC_WS_URL || `${protocol}//${window.location.host}/ws`;

    const client = new Client({
      brokerURL,
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnected(true);
        client.subscribe(`/topic/branches/${branchId}/seating`, (msg) => {
          try {
            const parsed = JSON.parse(msg.body) as SeatingRealtimeEvent;
            onEvent(parsed);
          } catch {
            // Ignore malformed payloads
          }
        });
      },
      onDisconnect: () => setConnected(false),
      onStompError: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
    });

    client.activate();
    return () => {
      setConnected(false);
      void client.deactivate();
    };
  }, [branchId, onEvent]);

  return { connected };
}
