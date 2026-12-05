import React, { useEffect, useState } from 'react';
import { usePlayer } from '../context/PlayerContext';
import {
  EQ_FREQUENCIES,
  EQ_FREQUENCY_LABELS,
  EQ_PRESETS,
  getEqPresetById
} from '../services/audioEqualizerService';
import { SlidersHorizontal, Clock, Gauge, X, RotateCcw, Power } from 'lucide-react';

function formatCountdown(seconds) {
  const s = Math.max(0, Math.floor(Number(seconds) || 0));
  const hrs = Math.floor(s / 3600);
  const mins = Math.floor((s % 3600) / 60);
  const rem = s % 60;
  if (hrs > 0) return `${hrs}:${mins < 10 ? '0' : ''}${mins}:${rem < 10 ? '0' : ''}${rem}`;
  return `${mins}:${rem < 10 ? '0' : ''}${rem}`;
}

export default function AudioEffectsModal() {
  const {
    isAudioEffectsOpen,
    closeAudioEffects,
    playbackRate,
    preservesPitch,
    setPlaybackSpeed,
    togglePreservesPitch,
    eqSettings,
    updateEqSettings,
    resetEqSettings,
    sleepTimerMode,
    sleepTimerRemainingSec,
    startSleepTimer,
    clearSleepTimer
  } = usePlayer();

  const [tab, setTab] = useState('eq'); // 'eq' | 'speed-sleep'

  useEffect(() => {
    if (!isAudioEffectsOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') closeAudioEffects();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isAudioEffectsOpen, closeAudioEffects]);

  if (!isAudioEffectsOpen) return null;

  const speedPresets = [0.75, 1.0, 1.25, 1.5, 1.75, 2.0];
  const sleepPresets = [
    { label: '15 min', value: 15 },
    { label: '30 min', value: 30 },
    { label: '45 min', value: 45 },
    { label: '60 min', value: 60 },
    { label: 'End of track', value: 'end_of_track' }
  ];

  const handleSelectPreset = (presetId) => {
    const preset = getEqPresetById(presetId);
    updateEqSettings({
      enabled: presetId !== 'flat',
      presetId: preset.id,
      preamp: preset.preamp,
      bands: [...preset.bands]
    });
  };

  const handleBandChange = (index, val) => {
    const nextBands = [...(eqSettings.bands || Array(10).fill(0))];
    nextBands[index] = parseFloat(val);
    updateEqSettings({
      ...eqSettings,
      enabled: true,
      presetId: 'custom',
      bands: nextBands
    });
  };

  return (
    <div className="settings-modal-overlay" onClick={closeAudioEffects}>
      <div
        className="settings-modal-card animate-slide-up"
        style={{ maxWidth: '520px' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <SlidersHorizontal size={20} style={{ color: 'var(--echo-accent)' }} />
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.2rem', fontWeight: 800, margin: 0 }}>
              Audio &amp; Sleep Timer
            </h3>
          </div>
          <button
            type="button"
            onClick={closeAudioEffects}
            aria-label="Close Audio Controls"
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={18} />
          </button>
        </div>

        <div className="settings-modal-body" style={{ gap: '16px' }}>
          {/* Echo Segmented Pill Switcher */}
          <div className="echo-segmented-control">
            <button
              type="button"
              onClick={() => setTab('eq')}
              className={`echo-segmented-btn ${tab === 'eq' ? 'active' : ''}`}
            >
              <SlidersHorizontal size={14} />
              <span>Equalizer</span>
            </button>
            <button
              type="button"
              onClick={() => setTab('speed-sleep')}
              className={`echo-segmented-btn ${tab === 'speed-sleep' ? 'active' : ''}`}
            >
              <Clock size={14} />
              <span>Speed &amp; Sleep</span>
            </button>
          </div>

          {tab === 'eq' ? (
            <section className="echo-settings-group" style={{ padding: '16px' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '12px' }}>
                <span className="echo-page-eyebrow">10-Band Audio Equalizer</span>

                <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                  <button
                    type="button"
                    onClick={resetEqSettings}
                    className="echo-chip"
                    style={{ padding: '5px 10px', fontSize: '0.73rem' }}
                    title="Reset Equalizer to Flat"
                  >
                    <RotateCcw size={12} />
                    <span>Reset</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => updateEqSettings({ ...eqSettings, enabled: !eqSettings.enabled })}
                    className={`echo-chip ${eqSettings.enabled ? 'active' : ''}`}
                    style={{ padding: '5px 12px', fontSize: '0.73rem' }}
                  >
                    <Power size={12} />
                    <span>{eqSettings.enabled ? 'ON' : 'OFF'}</span>
                  </button>
                </div>
              </div>

              <div className="echo-chip-row" style={{ marginBottom: '14px' }}>
                {EQ_PRESETS.map((preset) => {
                  const active = eqSettings.presetId === preset.id;
                  return (
                    <button
                      key={preset.id}
                      type="button"
                      onClick={() => handleSelectPreset(preset.id)}
                      className={`echo-chip ${active ? 'active' : ''}`}
                      style={{ padding: '6px 12px', fontSize: '0.75rem' }}
                    >
                      {preset.name}
                    </button>
                  );
                })}
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '10px 16px', opacity: eqSettings.enabled ? 1 : 0.65 }}>
                {EQ_FREQUENCIES.map((freq, idx) => {
                  const gainVal = eqSettings.bands?.[idx] ?? 0;
                  return (
                    <div key={freq} style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                      <span style={{ width: '34px', fontSize: '0.72rem', fontWeight: 700, color: 'var(--text-muted)', fontVariantNumeric: 'tabular-nums' }}>
                        {EQ_FREQUENCY_LABELS[idx]}
                      </span>
                      <input
                        type="range"
                        min={-12}
                        max={12}
                        step={0.5}
                        value={gainVal}
                        aria-label={`${EQ_FREQUENCY_LABELS[idx]} Hz`}
                        onChange={(e) => handleBandChange(idx, e.target.value)}
                        style={{ flex: 1, cursor: 'pointer' }}
                      />
                      <span style={{ width: '38px', textAlign: 'right', fontSize: '0.72rem', color: 'var(--text-secondary)', fontVariantNumeric: 'tabular-nums' }}>
                        {gainVal > 0 ? `+${gainVal}` : gainVal}dB
                      </span>
                    </div>
                  );
                })}
              </div>
            </section>
          ) : (
            <>
              {/* Sleep Timer */}
              <section className="echo-settings-group" style={{ padding: '16px' }}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '12px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <Clock size={16} style={{ color: 'var(--echo-accent)' }} />
                    <span className="echo-page-eyebrow">Sleep Timer</span>
                  </div>

                  {sleepTimerMode !== 'off' && (
                    <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                      <span
                        style={{
                          fontSize: '0.74rem',
                          fontWeight: 700,
                          padding: '3px 9px',
                          borderRadius: 'var(--radius-full)',
                          backgroundColor: 'var(--echo-accent-soft)',
                          color: 'var(--echo-accent)',
                          fontVariantNumeric: 'tabular-nums'
                        }}
                      >
                        {sleepTimerMode === 'end_of_track' ? 'Ends after track' : formatCountdown(sleepTimerRemainingSec)}
                      </span>
                      <button
                        type="button"
                        onClick={() => clearSleepTimer(false)}
                        className="echo-chip"
                        style={{ padding: '4px 10px', fontSize: '0.72rem' }}
                      >
                        Cancel
                      </button>
                    </div>
                  )}
                </div>

                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                  {sleepPresets.map((item) => {
                    const isActive =
                      (item.value === 'end_of_track' && sleepTimerMode === 'end_of_track') ||
                      (typeof item.value === 'number' && sleepTimerMode === 'countdown' && Math.ceil(sleepTimerRemainingSec / 60) === item.value);
                    return (
                      <button
                        key={String(item.value)}
                        type="button"
                        onClick={() => startSleepTimer(item.value)}
                        className={`echo-chip ${isActive ? 'active' : ''}`}
                        style={{ padding: '7px 14px', fontSize: '0.78rem' }}
                      >
                        {item.label}
                      </button>
                    );
                  })}
                </div>
              </section>

              {/* Playback Speed & Pitch Lock */}
              <section className="echo-settings-group" style={{ padding: '16px' }}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '12px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <Gauge size={16} style={{ color: 'var(--echo-accent)' }} />
                    <span className="echo-page-eyebrow">
                      Playback Speed · {playbackRate.toFixed(2)}x
                    </span>
                  </div>

                  <button
                    type="button"
                    onClick={togglePreservesPitch}
                    className={`echo-chip ${preservesPitch ? 'active' : ''}`}
                    style={{ padding: '5px 11px', fontSize: '0.72rem' }}
                    title="Keep vocal pitch unchanged when altering playback speed"
                  >
                    {preservesPitch ? 'Pitch Lock: ON' : 'Pitch Lock: OFF'}
                  </button>
                </div>

                <input
                  type="range"
                  min={0.5}
                  max={2.0}
                  step={0.05}
                  value={playbackRate}
                  onChange={(e) => setPlaybackSpeed(e.target.value)}
                  style={{ width: '100%', cursor: 'pointer', marginBottom: '12px' }}
                />

                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
                  {speedPresets.map((spd) => {
                    const active = Math.abs(playbackRate - spd) < 0.01;
                    return (
                      <button
                        key={spd}
                        type="button"
                        onClick={() => setPlaybackSpeed(spd)}
                        className={`echo-chip ${active ? 'active' : ''}`}
                        style={{ padding: '6px 12px', fontSize: '0.76rem' }}
                      >
                        {spd}x
                      </button>
                    );
                  })}
                </div>
              </section>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
