const { spawn, spawnSync } = require("child_process");
const path = require("path");
const fs = require("fs");
const http = require("http");
const { chromium } = require("@playwright/test");

const GO_DIR = path.resolve(__dirname, "..", "Client", "apps", "go");
const BASE_URL = "http://127.0.0.1:3003";

const ROUTES = [
  "/",
  "/discover",
  "/smartpass",
  "/offline-voucher",
  "/wallet",
  "/topup",
  "/payment",
  "/booking",
  "/profile",
  "/login",
];

const VIEWPORTS = [
  { name: "mobile-360", width: 360, height: 800 },
  { name: "mobile-390", width: 390, height: 844 },
  { name: "mobile-430", width: 430, height: 932 },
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
      if (Date.now() - start > timeoutMs) reject(new Error("Go server start timeout"));
      else setTimeout(ping, 400);
    }
    ping();
  });
}

async function main() {
  const nextBin = path.join(GO_DIR, "node_modules", ".bin", "next.cmd");
  const serverProc = spawn("cmd.exe", ["/c", nextBin, "start", "-p", "3003", "-H", "127.0.0.1"], {
    cwd: GO_DIR,
    stdio: ["ignore", "pipe", "pipe"],
  });

  let browser;
  const failures = [];
  const e2eResults = [];
  let vpChecks = 0;

  try {
    await waitForServer(BASE_URL);
    console.log("SmartPark Go server ready at", BASE_URL);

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

      await page.setViewportSize({ width: 390, height: 844 });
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
        const hasTech = /GO\s*\/\s*U\d+|\[MOCK_PROTOTYPE\]|\(U\d{2}\)/.test(txt);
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

    await page.setViewportSize({ width: 390, height: 844 });

    await runCase("E2E-GO-01 (Home A+ Touch Target >=44px & State Tabs)", async () => {
      await page.goto(`${BASE_URL}/`, { waitUntil: "domcontentloaded" });
      const btn = page.getByRole("button", { name: /Chế độ chữ lớn/i });
      const box = await btn.boundingBox();
      if (!box || box.width < 44 || box.height < 44) {
        throw new Error(`A+ button too small: ${box?.width}x${box?.height}`);
      }
      await btn.click();
      await page.getByRole("tab", { name: "Chưa có phiên gửi" }).click();
      const idleVisible = await page.getByText("Chưa có xe đang gửi").isVisible();
      if (!idleVisible) throw new Error("Idle state card not visible");
      return `A+=${Math.round(box.width)}x${Math.round(box.height)}px + Idle tab PASS`;
    });

    await runCase("E2E-GO-02 (SmartPass QR Refresh & Find My Car Note)", async () => {
      await page.goto(`${BASE_URL}/smartpass`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "Làm mới mã QR" }).click();
      const refreshed = await page.getByText("QR sẵn sàng #2").isVisible();
      if (!refreshed) throw new Error("QR did not refresh to #2");
      await page.getByRole("button", { name: "Lưu" }).click();
      const saved = await page.getByText("Đã lưu ghi chú ✓").isVisible();
      if (!saved) throw new Error("Find My Car note confirmation missing");
      return "QR refresh #2 + Find My Car note saved PASS";
    });

    await runCase("E2E-GO-03 (Offline Voucher All 4 States)", async () => {
      await page.goto(`${BASE_URL}/offline-voucher`, { waitUntil: "domcontentloaded" });
      const seen = [];
      for (const label of ["Không khả dụng", "Hết hạn", "Đã dùng", "Hợp lệ"]) {
        await page.getByRole("button", { name: label }).click();
        seen.push(await page.getByTestId("offline-badge").innerText());
      }
      if (seen.join("|") !== "Không khả dụng|Đã hết hạn|Đã sử dụng|Sẵn sàng dự phòng") {
        throw new Error(`Unexpected states: ${seen.join("|")}`);
      }
      return "All 4 offline voucher states PASS";
    });

    await runCase("E2E-GO-04 (Top-Up -> Wallet Balance -> Session Payment PAID != EXITED)", async () => {
      await page.goto(`${BASE_URL}/topup`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: /Xác nhận nạp/i }).click();
      await page.getByRole("link", { name: /Xem số dư ví/i }).click();
      await page.waitForURL(`${BASE_URL}/wallet`);
      const bal1 = await page.getByTestId("go-main-balance").innerText();
      if (!bal1.includes("445.000")) throw new Error(`Expected 445.000 balance after topup, got: ${bal1}`);
      await page.goto(`${BASE_URL}/payment`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: /Thanh toán 25\.000/i }).click();
      const paidAlert = await page.locator("main [role='alert']").first().innerText();
      if (!paidAlert.includes("tách biệt")) throw new Error(`Expected PAID != EXITED notice, got: ${paidAlert}`);
      return "Top-up (+100k -> 445k) + Session Payment (PAID != EXITED) PASS";
    });

    await runCase("E2E-GO-05 (Login Negative Validation & Redirect)", async () => {
      await page.goto(`${BASE_URL}/login`, { waitUntil: "domcontentloaded" });
      await page.getByLabel("Số điện thoại").fill("123");
      await page.getByRole("button", { name: "Đăng nhập SmartPark Go" }).click();
      const err = await page.locator("main [role='alert']").first().innerText();
      if (!err.includes("10 chữ số")) throw new Error(`Expected 10-digit phone error, got: ${err}`);
      await page.getByLabel("Số điện thoại").fill("0912345678");
      await page.getByRole("button", { name: "Đăng nhập SmartPark Go" }).click();
      await page.waitForURL(`${BASE_URL}/`);
      return "Phone validation + login redirect PASS";
    });

    console.log("\n=== SMARTPARK GO E2E SUMMARY ===");
    console.log(`Routes tested: ${ROUTES.length} | Viewport checks: ${vpChecks} | E2E cases: ${e2eResults.length}`);
    e2eResults.forEach((r) => console.log(`  [${r.status}] ${r.id}: ${r.detail}`));
    console.log(`Total failures: ${failures.length}`);
    if (failures.length > 0) failures.forEach((f) => console.error("  FAIL:", f));

    fs.writeFileSync(
      path.resolve(__dirname, "..", "Docs", "audit", "go-e2e-results.json"),
      JSON.stringify(
        {
          executed_at_utc: new Date().toISOString(),
          app: "@smartpark/go",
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
