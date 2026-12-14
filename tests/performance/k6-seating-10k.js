import http from "k6/http";
import { check, sleep } from "k6";
import { Rate, Trend } from "k6/metrics";

const errorRate = new Rate("unexpected_errors");
const floorPlanLatency = new Trend("floor_plan_load_duration");
const occupancyLatency = new Trend("occupancy_analytics_duration");

export const options = {
  scenarios: {
    seating_mixed_load: {
      executor: "ramping-vus",
      startVUs: 10,
      stages: [
        { duration: "1m", target: 200 },
        { duration: "3m", target: 1000 },
        { duration: "1m", target: 0 },
      ],
    },
  },
  thresholds: {
    floor_plan_load_duration: ["p(95)<2000"],
    occupancy_analytics_duration: ["p(95)<500"],
    unexpected_errors: ["rate<0.005"],
  },
};

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";
const BEARER_TOKEN = __ENV.BEARER_TOKEN || "";

export default function () {
  const params = BEARER_TOKEN
    ? { headers: { Authorization: `Bearer ${BEARER_TOKEN}` } }
    : {};

  const fpRes = http.get(`${BASE_URL}/api/v1/floor-plans`, params);
  floorPlanLatency.add(fpRes.timings.duration);
  check(fpRes, { "floor plans auth/ok": (r) => r.status === 200 || r.status === 401 });
  errorRate.add(fpRes.status >= 500);

  const occRes = http.get(`${BASE_URL}/api/v1/seats/availability`, params);
  occupancyLatency.add(occRes.timings.duration);
  check(occRes, { "availability auth/ok": (r) => r.status === 200 || r.status === 401 });
  errorRate.add(occRes.status >= 500);

  sleep(0.5);
}
