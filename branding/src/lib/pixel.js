/*
 * Heirlooms: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator.
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#0b0f0c',        // outlines

    // Bottle green: the wallpaper of an old house, after dark.
    w0: '#0a1712',
    w1: '#0f231b',
    w2: '#163428',
    w3: '#1f4837',
    w4: '#2a5f48',
    w5: '#3b7c5e',
    w6: '#5a9d7a',
    w7: '#93c7a6',

    // The ribbon around every keepsake.
    r0: '#4f0f16',
    r1: '#7a181e',
    r2: '#b2282c',
    r3: '#de544e',
    r4: '#ff9a86',

    // Old gold.
    brass: '#d9a336',
    brassLight: '#fad65c',
    brassPale: '#fff3bd',
    brassDark: '#a0701f',
    brassDeep: '#5f3f12',

    white: '#ffffff',
    cream: '#f6e7c4',
    creamLight: '#fffaea',
    creamDim: '#dfc79b',
    creamDark: '#b09167',
    creamDeep: '#74593a',

    green: '#6fbf62',
    greenLight: '#b0ec9a',
    greenDark: '#3f8a45',

    // Deep stone.
    a0: '#1f2227',
    a1: '#34383f',
    a2: '#4b5058',
    a3: '#666c75',
    a4: '#878d95',
    a5: '#b0b5ba',

    // Walnut.
    wood: '#7d4d2b',
    woodLight: '#a8713f',
    woodPale: '#d3a064',
    woodDark: '#553220',
    woodDeep: '#321c13',
  };

  /** What tools are made of. */
  const TIERS = {
    wood: { fill: '#a9793f', light: '#d6a768', dark: '#6f4a22' },
    stone: { fill: '#8b9095', light: '#bcc1c4', dark: '#575c62' },
    iron: { fill: '#cdd2d6', light: '#ffffff', dark: '#868d95' },
    gold: { fill: '#f2c744', light: '#fff0a0', dark: '#b27f1e' },
    diamond: { fill: '#4fe0cf', light: '#c9fff6', dark: '#1d8f8e' },
    netherite: { fill: '#5a525c', light: '#8d8391', dark: '#332d36' },
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i, y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  /** Draws a sprite onto its own canvas, scaled by `s`. */
  function spriteCanvas(spr, s) {
    const c = canvas(spr.w, spr.h);
    draw(c.getContext('2d'), spr, 0, 0);
    return scaled(c, s);
  }

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** A band of light that crosses a sprite once while `t` goes from 0 to 1. Outlines stay dark. */
  function glint(spr, t) {
    const at = Math.round(t * 1.8 * (spr.w + spr.h)) - 3;
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => {
      const d = x + y - at;
      return c && c !== C.ink && at > 0 && d >= 0 && d < 4 ? mix(c, C.white, d === 0 || d === 3 ? 0.3 : 0.6) : c;
    })) };
  }

  /** Mixes two hex colours: 0 is all `a`, 1 is all `b`. */
  function mix(a, b, t) {
    return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t)
      .toString(16).padStart(2, '0')).join('');
  }

  /** Reads back what is drawn: at(x, y) gives the colour there. */
  function reader(ctx, w, h) {
    const d = ctx.getImageData(0, 0, w, h).data;
    return (x, y) => '#' + [0, 1, 2].map((k) => d[(y * w + x) * 4 + k].toString(16).padStart(2, '0')).join('');
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  S.star = () => mask([
    '....#....',
    '....#....',
    '...###...',
    '..#####..',
    '#########',
    '..#####..',
    '...###...',
    '....#....',
    '....#....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  S.arrow = () => mask([
    '..#####..',
    '..#####..',
    '..#####..',
    '..#####..',
    '#########',
    '.#######.',
    '..#####..',
    '...###...',
    '....#....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  S.tray = () => mask([
    '#.........#',
    '#.........#',
    '###########',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.next = () => mask([
    '....#...',
    '....##..',
    '#######.',
    '########',
    '#######.',
    '....##..',
    '....#...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.question = () => mask([
    '.#####.',
    '###.###',
    '##...##',
    '....###',
    '...###.',
    '..###..',
    '..##...',
    '.......',
    '..##...',
    '..##...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  /** A gear. `turned` is in teeth: 1 looks the same as 0. */
  S.gear = (d = 13, turned = 0) => {
    const c = d / 2;
    const inside = (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c;
      const r = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) + Math.PI / 8 - turned * Math.PI / 4;
      const tooth = ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5;
      if (r < d * 0.16) return false;
      return r <= d * 0.36 || (r <= d * 0.5 && tooth);
    };
    return bevel(d, d, inside, { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });
  };

  /** A speech bubble with up to three dots `typed` in it. */
  S.bubble = (typed = 3) => {
    const inside = (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      const inRect = (X >= 1 && X <= 14 && Y >= 0 && Y <= 9) && !(
        (X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8));
      const tail = Y > 9 && Y <= 12 && X >= 3 && X <= 3 + (12 - Y) * 1.4 + 0.5;
      return inRect || tail;
    };
    const dots = [[4, 4], [5, 4], [7, 4], [8, 4], [10, 4], [11, 4], [4, 5], [5, 5], [7, 5], [8, 5], [10, 5], [11, 5]].filter(([x]) => x < 4 + typed * 3);
    return bevel(15, 12, inside, {
      fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink,
      paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.w3 : null),
    });
  };

  S.hammer = () => {
    const head = mask([
      '.##########.',
      '############',
      '############',
      '.##########.',
    ], { fill: C.a3, light: '#a1958a', dark: C.a1, outline: C.ink });
    const handle = mask(['##', '##', '##', '##', '##', '##', '##', '##'],
      { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  S.shield = () => mask([
    '.#########.',
    '###########',
    '#######..##',
    '##..##..###',
    '###....####',
    '####..#####',
    '###########',
    '.#########.',
    '..#######..',
    '...#####...',
    '....###....',
    '.....#.....',
  ], { fill: C.brass, light: C.brassLight, dark: C.brassDark, outline: C.ink });

  S.craftingTable = () => sprite([
    'oooooooooooooooo',
    'oTtTtTtTTtTtTtTo',
    'otDtttDttttDtttO',
    'oTDDDDDDDDDDDDTo',
    'otttDtttDtttDtto',
    'oDDDDDDDDDDDDDDo',
    'oWwwwwwwWwwwwwwo',
    'oWwsswwwWwwhhwwo',
    'oWwsSswwWwwhHwwo',
    'oWwwsSswWwwlhwwo',
    'oWwwwsSwWwwlwwwo',
    'oWwwwwswWwwlwwwo',
    'oWwwwwwwWwwlwwwo',
    'oWwwwwwwWwwwwwwo',
    'oWWWWWWWWWWWWWWo',
    'oooooooooooooooo',
  ], {
    o: C.ink, O: C.ink, T: '#d8a86a', t: '#c08550', D: C.woodDark,
    W: C.woodDark, w: C.wood, s: C.a3, S: '#b8aea2', h: C.a2, H: C.a3, l: C.woodLight,
  });
  /** A shield with a tick: versions that are looked after. */

  /** The item from the game, with the same pixels. */
  S.keepsake = () => sprite([
    '...........a....',
    '..........aba.a.',
    '..........acaaba',
    '.........abcbca.',
    '........abcdda..',
    '.......aefcda...',
    '......aegefa....',
    '.....afgfeaa....',
    '....acfefafea...',
    '...abcdeaaefha..',
    '..abcdia..ahjja.',
    '.abcdia...ahjha.',
    '.acdia.....aaa..',
    '.aiia...........',
    '..aa............',
  ], { a: C.ink, b: '#c39a52', c: '#94703a', d: '#684e1e', e: C.r1, f: C.r2, g: C.r3, h: '#c49228', i: '#493615', j: C.brassLight });

  // ------------------------------------------------------------------ tools
  /**
   * A tool, turned by any angle (0 is upright, clockwise). It's drawn from its
   * shape and not from a turned picture, so the pixels stay clean.
   *   kind    pickaxe, axe, shovel, hoe or sword
   *   tier    a key of TIERS
   *   size    1 is about 26 pixels long
   *   ribbon  whether it is an heirloom
   * The sprite's `px` and `py` say where the end of its handle is.
   */
  function tool(opts = {}) {
    const { kind = 'pickaxe', tier = 'iron', angle = 0, size = 1, ribbon = false, broken = false } = opts;
    const cos = Math.cos(angle), sin = Math.sin(angle), R = Math.ceil(27 * size);
    const material = (u, v) => {
      // u goes across the handle, v along it: 0 is the end you hold, the head is at the top
      const a = Math.abs(u);
      if (kind === 'sword') {
        if (v >= 0 && v <= 1.6 && a <= 1.6) return 'g';
        if (v > 1.6 && v <= 6 && a <= 1) return ribbon && v > 2.8 && v < 5 ? 'r' : 'h';
        if (v > 6 && v <= 8 && a <= 4.2) return 'g';
        if (v > 8 && v <= 24 && a <= Math.min(1.9, (25 - v) * 0.8)) return a < 0.45 ? 's' : 'm';
        return null;
      }
      const top = broken ? 13 : 23;
      if (!broken) {
        if (kind === 'pickaxe') {
          const mid = 22.4 - (u * u) / 20, half = 2.1 - (a / 11.5) * 1.35;
          if (a <= 11.5 && Math.abs(v - mid) <= half) return 'm';
        } else if (kind === 'axe') {
          const reach = 3.4 + Math.max(0, -u - 1.4) * 0.42;
          if (u <= 2.4 && u >= -8.2 && Math.abs(v - 18.9) <= (u > -1.4 ? 2.6 : reach)) return 'm';
        } else if (kind === 'shovel') {
          if (v > 15.5 && v <= 25 && a <= Math.min(3.7, (25.6 - v) * 1.4 + 0.5)) return a < 0.5 && v < 22 ? 's' : 'm';
        } else if (kind === 'hoe') {
          if (Math.abs(v - 22) <= 1.5 && u <= 2.2 && u >= -8.6) return 'm';
          if (u >= -8.6 && u <= -5.9 && v <= 22 && v >= 18.4) return 'm';
        }
      }
      if (v >= 0 && v <= top + (broken ? Math.round(Math.sin(u * 3.1)) : 0) && a <= 1.15) {
        if (ribbon && v >= 10.6 && v <= 14) return 'r';
        return v < 1.4 ? 'e' : 'h';
      }
      if (ribbon && v >= 6.8 && v < 11.4 && (Math.abs(u - 2.3 - (11.4 - v) * 0.35) <= 0.62)) return 'r';
      return null;
    };
    const rows = [];
    for (let y = -R; y <= R; y++) {
      let row = '';
      for (let x = -R; x <= R; x++) row += material((x * cos + y * sin) / size, (x * sin - y * cos) / size) || '.';
      rows.push(row);
    }
    const m = TIERS[tier];
    const spr = shaded(rows, {
      m, s: { fill: m.light },
      h: { fill: '#8a5c33', light: '#b98450', dark: '#5a371d' },
      e: { fill: '#5a371d', light: '#7a4d29', dark: '#3d2413' },
      g: { fill: C.brass, light: C.brassLight, dark: C.brassDark },
      r: { fill: C.r2, light: C.r3, dark: C.r1 },
    }, { flat: 's' });
    spr.px = R + 1; spr.py = R + 1;
    return spr;
  }

  /** Draws a tool with the end of its handle at (x, y). */
  function drawTool(ctx, x, y, opts, more) {
    const t = tool(opts);
    draw(ctx, t, Math.round(x) - t.px, Math.round(y) - t.py, more);
  }

  /** The spot `v` pixels up the handle of a tool that is held at (x, y). */
  const along = (x, y, angle, v) => [x + Math.sin(angle) * v, y - Math.cos(angle) * v];

  // -------------------------------------------------------------- the house
  /** Striped wallpaper with a little ornament that repeats. */
  function wallpaper(ctx, inside) {
    const at = reader(ctx, ctx.canvas.width, ctx.canvas.height);
    const MOTIF = ['...#...', '..###..', '.#.#.#.', '##.#.##', '.#.#.#.', '..###..', '...#...'];
    for (let y = 0; y < ctx.canvas.height; y++) for (let x = 0; x < ctx.canvas.width; x++) {
      if (!inside(x, y)) continue;
      const col = Math.floor(x / 14), X = x % 14, Y = (y + (col % 2) * 9) % 18;
      if (X === 0) px(ctx, x, y, mix(at(x, y), C.w0, 0.35));
      else if (X === 1) px(ctx, x, y, mix(at(x, y), C.w7, 0.08));
      else if (X >= 4 && X < 11 && Y >= 5 && Y < 12 && MOTIF[Y - 5][X - 4] === '#') px(ctx, x, y, mix(at(x, y), C.w7, 0.13));
    }
  }

  /** Walnut panelling from y0 down to y1, with a rail on top. */
  function panelling(ctx, w, y0, y1, inside, lit = () => 0) {
    for (let y = y0; y < y1; y++) for (let x = 0; x < w; x++) {
      if (!inside(x, y)) continue;
      const X = x % 24, k = y - y0;
      let c = '#43271a';
      if (k === 0) c = C.woodPale; else if (k === 1) c = C.wood; else if (k === 2) c = C.woodDeep;
      else if (X === 3 || X === 21 || k === 5 || y === y1 - 3) c = X > 3 && X < 21 || k > 5 && y < y1 - 3 ? (X === 21 || y === y1 - 3 ? '#5d3823' : C.woodDeep) : '#43271a';
      else if (X > 3 && X < 21 && k > 5 && y < y1 - 3) c = '#4c2d1d';
      const l = lit(x, y);
      px(ctx, x, y, l ? mix(c, '#f0a84a', l) : c);
    }
  }

  /** A floor of walnut boards. */
  function floor(ctx, w, y0, h, inside, lit = () => 0) {
    for (let y = y0; y < h; y++) for (let x = 0; x < w; x++) {
      if (!inside(x, y)) continue;
      const k = y - y0;
      const c = k === 0 ? C.woodLight : k % 4 === 0 ? C.woodDeep : (x * 3 + (Math.floor(k / 4) % 2) * 40) % 93 < 3 ? C.woodDeep : C.woodDark;
      const l = lit(x, y);
      px(ctx, x, y, l ? mix(c, '#f0a84a', l) : c);
    }
  }

  /** A gilded picture frame with `paint(ctx, x, y, w, h)` for what is in it. */
  function picture(ctx, x, y, w, h, paint) {
    rect(ctx, x - 1, y - 1, w + 2, h + 3, C.ink);
    rect(ctx, x, y, w, h, C.brass);
    rect(ctx, x, y, w, 1, C.brassPale); rect(ctx, x, y, 1, h, C.brassLight);
    rect(ctx, x, y + h - 1, w, 1, C.brassDark); rect(ctx, x + w - 1, y, 1, h, C.brassDark);
    [[x, y], [x + w - 2, y], [x, y + h - 2], [x + w - 2, y + h - 2]].forEach(([a, b]) => { rect(ctx, a, b, 2, 2, C.brassLight); px(ctx, a + 1, b + 1, C.brassDark); });
    rect(ctx, x + 2, y + 2, w - 4, h - 4, C.brassDeep);
    const c = canvas(w - 6, h - 6), i = c.getContext('2d', { willReadFrequently: true });
    vGradient(i, 0, 0, w - 6, h - 6, ['#4a2f27', '#6b4630', '#8a6340']);
    paint(i, w - 6, h - 6);
    ctx.drawImage(c, x + 3, y + 3);
  }

  /** The portrait of a tool, hung like in Minecraft: head up, to the right. */
  function portrait(ctx, x, y, w, h, opts) {
    picture(ctx, x, y, w, h, (c, W, H) => {
      const size = opts.size || (Math.min(W, H) - 2) / 24, a = opts.angle === undefined ? Math.PI / 4 : opts.angle;
      const [ox, oy] = along(0, 0, a, 12.4 * size);
      drawTool(c, W / 2 - ox - 0.5, H / 2 - oy - 0.5, { ...opts, size, angle: a });
    });
  }

  const FLAMES = [
    ['..#..', '..#..', '.###.', '.###.', '#####', '#####', '.###.'],
    ['...#.', '..##.', '..##.', '.###.', '####.', '#####', '.###.'],
    ['.....', '..#..', '.###.', '.###.', '.####', '#####', '.###.'],
    ['.#...', '.##..', '.##..', '.###.', '.####', '#####', '.###.'],
  ];
  /** A candle in a brass holder, standing on y. `frame` makes it flicker. */
  function candle(ctx, x, y, high, frame = 0) {
    rect(ctx, x - 1, y - high, 5, high, C.ink);
    rect(ctx, x, y - high, 3, high - 2, C.cream); rect(ctx, x + 2, y - high, 1, high - 2, C.creamDark); rect(ctx, x, y - high, 1, 2, C.creamLight);
    rect(ctx, x - 3, y - 3, 9, 3, C.ink); rect(ctx, x - 2, y - 2, 7, 1, C.brassLight); rect(ctx, x - 1, y - 1, 5, 1, C.brassDark);
    px(ctx, x + 1, y - high - 1, C.ink);
    const f = FLAMES[frame % 4];
    f.forEach((row, j) => [...row].forEach((ch, i) => {
      if (ch !== '#') return;
      const core = j >= 4 && i > 0 && i < 4 && row[i - 1] === '#' && row[i + 1] === '#';
      px(ctx, x - 1 + i, y - high - 8 + j, core ? C.creamLight : j < 3 ? '#f08a2c' : C.brassLight);
    }));
  }

  /** A four-pointed sparkle; `s` is 0 (a dot) to 3 (big). */
  function sparkle(ctx, x, y, s, inside, col = [C.brassPale, C.brassLight, C.brass]) {
    const put = (a, b, c) => { if (!inside || inside(a, b)) px(ctx, a, b, c); };
    put(x, y, col[0]);
    for (let k = 1; k <= s; k++) [[k, 0], [-k, 0], [0, k], [0, -k]].forEach(([a, b]) => put(x + a, y + b, k === s && s > 1 ? col[2] : col[1]));
  }

  /** A block of deep stone with a bit of ore. `crack` goes from 0 to 1. */
  function block(ctx, x, y, s, crack = 0, seed = 5) {
    rect(ctx, x - 1, y - 1, s + 2, s + 2, C.ink);
    const r = rng(seed);
    const shades = [C.a1, C.a1, C.a2, C.a2, C.a2, C.a3];
    for (let j = 0; j < s; j++) {
      let c = shades[Math.floor(r() * 6)], left = 0;
      for (let i = 0; i < s; i++) {
        if (left-- <= 0) { c = shades[Math.floor(r() * 6)]; left = 1 + Math.floor(r() * 4); }
        px(ctx, x + i, y + j, c);
      }
    }
    rect(ctx, x, y, s, 1, C.a4); rect(ctx, x, y, 1, s, C.a3); rect(ctx, x, y + s - 1, s, 1, C.a0); rect(ctx, x + s - 1, y, 1, s, C.a0);
    [[4, 5], [5, 5], [4, 6], [5, 4], [s - 6, 8], [s - 5, 8], [s - 6, 9], [6, s - 6], [7, s - 6], [7, s - 5], [s - 7, s - 4], [s - 6, s - 4]]
      .forEach(([a, b], k) => px(ctx, x + a, y + b, k % 3 ? '#e2b23f' : '#fff0a0'));
    // Cracks grow from the left side, where the tool hits.
    const paths = [[[0, 5], [1, 5], [2, 6], [3, 6], [4, 7], [5, 8], [6, 8], [7, 9], [8, 11], [9, 12], [10, 12], [11, 14], [12, 15]],
      [[1, 4], [2, 3], [4, 3], [5, 2], [7, 3], [9, 3], [10, 4], [12, 5], [13, 5], [14, 6], [16, 6]], [[2, 7], [2, 9], [3, 11], [2, 12], [3, 14], [4, 16]],
      [[7, 9], [9, 8], [10, 8], [12, 9], [13, 10], [15, 10], [16, 11]]];
    paths.forEach((p) => p.slice(0, Math.round(p.length * crack)).forEach(([a, b]) => { if (a < s && b < s) { px(ctx, x + a, y + b, C.ink); if (a + 1 < s) px(ctx, x + a + 1, y + b, C.a0); } }));
  }

  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }

  /** The 32 x 32 mod icon: a keepsake in a gilded frame. `now` goes from 0 to 23, and 0 is the icon that stands still. */
  function icon(now = 0) {
    const W = 32, H = 32, sub = canvas(W, H);
    const c = sub.getContext('2d', { willReadFrequently: true });
    rect(c, 0, 0, W, H, C.ink);
    const inside = frame(c, W, H, 4, C.ink, null);
    const ring = (n) => (x, y) => inside(x - n, y) && inside(x + n, y) && inside(x, y - n) && inside(x, y + n) && x >= n && y >= n && x < W - n && y < H - n
      && inside(x - n + 1, y - n + 1) && inside(x + n - 1, y - n + 1) && inside(x - n + 1, y + n - 1) && inside(x + n - 1, y + n - 1);
    const gold = ring(1), hole = ring(4), pic = ring(5);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!gold(x, y)) continue;
      const outer = !gold(x - 1, y) || !gold(x, y - 1), outerDark = !gold(x + 1, y) || !gold(x, y + 1);
      const near = hole(x + 1, y) || hole(x, y + 1), nearDark = hole(x - 1, y) || hole(x, y - 1);
      let k = C.brass;
      if (outer && !outerDark) k = C.brassPale; else if (outerDark && !outer) k = C.brassDark;
      else if (near && !nearDark) k = C.brassDark; else if (nearDark && !near) k = C.brassLight;
      if (hole(x, y)) k = pic(x, y) ? null : C.ink;
      if (k) px(c, x, y, k);
    }
    // Little ornaments in the middle of every side.
    [[15, 2], [16, 2], [15, 29], [16, 29], [2, 15], [2, 16], [29, 15], [29, 16]].forEach(([x, y]) => px(c, x, y, C.r2));
    [[14, 2], [17, 2], [14, 29], [17, 29], [2, 14], [2, 17], [29, 14], [29, 17]].forEach(([x, y]) => px(c, x, y, C.brassDeep));
    glow(c, 16, 16, 19 + 2.5 * Math.sin(now / 24 * Math.PI * 2), [C.w1, C.w2, C.w3, C.w4, C.w5, C.w6], pic);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (pic(x, y) && !sub.getContext('2d').getImageData(x, y, 1, 1).data[1]) px(c, x, y, C.w1);
    const keepsake = S.keepsake(), top = 8 - [0, 1, 1, 0][Math.floor(now / 6)];
    draw(c, keepsake, 8, top);

    // Every sparkle has its own turn: how big it is in each frame, with nothing for a dash.
    const twinkle = (x, y, sizes) => { const s = sizes[Math.floor(now / 2)]; if (s !== '-') sparkle(c, x, y, +s, pic); };
    twinkle(9, 10, '110---012111'); twinkle(23, 23, '121110---011');
    const dot = (x, y, color, from, to) => { if (now < from || now >= to) px(c, x, y, color); };
    dot(22, 8, C.brassPale, 6, 14); dot(11, 24, C.w7, 12, 20);

    // Light that slides over the frame, and along the keepsake from its end to the broken tip.
    if (now >= 9 && now < 19) {
      const at = reader(c, W, H), shine = (x, y, d) => { if (d >= 0 && d <= 5) px(c, x, y, mix(at(x, y), C.white, d === 0 || d === 5 ? 0.25 : 0.6)); };
      for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
        const item = (keepsake.data[y - top] || [])[x - 8];
        if (gold(x, y) && !hole(x, y)) shine(x, y, x + y - (now - 9) * 7);
        else if (item && item !== C.ink) shine(x, y, x - y + 16 - (now - 10) * 4);
      }
    }
    return sub;
  }

  /** Marks the page as finished once fonts are loaded (the renderer waits on this). */
  function ready() {
    document.fonts.ready.then(() => requestAnimationFrame(() => { document.body.dataset.ready = '1'; }));
  }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }

  global.PX = {
    C, S, TIERS, rng, canvas, px, rect, scaled, shade, mix, reader, dither, vGradient, glow, glint, sprite, bevel, mask, draw, compose, outline,
    shaded, spriteCanvas, tool, drawTool, along, wallpaper, panelling, floor, picture, portrait, candle, sparkle, block, frame, icon, ready, param,
  };
})(window);
