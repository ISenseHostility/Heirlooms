#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src.
 *
 *   node render.js            render everything
 *   node render.js header     render only outputs whose path contains "header"
 *
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');

const headers = [
  ['about', 'About', 'keepsake'],
  ['how-it-works', 'How it works', 'gear'],
  ['bonuses', 'Bonuses', 'star'],
  ['generations', 'Generations', 'frame'],
  ['installation', 'Installation', 'arrow'],
  ['supported-versions', 'Supported versions', 'shield'],
  ['faq', 'FAQ', 'question'],
  ['building', 'Building from source', 'hammer'],
  ['support', 'Support', 'bubble'],
];

const badges = [
  ['curseforge', 'platform', { platform: 'curseforge' }],
  ['github', 'platform', { platform: 'github' }],
  ['fabric', 'loader', { loader: 'fabric' }],
  ['forge', 'loader', { loader: 'forge' }],
  ['neoforge', 'loader', { loader: 'neoforge' }],
  ['license', 'license', { name: 'MIT' }],
  ['requires-fabric-api', 'requires', { name: 'Fabric API' }],
  ['lts-1.20.1', 'lts', { versions: '1.20.1' }],
  ['lts-1.21.1', 'lts', { versions: '1.21.1' }],
  ['lts-26.x', 'lts', { versions: '26.x' }],
];

// A job with `frames` becomes a GIF: the page is drawn once for every ?frame=, and every frame is shown `delay` ms.
const jobs = [
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.png' },
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.gif', frames: 24, delay: 100 },
  { page: 'icon.html', query: { scale: 8 }, out: '../common/src/main/resources/toolheirlooms.png' },
  { page: 'logo.html', out: 'logo.png' },
  { page: 'logo.html', out: 'logo.gif', frames: 24, delay: 100 },
  { page: 'banner.html', out: 'banner.png' },
  { page: 'banner.html', out: 'banner.gif', frames: 40, delay: 100 },
  { page: 'how-it-works.html', out: 'how-it-works.gif', frames: 16, delay: 160 },
  { page: 'generations.html', out: 'generations.gif', frames: 20, delay: 140 },
  { page: 'footer.html', out: 'footer.gif', frames: 8, delay: 180 },
  ...headers.flatMap(([file, title, icon]) => [
    { page: 'header.html', query: { title, icon }, out: `headers/${file}.png` },
    { page: 'header.html', query: { title, icon }, out: `headers/${file}.gif`, frames: 24, delay: 100 },
  ]),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.png` })),
];

/** Puts PNG frames into one looping GIF. Only what changed since the last frame is stored. */
function gif(frames, delay) {
  const { GIFEncoder, quantize, applyPalette } = require('gifenc');
  const { PNG } = require('pngjs');
  const pngs = frames.map((f) => PNG.sync.read(f));
  const { width, height } = pngs[0];
  const CLEAR = 255;
  // One palette for the whole loop, so that colours don't flicker. The last entry means "see-through".
  const all = new Uint8Array(pngs.reduce((n, p) => n + p.data.length, 0));
  pngs.reduce((at, p) => { all.set(p.data, at); return at + p.data.length; }, 0);
  const palette = quantize(all, 254);
  while (palette.length < 256) palette.push([0, 0, 0]);
  const enc = GIFEncoder();
  let last = null;
  pngs.forEach((p, k) => {
    const index = applyPalette(p.data, palette.slice(0, 255));
    const out = new Uint8Array(index);
    for (let i = 0; i < index.length; i++) if (p.data[i * 4 + 3] < 128 || (last && last[i] === index[i])) out[i] = CLEAR;
    enc.writeFrame(out, width, height, { palette: k === 0 ? palette : undefined, delay, transparent: true, transparentIndex: CLEAR, dispose: 1, repeat: 0 });
    last = index;
  });
  enc.finish();
  return Buffer.from(enc.bytes());
}

(async () => {
  const filter = process.argv[2];
  const todo = jobs.filter((j) => !filter || j.out.includes(filter));
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 2000, height: 1200 }, deviceScaleFactor: 1 });
  let failed = false;
  page.on('pageerror', (e) => { failed = true; console.error('page error:', e.message); });
  page.on('console', (m) => { if (m.type() === 'error') { failed = true; console.error('console:', m.text()); } });

  const shoot = async (job, query) => {
    const url = new URL('file://' + path.join(ROOT, 'src', job.page));
    for (const [k, v] of Object.entries(query)) url.searchParams.set(k, v);
    await page.goto(url.href);
    await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
    return page.locator('#art').screenshot({ omitBackground: true });
  };

  for (const job of todo) {
    let data;
    if (job.frames) {
      const shots = [];
      for (let frame = 0; frame < job.frames; frame++) shots.push(await shoot(job, { ...job.query, frame }));
      data = gif(shots, job.delay);
    } else {
      data = await shoot(job, job.query || {});
    }
    const out = path.resolve(ROOT, job.out);
    fs.mkdirSync(path.dirname(out), { recursive: true });
    fs.writeFileSync(out, data);
    console.log('rendered', path.relative(REPO, out));
  }
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
