const { spawn, spawnSync } = require("child_process");
const path = require("path");
const fs = require("fs");
const http = require("http");
const { chromium } = require("@playwright/test");

const PARTNER_DIR = path.resolve(__dirname, "..", "Client", "apps", "partner");
const BASE_URL = "http://127.0.0.1:3002";

const ROUTES = [
  "/",
  "/operations",
  "/residents",
  "/finance",
  "/services",
  "/staff",
  "/settings",
  "/devices",
  "/support",
  "/login",
  "/gate/simulator",
  "/gate/display",
];

const VIEWPORTS = [
  { name: "mobile-390", width: 390, height: 844 },
  { name: "desktop-1024", width: 1024, height: 768 },
  { name: "desktop-1280", width: 1280, height: 800 },
  { name: "desktop-1440", width: 1440, height: 900 },
  { name: "desktop-1920", width: 1920, height: 1080 },
];

function waitForServer(url, timeoutMs = 30000) {
  const start = Date.now();
  return new Promise((resolve, reject) => {
    function ping() {
      http
        .get(url, (res) => {
          res.resume();
          if (res.statusCode === 200) resolve();
          else retry();
        })
        .on("error", retry);
    }
    function retry() {
      if (Date.now() - start > timeoutMs) reject(new Error("Partner server start timeout"));
      else setTimeout(ping, 400);
    }
    ping();
  });
}

