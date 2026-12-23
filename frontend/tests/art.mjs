import { chromium } from "@playwright/test";
import { pathToFileURL } from "node:url";
const browser = await chromium.launch({ channel: "msedge" });
try {
  const page = await browser.newPage({ viewport: { width: 300, height: 410 } });
  for (let i = Number(process.argv[2] || 0); i < 16; i++) {
    await page.goto(pathToFileURL("public/art/" + i + ".svg").href);
    await page.screenshot({
      path: "../backend/src/main/resources/art/" + i + ".png",
    });
  }
} finally {
  await browser.close();
}
