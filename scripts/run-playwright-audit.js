const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { chromium } = require('@playwright/test');

const MODE = process.argv[2] || 'baseline'; // 'baseline' or 'repaired'
const ROOT_DIR = path.resolve(__dirname, '..');
const SCREENS_DIR = path.join(ROOT_DIR, 'Design', MODE, 'screens');
const OUT_FILE = process.argv[3] || path.join(ROOT_DIR, 'Docs', 'audit', `playwright-${MODE}-raw.json`);
const INVENTORY_CSV = path.join(ROOT_DIR, 'Docs', 'audit', 'screen-inventory.csv');

function parseInventoryCsv(filePath) {
  const raw = fs.readFileSync(filePath, 'utf8').replace(/^\uFEFF/, '');
  const lines = raw.split(/\r?\n/).filter(Boolean);
  const headers = lines[0].split(',').map(s => s.replace(/^"|"$/g, ''));
  return lines.slice(1).map(line => {
    const vals = [];
    let cur = '', inQ = false;
    for (let i = 0; i < line.length; i++) {
      const ch = line[i];
      if (ch === '"' && line[i+1] === '"') { cur += '"'; i++; }
      else if (ch === '"') inQ = !inQ;
      else if (ch === ',' && !inQ) { vals.push(cur); cur = ''; }
      else cur += ch;
    }
    vals.push(cur);
    const obj = {};
    headers.forEach((h, idx) => obj[h] = vals[idx] || '');
    return obj;
  });
}

function getViewports(screen) {
  if (screen.device_type === 'MOBILE') {
    return [
      { name: 'mobile-360', width: 360, height: 800 },
      { name: 'mobile-390', width: 390, height: 844 },
      { name: 'mobile-430', width: 430, height: 932 }
    ];
  }
  if (screen.device_type === 'DESKTOP') {
    return [
      { name: 'desktop-1024', width: 1024, height: 768 },
      { name: 'desktop-1280', width: 1280, height: 800 },
      { name: 'desktop-1440', width: 1440, height: 900 },
      { name: 'desktop-1920', width: 1920, height: 1080 }
    ];
  }
  return [
    { name: 'board-1024', width: 1024, height: 768 },
    { name: 'board-1280', width: 1280, height: 800 }
  ];
}

function startServer(dir) {
  return new Promise((resolve) => {
    const server = http.createServer((req, res) => {
      const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
      const safePath = path.normalize(urlPath).replace(/^(\.\.[\/\\])+/, '');
      const fullPath = path.join(dir, safePath);
      if (fs.existsSync(fullPath) && fs.statSync(fullPath).isFile()) {
        const ext = path.extname(fullPath).toLowerCase();
        const mime = ext === '.html' ? 'text/html; charset=utf-8'
          : ext === '.js' ? 'application/javascript; charset=utf-8'
          : ext === '.css' ? 'text/css; charset=utf-8'
          : 'application/octet-stream';
        res.writeHead(200, { 'Content-Type': mime });
        fs.createReadStream(fullPath).pipe(res);
      } else {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('Not Found');
      }
    });
    server.listen(0, '127.0.0.1', () => {
      resolve({ server, port: server.address().port });
    });
  });
}

