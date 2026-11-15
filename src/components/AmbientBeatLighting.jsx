import React, { useEffect, useRef, useState } from 'react';
import { getAudioMetrics } from '../services/ambientAudioVisualizer';
import { getPerimeterCoordinates } from '../services/ambientColorService';

export default function AmbientBeatLighting({
  palette,
  isPlaying = true,
  enabled = true
}) {
  const containerRef = useRef(null);
  const canvasRef = useRef(null);
  const animFrameRef = useRef(null);
  const offsetRef = useRef(0);
  const lastTimeRef = useRef(0);

  // Smoothly interpolated active colors across track changes
  const curDomRef = useRef({ r: 244, g: 63, b: 94 });
  const curSecRef = useRef({ r: 225, g: 29, b: 72 });
  const curAccRef = useRef({ r: 251, g: 113, b: 133 });

  const [dimensions, setDimensions] = useState({ width: 900, height: 600 });

  // Responsive window/container resize handler
  useEffect(() => {
    if (!enabled) return;

    const container = containerRef.current;
    if (!container) return;

    const updateSize = () => {
      const rect = container.getBoundingClientRect();
      const w = Math.round(rect.width);
      const h = Math.round(rect.height);
      if (w > 0 && h > 0) {
        setDimensions((prev) => {
          if (prev.width === w && prev.height === h) return prev;
          return { width: w, height: h };
        });
      }
    };

    updateSize();

    let resizeObserver = null;
    if (typeof ResizeObserver !== 'undefined') {
      resizeObserver = new ResizeObserver(() => updateSize());
      resizeObserver.observe(container);
    }

    return () => {
      if (resizeObserver) resizeObserver.disconnect();
    };
  }, [enabled]);

  // Main 60fps/120fps requestAnimationFrame loop rendering full-screen bias backlighting
  useEffect(() => {
    if (!enabled) return;

    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const prefersReducedMotion = typeof window !== 'undefined' &&
      window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches;

    let isDestroyed = false;

    const render = (timestamp) => {
      if (isDestroyed) return;

      // Pause rendering if tab is hidden to save GPU and battery
      if (typeof document !== 'undefined' && document.hidden) {
        animFrameRef.current = requestAnimationFrame(render);
        return;
      }

      if (!lastTimeRef.current) lastTimeRef.current = timestamp;
      const dt = Math.min(0.08, (timestamp - lastTimeRef.current) * 0.001);
      lastTimeRef.current = timestamp;

      const metrics = getAudioMetrics(isPlaying);
      const bass = metrics.bass;
      const treble = metrics.treble;
      const beatPulse = metrics.beatPulse;

      // ─── 1. Audio-Reactive Flow Speed ───
      // Base speed is serene in quiet sections, accelerates dynamically on strong beats and bass drops
      const baseSpeed = prefersReducedMotion ? 0.02 : 0.055; // cycles per second
      const speedBoost = 1 + (bass * 0.9) + (beatPulse * 1.9);
      const currentSpeed = baseSpeed * speedBoost;

      // Continuously travel clockwise along Top -> Right -> Bottom -> Left
      offsetRef.current = (offsetRef.current + dt * currentSpeed) % 1;
      const u = offsetRef.current;

      // ─── 2. Smooth Color Interpolation (1.2s crossfading between song palettes) ───
      const targetDom = palette?.dominant || { r: 244, g: 63, b: 94 };
      const targetSec = palette?.secondary || { r: 225, g: 29, b: 72 };
      const targetAcc = palette?.accent || { r: 251, g: 113, b: 133 };

      const lerpSpeed = Math.min(1, dt * 3.2);
      const dom = curDomRef.current;
      const sec = curSecRef.current;
      const acc = curAccRef.current;

      dom.r += (targetDom.r - dom.r) * lerpSpeed;
      dom.g += (targetDom.g - dom.g) * lerpSpeed;
      dom.b += (targetDom.b - dom.b) * lerpSpeed;

      sec.r += (targetSec.r - sec.r) * lerpSpeed;
      sec.g += (targetSec.g - sec.g) * lerpSpeed;
      sec.b += (targetSec.b - sec.b) * lerpSpeed;

      acc.r += (targetAcc.r - acc.r) * lerpSpeed;
      acc.g += (targetAcc.g - acc.g) * lerpSpeed;
      acc.b += (targetAcc.b - acc.b) * lerpSpeed;

      const domR = Math.round(dom.r);
      const domG = Math.round(dom.g);
      const domB = Math.round(dom.b);

      const secR = Math.round(sec.r);
      const secG = Math.round(sec.g);
      const secB = Math.round(sec.b);

      const accR = Math.round(acc.r);
      const accG = Math.round(acc.g);
      const accB = Math.round(acc.b);

      const blendR = Math.round((domR + secR) / 2);
      const blendG = Math.round((domG + secG) / 2);
      const blendB = Math.round((domB + secB) / 2);

      // Canvas dimensions
      const W = canvas.width;
      const H = canvas.height;
      if (W <= 0 || H <= 0) {
        animFrameRef.current = requestAnimationFrame(render);
        return;
      }

      ctx.clearRect(0, 0, W, H);

      // ─── 3. Base Perimeter Edge Inward Bias Glow (4 Edges) ───
      // Casts subtle continuous ambient backlighting inward from top, right, bottom, left
      const edgeBleedY = Math.round(H * 0.24);
      const edgeBleedX = Math.round(W * 0.24);
      const baseEdgeAlpha = Math.min(0.32, 0.14 + (bass * 0.12) + (beatPulse * 0.10));

      // Top Edge Glow
      const topGrad = ctx.createLinearGradient(0, 0, 0, edgeBleedY);
      topGrad.addColorStop(0, `rgba(${domR}, ${domG}, ${domB}, ${baseEdgeAlpha})`);
      topGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = topGrad;
      ctx.fillRect(0, 0, W, edgeBleedY);

      // Right Edge Glow
      const rightGrad = ctx.createLinearGradient(W, 0, W - edgeBleedX, 0);
      rightGrad.addColorStop(0, `rgba(${secR}, ${secG}, ${secB}, ${baseEdgeAlpha})`);
      rightGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = rightGrad;
      ctx.fillRect(W - edgeBleedX, 0, edgeBleedX, H);

      // Bottom Edge Glow
      const bottomGrad = ctx.createLinearGradient(0, H, 0, H - edgeBleedY);
      bottomGrad.addColorStop(0, `rgba(${blendR}, ${blendG}, ${blendB}, ${baseEdgeAlpha})`);
      bottomGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = bottomGrad;
      ctx.fillRect(0, H - edgeBleedY, W, edgeBleedY);

      // Left Edge Glow
      const leftGrad = ctx.createLinearGradient(0, 0, edgeBleedX, 0);
      leftGrad.addColorStop(0, `rgba(${accR}, ${accG}, ${accB}, ${baseEdgeAlpha})`);
      leftGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = leftGrad;
      ctx.fillRect(0, 0, edgeBleedX, H);

      // ─── 4. Flowing Ambient Light Patches Travelling Along Perimeter ───
      // 4 luminous color pools moving continuously along the screen edges and corners
      const baseRadius = Math.max(90, Math.min(W, H) * 0.35);

      const patches = [
        { u: u, r: domR, g: domG, b: domB, relRadius: 1.15, relAlpha: 1.0 },
        { u: (u + 0.28) % 1, r: secR, g: secG, b: secB, relRadius: 1.0, relAlpha: 0.95 },
        { u: (u + 0.54) % 1, r: accR, g: accG, b: accB, relRadius: 0.95, relAlpha: 0.90 },
        { u: (u + 0.79) % 1, r: blendR, g: blendG, b: blendB, relRadius: 1.05, relAlpha: 0.92 }
      ];

      for (const patch of patches) {
        const { x, y } = getPerimeterCoordinates(patch.u, W, H);

        const patchRadius = baseRadius * patch.relRadius * (1 + (bass * 0.28) + (beatPulse * 0.35));
        const patchAlpha = Math.min(0.85, (0.42 + (bass * 0.22) + (beatPulse * 0.28) + (treble * 0.08)) * patch.relAlpha);

        const radial = ctx.createRadialGradient(x, y, 0, x, y, patchRadius);
        radial.addColorStop(0, `rgba(${patch.r}, ${patch.g}, ${patch.b}, ${patchAlpha.toFixed(3)})`);
        radial.addColorStop(0.35, `rgba(${patch.r}, ${patch.g}, ${patch.b}, ${(patchAlpha * 0.65).toFixed(3)})`);
        radial.addColorStop(0.70, `rgba(${patch.r}, ${patch.g}, ${patch.b}, ${(patchAlpha * 0.20).toFixed(3)})`);
        radial.addColorStop(1, `rgba(${patch.r}, ${patch.g}, ${patch.b}, 0)`);

        ctx.fillStyle = radial;
        ctx.beginPath();
        ctx.arc(x, y, patchRadius, 0, Math.PI * 2);
        ctx.fill();
      }

      // ─── 5. Center Screen Dark Mask (Guarantees Dark Cinematic Center) ───
      // Keeps the screen interior completely black so album artwork & lyrics have high contrast
      ctx.globalCompositeOperation = 'destination-out';
      const centerRadius = Math.min(W, H) * 0.44;
      const maskGrad = ctx.createRadialGradient(W / 2, H / 2, 0, W / 2, H / 2, centerRadius);
      maskGrad.addColorStop(0, 'rgba(0, 0, 0, 1.0)');
      maskGrad.addColorStop(0.40, 'rgba(0, 0, 0, 0.92)');
      maskGrad.addColorStop(0.75, 'rgba(0, 0, 0, 0.45)');
      maskGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');

      ctx.fillStyle = maskGrad;
      ctx.fillRect(0, 0, W, H);
      ctx.globalCompositeOperation = 'source-over';

      animFrameRef.current = requestAnimationFrame(render);
    };

    animFrameRef.current = requestAnimationFrame(render);

    return () => {
      isDestroyed = true;
      if (animFrameRef.current) cancelAnimationFrame(animFrameRef.current);
    };
  }, [enabled, isPlaying, palette]);

  if (!enabled) return null;

  // Use half-resolution canvas with CSS blur for high performance and smooth optical diffusion
  const canvasW = Math.max(200, Math.round(dimensions.width * 0.5));
  const canvasH = Math.max(150, Math.round(dimensions.height * 0.5));

  return (
    <div
      ref={containerRef}
      className="ambient-bias-lighting-container"
      aria-hidden="true"
    >
      <canvas
        ref={canvasRef}
        className="ambient-bias-lighting-canvas"
        width={canvasW}
        height={canvasH}
      />
    </div>
  );
}
