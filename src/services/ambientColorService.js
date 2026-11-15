// NOIR Ambient Mode Color Palette Extraction Service
// Extracts vibrant dominant, secondary, and deep mood colors from album artwork
// with deterministic fallback palettes and performance caching.

const paletteMemoryCache = new Map();
const MAX_CACHE_SIZE = 200;

export function rgbToHsl(r, g, b) {
  const rf = r / 255;
  const gf = g / 255;
  const bf = b / 255;
  const max = Math.max(rf, gf, bf);
  const min = Math.min(rf, gf, bf);
  let h = 0;
  let s = 0;
  const l = (max + min) / 2;

  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    switch (max) {
      case rf:
        h = ((gf - bf) / d + (gf < bf ? 6 : 0)) / 6;
        break;
      case gf:
        h = ((bf - rf) / d + 2) / 6;
        break;
      case bf:
        h = ((rf - gf) / d + 4) / 6;
        break;
      default:
        break;
    }
  }
  return [Math.round(h * 360), s, l];
}

export function hslToRgb(h, s, l) {
  h = ((h % 360) + 360) % 360;
  const c = (1 - Math.abs(2 * l - 1)) * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const m = l - c / 2;
  let r = 0;
  let g = 0;
  let b = 0;

  if (h >= 0 && h < 60) {
    r = c; g = x; b = 0;
  } else if (h >= 60 && h < 120) {
    r = x; g = c; b = 0;
  } else if (h >= 120 && h < 180) {
    r = 0; g = c; b = x;
  } else if (h >= 180 && h < 240) {
    r = 0; g = x; b = c;
  } else if (h >= 240 && h < 300) {
    r = x; g = 0; b = c;
  } else if (h >= 300 && h < 360) {
    r = c; g = 0; b = x;
  }

  return [
    Math.round((r + m) * 255),
    Math.round((g + m) * 255),
    Math.round((b + m) * 255)
  ];
}

