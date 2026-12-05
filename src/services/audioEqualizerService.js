// NOIR 10-Band Equalizer & Audio DSP Preset Service
// Splices safely into the single Web Audio API graph managed by ambientAudioVisualizer.js
// without creating duplicate AudioContext or MediaElementAudioSourceNode instances.

import { initAudioVisualizer, resumeAudioVisualizer, setAudioGraphProcessor } from './ambientAudioVisualizer.js';

export const EQ_FREQUENCIES = [32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000];

export const EQ_FREQUENCY_LABELS = ['32', '64', '125', '250', '500', '1K', '2K', '4K', '8K', '16K'];

export const EQ_PRESETS = [
  { id: 'flat', name: 'Flat', preamp: 0, bands: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },
  { id: 'bass_boost', name: 'Bass Boost', preamp: -1.5, bands: [5.5, 4.5, 3.2, 1.5, 0, 0, 0.5, 1.0, 1.2, 1.0] },
  { id: 'vocal', name: 'Vocal Clarity', preamp: -1.0, bands: [-2.0, -1.5, -0.5, 1.0, 2.5, 4.0, 4.5, 3.0, 1.5, 0.5] },
  { id: 'acoustic', name: 'Acoustic', preamp: -0.5, bands: [2.0, 2.5, 1.5, 0.5, 1.0, 1.5, 2.5, 3.0, 2.5, 1.5] },
  { id: 'electronic', name: 'Electronic', preamp: -1.5, bands: [4.5, 3.8, 1.5, 0, -1.5, 1.0, 2.5, 3.5, 4.2, 4.5] },
  { id: 'rock', name: 'Rock', preamp: -1.0, bands: [4.0, 3.0, 1.5, -0.5, -1.5, 0.5, 2.5, 3.5, 3.8, 3.0] },
  { id: 'late_night', name: 'Late Night', preamp: 1.5, bands: [-1.5, -0.5, 1.0, 2.0, 2.5, 2.0, 1.5, 1.0, 0.5, -1.0] },
  { id: 'treble', name: 'Treble Boost', preamp: -1.0, bands: [0, 0, 0, 0, 0.5, 1.5, 3.0, 4.5, 5.5, 6.0] }
];

const EQ_STORAGE_KEY_PREFIX = 'noir_audio_eq';
const DEFAULT_SETTINGS = {
  enabled: false,
  presetId: 'flat',
  preamp: 0,
  bands: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
};

let activeEqNodes = null;
let lastAudioCtx = null;

export function clampBandGain(value) {
  const num = Number(value);
  if (!Number.isFinite(num)) return 0;
  return Math.max(-12, Math.min(12, Math.round(num * 10) / 10));
}

export function clampPreampGain(value) {
  const num = Number(value);
  if (!Number.isFinite(num)) return 0;
  return Math.max(-12, Math.min(6, Math.round(num * 10) / 10));
}

export function normalizeEqSettings(raw) {
  if (!raw || typeof raw !== 'object') {
    return { ...DEFAULT_SETTINGS, bands: [...DEFAULT_SETTINGS.bands] };
  }
  const rawBands = Array.isArray(raw.bands) ? raw.bands : DEFAULT_SETTINGS.bands;
  const bands = EQ_FREQUENCIES.map((_, i) => clampBandGain(rawBands[i] ?? 0));
  return {
    enabled: Boolean(raw.enabled),
    presetId: typeof raw.presetId === 'string' ? raw.presetId : 'custom',
    preamp: clampPreampGain(raw.preamp ?? 0),
    bands
  };
}

export function getSavedEqSettings(userId = 'guest') {
  try {
    const raw = localStorage.getItem(`${EQ_STORAGE_KEY_PREFIX}_${userId}`);
    if (!raw) return normalizeEqSettings(DEFAULT_SETTINGS);
    return normalizeEqSettings(JSON.parse(raw));
  } catch {
    return normalizeEqSettings(DEFAULT_SETTINGS);
  }
}

export function saveEqSettings(settings, userId = 'guest') {
  const normalized = normalizeEqSettings(settings);
  try {
    localStorage.setItem(`${EQ_STORAGE_KEY_PREFIX}_${userId}`, JSON.stringify(normalized));
  } catch {}
  return normalized;
}

export function getEqPresetById(presetId) {
  return EQ_PRESETS.find(p => p.id === presetId) || EQ_PRESETS[0];
}

function updateNodesFromSettings(nodes, settings) {
  if (!nodes) return;
  const { enabled, preamp, bands } = normalizeEqSettings(settings);
  const linearPreamp = enabled ? Math.pow(10, preamp / 20) : 1.0;

  try {
    nodes.preampGain.gain.value = linearPreamp;
    nodes.filters.forEach((filter, idx) => {
      filter.gain.value = enabled ? (bands[idx] || 0) : 0;
    });
  } catch {}
}

/**
 * Applies EQ gains to the shared Web Audio graph.
 * Only attaches the Web Audio graph when EQ is actively enabled (or already connected by Ambient Mode),
 * avoiding touching playback when EQ is off.
 */
export function applyEqualizerSettings(settings, audioElement = null) {
  const normalized = normalizeEqSettings(settings);

  setAudioGraphProcessor((audioCtx) => {
    if (!audioCtx) return null;

    if (!activeEqNodes || lastAudioCtx !== audioCtx) {
      const preampGain = audioCtx.createGain();
      const filters = EQ_FREQUENCIES.map((freq, idx) => {
        const filter = audioCtx.createBiquadFilter();
        filter.type = idx === 0 ? 'lowshelf' : idx === EQ_FREQUENCIES.length - 1 ? 'highshelf' : 'peaking';
        filter.frequency.value = freq;
        filter.Q.value = idx === 0 || idx === EQ_FREQUENCIES.length - 1 ? 0.707 : 1.4;
        filter.gain.value = 0;
        return filter;
      });

      preampGain.connect(filters[0]);
      for (let i = 0; i < filters.length - 1; i++) {
        filters[i].connect(filters[i + 1]);
      }

      activeEqNodes = {
        input: preampGain,
        output: filters[filters.length - 1],
        preampGain,
        filters
      };
      lastAudioCtx = audioCtx;
    }

    updateNodesFromSettings(activeEqNodes, normalized);
    return activeEqNodes;
  });

  if (normalized.enabled && typeof window !== 'undefined') {
    const initialized = initAudioVisualizer(audioElement);
    if (initialized) {
      resumeAudioVisualizer();
    }
  } else if (activeEqNodes) {
    updateNodesFromSettings(activeEqNodes, normalized);
  }

  return normalized;
}
