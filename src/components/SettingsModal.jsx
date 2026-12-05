import React, { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useLibrary } from '../context/LibraryContext';
import { useTheme } from '../context/ThemeContext';
import { usePlayer } from '../context/PlayerContext';
import {
  Settings,
  X,
  Sun,
  Moon,
  User,
  LogIn,
  LogOut,
  Sparkles,
  SlidersHorizontal,
  Download,
  Upload,
  Search,
  BarChart3,
  ChevronRight
} from 'lucide-react';

export default function SettingsModal({ isOpen, onClose, onOpenAuth }) {
  const navigate = useNavigate();
  const { user, signOut, openInterestPicker, exportLibraryBackup, restoreLibraryBackup, showToast } = useLibrary();
  const { toggleTheme, isDark } = useTheme();
  const { openAudioEffects } = usePlayer();
  const restoreFileRef = useRef(null);
  const [searchQuery, setSearchQuery] = useState('');

  if (!isOpen) return null;

  const q = searchQuery.trim().toLowerCase();
  const matches = (keywords) => !q || keywords.some((kw) => kw.includes(q));

  const userInitial = user?.email ? user.email.charAt(0).toUpperCase() : 'U';
  const displayName = user?.user_metadata?.display_name || user?.email?.split('@')[0] || 'User';

  return (
    <div className="settings-modal-overlay" onClick={onClose}>
      <div
        className="settings-modal-card animate-slide-up"
        onClick={(e) => e.stopPropagation()}
        style={{ maxWidth: '490px' }}
      >
        {/* Echo Settings Header */}
        <div className="settings-modal-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <Settings size={20} style={{ color: 'var(--echo-accent)' }} />
            <h3 style={{ fontFamily: 'var(--font-display)', fontSize: '1.25rem', fontWeight: 800, margin: 0 }}>
              Settings
            </h3>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close Settings"
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
          >
            <X size={18} />
          </button>
        </div>

        {/* Body */}
        <div className="settings-modal-body" style={{ gap: '18px' }}>
          {/* Echo Searchable Settings Pill */}
          <div style={{ position: 'relative' }}>
            <Search size={16} style={{ position: 'absolute', left: '14px', top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search settings..."
              style={{
                width: '100%',
                height: '42px',
                padding: searchQuery ? '0 36px 0 40px' : '0 16px 0 40px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--bg-input)',
                border: '1px solid var(--border-subtle)',
                color: 'var(--text-primary)',
                fontSize: '0.86rem'
              }}
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                style={{
                  position: 'absolute',
                  right: '10px',
                  top: '50%',
                  transform: 'translateY(-50%)',
                  color: 'var(--text-muted)',
                  padding: '4px'
                }}
              >
                <X size={14} />
              </button>
            )}
          </div>

          {/* 1. Account & Personalization Group */}
          {matches(['profile', 'account', 'preferences', 'sign in', 'sign out', 'music']) && (
            <section>
              <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '8px', paddingLeft: '4px' }}>
                Account &amp; Profile
              </span>

              <div className="echo-settings-group">
                <div className="echo-settings-row">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px', minWidth: 0 }}>
                    <div
                      style={{
                        width: '42px',
                        height: '42px',
                        borderRadius: '50%',
                        backgroundColor: user ? 'var(--accent-solid)' : 'var(--bg-surface)',
                        color: user ? 'var(--accent-text)' : 'var(--text-muted)',
                        border: user ? 'none' : '1px solid var(--border-medium)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontSize: '1.05rem',
                        fontWeight: 700,
                        flexShrink: 0
                      }}
                    >
                      {user ? userInitial : <User size={19} />}
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <h4 style={{ fontSize: '0.92rem', fontWeight: 700, margin: 0, color: 'var(--text-primary)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                        {user ? displayName : 'Guest Listener'}
                      </h4>
                      <p style={{ fontSize: '0.76rem', color: 'var(--text-secondary)', margin: '2px 0 0', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                        {user ? user.email : 'Sign in to sync your playlists & liked tracks'}
                      </p>
                    </div>
                  </div>

                  {user ? (
                    <span
                      style={{
                        fontSize: '0.68rem',
                        fontWeight: 700,
                        textTransform: 'uppercase',
                        padding: '3px 9px',
                        borderRadius: 'var(--radius-full)',
                        backgroundColor: 'var(--echo-accent-soft)',
                        color: 'var(--echo-accent)',
                        flexShrink: 0
                      }}
                    >
                      Synced
                    </span>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        if (onOpenAuth) onOpenAuth();
                        else onClose();
                      }}
                      style={{
                        display: 'inline-flex',
                        alignItems: 'center',
                        gap: '6px',
                        padding: '7px 13px',
                        borderRadius: 'var(--radius-full)',
                        backgroundColor: 'var(--accent-solid)',
                        color: 'var(--accent-text)',
                        fontSize: '0.78rem',
                        fontWeight: 700,
                        flexShrink: 0
                      }}
                    >
                      <LogIn size={13} />
                      <span>Sign In</span>
                    </button>
                  )}
                </div>

                <button
                  type="button"
                  onClick={() => {
                    onClose();
                    openInterestPicker();
                  }}
                  className="echo-settings-row"
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <Sparkles size={17} style={{ color: 'var(--echo-accent)' }} />
                    <div>
                      <div style={{ fontSize: '0.88rem', fontWeight: 650 }}>Music Preferences</div>
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>Customize favorite genres &amp; artists</div>
                    </div>
                  </div>
                  <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                </button>

                {user && (
                  <button
                    type="button"
                    onClick={() => signOut()}
                    className="echo-settings-row"
                    style={{ color: '#f87171' }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                      <LogOut size={17} />
                      <span style={{ fontSize: '0.88rem', fontWeight: 650 }}>Sign Out</span>
                    </div>
                  </button>
                )}
              </div>
            </section>
          )}

          {/* 2. Appearance Theme Group */}
          {matches(['appearance', 'theme', 'dark', 'light']) && (
            <section>
              <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '8px', paddingLeft: '4px' }}>
                Appearance
              </span>

              <div className="echo-settings-group" style={{ padding: '12px' }}>
                <div className="echo-segmented-control">
                  <button
                    type="button"
                    onClick={() => {
                      if (!isDark) toggleTheme();
                    }}
                    className={`echo-segmented-btn ${isDark ? 'active' : ''}`}
                  >
                    <Moon size={15} />
                    <span>Dark Glass</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      if (isDark) toggleTheme();
                    }}
                    className={`echo-segmented-btn ${!isDark ? 'active' : ''}`}
                  >
                    <Sun size={15} />
                    <span>Light Glass</span>
                  </button>
                </div>
              </div>
            </section>
          )}

          {/* 3. Audio & Insights Group */}
          {matches(['audio', 'equalizer', 'eq', 'speed', 'sleep', 'timer', 'insights', 'stats']) && (
            <section>
              <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '8px', paddingLeft: '4px' }}>
                Audio &amp; Playback
              </span>

              <div className="echo-settings-group">
                <button
                  type="button"
                  onClick={() => {
                    onClose();
                    openAudioEffects();
                  }}
                  className="echo-settings-row"
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <SlidersHorizontal size={17} style={{ color: 'var(--echo-accent)' }} />
                    <div>
                      <div style={{ fontSize: '0.88rem', fontWeight: 650 }}>10-Band Equalizer &amp; Effects</div>
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>EQ presets, playback speed, pitch lock &amp; sleep timer</div>
                    </div>
                  </div>
                  <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                </button>

                <button
                  type="button"
                  onClick={() => {
                    onClose();
                    navigate('/recent');
                  }}
                  className="echo-settings-row"
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <BarChart3 size={17} style={{ color: 'var(--text-primary)' }} />
                    <div>
                      <div style={{ fontSize: '0.88rem', fontWeight: 650 }}>Listening Insights &amp; History</div>
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>View weekly vibe &amp; top played tracks</div>
                    </div>
                  </div>
                  <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                </button>
              </div>
            </section>
          )}

          {/* 4. Data & Backup Group */}
          {matches(['backup', 'restore', 'export', 'import', 'json', 'library']) && (
            <section>
              <span className="echo-page-eyebrow" style={{ display: 'block', marginBottom: '8px', paddingLeft: '4px' }}>
                Data &amp; Backup
              </span>

              <div className="echo-settings-group">
                <button
                  type="button"
                  onClick={() => {
                    const payload = exportLibraryBackup();
                    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
                    const url = URL.createObjectURL(blob);
                    const link = document.createElement('a');
                    link.href = url;
                    link.download = `noir-backup-${new Date().toISOString().slice(0, 10)}.json`;
                    document.body.appendChild(link);
                    link.click();
                    link.remove();
                    URL.revokeObjectURL(url);
                    showToast('Library backup exported', 'success');
                  }}
                  className="echo-settings-row"
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <Download size={17} style={{ color: 'var(--text-primary)' }} />
                    <div>
                      <div style={{ fontSize: '0.88rem', fontWeight: 650 }}>Export Library Backup</div>
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>Download playlists, likes &amp; settings as JSON</div>
                    </div>
                  </div>
                  <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                </button>

                <button
                  type="button"
                  onClick={() => restoreFileRef.current?.click()}
                  className="echo-settings-row"
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <Upload size={17} style={{ color: 'var(--text-primary)' }} />
                    <div>
                      <div style={{ fontSize: '0.88rem', fontWeight: 650 }}>Restore Backup</div>
                      <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>Import a validated NOIR JSON backup</div>
                    </div>
                  </div>
                  <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                </button>

                <input
                  ref={restoreFileRef}
                  type="file"
                  accept="application/json,.json"
                  style={{ display: 'none' }}
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    e.target.value = '';
                    if (!file) return;
                    const reader = new FileReader();
                    reader.onload = () => restoreLibraryBackup(String(reader.result || ''));
                    reader.readAsText(file);
                  }}
                />
              </div>
            </section>
          )}
        </div>
      </div>
    </div>
  );
}
