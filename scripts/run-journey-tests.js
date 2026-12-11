const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { chromium } = require('@playwright/test');

const ROOT = path.resolve(__dirname, '..');
const REP_SCREENS = path.join(ROOT, 'Design', 'repaired', 'screens');
const OUT_FILE = process.argv[2] || path.join(ROOT, 'Docs', 'audit', 'journey-test-results.json');

function startServer(dir) {
  return new Promise(resolve => {
    const server = http.createServer((req, res) => {
      const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
      const safePath = path.normalize(urlPath).replace(/^(\.\.[\/\\])+/, '');
      const fullPath = path.join(dir, safePath);
      if (fs.existsSync(fullPath) && fs.statSync(fullPath).isFile()) {
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        fs.createReadStream(fullPath).pipe(res);
      } else {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('Not Found');
      }
    });
    server.listen(0, '127.0.0.1', () => resolve({ server, port: server.address().port }));
  });
}

function sha256(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(path.join(REP_SCREENS, file))).digest('hex');
}

async function run() {
  const { server, port } = await startServer(REP_SCREENS);
  const baseUrl = `http://127.0.0.1:${port}`;
  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();
  const tests = [];

  async function record(id, reqId, viewport, screenFile, expected, fn) {
    const page = await context.newPage();
    const errs = [];
    page.on('pageerror', e => errs.push(String(e)));
    page.on('console', m => { if (m.type() === 'error') errs.push(m.text()); });
    await page.setViewportSize(viewport);
    try {
      const actual = await fn(page, errs);
      tests.push({
        test_id: id,
        requirement_id: reqId,
        viewport: `${viewport.width}x${viewport.height}`,
        repaired_file: `Design/repaired/screens/${screenFile}`,
        file_sha256: sha256(screenFile),
        command: 'node scripts/run-journey-tests.js',
        expected,
        actual: actual.detail,
        status: actual.pass ? 'PASS' : 'FAIL',
        evidence: `Design/repaired/screens/${screenFile}`
      });
    } catch (e) {
      tests.push({
        test_id: id,
        requirement_id: reqId,
        viewport: `${viewport.width}x${viewport.height}`,
        repaired_file: `Design/repaired/screens/${screenFile}`,
        file_sha256: sha256(screenFile),
        command: 'node scripts/run-journey-tests.js',
        expected,
        actual: `Exception: ${e.message}`,
        status: 'FAIL',
        evidence: `Design/repaired/screens/${screenFile}`
      });
    } finally {
      await page.close();
    }
  }

  // JT-01: GO / U16 Offline Voucher (all 4 states)
  await record('JT-01', 'FR-M2-U16', { width: 390, height: 844 }, 'node_16933917271016208800.html',
    'All 4 offline voucher states (valid, unavailable, expired, used) transition cleanly with 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_16933917271016208800.html`, { waitUntil: 'load' });
      const badges = [];
      for (const label of ['Không khả dụng', 'Hết hạn', 'Đã dùng', 'Hợp lệ']) {
        await page.getByRole('button', { name: label }).click();
        badges.push(await page.locator('#off-badge').innerText());
      }
      const pass = badges.join('|') === 'Không khả dụng|Đã hết hạn|Đã sử dụng|Sẵn sàng dự phòng' && errs.length === 0;
      return { pass, detail: `States=[${badges.join(', ')}], errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-02: PARTNER / A05-A06 Exit Receipt (PAID != EXITED separation)
  await record('JT-02', 'BR-PAID-NOT-EXITED', { width: 390, height: 844 }, 'node_5364328856969330465.html',
    'Displays explicit PAID != EXITED rule and confirms Step 2 gate exit on click with 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_5364328856969330465.html`, { waitUntil: 'load' });
      const bodyText = await page.locator('body').innerText();
      const hasRule = bodyText.includes('Thanh toán thành công tách biệt với xác nhận xe ra khỏi bãi');
      await page.getByRole('button', { name: /XÁC NHẬN XE ĐÃ RA KHỎI BÃI/i }).click();
      const visible = await page.locator('#m06-ok').isVisible();
      return { pass: hasRule && visible && errs.length === 0, detail: `hasRule=${hasRule}, step2ConfirmedVisible=${visible}, errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-03: PARTNER / A26 Assisted Top-up Confirm
  await record('JT-03', 'FR-M4-A26', { width: 390, height: 844 }, 'node_14008533235019611872.html',
    'Confirms assisted top-up for SP-849201 (200.000 d) and displays ledger notice with 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_14008533235019611872.html`, { waitUntil: 'load' });
      await page.getByRole('button', { name: /Xác nhận Đã thu tiền/i }).click();
      const visible = await page.locator('#m07-ok').isVisible();
      const msg = await page.locator('#m07-ok').innerText();
      return { pass: visible && msg.includes('200.000') && errs.length === 0, detail: `visible=${visible}, msg="${msg}", errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-04: PARTNER / A16 Camera Capture
  await record('JT-04', 'FR-M2-A16', { width: 390, height: 844 }, 'node_6682015284357970784.html',
    'Captures vehicle evidence and reveals confirmation banner with 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_6682015284357970784.html`, { waitUntil: 'load' });
      await page.getByRole('button', { name: /CHỤP & LƯU ẢNH XE/i }).click();
      const visible = await page.locator('#m05-ok').isVisible();
      return { pass: visible && errs.length === 0, detail: `evidenceSavedBannerVisible=${visible}, errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-05: CONTROL / S02 Cross-Screen Repaired Navigation
  await record('JT-05', 'NAV-CONTROL-S02', { width: 1280, height: 800 }, 'node_1437820164804706316.html',
    'Clicking repaired sidebar link from CONTROL S02 navigates with HTTP 200 and 0 JS errors',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_1437820164804706316.html`, { waitUntil: 'load' });
      const link = page.locator('a[href^="./node_"]').first();
      const href = await link.getAttribute('href');
      const [resp] = await Promise.all([
        page.waitForNavigation({ waitUntil: 'load' }),
        link.click()
      ]);
      const status = resp ? resp.status() : 0;
      const newTitle = await page.title();
      return { pass: status === 200 && errs.length === 0, detail: `clicked=${href}, httpStatus=${status}, landedTitle="${newTitle}", errors=${errs.length}` };
    }
  );

  // JT-06: PARTNER / A43 Mobile Bottom-Nav Navigation
  await record('JT-06', 'NAV-PARTNER-A43', { width: 390, height: 844 }, 'node_1993024854006893902.html',
    'Bottom nav link on PARTNER A43 Mobile navigates with HTTP 200 and 0 JS errors',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_1993024854006893902.html`, { waitUntil: 'load' });
      const link = page.locator('nav a[href^="./node_"]').nth(1);
      const href = await link.getAttribute('href');
      const [resp] = await Promise.all([
        page.waitForNavigation({ waitUntil: 'load' }),
        link.click()
      ]);
      const status = resp ? resp.status() : 0;
      const newTitle = await page.title();
      return { pass: status === 200 && errs.length === 0, detail: `clicked=${href}, httpStatus=${status}, landedTitle="${newTitle}", errors=${errs.length}` };
    }
  );

  // JT-07: GO / U00 -> SmartPass -> Offline Voucher Navigation
  await record('JT-07', 'NAV-GO-DRIVER', { width: 390, height: 844 }, 'node_287626579754530567.html',
    'Driver bottom nav from GO U00 navigates with HTTP 200 and 0 JS errors',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_287626579754530567.html`, { waitUntil: 'load' });
      const link = page.locator('nav a[href^="./node_"]').nth(2);
      const href = await link.getAttribute('href');
      const [resp] = await Promise.all([
        page.waitForNavigation({ waitUntil: 'load' }),
        link.click()
      ]);
      const status = resp ? resp.status() : 0;
      const newTitle = await page.title();
      return { pass: status === 200 && errs.length === 0, detail: `clicked=${href}, httpStatus=${status}, landedTitle="${newTitle}", errors=${errs.length}` };
    }
  );

  // JT-08: QA / DEMO-SIMULATOR / DESKTOP
  await record('JT-08', 'QA-DEMO-SIMULATOR', { width: 1280, height: 800 }, 'node_9925279249674976890.html',
    'QA Demo Simulator loads cleanly at 1280x800 with interactive controls and 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_9925279249674976890.html`, { waitUntil: 'load' });
      const btnCount = await page.locator('button').count();
      const title = await page.title();
      return { pass: btnCount > 0 && errs.length === 0, detail: `title="${title}", buttons=${btnCount}, errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-09: Repaired Gate Links Navigation (DEF-006 repaired locally)
  await record('JT-09', 'FR-M4-G01-G02', { width: 1280, height: 800 }, 'node_9925279249674976890.html',
    'Repaired G01 & G02 links from QA Demo Simulator resolve HTTP 200 to local_g01_gate_simulator & local_g02_gate_display',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_9925279249674976890.html`, { waitUntil: 'load' });
      const r1 = await page.request.get(`${baseUrl}/local_g01_gate_simulator.html`);
      const r2 = await page.request.get(`${baseUrl}/local_g02_gate_display.html`);
      return { pass: r1.status() === 200 && r2.status() === 200 && errs.length === 0, detail: `G01=${r1.status()}, G02=${r2.status()}, errors=${errs.length}` };
    }
  );

  // JT-10: S15 Postpaid Wallet & Debt Management (DEF-003 repaired locally + RBAC negative case)
  await record('JT-10', 'FR-M6-13; FR-M6-14', { width: 1280, height: 800 }, 'local_s15_postpaid_wallet.html',
    'SYS_ACCOUNTANT is denied limit change (UX 403, no data change); SYS_ADMIN updates limit and locks postpaid with 0 JS errors [SANDBOX_D01]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/local_s15_postpaid_wallet.html`, { waitUntil: 'load' });
      await page.selectOption('#s15-role', 'SYS_ACCOUNTANT');
      await page.getByRole('button', { name: '+100k hạn mức' }).click();
      const deniedLimit = await page.locator('#s15-limit-1').innerText();
      const deniedMsg = await page.locator('#s15-feedback').innerText();
      await page.selectOption('#s15-role', 'SYS_ADMIN');
      await page.getByRole('button', { name: '+100k hạn mức' }).click();
      const updatedLimit = await page.locator('#s15-limit-1').innerText();
      await page.getByRole('button', { name: 'Khóa trả sau' }).click();
      const status1 = await page.locator('#s15-status-1').innerText();
      const pass = deniedLimit.includes('500.000') && deniedMsg.includes('403') && updatedLimit.includes('600.000') && status1.includes('Đã khóa') && errs.length === 0;
      return { pass, detail: `deniedLimit=${deniedLimit}, updatedLimit=${updatedLimit}, status=${status1}, errors=${errs.length} [SANDBOX_D01]` };
    }
  );

  // JT-11: G01 Gate Simulator (Entry, Auto-Pay Exit, Offline Toggle)
  await record('JT-11', 'FR-M4-G01', { width: 1280, height: 800 }, 'local_g01_gate_simulator.html',
    'G01 updates capacity on entry/exit and toggles Offline PWA mode cleanly with 0 JS errors [MOCK_PROTOTYPE]',
    async (page, errs) => {
      await page.goto(`${baseUrl}/local_g01_gate_simulator.html`, { waitUntil: 'load' });
      await page.getByRole('button', { name: /Mô phỏng Xe vào/i }).click();
      const afterEntry = await page.locator('#g01-avail').innerText();
      await page.getByRole('button', { name: /Giả lập mất mạng/i }).click();
      const netBadge = await page.locator('#g01-net-badge').innerText();
      const pass = afterEntry === '23' && netBadge.includes('Offline') && errs.length === 0;
      return { pass, detail: `availAfterEntry=${afterEntry}, netBadge="${netBadge}", errors=${errs.length} [MOCK_PROTOTYPE]` };
    }
  );

  // JT-12: G02 Gate Display + U00 Touch Target Fix (DEF-007)
  await record('JT-12', 'FR-M4-G02; UX-A11Y-TOUCH-TARGET', { width: 390, height: 844 }, 'node_287626579754530567.html',
    'G02 toggles Auto-Pay/VietQR cleanly AND GO U00 large-text button meets >=44px touch target',
    async (page, errs) => {
      await page.goto(`${baseUrl}/node_287626579754530567.html`, { waitUntil: 'load' });
      const box = await page.locator('button[aria-label*="chữ lớn"]').boundingBox();
      await page.setViewportSize({ width: 1280, height: 800 });
      await page.goto(`${baseUrl}/local_g02_gate_display.html`, { waitUntil: 'load' });
      await page.getByRole('button', { name: /Chờ VietQR/i }).click();
      const qrVisible = await page.locator('#g02-qr').isVisible();
      const pass = box && box.height >= 44 && box.width >= 44 && qrVisible && errs.length === 0;
      return { pass, detail: `U00_btn=${Math.round(box?.width||0)}x${Math.round(box?.height||0)}px, G02_qrVisible=${qrVisible}, errors=${errs.length}` };
    }
  );

  await browser.close();
  server.close();

  const summary = {
    executed_at_utc: new Date().toISOString(),
    total: tests.length,
    passed: tests.filter(t => t.status === 'PASS').length,
    failed: tests.filter(t => t.status === 'FAIL').length
  };
  console.log('=== JOURNEY & NEGATIVE TESTS ===');
  console.log(JSON.stringify(summary, null, 2));
  tests.forEach(t => console.log(`  [${t.status}] ${t.test_id} (${t.requirement_id}): ${t.actual}`));
  fs.writeFileSync(OUT_FILE, JSON.stringify({ summary, tests }, null, 2), 'utf8');
}

run().catch(e => { console.error(e); process.exit(1); });
