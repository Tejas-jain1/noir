import test from 'node:test';
import assert from 'node:assert/strict';

import {
  rgbToHsl,
  hslToRgb,
  rgbToHex,
  getDeterministicPalette,
  extractArtworkPalette,
  createPaletteObject,
  getPerimeterCoordinates
} from '../src/services/ambientColorService.js';

import {
  initAudioVisualizer,
  getAudioMetrics,
  resetAudioMetrics
} from '../src/services/ambientAudioVisualizer.js';

test('rgbToHsl and hslToRgb accurately convert primary and secondary colors', () => {
  // Pure Red
  const [h1, s1, l1] = rgbToHsl(255, 0, 0);
  assert.equal(h1, 0);
  assert.equal(Math.round(s1), 1);
  assert.equal(Math.round(l1 * 10) / 10, 0.5);
  const [r1, g1, b1] = hslToRgb(h1, s1, l1);
  assert.deepEqual([r1, g1, b1], [255, 0, 0]);

  // Pure Green
  const [h2, s2, l2] = rgbToHsl(0, 255, 0);
  assert.equal(h2, 120);
  const [r2, g2, b2] = hslToRgb(h2, s2, l2);
  assert.deepEqual([r2, g2, b2], [0, 255, 0]);

  // Pure Blue
  const [h3, s3, l3] = rgbToHsl(0, 0, 255);
  assert.equal(h3, 240);
  const [r3, g3, b3] = hslToRgb(h3, s3, l3);
  assert.deepEqual([r3, g3, b3], [0, 0, 255]);
});

test('rgbToHex converts numbers to valid 6-character hex strings', () => {
  assert.equal(rgbToHex(255, 255, 255), '#ffffff');
  assert.equal(rgbToHex(0, 0, 0), '#000000');
  assert.equal(rgbToHex(139, 92, 246), '#8b5cf6');
  assert.equal(rgbToHex(225, 29, 72), '#e11d48');
});

test('createPaletteObject generates complete color tokens with dark gradients', () => {
  const palette = createPaletteObject([139, 92, 246], [99, 102, 241], 'test');

  assert.equal(palette.dominant.hex, '#8b5cf6');
  assert.equal(palette.dominant.r, 139);
  assert.equal(palette.dominant.rgb, 'rgb(139, 92, 246)');
  assert.equal(palette.dominant.rgba(0.5), 'rgba(139, 92, 246, 0.5)');

  assert.equal(palette.secondary.hex, '#6366f1');
  assert.equal(palette.secondary.r, 99);

  assert.ok(palette.accent.hex.startsWith('#'));
  assert.ok(palette.glowGradient.includes('radial-gradient'));
  assert.ok(palette.glowGradient.includes('139, 92, 246'));
  assert.ok(palette.glowGradient.includes('99, 102, 241'));
});

test('getDeterministicPalette generates distinct, reproducible color harmonies', () => {
  const pal1 = getDeterministicPalette('Bairi Piya', 'Shreya Ghoshal');
  const pal2 = getDeterministicPalette('Bairi Piya', 'Shreya Ghoshal');
  const pal3 = getDeterministicPalette('Bairan', 'Banjaare');

  // Must be deterministic (same input produces exact same palette)
  assert.equal(pal1.dominant.hex, pal2.dominant.hex);
  assert.equal(pal1.secondary.hex, pal2.secondary.hex);

  // Different songs receive distinct, unique color harmonies
  assert.notEqual(pal1.dominant.hex, pal3.dominant.hex);
  assert.ok(pal1.glowGradient.length > 50);
});

test('extractArtworkPalette safely handles placeholder and missing artwork without throwing', async () => {
  const pal1 = await extractArtworkPalette('', 'Song A', 'Artist A');
  assert.ok(pal1.dominant.hex);

  const pal2 = await extractArtworkPalette(null, 'Song B', 'Artist B');
  assert.ok(pal2.dominant.hex);

  const pal3 = await extractArtworkPalette('data:image/svg+xml,...', 'Song C', 'Artist C');
  assert.ok(pal3.dominant.hex);
});

test('initAudioVisualizer handles non-browser environment safely without crashing', () => {
  const res = initAudioVisualizer(null);
  assert.equal(res, null);
});

test('getAudioMetrics returns normalized 0..1 metrics and procedural fallback when audio is unavailable', () => {
  resetAudioMetrics();

  // Paused state
  const pausedMetrics = getAudioMetrics(false);
  assert.equal(pausedMetrics.isAvailable, false);
  assert.ok(pausedMetrics.bass >= 0 && pausedMetrics.bass <= 1);
  assert.ok(pausedMetrics.mid >= 0 && pausedMetrics.mid <= 1);
  assert.ok(pausedMetrics.treble >= 0 && pausedMetrics.treble <= 1);
  assert.ok(pausedMetrics.beatPulse >= 0 && pausedMetrics.beatPulse <= 1);

  // Playing state with synthetic breathing fallback
  const playingMetrics = getAudioMetrics(true);
  assert.equal(playingMetrics.isAvailable, false);
  assert.ok(playingMetrics.bass >= 0.1 && playingMetrics.bass <= 1.0);
  assert.ok(playingMetrics.energy > 0);
});

