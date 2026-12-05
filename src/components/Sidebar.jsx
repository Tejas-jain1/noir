import React from 'react';
import { NavLink, useNavigate, useLocation } from 'react-router-dom';
import { useLibrary } from '../context/LibraryContext';
import {
  Home,
  Search,
  Compass,
  Library,
  Heart,
  Clock,
  Plus,
  Music2,
  Disc,
  ChevronLeft,
  ChevronRight
} from 'lucide-react';

export default function Sidebar({
  isCollapsed = false,
  setIsCollapsed = () => {},
  onOpenCreatePlaylist,
  onNavigate = null,
  className = ''
}) {
  const { playlists, likedSongs } = useLibrary();
  const navigate = useNavigate();
  const location = useLocation();

  const handleLinkClick = (to) => {
    navigate(to);
    if (onNavigate) onNavigate();
  };

  const navLinks = [
    { to: '/', label: 'Home', icon: Home },
    { to: '/search', label: 'Search', icon: Search },
    { to: '/explore', label: 'Explore', icon: Compass },
    { to: '/library', label: 'Library', icon: Library },
    { to: '/liked', label: 'Liked Songs', icon: Heart, badge: likedSongs.length },
    { to: '/recent', label: 'History', icon: Clock }
  ];

  return (
    <aside
      className={className}
      style={{
        width: isCollapsed ? 'var(--sidebar-collapsed-width)' : 'var(--sidebar-width)',
        background: 'var(--glass-surface)',
        backdropFilter: 'var(--echo-vibrancy)',
        WebkitBackdropFilter: 'var(--echo-vibrancy)',
        borderRight: '1px solid var(--border-subtle)',
        display: 'flex',
        flexDirection: 'column',
        height: '100%',
        transition: 'width var(--transition-normal)',
        position: 'relative',
        zIndex: 20,
        userSelect: 'none'
      }}
    >
      {/* Echo Brand Header */}
      <div
        style={{
          height: 'var(--navbar-height)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: isCollapsed ? 'center' : 'space-between',
          padding: isCollapsed ? '0 12px' : '0 20px',
          borderBottom: '1px solid var(--border-subtle)'
        }}
      >
        <div
          onClick={() => handleLinkClick('/')}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '11px',
            cursor: 'pointer'
          }}
        >
          <div
            style={{
              width: '36px',
              height: '36px',
              borderRadius: 'var(--radius-md)',
              backgroundColor: 'var(--accent-solid)',
              color: 'var(--accent-text)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontWeight: 900,
              boxShadow: 'var(--shadow-sm)',
              flexShrink: 0
            }}
          >
            <Disc size={19} className="brand-logo-spin" />
          </div>

          {!isCollapsed && (
            <div style={{ minWidth: 0 }}>
              <span
                style={{
                  fontFamily: 'var(--font-display)',
                  fontWeight: 800,
                  fontSize: '1.25rem',
                  letterSpacing: '-0.02em',
                  color: 'var(--text-primary)',
                  display: 'block',
                  lineHeight: 1.05
                }}
              >
                NOIR
              </span>
              <span
                style={{
                  display: 'block',
                  fontSize: '0.62rem',
                  fontWeight: 700,
                  letterSpacing: '0.12em',
                  textTransform: 'uppercase',
                  color: 'var(--text-muted)',
                  marginTop: '2px'
                }}
              >
                Soundscape
              </span>
            </div>
          )}
        </div>

        <button
          onClick={() => setIsCollapsed(!isCollapsed)}
          className="desktop-only"
          style={{
            color: 'var(--text-secondary)',
            width: '30px',
            height: '30px',
            borderRadius: 'var(--radius-full)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: 'var(--bg-surface)',
            border: '1px solid var(--border-subtle)',
            flexShrink: 0
          }}
          title={isCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
        >
          {isCollapsed ? <ChevronRight size={15} /> : <ChevronLeft size={15} />}
        </button>
      </div>

      {/* Echo Pill Navigation */}
      <div style={{ padding: '14px 12px', display: 'flex', flexDirection: 'column', gap: '4px' }}>
        {navLinks.map(({ to, label, icon: Icon, badge }) => {
          const isActive = location.pathname === to;
          return (
            <NavLink
              key={to}
              to={to}
              onClick={() => {
                if (onNavigate) onNavigate();
              }}
              title={label}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '12px',
                padding: isCollapsed ? '11px' : '10px 14px',
                justifyContent: isCollapsed ? 'center' : 'flex-start',
                borderRadius: 'var(--radius-full)',
                color: isActive ? 'var(--text-primary)' : 'var(--text-secondary)',
                backgroundColor: isActive ? 'var(--glass-pill-active)' : 'transparent',
                border: isActive ? '1px solid var(--border-medium)' : '1px solid transparent',
                fontWeight: isActive ? 700 : 550,
                fontSize: '0.86rem',
                transition: 'all var(--transition-fast)'
              }}
            >
              <Icon
                size={18}
                style={{
                  color: isActive ? 'var(--echo-accent)' : 'currentColor',
                  flexShrink: 0
                }}
              />

              {!isCollapsed && (
                <span style={{ flex: 1, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {label}
                </span>
              )}

              {!isCollapsed && badge !== undefined && badge > 0 && (
                <span
                  style={{
                    fontSize: '0.7rem',
                    padding: '2px 8px',
                    borderRadius: 'var(--radius-full)',
                    backgroundColor: 'var(--glass-pill)',
                    color: 'var(--text-primary)',
                    fontWeight: 700
                  }}
                >
                  {badge}
                </span>
              )}
            </NavLink>
          );
        })}
      </div>

      <div style={{ height: '1px', backgroundColor: 'var(--border-subtle)', margin: '2px 16px 12px' }} />

      {/* Playlists Shelf */}
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', overflow: 'hidden', padding: '0 12px' }}>
        {!isCollapsed && (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              padding: '4px 12px 10px',
              fontSize: '0.68rem',
              fontWeight: 700,
              textTransform: 'uppercase',
              letterSpacing: '0.1em',
              color: 'var(--text-muted)'
            }}
          >
            <span>Playlists</span>
            <button
              onClick={() => {
                if (onOpenCreatePlaylist) onOpenCreatePlaylist();
                if (onNavigate) onNavigate();
              }}
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                width: '26px',
                height: '26px',
                borderRadius: 'var(--radius-full)',
                backgroundColor: 'var(--bg-surface)',
                border: '1px solid var(--border-subtle)',
                color: 'var(--text-primary)'
              }}
              title="Create new playlist"
            >
              <Plus size={14} />
            </button>
          </div>
        )}

        <div
          style={{
            flex: 1,
            overflowY: 'auto',
            display: 'flex',
            flexDirection: 'column',
            gap: '4px',
            paddingRight: '4px'
          }}
        >
          {playlists.map((pl) => {
            const isPlActive = location.pathname === `/playlist/${pl.id}`;
            const count = pl.tracks ? pl.tracks.length : (pl.trackIds ? pl.trackIds.length : 0);
            const cover = pl.artwork || pl.tracks?.[0]?.thumbnail || null;

            return (
              <NavLink
                key={pl.id}
                to={`/playlist/${pl.id}`}
                onClick={() => {
                  if (onNavigate) onNavigate();
                }}
                title={pl.name}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '10px',
                  padding: isCollapsed ? '8px' : '7px 10px',
                  justifyContent: isCollapsed ? 'center' : 'flex-start',
                  borderRadius: 'var(--radius-md)',
                  color: isPlActive ? 'var(--text-primary)' : 'var(--text-secondary)',
                  backgroundColor: isPlActive ? 'var(--glass-pill-active)' : 'transparent',
                  border: isPlActive ? '1px solid var(--border-subtle)' : '1px solid transparent',
                  fontSize: '0.84rem',
                  fontWeight: isPlActive ? 650 : 500,
                  transition: 'background var(--transition-fast)'
                }}
              >
                {cover ? (
                  <img
                    src={cover}
                    alt=""
                    style={{
                      width: '32px',
                      height: '32px',
                      borderRadius: 'var(--radius-sm)',
                      objectFit: 'cover',
                      flexShrink: 0,
                      border: '1px solid var(--border-subtle)'
                    }}
                  />
                ) : (
                  <div
                    style={{
                      width: '32px',
                      height: '32px',
                      borderRadius: 'var(--radius-sm)',
                      backgroundColor: 'var(--bg-surface)',
                      border: '1px solid var(--border-subtle)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      flexShrink: 0
                    }}
                  >
                    <Music2 size={15} style={{ color: isPlActive ? 'var(--echo-accent)' : 'var(--text-muted)' }} />
                  </div>
                )}

                {!isCollapsed && (
                  <div style={{ flex: 1, overflow: 'hidden' }}>
                    <div style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                      {pl.name}
                    </div>
                    <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)' }}>
                      {count} {count === 1 ? 'song' : 'songs'}
                    </div>
                  </div>
                )}
              </NavLink>
            );
          })}
        </div>
      </div>

      {/* Footer New Playlist Floating Pill */}
      <div style={{ padding: isCollapsed ? '12px' : '14px 16px', borderTop: '1px solid var(--border-subtle)' }}>
        <button
          onClick={() => {
            if (onOpenCreatePlaylist) onOpenCreatePlaylist();
            if (onNavigate) onNavigate();
          }}
          style={{
            width: '100%',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            padding: isCollapsed ? '11px' : '10px 16px',
            borderRadius: 'var(--radius-full)',
            backgroundColor: 'var(--accent-solid)',
            color: 'var(--accent-text)',
            fontWeight: 700,
            fontSize: '0.84rem',
            boxShadow: 'var(--shadow-sm)',
            transition: 'transform var(--transition-fast), opacity var(--transition-fast)'
          }}
          title="Create Playlist"
        >
          <Plus size={17} />
          {!isCollapsed && <span>New Playlist</span>}
        </button>
      </div>
    </aside>
  );
}