export function rgbToHex(r, g, b) {
  const toHex = (n) => Math.max(0, Math.min(255, Math.round(n))).toString(16).padStart(2, '0');
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`;
}

function stringHash(str = '') {
  let hash = 0;
  for (let i = 0; i < str.length; i++) {
    hash = (hash << 5) - hash + str.charCodeAt(i);
    hash |= 0;
  }
  return Math.abs(hash);
}

// 8 curated, luxurious cinematic color harmonies for deterministic fallback
const CINEMATIC_FALLBACK_PAIRS = [
  { dominant: [139, 92, 246], secondary: [99, 102, 241], name: 'Electric Violet & Indigo' },
  { dominant: [225, 29, 72], secondary: [244, 63, 94], name: 'Crimson Rose & Ruby' },
  { dominant: [16, 185, 129], secondary: [20, 184, 166], name: 'Emerald Noir & Mint' },
  { dominant: [6, 182, 212], secondary: [59, 130, 246], name: 'Cyan Azure & Ocean' },
  { dominant: [245, 158, 11], secondary: [239, 68, 68], name: 'Sunset Amber & Warm Coral' },
  { dominant: [79, 70, 229], secondary: [168, 85, 247], name: 'Midnight Sapphire & Amethyst' },
  { dominant: [217, 70, 239], secondary: [162, 28, 175], name: 'Ruby Blaze & Magenta' },
  { dominant: [148, 163, 184], secondary: [100, 116, 139], name: 'Platinum & Slate Silver' }
];

export function getDeterministicPalette(title = '', artist = '') {
  const seed = `${String(title || '').trim().toLowerCase()}:${String(artist || '').trim().toLowerCase()}`;
  const pairIndex = stringHash(seed) % CINEMATIC_FALLBACK_PAIRS.length;
  const pair = CINEMATIC_FALLBACK_PAIRS[pairIndex];

  return createPaletteObject(pair.dominant, pair.secondary, 'fallback');
}

export function createPaletteObject([dr, dg, db], [sr, sg, sb], source = 'artwork') {
  // Accent color is a high-vibrancy, lighter variant for beam bloom
  const [dh, ds] = rgbToHsl(dr, dg, db);
  const [ar, ag, ab] = hslToRgb(dh, Math.min(1.0, ds + 0.15), 0.65);

  const dominantHex = rgbToHex(dr, dg, db);
  const secondaryHex = rgbToHex(sr, sg, sb);
  const accentHex = rgbToHex(ar, ag, ab);

  return {
    source,
    dominant: {
      r: dr,
      g: dg,
      b: db,
      hex: dominantHex,
      rgb: `rgb(${dr}, ${dg}, ${db})`,
      rgba: (a = 1) => `rgba(${dr}, ${dg}, ${db}, ${a})`
    },
    secondary: {
      r: sr,
      g: sg,
      b: sb,
      hex: secondaryHex,
      rgb: `rgb(${sr}, ${sg}, ${sb})`,
      rgba: (a = 1) => `rgba(${sr}, ${sg}, ${sb}, ${a})`
    },
    accent: {
      r: ar,
      g: ag,
      b: ab,
      hex: accentHex,
      rgb: `rgb(${ar}, ${ag}, ${ab})`,
      rgba: (a = 1) => `rgba(${ar}, ${ag}, ${ab}, ${a})`
    },
    darkDominant: `rgba(${dr}, ${dg}, ${db}, 0.16)`,
    darkSecondary: `rgba(${sr}, ${sg}, ${sb}, 0.12)`,
    glowGradient: `radial-gradient(ellipse 90% 80% at 8% 25%, rgba(${dr}, ${dg}, ${db}, 0.22) 0%, transparent 68%),
                   radial-gradient(ellipse 85% 75% at 92% 75%, rgba(${sr}, ${sg}, ${sb}, 0.18) 0%, transparent 68%),
                   radial-gradient(ellipse 65% 65% at 50% 50%, rgba(${dr}, ${dg}, ${db}, 0.08) 0%, transparent 78%)`
  };
}

export async function extractArtworkPalette(imageUrl = '', title = '', artist = '') {
  const cacheKey = `${String(imageUrl || '').trim()}__${title}__${artist}`;
  if (paletteMemoryCache.has(cacheKey)) {
    return paletteMemoryCache.get(cacheKey);
  }

  // Handle missing or placeholder artwork URLs
  if (
    !imageUrl ||
    typeof imageUrl !== 'string' ||
    imageUrl.startsWith('data:image/svg') ||
    imageUrl.includes('default')
  ) {
    const fallback = getDeterministicPalette(title, artist);
    paletteMemoryCache.set(cacheKey, fallback);
    return fallback;
  }

  // In Node.js or SSR without document, return deterministic fallback
  if (typeof document === 'undefined' || typeof window === 'undefined') {
    const fallback = getDeterministicPalette(title, artist);
    paletteMemoryCache.set(cacheKey, fallback);
    return fallback;
  }

  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';

    const finishWithFallback = () => {
      const fallback = getDeterministicPalette(title, artist);
      paletteMemoryCache.set(cacheKey, fallback);
      resolve(fallback);
    };

    img.onload = () => {
      try {
        const canvas = document.createElement('canvas');
        canvas.width = 36;
        canvas.height = 36;
        const ctx = canvas.getContext('2d', { willReadFrequently: true });
        if (!ctx) return finishWithFallback();

        ctx.drawImage(img, 0, 0, 36, 36);
        const { data } = ctx.getImageData(0, 0, 36, 36);

        // 12 Hue Buckets (30 degrees each)
        const buckets = Array.from({ length: 12 }, () => ({
          count: 0,
          score: 0,
          totalR: 0,
          totalG: 0,
          totalB: 0
        }));

        let totalS = 0;
        let validPixels = 0;

        for (let i = 0; i < data.length; i += 4) {
          const a = data[i + 3];
          if (a < 128) continue;

          const r = data[i];
          const g = data[i + 1];
          const b = data[i + 2];

          const [h, s, l] = rgbToHsl(r, g, b);

          // Discard extreme blacks, extreme whites, and uncolorful washed-out noise
          if (l < 0.12 || l > 0.88) continue;

          totalS += s;
          validPixels++;

          const bucketIdx = Math.floor(h / 30) % 12;
          const vibrancyWeight = s * (1 - Math.abs(l - 0.5) * 1.5);
          buckets[bucketIdx].count++;
          buckets[bucketIdx].score += Math.max(0.1, vibrancyWeight);
          buckets[bucketIdx].totalR += r;
          buckets[bucketIdx].totalG += g;
          buckets[bucketIdx].totalB += b;
        }

        // If overall image is low saturation monochrome (e.g. vintage B&W cover)
        const avgSaturation = validPixels > 0 ? totalS / validPixels : 0;
        if (avgSaturation < 0.14) {
          // Tasteful monochrome slate blue & cool platinum for NOIR
          const mono = createPaletteObject([100, 116, 139], [51, 65, 85], 'monochrome');
          paletteMemoryCache.set(cacheKey, mono);
          return resolve(mono);
        }

        // Sort hue buckets by vibrancy score descending
        const sortedBuckets = buckets
          .map((b, idx) => ({ ...b, hueIdx: idx }))
          .filter((b) => b.count > 0)
          .sort((a, b) => b.score - a.score);

        if (sortedBuckets.length === 0) {
          return finishWithFallback();
        }

        const topBucket = sortedBuckets[0];
        const dominantColor = [
          Math.round(topBucket.totalR / topBucket.count),
          Math.round(topBucket.totalG / topBucket.count),
          Math.round(topBucket.totalB / topBucket.count)
        ];

        // Find secondary bucket with at least 40 degrees difference
        const topHue = topBucket.hueIdx * 30;
        let secondaryBucket = sortedBuckets.find((b) => {
          const hue = b.hueIdx * 30;
          const diff = Math.abs(hue - topHue);
          const circularDiff = Math.min(diff, 360 - diff);
          return circularDiff >= 40;
        });

        let secondaryColor;
        if (secondaryBucket) {
          secondaryColor = [
            Math.round(secondaryBucket.totalR / secondaryBucket.count),
            Math.round(secondaryBucket.totalG / secondaryBucket.count),
            Math.round(secondaryBucket.totalB / secondaryBucket.count)
          ];
        } else {
          // If all colors belong to same hue cluster, generate complementary or analogous shift
          const [dh, ds, dl] = rgbToHsl(...dominantColor);
          secondaryColor = hslToRgb((dh + 45) % 360, Math.min(1.0, ds + 0.1), Math.max(0.35, dl * 0.85));
        }

        const palette = createPaletteObject(dominantColor, secondaryColor, 'artwork');

        // Manage cache size limit
        if (paletteMemoryCache.size >= MAX_CACHE_SIZE) {
          const firstKey = paletteMemoryCache.keys().next().value;
          paletteMemoryCache.delete(firstKey);
        }
        paletteMemoryCache.set(cacheKey, palette);
        resolve(palette);
      } catch {
        finishWithFallback();
      }
    };

    img.onerror = () => {
      finishWithFallback();
    };

    img.src = imageUrl;
  });
}

export function clearPaletteCache() {
  paletteMemoryCache.clear();
}

// Maps normalized perimeter progress u in [0, 1) to (x, y) coordinates along Top -> Right -> Bottom -> Left
export function getPerimeterCoordinates(u, W, H) {
  const total = 2 * (W + H);
  if (total <= 0) return { x: 0, y: 0, edge: 'top' };

  let d = (((u % 1) + 1) % 1) * total;

  // 1. Top Edge: left to right (0, 0) -> (W, 0)
  if (d <= W) {
    return { x: d, y: 0, edge: 'top' };
  }
  d -= W;

  // 2. Right Edge: top to bottom (W, 0) -> (W, H)
  if (d <= H) {
    return { x: W, y: d, edge: 'right' };
  }
  d -= H;

  // 3. Bottom Edge: right to left (W, H) -> (0, H)
  if (d <= W) {
    return { x: W - d, y: H, edge: 'bottom' };
  }
  d -= W;

  // 4. Left Edge: bottom to top (0, H) -> (0, 0)
  return { x: 0, y: Math.max(0, H - d), edge: 'left' };
}
