import { test, expect } from "@playwright/test";
test.use({ channel: "msedge", viewport: { width: 1400, height: 950 } });
test.setTimeout(90000);
for (const account of ["admin", "host"]) {
  test(
    account + " dashboard and role-specific navigation",
    async ({ page }) => {
      const errors = [];
      page.on("pageerror", (err) => errors.push(err.message));
      await page.goto(
        (process.env.APP_URL || "http://localhost:5173") + "/login",
      );
      await page.locator("[name=email]").fill(account + "@example.test");
      await page.locator("[name=password]").fill(process.env.DEMO_PASSWORD);
      await page.getByRole("button", { name: "Sign in" }).click();
      await expect(page.locator(".metrics")).toContainText("gross", {
        timeout: 25000,
      });
      await expect(page.locator("table").first()).toBeVisible();
      await page.screenshot({ path: "../screenshots/" + account + ".png" });
      const sidebar = page.locator(".dashboard aside");
      await sidebar.getByText("events", { exact: true }).click();
      await expect(page.locator("table")).toContainText("Neon Horizon");
      await page
        .getByRole("button", { name: "Add event", exact: true })
        .click();
      await expect(page.locator("input[name=title]")).toBeVisible();
      if (account === "admin") {
        await sidebar.getByText("users").click();
        await expect(page.locator("table")).toContainText("guest@example.test");
      } else {
        await expect(sidebar.getByText("users")).toHaveCount(0);
        await sidebar.getByText("verify").click();
        await expect(page.locator("[name=code]")).toBeVisible();
      }
      expect(errors).toEqual([]);
    },
  );
}
