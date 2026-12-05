// NOIR Ambient Mode Real-Time Audio Visualizer & Beat Analyzer Service
// Uses Web Audio API AnalyserNode with low-latency FFT, exponential smoothing,
// beat-onset pulse detection, and organic graceful fallback.

let sharedAudioContext = null;
let sharedAnalyser = null;
let sharedSourceNode = null;
let connectedElement = null;
let frequencyDataArray = null;
let dspInputNode = null;
let dspOutputNode = null;
let activeChainBuilder = null;

// Smoothed metrics state
let smoothedBass = 0;
let smoothedMid = 0;
let smoothedTreble = 0;
let smoothedEnergy = 0;
let beatPulse = 0;
let bassHistoryAvg = 0.2;

function wireAudioGraph() {
  if (!sharedSourceNode || !sharedAnalyser || !sharedAudioContext) return;

  try {
    sharedSourceNode.disconnect();
  } catch {}
  try {
    if (dspOutputNode) dspOutputNode.disconnect();
  } catch {}

  if (dspInputNode && dspOutputNode) {
    sharedSourceNode.connect(dspInputNode);
    dspOutputNode.connect(sharedAnalyser);
  } else {
    sharedSourceNode.connect(sharedAnalyser);
  }

  try {
    sharedAnalyser.disconnect();
  } catch {}
  sharedAnalyser.connect(sharedAudioContext.destination);
}

/**
 * Registers or updates an optional DSP chain (such as an Equalizer) between the single
 * MediaElementAudioSourceNode and the shared AnalyserNode -> destination.
 */
export function setAudioGraphProcessor(builderFn) {
  activeChainBuilder = typeof builderFn === 'function' ? builderFn : null;

  if (!sharedAudioContext || !sharedSourceNode || !sharedAnalyser) {
    return null;
  }

  if (!activeChainBuilder) {
    dspInputNode = null;
    dspOutputNode = null;
    wireAudioGraph();
    return null;
  }

  const built = activeChainBuilder(sharedAudioContext);
  if (built && built.input && built.output) {
    dspInputNode = built.input;
    dspOutputNode = built.output;
    wireAudioGraph();
    return built;
  }

  dspInputNode = null;
  dspOutputNode = null;
  wireAudioGraph();
  return null;
}

export function getAudioGraphStatus() {
  return {
    isConnected: Boolean(sharedSourceNode && sharedAudioContext),
    hasDspChain: Boolean(dspInputNode && dspOutputNode),
    contextState: sharedAudioContext?.state || 'uninitialized'
  };
}

/**
 * Initializes or retrieves the singleton Web Audio API analyser attached to NOIR's <audio> element.
 */
export function initAudioVisualizer(audioElement) {
  if (typeof window === 'undefined') return null;
  if (!audioElement) {
    audioElement = document.getElementById('noir-audio-element');
  }
  if (!audioElement) return null;

  // Never attach MediaElementAudioSourceNode if the current audio element fell back to non-CORS playback
  // (browsers output silence from a MediaElementAudioSourceNode when CORS was stripped).
  if (audioElement.dataset?.noirCorsBypassed === 'true' && !sharedSourceNode) {
    return null;
  }

  try {
    const AudioContextClass = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextClass) return null;

    if (!sharedAudioContext || sharedAudioContext.state === 'closed') {
      sharedAudioContext = new AudioContextClass();
    }

    if (sharedAudioContext.state === 'suspended') {
      sharedAudioContext.resume().catch(() => {});
    }

    // MediaElementSourceNode can only be created ONCE per HTMLMediaElement instance
    if (!sharedSourceNode || connectedElement !== audioElement) {
      try {
        sharedSourceNode = sharedAudioContext.createMediaElementSource(audioElement);
        sharedAnalyser = sharedAudioContext.createAnalyser();
        sharedAnalyser.fftSize = 128; // 64 frequency bins (0..63) - lightweight & responsive
        sharedAnalyser.smoothingTimeConstant = 0.82; // Natural acoustic inertia without jitter

        if (activeChainBuilder) {
          const built = activeChainBuilder(sharedAudioContext);
          if (built && built.input && built.output) {
            dspInputNode = built.input;
            dspOutputNode = built.output;
          }
        }
        wireAudioGraph();
        connectedElement = audioElement;

        frequencyDataArray = new Uint8Array(sharedAnalyser.frequencyBinCount);
      } catch {
        // If element was already connected in a prior hot reload
        if (!sharedAnalyser && sharedAudioContext) {
          sharedAnalyser = sharedAudioContext.createAnalyser();
          sharedAnalyser.fftSize = 128;
          sharedAnalyser.smoothingTimeConstant = 0.82;
          frequencyDataArray = new Uint8Array(sharedAnalyser.frequencyBinCount);
        }
      }
    }

    return {
      audioContext: sharedAudioContext,
      analyser: sharedAnalyser
    };
  } catch (err) {
    console.warn('Web Audio visualizer setup deferred:', err);
    return null;
  }
}

/**
 * Ensures AudioContext is running after user gestures or track changes.
 */
export function resumeAudioVisualizer() {
  if (sharedAudioContext && sharedAudioContext.state === 'suspended') {
    sharedAudioContext.resume().catch(() => {});
  }
}

