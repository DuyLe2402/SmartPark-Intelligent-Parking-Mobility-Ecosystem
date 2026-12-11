const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const BASE_SCREENS = path.join(ROOT, 'Design', 'baseline', 'screens');
const REP_SCREENS = path.join(ROOT, 'Design', 'repaired', 'screens');
const INV_CSV = path.join(ROOT, 'Docs', 'audit', 'screen-inventory.csv');

fs.mkdirSync(REP_SCREENS, { recursive: true });

function parseCsv(filePath) {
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

const inventory = parseCsv(INV_CSV);

// Collect all unique relative hrefs across baseline
const uniqueHrefs = new Set();
inventory.forEach(s => {
  const html = fs.readFileSync(path.join(BASE_SCREENS, `${s.screen_id}.html`), 'utf8');
  for (const m of html.matchAll(/href=["'](\.\.\/[^"'#?]+)(?:[#?][^"']*)?["']/gi)) {
    uniqueHrefs.add(m[1]);
  }
});

// Score each inventory screen against a relative href path
const explicitOverrides = {
  '../control-s22-sessions/ControlSessions.html': 'S21-S24-S50',
  '../control-accountant-finance/ControlAccountantFinance.html': 'ACCOUNTANT-SESSION',
  '../control-support-agent/ControlSupportAgent.html': 'SUPPORT-SESSION',
  '../control-c06-partner-directory/ControlPartnerDirectory.html': 'OWNER-DIRECTORY',
  '../partner-p01-facility-info/PartnerFacilityInfo.html': 'A02 / DESKTOP / FACILITY-INFO',
  '../partner-p02-gate-config/PartnerGateConfig.html': 'A02 / DESKTOP / GATE-CONFIG',
  '../partner-p03-employee-directory/PartnerEmployeeDirectory.html': 'A03 / DESKTOP / EMPLOYEE-DIRECTORY',
  '../partner-p04-employee-role/PartnerEmployeeRole.html': 'A03 / DESKTOP / EMPLOYEE-ROLE',
  '../partner-p05-session-detail/PartnerSessionDetail.html': 'A05 / DESKTOP / SESSION-DETAIL',
  '../partner-p09-vehicle-evidence/PartnerVehicleEvidence.html': 'A14-A16',
  '../partner-p18-room-detail/PartnerRoomDetail.html': 'A44 / DESKTOP / ROOM-DETAIL',
  '../partner-p19-resident-profile/PartnerResidentProfile.html': 'A45 / DESKTOP / RESIDENT-PROFILE',
  '../partner-p20-room-change-confirm/PartnerRoomChangeConfirm.html': 'A48 / DESKTOP / ROOM-CHANGE-CONFIRM',
  '../partner-m01-mobile-login/PartnerMobileLogin.html': 'A00 / MOBILE / LOGIN'
};

const localScreenOverrides = {
  '../gate-g01-simulator/GateSimulator.html': { target: 'local_g01_gate_simulator', title: 'PARTNER / G01 / DESKTOP / GATE-SIMULATOR', score: 100 },
  '../gate-g02-display/GateDisplay.html': { target: 'local_g02_gate_display', title: 'PARTNER / G02 / DESKTOP / GATE-DISPLAY', score: 100 }
};

function resolveHref(href) {
  if (localScreenOverrides[href]) return localScreenOverrides[href];
  if (explicitOverrides[href]) {
    const needle = explicitOverrides[href].toUpperCase();
    const match = inventory.find(s => s.stitch_title.toUpperCase().includes(needle));
    if (match) return { target: match.screen_id, title: match.stitch_title, score: 100 };
  }
  const lower = href.toLowerCase();
  const folder = lower.split('/')[1] || '';
  const file = (lower.split('/')[2] || '').replace(/\.html$/, '');

  // Determine portal
  let portal = null;
  if (folder.startsWith('control-')) portal = 'CONTROL';
  else if (folder.startsWith('partner-')) portal = 'PARTNER';
  else if (folder.startsWith('go-')) portal = 'GO';
  else if (folder.includes('qa') || folder.includes('demo') || file.includes('demo')) portal = 'QA';

  // Determine device hint
  const isMobile = folder.includes('mobile') || file.includes('mobile') || /partner-m\d+/.test(folder) || portal === 'GO';
  const isDesktop = folder.includes('desktop') || file.includes('desktop') || portal === 'CONTROL';

  // Extract SRS code from folder, e.g. control-s02-dashboard -> S02, partner-a43-mobile-home -> A43
  const codeMatch = folder.match(/-(s\d+|a\d+|u\d+)(?:-|$)/i);
  const code = codeMatch ? codeMatch[1].toUpperCase() : null;

  // Tokenize keywords from folder & filename
  const rawTokens = `${folder} ${file}`
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .toLowerCase()
    .split(/[^a-z0-9]+/)
    .filter(t => t.length >= 2 && !['control', 'partner', 'go', 'mobile', 'desktop', 'html', 'page'].includes(t));

  let best = null;
  let bestScore = -1;

  for (const s of inventory) {
    if (portal && s.module !== portal) continue;
    let score = 0;
    const titleU = s.stitch_title.toUpperCase();
    const titleL = s.stitch_title.toLowerCase();
    const mappedCodes = (s.srs_codes_mapped || '').split(';').filter(Boolean);

    // Exact code in title or mapped
    if (code) {
      if (titleU.includes(`/ ${code} /`)) score += 50;
      else if (mappedCodes.includes(code)) score += 35;
    }

    // Device match
    if (isMobile && s.device_type === 'MOBILE') score += 15;
    else if (isDesktop && s.device_type === 'DESKTOP') score += 15;
    else if (isMobile && s.device_type === 'DESKTOP') score -= 25;

    // Keyword overlap with stitch title & html title
    const hay = `${titleL} ${s.html_title.toLowerCase()}`;
    for (const tok of rawTokens) {
      if (hay.includes(tok)) score += 8;
    }

    // Specific helpful disambiguations
    if (folder.includes('mobile-home') && titleU.includes('A43 / MOBILE / OWNER')) score += 40;
    if (folder.includes('mobile-ops') && titleU.includes('A43 / MOBILE / OPS-TAB')) score += 40;
    if (folder.includes('mobile-customers') && titleU.includes('A43 / MOBILE / CUSTOMERS-TAB')) score += 40;
    if (folder.includes('mobile-finance') && titleU.includes('A43 / MOBILE / FINANCE-TAB')) score += 40;
    if (folder.includes('mobile-more') && titleU.includes('A43 / MOBILE / MORE-TAB')) score += 40;
    if (folder.includes('m03-active-vehicles') && titleU.includes('A43 / MOBILE / OPS-TAB')) score += 35;
    if (folder.includes('m04-session-detail') && titleU.includes('A05 / MOBILE / SESSION-DETAIL')) score += 50;
    if (folder.includes('m05-camera-capture') && titleU.includes('A16 / MOBILE / CAMERA-CAPTURE')) score += 50;
    if (folder.includes('m06-exit-receipt') && titleU.includes('A05-A06 / MOBILE / EXIT-RECEIPT')) score += 50;
    if (folder.includes('a07-exit') && titleU.includes('A05-A06 / MOBILE / VEHICLE-EXIT')) score += 50;
    if (folder.includes('a06-entry') && titleU.includes('A06 / MOBILE / VEHICLE-ENTRY')) score += 50;
    if (folder.includes('s02-dashboard') && titleU.includes('S02 / DESKTOP / DEFAULT')) score += 40;
    if (folder.includes('s01-auth') && titleU.includes('S01 / DESKTOP / DEFAULT')) score += 40;
    if (folder.includes('u00-home') && titleU.includes('U00 / MOBILE / DEFAULT')) score += 40;
    if (folder.includes('u29-smartpass') && titleU.includes('U29 / MOBILE / DEFAULT')) score += 40;

    if (score > bestScore) {
      bestScore = score;
      best = s;
    }
  }

  return bestScore >= 25 ? { target: best.screen_id, title: best.stitch_title, score: bestScore } : null;
}

const linkMapping = {};
const unmappedHrefs = [];
for (const href of uniqueHrefs) {
  const res = resolveHref(href);
  if (res) linkMapping[href] = res;
  else unmappedHrefs.push(href);
}

console.log(`Mapped relative hrefs: ${Object.keys(linkMapping).length}/${uniqueHrefs.size}`);
if (unmappedHrefs.length > 0) {
  console.log(`Unmapped hrefs (${unmappedHrefs.length}): ${unmappedHrefs.join(', ')}`);
}

// 7 Title mismatch fixes (DEF-004)
const titleFixes = new Map([
  ['node_12539072989588748815', 'GO / U01-U04 / MOBILE / AUTH-ONBOARDING — SmartPark V4.2'],
  ['node_9387575186195624183', 'GO / U05-U07 / MOBILE / DISCOVER — SmartPark V4.2'],
  ['node_4613376078170215109', 'GO / U18-U24 / MOBILE / BOOKING-CHECKOUT — SmartPark V4.2'],
  ['node_1481049108221868232', 'GO / U09-U12-U25-U28 / MOBILE / PASSES-VEHICLES — SmartPark V4.2'],
  ['node_15198865406317517445', 'CONTROL / S03-S04-S49 / DESKTOP / CONTRACTS-LOTS — SmartPark V4.2'],
  ['node_6150162496731308386', 'CONTROL / S28 / DESKTOP / EMPLOYEE-DIRECTORY — SmartPark V4.2'],
  ['node_7923814222049806530', 'CONTROL / S07-S31 / DESKTOP / TRANSACTION-DETAIL — SmartPark V4.2']
]);

let totalLinksRewritten = 0;
let totalLucideGuarded = 0;
let totalTitlesFixed = 0;

for (const s of inventory) {
  let html = fs.readFileSync(path.join(BASE_SCREENS, `${s.screen_id}.html`), 'utf8');

  // Fix DEF-001: rewrite mapped relative links (both HTML href="..." and JS string literals '../...html')
  html = html.replace(/(["'])(\.\.\/[a-z0-9_-]+\/[A-Za-z0-9_-]+\.html)([#?][^"']*)?\1/gi, (full, q, baseHref, suffix) => {
    const mapped = linkMapping[baseHref];
    if (mapped) {
      totalLinksRewritten++;
      return `${q}./${mapped.target}.html${suffix || ''}${q}`;
    }
    return full;
  });

  // Fix DEF-002: guard every unguarded lucide.createIcons() for offline resilience
  if (/(?<!window\.)lucide\.createIcons\(\)/.test(html)) {
    html = html.replace(/(?<!window\.)lucide\.createIcons\(\)/g, 'window.lucide && window.lucide.createIcons()');
    totalLucideGuarded++;
  }

  // Fix DEF-004: align mismatched <title>
  if (titleFixes.has(s.screen_id)) {
    html = html.replace(/<title>[^<]*<\/title>/i, `<title>${titleFixes.get(s.screen_id)}</title>`);
    totalTitlesFixed++;
  }

  // Fix DEF-007: ensure >=44px touch target on GO / U00 large-text toggle button
  if (s.screen_id === 'node_287626579754530567') {
    html = html.replace(
      'onclick="toggleLargeText(this)" aria-label="Chế độ chữ lớn cho người cao tuổi" class="px-sp-2 py-sp-1 rounded-md',
      'onclick="toggleLargeText(this)" aria-label="Chế độ chữ lớn cho người cao tuổi" class="min-h-[44px] min-w-[44px] px-sp-3 py-sp-2 rounded-md'
    );
  }

  fs.writeFileSync(path.join(REP_SCREENS, `${s.screen_id}.html`), html, 'utf8');
}

// Save link mapping record for traceability
fs.writeFileSync(path.join(ROOT, 'Design', 'repaired', 'repair-mapping.json'), JSON.stringify({
  generated_at_utc: new Date().toISOString(),
  baseline_preserved: true,
  stitch_sync_status: 'PENDING_HUMAN_APPROVAL',
  repairs_applied: {
    DEF_001_relative_links_rewritten: totalLinksRewritten,
    DEF_001_unique_targets_mapped: Object.keys(linkMapping).length,
    DEF_001_unique_targets_unmapped: unmappedHrefs.length,
    DEF_002_lucide_offline_guards: totalLucideGuarded,
    DEF_004_html_titles_aligned: totalTitlesFixed
  },
  unmapped_hrefs: unmappedHrefs,
  link_mapping: linkMapping
}, null, 2), 'utf8');

console.log(`Repaired ${inventory.length} screens in Design/repaired/screens/`);
console.log(`  DEF-001 links rewritten: ${totalLinksRewritten}`);
console.log(`  DEF-002 lucide guards added: ${totalLucideGuarded}`);
console.log(`  DEF-004 titles fixed: ${totalTitlesFixed}`);
