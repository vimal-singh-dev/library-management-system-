import { describe, expect, it } from "vitest";
import { cn, formatINR, formatDateOnly } from "@/lib/utils";

describe("LibraryOS frontend utilities", () => {
  it("formats INR monetary amounts accurately", () => {
    expect(formatINR(25)).toContain("25.00");
    expect(formatINR(1250.5)).toContain("1,250.50");
    expect(formatINR(null)).toContain("0.00");
  });

  it("merges Tailwind classes cleanly", () => {
    expect(cn("px-2", "px-4")).toBe("px-4");
  });

  it("handles missing dates safely", () => {
    expect(formatDateOnly(null)).toBe("—");
  });
});