/**
 * Extracts normalized bass, midrange, treble, overall energy, and beat pulse metrics.
 * Falls back to smooth organic procedural animation if audio is unavailable or muted by CORS.
 */
export function getAudioMetrics(isPlaying = true) {
  // If analyser is active, read real FFT frequencies
  if (sharedAnalyser && frequencyDataArray) {
    try {
      sharedAnalyser.getByteFrequencyData(frequencyDataArray);

      // Check if real signal is present (non-zero)
      let sum = 0;
      for (let i = 0; i < frequencyDataArray.length; i++) {
        sum += frequencyDataArray[i];
      }

      if (sum > 0 && isPlaying) {
        // Real Audio Spectrum Available:
        // FFT bins (0..63 with sample rate ~44.1kHz -> ~345 Hz per bin)
        // Bass / Sub-bass: bins 1 to 5 (~50Hz - ~180Hz)
        let bassSum = 0;
        let bassCount = 0;
        for (let i = 1; i <= 5; i++) {
          bassSum += frequencyDataArray[i];
          bassCount++;
        }
        const rawBass = bassCount > 0 ? (bassSum / bassCount) / 255 : 0;

        // Midrange (Vocals, acoustic rhythm, keyboards): bins 6 to 22 (~200Hz - ~2200Hz)
        let midSum = 0;
        let midCount = 0;
        for (let i = 6; i <= 22; i++) {
          midSum += frequencyDataArray[i];
          midCount++;
        }
        const rawMid = midCount > 0 ? (midSum / midCount) / 255 : 0;

        // Treble (Hi-hats, air, brilliance): bins 23 to 50 (~2300Hz - ~8500Hz)
        let trebleSum = 0;
        let trebleCount = 0;
        for (let i = 23; i <= 50; i++) {
          trebleSum += frequencyDataArray[i];
          trebleCount++;
        }
        const rawTreble = trebleCount > 0 ? (trebleSum / trebleCount) / 255 : 0;

        // Exponential smoothing (prevents strobe effect and flickering)
        smoothedBass = smoothedBass * 0.82 + rawBass * 0.18;
        smoothedMid = smoothedMid * 0.85 + rawMid * 0.15;
        smoothedTreble = smoothedTreble * 0.88 + rawTreble * 0.12;
        smoothedEnergy = (smoothedBass * 0.5) + (smoothedMid * 0.35) + (smoothedTreble * 0.15);

        // Dynamic beat-onset detection
        bassHistoryAvg = bassHistoryAvg * 0.94 + smoothedBass * 0.06;
        if (smoothedBass > bassHistoryAvg * 1.22 && smoothedBass > 0.2) {
          const delta = (smoothedBass - bassHistoryAvg) * 2.8;
          beatPulse = Math.max(beatPulse, Math.min(1.0, delta));
        } else {
          beatPulse *= 0.91; // Smooth decay (~180ms)
        }

        return {
          bass: smoothedBass,
          mid: smoothedMid,
          treble: smoothedTreble,
          energy: smoothedEnergy,
          beatPulse,
          isAvailable: true
        };
      }
    } catch {
      // Fall through to graceful procedural animation
    }
  }

  // Graceful Fallback (CORS restriction, paused state, or unsupported environment)
  if (!isPlaying) {
    // Restful resting state
    smoothedBass *= 0.94;
    smoothedMid *= 0.94;
    smoothedTreble *= 0.94;
    beatPulse *= 0.9;
    return {
      bass: Math.max(0.08, smoothedBass),
      mid: Math.max(0.05, smoothedMid),
      treble: Math.max(0.03, smoothedTreble),
      energy: 0.06,
      beatPulse: Math.max(0, beatPulse),
      isAvailable: false
    };
  }

  // Organic harmonic breathing simulation for fallback
  const now = typeof performance !== 'undefined' ? performance.now() * 0.001 : Date.now() * 0.001;
  const synthBass = 0.32 + 0.22 * Math.sin(now * 2.4) * Math.sin(now * 1.2);
  const synthMid = 0.28 + 0.18 * Math.cos(now * 3.1);
  const synthTreble = 0.24 + 0.14 * Math.sin(now * 3.8);

  // Soft rhythmic beat pulse
  const rawPulse = Math.max(0, Math.sin(now * 2.8)) ** 4;
  beatPulse = Math.max(beatPulse * 0.92, rawPulse * 0.65);

  smoothedBass = smoothedBass * 0.85 + synthBass * 0.15;
  smoothedMid = smoothedMid * 0.85 + synthMid * 0.15;
  smoothedTreble = smoothedTreble * 0.85 + synthTreble * 0.15;

  return {
    bass: smoothedBass,
    mid: smoothedMid,
    treble: smoothedTreble,
    energy: (smoothedBass * 0.5) + (smoothedMid * 0.35) + (smoothedTreble * 0.15),
    beatPulse,
    isAvailable: false
  };
}

/**
 * Resets smoothed state on track navigation.
 */
export function resetAudioMetrics() {
  smoothedBass = 0.1;
  smoothedMid = 0.08;
  smoothedTreble = 0.05;
  smoothedEnergy = 0.08;
  beatPulse = 0;
  bassHistoryAvg = 0.2;
}