async function main() {
  const nextBin = path.join(PARTNER_DIR, "node_modules", ".bin", "next.cmd");
  const serverProc = spawn("cmd.exe", ["/c", nextBin, "start", "-p", "3002", "-H", "127.0.0.1"], {
    cwd: PARTNER_DIR,
    stdio: ["ignore", "pipe", "pipe"],
  });

  let browser;
  const failures = [];
  const e2eResults = [];
  let vpChecks = 0;

  try {
    await waitForServer(BASE_URL);
    console.log("SmartPark Partner server ready at", BASE_URL);

    browser = await chromium.launch({ headless: true });
    const context = await browser.newContext();
    const page = await context.newPage();

    for (const route of ROUTES) {
      const pageErrors = [];
      const localHttpErrors = [];
      const onErr = (e) => pageErrors.push(String(e));
      const onResp = (r) => {
        if (r.url().startsWith(BASE_URL) && r.status() >= 400) {
          localHttpErrors.push(`${r.status()} ${r.url()}`);
        }
      };
      page.on("pageerror", onErr);
      page.on("response", onResp);

      await page.setViewportSize({ width: 1280, height: 800 });
      const resp = await page.goto(`${BASE_URL}${route}`, { waitUntil: "domcontentloaded" });
      if (!resp || resp.status() !== 200) {
        failures.push(`Route ${route} returned HTTP ${resp ? resp.status() : 0}`);
      }

      for (const vp of VIEWPORTS) {
        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.waitForTimeout(40);
        const overflow = await page.evaluate(
          () => document.documentElement.scrollWidth - document.documentElement.clientWidth
        );
        vpChecks++;
        if (overflow > 1) failures.push(`Overflow on ${route} @ ${vp.name}: +${overflow}px`);
      }

      const check = await page.evaluate(() => {
        const txt = document.body.innerText || "";
        const hasTech = /PARTNER\s*\/\s*A\d+|\[MOCK_PROTOTYPE\]|\(A\d{2}\)|\(G0[12]\)/.test(txt);
        const inputs = Array.from(document.querySelectorAll("input:not([type='hidden']), select, textarea"));
        let unlabelled = 0;
        for (const el of inputs) {
          const id = el.getAttribute("id");
          const hasFor = id && document.querySelector(`label[for="${CSS.escape(id)}"]`);
          if (!hasFor && !el.closest("label") && !el.getAttribute("aria-label")) unlabelled++;
        }
        return { hasTech, unlabelled };
      });
      if (check.hasTech) failures.push(`Technical SRS tag visible on ${route}`);
      if (check.unlabelled > 0) failures.push(`Unlabelled inputs on ${route}: ${check.unlabelled}`);
      if (pageErrors.length > 0) failures.push(`Page errors on ${route}: ${pageErrors.join("; ")}`);
      if (localHttpErrors.length > 0) failures.push(`Local HTTP errors on ${route}: ${localHttpErrors.join("; ")}`);

      page.off("pageerror", onErr);
      page.off("response", onResp);
    }

    async function runCase(id, fn) {
      try {
        const detail = await fn();
        e2eResults.push({ id, status: "PASS", detail });
      } catch (err) {
        e2eResults.push({ id, status: "FAIL", detail: err.message });
        failures.push(`${id}: ${err.message}`);
      }
    }

    await page.setViewportSize({ width: 1280, height: 800 });

    await runCase("E2E-PTN-01 (Desktop Lite Toggle & Resident Fee)", async () => {
      await page.goto(`${BASE_URL}/`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "Desktop Lite" }).click();
      await page.getByRole("button", { name: "Thu phí tháng" }).click();
      const paidVisible = await page.getByText("Không có cảnh báo").isVisible();
      if (!paidVisible) throw new Error("Resident fee collection did not clear warning");
      await page.getByRole("button", { name: "Chế độ đầy đủ" }).click();
      return "Desktop Lite toggle + P.405 fee collection PASS";
    });

    await runCase("E2E-PTN-02 (Quick Entry Duplicate Guard & Capacity Update)", async () => {
      await page.goto(`${BASE_URL}/`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "XE VÀO" }).click();
      await page.getByLabel("Biển số xe").fill("29-B1 123.45");
      await page.getByRole("button", { name: "Xác nhận xe vào" }).click();
      const dupMsg = await page.locator("[role='dialog'] [role='alert']").innerText();
      if (!dupMsg.includes("trùng phiên")) throw new Error(`Expected duplicate guard, got: ${dupMsg}`);
      await page.getByLabel("Biển số xe").fill("29-B1 567.89");
      await page.getByRole("button", { name: "Xác nhận xe vào" }).click();
      const okMsg = await page.locator("[role='dialog'] [role='alert']").innerText();
      if (!okMsg.includes("85/120")) throw new Error(`Expected updated capacity 85/120, got: ${okMsg}`);
      await page.getByRole("button", { name: "Đóng hộp thoại" }).click();
      return "Duplicate plate blocked + new entry updated capacity 85/120 PASS";
    });

    await runCase("E2E-PTN-03 (Strict 2-Step Exit PAID !== EXITED)", async () => {
      await page.goto(`${BASE_URL}/operations`, { waitUntil: "domcontentloaded" });
      const row = page.locator("tr", { hasText: "29-B1 123.45" });
      await row.getByRole("button", { name: /Bước 2: Xác nhận xe ra/i }).click();
      const blockedMsg = await page.locator("main [role='alert']").nth(1).innerText();
      if (!blockedMsg.includes("chưa thanh toán")) throw new Error(`Expected unpaid block, got: ${blockedMsg}`);
      await row.getByRole("button", { name: /Bước 1: Thu phí/i }).click();
      await row.getByRole("button", { name: /Bước 2: Xác nhận xe ra/i }).click();
      const exitedText = await row.innerText();
      if (!exitedText.includes("Đã ra khỏi bãi")) throw new Error("Session did not reach EXITED");
      return "Unpaid exit blocked + 2-step PAID -> EXITED transition PASS";
    });

    await runCase("E2E-PTN-04 (Assisted Top-Up)", async () => {
      await page.goto(`${BASE_URL}/finance`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: /Xác nhận Đã thu tiền/i }).click();
      const msg = await page.locator("main [role='alert']").first().innerText();
      if (!msg.includes("200.000")) throw new Error(`Expected 200.000 topup alert, got: ${msg}`);
      return "Assisted top-up 200.000 d PASS";
    });

    await runCase("E2E-PTN-05 (Gate Simulator Offline & Gate Display VietQR)", async () => {
      await page.goto(`${BASE_URL}/gate/simulator`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "Giả lập mất mạng" }).click();
      const badge = await page.getByText("Ngoại tuyến", { exact: true }).isVisible();
      if (!badge) throw new Error("Offline badge did not activate");
      await page.goto(`${BASE_URL}/gate/display`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: /Chờ thanh toán VietQR/i }).click();
      const qr = await page.getByText(/MÃ VIETQR THANH TOÁN NHANH/i).isVisible();
      if (!qr) throw new Error("Gate display VietQR box not visible");
      return "Gate G01 offline toggle + Gate G02 VietQR mode PASS";
    });

    console.log("\n=== SMARTPARK PARTNER E2E SUMMARY ===");
    console.log(`Routes tested: ${ROUTES.length} | Viewport checks: ${vpChecks} | E2E cases: ${e2eResults.length}`);
    e2eResults.forEach((r) => console.log(`  [${r.status}] ${r.id}: ${r.detail}`));
    console.log(`Total failures: ${failures.length}`);
    if (failures.length > 0) failures.forEach((f) => console.error("  FAIL:", f));

    fs.writeFileSync(
      path.resolve(__dirname, "..", "Docs", "audit", "partner-e2e-results.json"),
      JSON.stringify(
        {
          executed_at_utc: new Date().toISOString(),
          app: "@smartpark/partner",
          routes_tested: ROUTES.length,
          viewport_checks: vpChecks,
          e2e_results: e2eResults,
          failures,
          status: failures.length === 0 ? "PASS" : "FAIL",
        },
        null,
        2
      ),
      "utf8"
    );
  } finally {
    if (browser) await browser.close();
    spawnSync("taskkill", ["/pid", String(serverProc.pid), "/T", "/F"], { stdio: "ignore" });
    process.exit(failures.length > 0 ? 1 : 0);
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