test('Full-screen ambient bias lighting computes realistic inward diffusion and beat reactivity', () => {
  function computeBiasLightingMetrics(metrics, prefersReducedMotion = false) {
    const { bass, beatPulse, treble } = metrics;
    const baseSpeed = prefersReducedMotion ? 0.02 : 0.055;
    const speedBoost = 1 + (bass * 0.9) + (beatPulse * 1.9);
    const currentSpeed = baseSpeed * speedBoost;

    const baseEdgeAlpha = Math.min(0.32, 0.14 + (bass * 0.12) + (beatPulse * 0.10));
    const patchAlpha = Math.min(0.85, 0.42 + (bass * 0.22) + (beatPulse * 0.28) + (treble * 0.08));

    return { currentSpeed, baseEdgeAlpha, patchAlpha };
  }

  // 1. Quiet Section: calm, soft, slow
  const quiet = computeBiasLightingMetrics({ bass: 0.05, beatPulse: 0.0, treble: 0.05 });
  assert.ok(quiet.currentSpeed >= 0.05 && quiet.currentSpeed <= 0.08, 'Quiet speed should be smooth and gentle');
  assert.ok(quiet.baseEdgeAlpha <= 0.18, 'Base edge alpha should be subtle');
  assert.ok(quiet.patchAlpha <= 0.46, 'Patch alpha should be gentle in quiet sections');

  // 2. Strong Bass Beat Drop: surges in speed and luminous glow
  const drop = computeBiasLightingMetrics({ bass: 0.90, beatPulse: 0.95, treble: 0.50 });
  assert.ok(drop.currentSpeed > quiet.currentSpeed * 2.5, 'Speed must accelerate on strong beats');
  assert.ok(drop.patchAlpha > quiet.patchAlpha * 1.5, 'Patch brightness must surge on beats');
  assert.ok(drop.baseEdgeAlpha > quiet.baseEdgeAlpha, 'Perimeter glow must swell on bass');

  // 3. Reduced Motion
  const reduced = computeBiasLightingMetrics({ bass: 0.90, beatPulse: 0.95, treble: 0.50 }, true);
  assert.ok(reduced.currentSpeed < quiet.currentSpeed * 1.5, 'Reduced motion speed should stay low');
});

test('getPerimeterCoordinates traces all 4 edges (Top, Right, Bottom, Left) and all 4 corners', () => {
  const W = 1000;
  const H = 600;
  // Total P = 2(1000 + 600) = 3200
  // Top: d in [0, 1000] -> u in [0, 0.3125]
  // Right: d in [1000, 1600] -> u in [0.3125, 0.5]
  // Bottom: d in [1600, 2600] -> u in [0.5, 0.8125]
  // Left: d in [2600, 3200] -> u in [0.8125, 1.0]

  // 1. Top Edge: left to right (y = 0)
  const ptTop = getPerimeterCoordinates(0.15, W, H);
  assert.equal(ptTop.edge, 'top');
  assert.equal(ptTop.y, 0);
  assert.ok(ptTop.x > 0 && ptTop.x < W);

  // 2. Top-Right Corner
  const ptTR = getPerimeterCoordinates(1000 / 3200, W, H);
  assert.equal(ptTR.x, W);
  assert.equal(ptTR.y, 0);

  // 3. Right Edge: top to bottom (x = W)
  const ptRight = getPerimeterCoordinates(0.40, W, H);
  assert.equal(ptRight.edge, 'right');
  assert.equal(ptRight.x, W);
  assert.ok(ptRight.y > 0 && ptRight.y < H);

  // 4. Bottom-Right Corner
  const ptBR = getPerimeterCoordinates(1600 / 3200, W, H);
  assert.equal(ptBR.x, W);
  assert.equal(ptBR.y, H);

  // 5. Bottom Edge: right to left (y = H)
  const ptBottom = getPerimeterCoordinates(0.65, W, H);
  assert.equal(ptBottom.edge, 'bottom');
  assert.equal(ptBottom.y, H);
  assert.ok(ptBottom.x > 0 && ptBottom.x < W);

  // 6. Bottom-Left Corner
  const ptBL = getPerimeterCoordinates(2600 / 3200, W, H);
  assert.equal(ptBL.x, 0);
  assert.equal(ptBL.y, H);

  // 7. Left Edge: bottom to top (x = 0)
  const ptLeft = getPerimeterCoordinates(0.90, W, H);
  assert.equal(ptLeft.edge, 'left');
  assert.equal(ptLeft.x, 0);
  assert.ok(ptLeft.y > 0 && ptLeft.y < H);

  // 8. Top-Left Corner (Wrap)
  const ptTL = getPerimeterCoordinates(0.0, W, H);
  assert.equal(ptTL.x, 0);
  assert.equal(ptTL.y, 0);
});

test('Color smoothing smoothly transitions between song palettes without NaN or jumps', () => {
  const current = { r: 100, g: 100, b: 200 };
  const target = { r: 240, g: 60, b: 80 };
  const dt = 0.016;
  const lerpSpeed = Math.min(1, dt * 3.2);

  current.r += (target.r - current.r) * lerpSpeed;
  current.g += (target.g - current.g) * lerpSpeed;
  current.b += (target.b - current.b) * lerpSpeed;

  assert.ok(current.r > 100 && current.r < 240);
  assert.ok(current.g < 100 && current.g > 60);
  assert.ok(current.b < 200 && current.b > 80);
  assert.ok(!isNaN(current.r) && !isNaN(current.g) && !isNaN(current.b));
});
