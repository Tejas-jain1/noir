import React, { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTheme } from '../context/ThemeContext';
import { useLibrary } from '../context/LibraryContext';
import { usePlayer } from '../context/PlayerContext';
import {
  Sun,
  Moon,
  Settings,
  ChevronLeft,
  ChevronRight,
  Menu,
  Disc,
  LogOut,
  LogIn,
  Sparkles,
  Search,
  History,
  SlidersHorizontal
} from 'lucide-react';

export default function Navbar({ onOpenSettings, onToggleMobileMenu, onOpenAuth }) {
  const { toggleTheme, isDark } = useTheme();
  const { user, signOut, openInterestPicker } = useLibrary();
  const { openAudioEffects } = usePlayer();
  const navigate = useNavigate();

  const [showUserMenu, setShowUserMenu] = useState(false);
  const userMenuRef = useRef(null);

  useEffect(() => {
    if (!showUserMenu) return;
    const handleOutside = (e) => {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target)) {
        setShowUserMenu(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [showUserMenu]);

  return (
    <header
      className="navbar-header"
      style={{
        height: 'var(--navbar-height)',
        background: 'var(--glass-surface)',
        backdropFilter: 'var(--echo-vibrancy)',
        WebkitBackdropFilter: 'var(--echo-vibrancy)',
        borderBottom: '1px solid var(--border-subtle)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        position: 'sticky',
        top: 0,
        zIndex: 15
      }}
    >
      {/* Left: Mobile Drawer Button, History Pills & Mobile Wordmark */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexShrink: 0 }}>
        <button
          onClick={onToggleMobileMenu}
          className="mobile-only echo-circle-btn"
          style={{ width: '36px', height: '36px' }}
          title="Open menu"
        >
          <Menu size={18} />
        </button>

        <div className="desktop-only" style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
          <button
            onClick={() => window.history.back()}
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
            title="Go back"
          >
            <ChevronLeft size={17} />
          </button>

          <button
            onClick={() => window.history.forward()}
            className="echo-circle-btn"
            style={{ width: '34px', height: '34px' }}
            title="Go forward"
          >
            <ChevronRight size={17} />
          </button>
        </div>

        <div
          onClick={() => navigate('/')}
          className="navbar-brand-link mobile-only"
          style={{ marginLeft: '2px' }}
          title="NOIR - Home"
        >
          <div
            style={{
              width: '26px',
              height: '26px',
              borderRadius: 'var(--radius-sm)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              boxShadow: 'var(--shadow-sm)'
            }}
          >
            <Disc size={14} />
          </div>
          <span className="navbar-brand-title" style={{ letterSpacing: '-0.02em' }}>
            NOIR
          </span>
        </div>
      </div>

      {/* Center: Echo Frosted Quick Search Pill on Desktop */}
      <button
        type="button"
        onClick={() => navigate('/search')}
        className="desktop-only"
        style={{
          alignItems: 'center',
          gap: '10px',
          width: 'min(380px, 38vw)',
          height: '38px',
          padding: '0 16px',
          borderRadius: 'var(--radius-full)',
          backgroundColor: 'var(--bg-surface)',
          border: '1px solid var(--border-subtle)',
          color: 'var(--text-muted)',
          fontSize: '0.84rem',
          fontWeight: 500,
          justifyContent: 'flex-start',
          transition: 'border-color var(--transition-fast), background var(--transition-fast)'
        }}
        title="Search artists, songs, albums or paste a Spotify link"
      >
        <Search size={15} style={{ flexShrink: 0 }} />
        <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
          Artists, Songs, Lyrics &amp; More
        </span>
      </button>

      {/* Right: Echo Music Utility Icons (History, EQ, Theme, Settings Ring, Profile) */}
      <div className="navbar-right-actions">
        <button
          onClick={() => navigate('/recent')}
          className="echo-circle-btn"
          style={{ width: '36px', height: '36px' }}
          title="Recently Played & Listening Insights"
        >
          <History size={16} />
        </button>

        <button
          onClick={() => openAudioEffects && openAudioEffects('eq')}
          className="echo-circle-btn"
          style={{ width: '36px', height: '36px' }}
          title="Equalizer, Speed & Sleep Timer"
        >
          <SlidersHorizontal size={16} />
        </button>

        <button
          onClick={toggleTheme}
          className="echo-circle-btn"
          style={{ width: '36px', height: '36px' }}
          title={isDark ? 'Switch to Light Theme' : 'Switch to Dark Theme'}
        >
          {isDark ? <Sun size={16} /> : <Moon size={16} />}
        </button>

        <button
          onClick={onOpenSettings}
          className="echo-circle-btn accent-ring"
          style={{ width: '36px', height: '36px' }}
          title="Application Settings"
        >
          <Settings size={16} />
        </button>

        {/* User Profile Pill / Auth Button */}
        <div ref={userMenuRef} style={{ position: 'relative' }}>
          {user ? (
            <button
              type="button"
              onClick={() => setShowUserMenu(!showUserMenu)}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
                padding: '3px 10px 3px 3px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--bg-surface)',
                border: '1px solid var(--border-subtle)',
                cursor: 'pointer',
                transition: 'background var(--transition-fast)'
              }}
              title={`Logged in as ${user.email}`}
            >
              <div
                style={{
                  width: '28px',
                  height: '28px',
                  borderRadius: '50%',
                  backgroundColor: 'var(--accent-solid)',
                  color: 'var(--accent-text)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontSize: '0.75rem',
                  fontWeight: 700
                }}
              >
                {(user.email?.[0] || 'U').toUpperCase()}
              </div>
              <span
                className="desktop-only"
                style={{
                  fontSize: '0.8rem',
                  fontWeight: 600,
                  color: 'var(--text-primary)',
                  maxWidth: '100px',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  whiteSpace: 'nowrap'
                }}
              >
                {user.user_metadata?.display_name || user.email?.split('@')[0] || 'User'}
              </span>
            </button>
          ) : (
            <button
              onClick={onOpenAuth}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '6px',
                padding: '7px 14px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--accent-solid)',
                color: 'var(--accent-text)',
                fontSize: '0.8rem',
                fontWeight: 700,
                border: 'none',
                cursor: 'pointer',
                transition: 'opacity var(--transition-fast)'
              }}
              title="Sign in with Supabase"
            >
              <LogIn size={14} />
              <span className="desktop-only">Sign In</span>
            </button>
          )}

          {user && showUserMenu && (
            <div
              className="echo-glass-strong animate-fade-in"
              style={{
                position: 'absolute',
                top: 'calc(100% + 10px)',
                right: 0,
                borderRadius: 'var(--radius-xl)',
                padding: '8px',
                minWidth: '210px',
                zIndex: 120,
                display: 'flex',
                flexDirection: 'column',
                gap: '4px'
              }}
            >
              <div style={{ padding: '8px 12px', borderBottom: '1px solid var(--border-subtle)' }}>
                <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)', fontWeight: 600 }}>Signed in as</div>
                <div style={{ fontSize: '0.82rem', fontWeight: 700, color: 'var(--text-primary)', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {user.email}
                </div>
              </div>

              <button
                onClick={() => {
                  setShowUserMenu(false);
                  openInterestPicker();
                }}
                className="popover-item"
              >
                <Sparkles size={15} style={{ color: 'var(--echo-accent)' }} />
                <span>Music Interests</span>
              </button>

              <button
                onClick={() => {
                  setShowUserMenu(false);
                  signOut();
                }}
                className="popover-item"
                style={{ color: 'var(--text-secondary)' }}
              >
                <LogOut size={15} />
                <span>Sign Out</span>
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
