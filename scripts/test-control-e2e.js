const { spawn, spawnSync } = require("child_process");
const path = require("path");
const fs = require("fs");
const http = require("http");
const { chromium } = require("@playwright/test");

const CONTROL_DIR = path.resolve(__dirname, "..", "Client", "apps", "control");
const BASE_URL = "http://127.0.0.1:3001";

const ROUTES = [
  "/",
  "/login",
  "/partners",
  "/lots",
  "/customers",
  "/staff",
  "/finance",
  "/payments",
  "/postpaid",
  "/support",
  "/marketing",
  "/monitoring",
  "/security",
  "/settings",
];

const VIEWPORTS = [
  { name: "1024x768", width: 1024, height: 768 },
  { name: "1280x800", width: 1280, height: 800 },
  { name: "1440x900", width: 1440, height: 900 },
  { name: "1920x1080", width: 1920, height: 1080 },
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
      if (Date.now() - start > timeoutMs) reject(new Error("Server start timeout"));
      else setTimeout(ping, 400);
    }
    ping();
  });
}

async function main() {
  const nextBin = path.join(CONTROL_DIR, "node_modules", ".bin", "next.cmd");
  const serverProc = spawn("cmd.exe", ["/c", nextBin, "start", "-p", "3001", "-H", "127.0.0.1"], {
    cwd: CONTROL_DIR,
    stdio: ["ignore", "pipe", "pipe"],
  });

  let browser;
  const failures = [];
  const e2eResults = [];
  let vpChecks = 0;

  try {
    await waitForServer(BASE_URL);
    console.log("SmartPark Control server ready at", BASE_URL);

    browser = await chromium.launch({ headless: true });
    const context = await browser.newContext();
    const page = await context.newPage();

    // 1. All 14 routes x 4 desktop viewports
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
        await page.waitForTimeout(50);
        const overflow = await page.evaluate(
          () => document.documentElement.scrollWidth - document.documentElement.clientWidth
        );
        vpChecks++;
        if (overflow > 1) {
          failures.push(`Horizontal overflow on ${route} @ ${vp.name}: +${overflow}px`);
        }
      }

      const a11y = await page.evaluate(() => {
        const bodyText = document.body.innerText || "";
        const hasTechSrsTag = /CONTROL\s*\/\s*S\d+|\[SANDBOX_D01\]|\[MOCK_PROTOTYPE\]|\bFR-M\d+-\d+\b|\bBR-V3-\d+\b/.test(bodyText);
        const inputs = Array.from(document.querySelectorAll("input:not([type='hidden']), select, textarea"));
        let unlabelled = 0;
        for (const el of inputs) {
          const id = el.getAttribute("id");
          const hasFor = id && document.querySelector(`label[for="${CSS.escape(id)}"]`);
          const inLabel = el.closest("label");
          const hasAria = el.getAttribute("aria-label") || el.getAttribute("aria-labelledby");
          if (!hasFor && !inLabel && !hasAria) unlabelled++;
        }
        return { unlabelled, hasTechSrsTag };
      });

      if (a11y.hasTechSrsTag) failures.push(`Unexpected technical SRS tag visible on ${route}`);
      if (a11y.unlabelled > 0) failures.push(`Unlabelled inputs on ${route}: ${a11y.unlabelled}`);
      if (pageErrors.length > 0) failures.push(`Page errors on ${route}: ${pageErrors.join("; ")}`);
      if (localHttpErrors.length > 0) failures.push(`Local HTTP errors on ${route}: ${localHttpErrors.join("; ")}`);

      page.off("pageerror", onErr);
      page.off("response", onResp);
    }

    // 2. Interactive E2E + RBAC + Negative Cases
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

    await runCase("E2E-CTL-01 (S01 Login & 2FA validation + S02 Export Modal)", async () => {
      await page.goto(`${BASE_URL}/login`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: /Đăng nhập Control/i }).click();
      const err1 = await page.locator("main [role='alert']").first().innerText();
      if (!err1.includes("6 ký tự")) throw new Error(`Expected short password error, got: ${err1}`);
      await page.getByPlaceholder("Nhập mật khẩu quản trị").fill("SmartPark@2026");
      await page.getByPlaceholder("Nhập 6 chữ số").fill("12");
      await page.getByRole("button", { name: /Đăng nhập Control/i }).click();
      const err2 = await page.locator("main [role='alert']").first().innerText();
      if (!err2.includes("6 chữ số")) throw new Error(`Expected 6-digit OTP error, got: ${err2}`);
      await page.getByPlaceholder("Nhập 6 chữ số").fill("482910");
      await page.getByRole("button", { name: /Đăng nhập Control/i }).click();
      await page.waitForURL(`${BASE_URL}/`);
      // Verify Stitch S02 lot filter tabs & Export Report modal
      await page.getByRole("tab", { name: "Cư dân" }).click();
      const tbl = await page.locator("table").innerText();
      if (!tbl.includes("An Phát") || tbl.includes("SmartPark Cầu Giấy")) {
        throw new Error("S02 Residential tab filter failed");
      }
      await page.getByRole("button", { name: /Xuất báo cáo ngày/i }).click();
      await page.getByRole("button", { name: "Tạo báo cáo" }).click();
      const expOk = await page.locator("main [role='alert']").first().innerText();
      if (!expOk.includes("Đã khởi tạo tệp báo cáo")) throw new Error("Export modal confirmation missing");
      return "S01 2FA validation + redirect + S02 tab filter + Export modal PASS";
    });

    await runCase("E2E-CTL-02 (S22/S23 Filter PAID_PENDING_EXIT & EmptyState)", async () => {
      await page.goto(`${BASE_URL}/lots`, { waitUntil: "domcontentloaded" });
      await page.getByLabel("Lọc theo trạng thái phiên gửi xe").selectOption("PAID_PENDING_EXIT");
      const text = await page.locator("table").innerText();
      if (!text.includes("29-B1 123.45") || text.includes("30H-109.22")) {
        throw new Error("Filter PAID_PENDING_EXIT did not isolate SES-901");
      }
      await page.getByPlaceholder("Lọc biển số / SmartID...").fill("ZZZ-NOT-FOUND");
      const emptyVisible = await page.getByText("Không tìm thấy phiên gửi xe phù hợp").isVisible();
      if (!emptyVisible) throw new Error("EmptyState not visible on no-match search");
      return "Filter PAID_PENDING_EXIT + EmptyState PASS";
    });

    await runCase("E2E-CTL-03 (S15 Postpaid RBAC 403 UX & Limit Update)", async () => {
      await page.goto(`${BASE_URL}/postpaid`, { waitUntil: "domcontentloaded" });
      await page.getByLabel("Chọn vai trò quản trị").selectOption("SYS_ACCOUNTANT");
      await page.getByRole("button", { name: "+100k hạn mức" }).first().click();
      const limitAfterDenied = await page.getByTestId("limit-SP-849201").innerText();
      if (!limitAfterDenied.includes("500.000")) throw new Error(`Limit changed under SYS_ACCOUNTANT: ${limitAfterDenied}`);
      await page.getByLabel("Chọn vai trò quản trị").selectOption("SYS_ADMIN");
      await page.getByRole("button", { name: "+100k hạn mức" }).first().click();
      const limitAfterAdmin = await page.getByTestId("limit-SP-849201").innerText();
      if (!limitAfterAdmin.includes("600.000")) throw new Error(`Expected 600.000 under SYS_ADMIN, got: ${limitAfterAdmin}`);
      return "SYS_ACCOUNTANT denied (500k unchanged) + SYS_ADMIN updated (600k) PASS";
    });

    await runCase("E2E-CTL-04 (S20 Suspend Partner -> S14 Audit Log)", async () => {
      await page.goto(`${BASE_URL}/partners`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "Tạm ngưng" }).first().click();
      await page.getByRole("button", { name: "Xác nhận tạm ngưng" }).click();
      await page.getByRole("link", { name: /Bảo mật và kiểm toán/i }).click();
      await page.waitForURL(`${BASE_URL}/security`);
      const auditText = await page.locator("table").innerText();
      if (!auditText.includes("Tạm ngưng đối tác")) throw new Error("Audit log S14 missing S20 entry");
      return "S20 suspend dialog + live S14 audit log entry PASS";
    });

    await runCase("E2E-CTL-05 (S47 Maintenance Mode RBAC Guard)", async () => {
      await page.goto(`${BASE_URL}/settings`, { waitUntil: "domcontentloaded" });
      await page.getByLabel("Chọn vai trò quản trị").selectOption("SYS_SUPPORT");
      await page.getByRole("button", { name: /Bật bảo trì khẩn cấp/i }).click();
      const denied = await page.locator("main [role='alert']").first().innerText();
      if (!denied.includes("Không có quyền")) throw new Error(`Expected permission denied under SYS_SUPPORT, got: ${denied}`);
      await page.getByLabel("Chọn vai trò quản trị").selectOption("SYS_ADMIN");
      await page.getByRole("button", { name: /Bật bảo trì khẩn cấp/i }).click();
      const activeText = await page.getByText("Đang bảo trì").isVisible();
      if (!activeText) throw new Error("Maintenance mode did not toggle under SYS_ADMIN");
      return "SYS_SUPPORT denied + SYS_ADMIN toggled S47 PASS";
    });

    await runCase("E2E-CTL-06 (S10 KYC Approval)", async () => {
      await page.goto(`${BASE_URL}/customers`, { waitUntil: "domcontentloaded" });
      await page.getByRole("button", { name: "Duyệt hồ sơ" }).first().click();
      const ok = await page.locator("main [role='alert']").first().innerText();
      if (!ok.includes("phê duyệt")) throw new Error(`Expected phê duyệt alert, got: ${ok}`);
      return "S10 KYC approval PASS";
    });

    console.log("\n=== SMARTPARK CONTROL E2E SUMMARY ===");
    console.log(`Routes tested: ${ROUTES.length} | Viewport checks: ${vpChecks} | E2E cases: ${e2eResults.length}`);
    e2eResults.forEach((r) => console.log(`  [${r.status}] ${r.id}: ${r.detail}`));
    console.log(`Total failures: ${failures.length}`);
    if (failures.length > 0) {
      failures.forEach((f) => console.error("  FAIL:", f));
      process.exitCode = 1;
    }

    fs.writeFileSync(
      path.resolve(__dirname, "..", "Docs", "audit", "control-e2e-results.json"),
      JSON.stringify(
        {
          executed_at_utc: new Date().toISOString(),
          app: "@smartpark/control",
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
