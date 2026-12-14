import http from "k6/http";
import { check, sleep } from "k6";
import { Rate, Trend } from "k6/metrics";

const errorRate = new Rate("unexpected_errors");
const searchLatency = new Trend("catalog_search_duration");

export const options = {
  scenarios: {
    baseline_and_load: {
      executor: "ramping-vus",
      startVUs: 10,
      stages: [
        { duration: "1m", target: 100 },
        { duration: "3m", target: 500 },
        { duration: "3m", target: 1000 },
        { duration: "1m", target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_duration: ["p(95)<500"],
    catalog_search_duration: ["p(95)<1000"],
    unexpected_errors: ["rate<0.005"],
  },
};

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export default function () {
  const catalogRes = http.get(`${BASE_URL}/api/v1/books?size=20`);
  check(catalogRes, { "catalog status 200": (r) => r.status === 200 });
  errorRate.add(catalogRes.status >= 500);

  const searchRes = http.get(`${BASE_URL}/api/v1/books?q=Algorithms&availableOnly=true`);
  searchLatency.add(searchRes.timings.duration);
  check(searchRes, { "search status 200": (r) => r.status === 200 });
  errorRate.add(searchRes.status >= 500);

  const branchesRes = http.get(`${BASE_URL}/api/v1/branches/public`);
  check(branchesRes, { "branches status 200": (r) => r.status === 200 });
  errorRate.add(branchesRes.status >= 500);

  sleep(1);
}
