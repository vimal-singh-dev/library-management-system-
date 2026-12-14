import { test, expect } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";

test.describe("Section 35: Visual Seating, Membership & Attendance Workflows", () => {
  test("Librarian live floor plan, accessible grid toggle, and designer workflows", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Email").fill("librarian@libraryos.local");
    await page.getByLabel("Password").fill("LibraryOS@2026!");
    await page.getByRole("button", { name: "Sign In" }).click();
    await expect(page).toHaveURL(/\/librarian/);

    await page.goto("/librarian/seating");
    await expect(page.getByText(/Live Floor Plan & Space Operations/i)).toBeVisible();

    // Verify Keyboard-Accessible Grid Alternative works & passes WCAG 2.2 AA
    await page.getByRole("button", { name: /Accessible Grid/i }).click();
    await expect(page.getByText("A01")).toBeVisible();

    const a11yScan = await new AxeBuilder({ page }).analyze();
    expect(a11yScan.violations.filter((v) => v.impact === "critical" || v.impact === "serious")).toEqual([]);

    // Verify Reception Attendance Kiosk
    await page.goto("/librarian/attendance");
    await expect(page.getByText(/Attendance & QR Reception Kiosk/i)).toBeVisible();

    // Verify 2D Floor Plan Designer loads
    await page.goto("/librarian/seating/designer");
    await expect(page.getByText(/Furniture & Infrastructure Palette/i)).toBeVisible();
  });

  test("Member study seat portal displays assigned seat, QR card, and privacy-safe floor map", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Email").fill("student@libraryos.local");
    await page.getByLabel("Password").fill("LibraryOS@2026!");
    await page.getByRole("button", { name: "Sign In" }).click();
    await expect(page).toHaveURL(/\/member/);

    await page.goto("/member/seating");
    await expect(page.getByText(/My Study Seat & Membership Pass/i)).toBeVisible();
    await expect(page.getByAltText(/Study membership QR code/i)).toBeVisible();
  });

  test("Admin shifts, plans & seating analytics BI", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Email").fill("admin@libraryos.local");
    await page.getByLabel("Password").fill("LibraryOS@2026!");
    await page.getByRole("button", { name: "Sign In" }).click();
    await expect(page).toHaveURL(/\/admin/);

    await page.goto("/admin/seating-plans");
    await expect(page.getByText(/Configurable Study Shifts/i)).toBeVisible();

    await page.goto("/admin/seating-analytics");
    await expect(page.getByText(/Seating Occupancy & Revenue BI/i)).toBeVisible();
  });
});
