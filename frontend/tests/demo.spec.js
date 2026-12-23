import { test, expect } from "@playwright/test";
const url = process.env.APP_URL || "http://localhost:5173";
test.use({ channel: "msedge", viewport: { width: 1440, height: 960 } });
test.setTimeout(150000);
test("browse, sign in, book, download and cancel", async ({ page }) => {
  const errors = [];
  page.on("pageerror", (err) => errors.push(err.message));
  page.on("response", (r) => {
    if (r.status() >= 400) console.log(r.status(), r.url());
  });
  await page.goto(url);
  await expect(page.locator(".card").first()).toBeVisible({ timeout: 40000 });
  await page.screenshot({ path: "../screenshots/home.png" });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.screenshot({ path: "../screenshots/mobile.png" });
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth),
  ).toBeLessThanOrEqual(390);
  await page.setViewportSize({ width: 1366, height: 900 });
  await page.getByLabel("Search events").fill("Neon");
  await page.getByLabel("Search events").press("Enter");
  await page.locator(".card a").first().click();
  await page.locator("a.show").first().click();
  await page.locator("[name=email]").fill("guest@example.test");
  await page.locator("[name=password]").fill(process.env.DEMO_PASSWORD);
  await page.getByRole("button", { name: "Sign in" }).click();
  await page.locator("button.AVAILABLE").first().click({ timeout: 25000 });
  await page.screenshot({ path: "../screenshots/seating.png" });
  await page.getByText("Reserve & continue").click();
  await expect(page.locator(".timer")).toContainText("remaining");
  await page.locator("[name=code]").fill("EASY10");
  await page.getByText("Apply coupon").click();
  await expect(page.getByText("Discount updated")).toBeVisible();
  await page.getByRole("button", { name: /^Pay / }).click();
  await expect(page.getByText("Booking confirmed")).toBeVisible();
  await page.locator("a.btn").filter({ hasText: "Ticket #" }).click();
  const download = page.waitForEvent("download");
  await page.getByText("Download PDF").click();
  expect((await download).suggestedFilename()).toContain(".pdf");
  await page.goBack();
  page.once("dialog", (dialog) => dialog.accept("Browser test"));
  await page.getByText("Cancel booking").click();
  await expect(page.locator("h1")).toHaveText(
    /Booking cancelled|Booking refunded/i,
  );
  expect(errors).toEqual([]);
});
test("protected route and registration", async ({ page }) => {
  await page.goto(url + "/bookings");
  await expect(page.locator("h1")).toHaveText("Welcome back");
  await page.getByText("Create account", { exact: true }).click();
  await page.locator("input[name=name]").fill("Demo Reader");
  await page
    .locator("input[name=email]")
    .fill("browser" + Date.now() + "@example.test");
  await page.locator("input[name=password]").fill(process.env.DEMO_PASSWORD);
  await page.getByText("Continue", { exact: true }).click();
  await expect(page.locator("summary")).toContainText("Demo");
});
