import { test, expect } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";

test.describe("LibraryOS Critical Workflows & WCAG 2.2 AA Audit", () => {
  test("Public landing, catalog search, book details, and accessibility scan", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toBeVisible();

    const landingScan = await new AxeBuilder({ page }).analyze();
    expect(landingScan.violations.filter((v) => v.impact === "critical" || v.impact === "serious")).toEqual([]);

    await page.getByPlaceholder(/Search by book title/i).fill("Designing Data");
    await page.getByRole("button", { name: "Search" }).click();
    await expect(page).toHaveURL(/\/catalog/);
    await expect(page.getByText(/Designing Data-Intensive Applications/i)).toBeVisible();

    await page.getByRole("button", { name: "View Copies" }).first().click();
    await expect(page.getByText(/Physical Copies & Branch Availability/i)).toBeVisible();
  });

  test("Student login, loans, fines sandbox payment, and digital card", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Email").fill("student@libraryos.local");
    await page.getByLabel("Password").fill("LibraryOS@2026!");
    await page.getByRole("button", { name: "Sign In" }).click();

    await expect(page).toHaveURL(/\/member/);
    await expect(page.getByText(/Welcome back/i)).toBeVisible();

    await page.goto("/member/fines");
    await expect(page.getByText(/Total Outstanding Balance/i)).toBeVisible();
    const payBtn = page.getByRole("button", { name: /Pay \(Sandbox\)/i });
    if (await payBtn.isVisible()) {
      await payBtn.click();
      await expect(page.getByText(/Sandbox payment settled/i)).toBeVisible();
    }

    await page.goto("/member/card");
    await expect(page.getByAltText(/Membership QR code/i)).toBeVisible();
  });

  test("Librarian circulation desk & Admin analytics dashboard", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Email").fill("admin@libraryos.local");
    await page.getByLabel("Password").fill("LibraryOS@2026!");
    await page.getByRole("button", { name: "Sign In" }).click();

    await expect(page).toHaveURL(/\/admin/);
    await expect(page.getByText(/Catalog Titles \/ Copies/i)).toBeVisible();
    await page.goto("/librarian");
    await expect(page.getByRole("heading", { name: "Issue Book" })).toBeVisible();
  });
});
