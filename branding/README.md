<img src="logo.gif" alt="Heirlooms" width="520">

# Branding

The logo, banners, diagrams, section headers and badges for Heirlooms. They are all drawn in code, from the HTML pages in
[`src/`](src), and rendered with Chromium, so they stay crisp and can be rendered again when something changes.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.png`](icon.png) | 512 × 512 | Project avatar on CurseForge |
| [`icon.gif`](icon.gif) | 512 × 512 | The same icon, animated |
| [`logo.gif`](logo.gif) | 978 × 300 | Icon and wordmark, transparent background |
| [`banner.gif`](banner.gif) | 1600 × 512 | Animated banner at the top of the README and the CurseForge page |
| [`banner.png`](banner.png) | 1600 × 512 | The same banner, standing still |
| [`how-it-works.gif`](how-it-works.gif) | 1600 × 496 | The three steps |
| [`generations.gif`](generations.gif) | 1600 × 432 | How the bonus grows |
| [`footer.gif`](footer.gif) | 1600 × 208 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Animated section headers |
| [`badges/`](badges) | 80 high | Shown at 40 pixels high |
| [`in-game/`](in-game) | | Pictures from the game |

The logo and the section headers have a `.png` next to them with the same picture, standing still.

The icon in the mod's jar, [`toolheirlooms.png`](../common/src/main/resources/toolheirlooms.png), comes from here too.

The CurseForge description is [`curseforge.html`](../curseforge.html): open the source code view (`<>`) of the
description editor on CurseForge and paste it in. Its images come from the `main` branch.

## Rendering

You need [Node.js](https://nodejs.org) 20 or newer.

```bash
cd branding
npm install
npx playwright install chromium
node render.js          # everything
node render.js banner   # only files with "banner" in their name
```

| Source | What it draws |
| --- | --- |
| [`src/lib/pixel.js`](src/lib/pixel.js) | Palette, dithering, tools at any angle, picture frames, candles and all other sprites |
| [`src/lib/base.css`](src/lib/base.css) | Fonts, the wordmark style and chips |
| [`src/banner.html`](src/banner.html) | The banner (200 × 64 pixel scene at 8×), `?frame=0` to `39` |
| [`src/how-it-works.html`](src/how-it-works.html) | The three steps, `?frame=0` to `15` |
| [`src/generations.html`](src/generations.html) | The family portraits, `?frame=0` to `19` |
| [`src/header.html`](src/header.html) | Section headers, `?title=…&icon=…`, `?frame=0` to `23` |
| [`src/badge.html`](src/badge.html) | The badges |
| [`src/icon.html`](src/icon.html) | The icon, `?frame=0` to `23` |
| [`src/logo.html`](src/logo.html), [`src/footer.html`](src/footer.html) | The rest |

## Palette

| Color | Hex | Used for |
| --- | --- | --- |
| Ink | `#0b0f0c` | Outlines |
| Bottle green | `#163428` `#1f4837` `#3b7c5e` `#5a9d7a` | Wallpaper, panels, badges |
| Old gold | `#d9a336` `#fad65c` | The second half of the wordmark, frames, icons |
| Ribbon red | `#7a181e` `#b2282c` `#de544e` | The ribbon around every keepsake and heirloom |
| Walnut | `#553220` `#7d4d2b` `#d3a064` | Panelling, floors, furniture |
| Cream | `#f6e7c4` | Text |

## Credits

- Fonts: Jersey 10, Silkscreen and Pixelify Sans, under the SIL Open Font License ([`src/fonts/OFL.txt`](src/fonts/OFL.txt)).
- CurseForge and GitHub glyphs: [Simple Icons](https://simpleicons.org) (CC0).
- Everything else is drawn for this mod, under its [MIT License](../LICENSE). No Minecraft textures are used, apart from
  what is visible in the pictures in `in-game/`.