async function auditScreen(context, baseUrl, screen) {
  const filePath = path.join(SCREENS_DIR, `${screen.screen_id}.html`);
  if (!fs.existsSync(filePath)) {
    return { screen_id: screen.screen_id, error: 'FILE_MISSING', viewports: [] };
  }
  const sha256 = crypto.createHash('sha256').update(fs.readFileSync(filePath)).digest('hex');
  const viewports = getViewports(screen);
  const page = await context.newPage();

  const consoleErrors = [];
  const pageErrors = [];
  const failedLocal = [];
  const failedExternal = [];

  page.on('console', msg => {
    if (msg.type() === 'error') consoleErrors.push(msg.text());
  });
  page.on('pageerror', err => pageErrors.push(String(err)));
  page.on('requestfailed', req => {
    const u = req.url();
    if (u.startsWith(baseUrl)) failedLocal.push(`${u} (${req.failure()?.errorText || 'failed'})`);
    else failedExternal.push(`${u} (${req.failure()?.errorText || 'failed'})`);
  });
  page.on('response', res => {
    if (res.status() >= 400 && res.url().startsWith(baseUrl)) {
      failedLocal.push(`${res.status()} ${res.url()}`);
    }
  });

  // Load page once at first viewport, then resize for remaining viewports
  const vpResults = [];
  let a11y = null;

  await page.setViewportSize({ width: viewports[0].width, height: viewports[0].height });
  await page.goto(`${baseUrl}/${screen.screen_id}.html`, { waitUntil: 'networkidle', timeout: 15000 }).catch(async () => {
    await page.goto(`${baseUrl}/${screen.screen_id}.html`, { waitUntil: 'load', timeout: 15000 });
  });
  // Brief settle for Tailwind CDN JIT
  await page.waitForTimeout(250);

  for (let i = 0; i < viewports.length; i++) {
    const vp = viewports[i];
    if (i > 0) {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      await page.waitForTimeout(100);
    }
    const metrics = await page.evaluate(() => {
      const docEl = document.documentElement;
      const overflowPx = docEl.scrollWidth - docEl.clientWidth;
      return {
        scrollWidth: docEl.scrollWidth,
        clientWidth: docEl.clientWidth,
        overflowPx,
        hasOverflow: overflowPx > 1,
        tailwindLoaded: typeof window.tailwind !== 'undefined' && !!document.querySelector('style')
      };
    });
    vpResults.push({ viewport: vp.name, width: vp.width, height: vp.height, ...metrics });

    // Run A11y & DOM checks on primary viewport (index 1 for mobile 390 / desktop 1280, or 0)
    if (i === Math.min(1, viewports.length - 1)) {
      await page.keyboard.press('Tab').catch(() => {});
      a11y = await page.evaluate(() => {
        const inputs = Array.from(document.querySelectorAll('input:not([type="hidden"]), select, textarea'));
        let unlabelledInputs = 0;
        const unlabelledInputSamples = [];
        for (const el of inputs) {
          const id = el.getAttribute('id');
          const hasFor = id && document.querySelector(`label[for="${CSS.escape(id)}"]`);
          const inLabel = el.closest('label');
          const hasAria = el.getAttribute('aria-label') || el.getAttribute('aria-labelledby') || el.getAttribute('title');
          if (!hasFor && !inLabel && !hasAria) {
            unlabelledInputs++;
            if (unlabelledInputSamples.length < 3) {
              unlabelledInputSamples.push(el.outerHTML.slice(0, 120));
            }
          }
        }

        const interactives = Array.from(document.querySelectorAll('button, a[href]'));
        let emptyNameCount = 0;
        const emptyNameSamples = [];
        let smallTouchTargets = 0;
        for (const el of interactives) {
          const rect = el.getBoundingClientRect();
          if (rect.width === 0 || rect.height === 0) continue;
          const txt = (el.innerText || el.textContent || '').trim();
          const aria = el.getAttribute('aria-label') || el.getAttribute('aria-labelledby') || el.getAttribute('title');
          const imgAlt = el.querySelector('img[alt]')?.getAttribute('alt');
          if (!txt && !aria && !imgAlt) {
            emptyNameCount++;
            if (emptyNameSamples.length < 3) emptyNameSamples.push(el.outerHTML.slice(0, 120));
          }
          if (rect.height < 40 && rect.width < 40) smallTouchTargets++;
        }

        const links = Array.from(document.querySelectorAll('a[href]'));
        const relativeBrokenCandidates = links
          .map(a => a.getAttribute('href'))
          .filter(h => h && /^\.\.\//.test(h));

        const imgs = Array.from(document.querySelectorAll('img'));
        const missingAltImgs = imgs.filter(img => !img.hasAttribute('alt')).length;
        const brokenImgs = imgs.filter(img => !img.complete || img.naturalWidth === 0).length;

        // Duplicate IDs
        const idCounts = {};
        document.querySelectorAll('[id]').forEach(el => {
          idCounts[el.id] = (idCounts[el.id] || 0) + 1;
        });
        const duplicateIds = Object.entries(idCounts).filter(([, c]) => c > 1).map(([k]) => k);

        const activeTag = document.activeElement ? document.activeElement.tagName : 'NONE';

        return {
          totalInputs: inputs.length,
          unlabelledInputs,
          unlabelledInputSamples,
          totalInteractives: interactives.length,
          emptyNameCount,
          emptyNameSamples,
          smallTouchTargets,
          relativeBrokenLinkCount: relativeBrokenCandidates.length,
          missingAltImgs,
          brokenImgs,
          duplicateIds,
          keyboardFocusActiveTag: activeTag
        };
      });
    }
  }

  await page.close();
  return {
    screen_id: screen.screen_id,
    module: screen.module,
    stitch_title: screen.stitch_title,
    device_type: screen.device_type,
    sha256,
    viewports: vpResults,
    a11y,
    consoleErrors,
    pageErrors,
    failedLocal,
    failedExternalCount: failedExternal.length
  };
}

async function run() {
  const screens = parseInventoryCsv(INVENTORY_CSV);
  const { server, port } = await startServer(SCREENS_DIR);
  const baseUrl = `http://127.0.0.1:${port}`;
  console.log(`[${MODE}] Serving ${SCREENS_DIR} at ${baseUrl} (${screens.length} screens)`);

  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();

  const results = [];
  const CONCURRENCY = 6;
  for (let i = 0; i < screens.length; i += CONCURRENCY) {
    const batch = screens.slice(i, i + CONCURRENCY);
    const batchRes = await Promise.all(batch.map(s => auditScreen(context, baseUrl, s)));
    results.push(...batchRes);
    if ((i + CONCURRENCY) % 30 === 0 || i + CONCURRENCY >= screens.length) {
      console.log(`Progress: ${Math.min(i + CONCURRENCY, screens.length)}/${screens.length}`);
    }
  }

  await browser.close();
  server.close();

  // Summarize
  let totalVpChecks = 0, overflowVpChecks = 0;
  let screensWithOverflow = 0, screensWithConsoleErr = 0, screensWithPageErr = 0;
  let screensWithUnlabelledInputs = 0, totalUnlabelledInputs = 0;
  let screensWithEmptyNames = 0, totalEmptyNames = 0;
  let screensWithDupIds = 0, screensWithBrokenRelLinks = 0, totalBrokenRelLinks = 0;
  let screensWithExternalFail = 0, tailwindLoadedCount = 0;

  results.forEach(r => {
    const hasOv = r.viewports.some(v => v.hasOverflow);
    if (hasOv) screensWithOverflow++;
    r.viewports.forEach(v => {
      totalVpChecks++;
      if (v.hasOverflow) overflowVpChecks++;
    });
    if (r.viewports[0]?.tailwindLoaded) tailwindLoadedCount++;
    if (r.consoleErrors.length > 0) screensWithConsoleErr++;
    if (r.pageErrors.length > 0) screensWithPageErr++;
    if (r.failedExternalCount > 0) screensWithExternalFail++;
    if (r.a11y) {
      if (r.a11y.unlabelledInputs > 0) { screensWithUnlabelledInputs++; totalUnlabelledInputs += r.a11y.unlabelledInputs; }
      if (r.a11y.emptyNameCount > 0) { screensWithEmptyNames++; totalEmptyNames += r.a11y.emptyNameCount; }
      if (r.a11y.duplicateIds.length > 0) screensWithDupIds++;
      if (r.a11y.relativeBrokenLinkCount > 0) { screensWithBrokenRelLinks++; totalBrokenRelLinks += r.a11y.relativeBrokenLinkCount; }
    }
  });

  const summary = {
    mode: MODE,
    executed_at_utc: new Date().toISOString(),
    total_screens: results.length,
    total_viewport_checks: totalVpChecks,
    tailwind_loaded_screens: tailwindLoadedCount,
    external_network_failures_screens: screensWithExternalFail,
    overflow_viewport_checks: overflowVpChecks,
    screens_with_overflow: screensWithOverflow,
    screens_with_console_errors: screensWithConsoleErr,
    screens_with_page_errors: screensWithPageErr,
    screens_with_unlabelled_inputs: screensWithUnlabelledInputs,
    total_unlabelled_inputs: totalUnlabelledInputs,
    screens_with_empty_accessible_names: screensWithEmptyNames,
    total_empty_accessible_names: totalEmptyNames,
    screens_with_duplicate_ids: screensWithDupIds,
    screens_with_broken_relative_links: screensWithBrokenRelLinks,
    total_broken_relative_links: totalBrokenRelLinks
  };

  console.log('\n=== PLAYWRIGHT AUDIT SUMMARY ===');
  console.log(JSON.stringify(summary, null, 2));

  fs.mkdirSync(path.dirname(OUT_FILE), { recursive: true });
  fs.writeFileSync(OUT_FILE, JSON.stringify({ summary, results }, null, 2), 'utf8');
  console.log(`Saved raw results to ${OUT_FILE}`);
}

run().catch(err => { console.error(err); process.exit(1); });
