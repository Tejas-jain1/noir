import React from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { Home, Search, Compass, Library, Heart } from 'lucide-react';
import { useLibrary } from '../context/LibraryContext';

export default function MobileNav() {
  const location = useLocation();
  const { likedSongs } = useLibrary();

  const links = [
    { to: '/', label: 'Home', icon: Home },
    { to: '/search', label: 'Search', icon: Search },
    { to: '/explore', label: 'Explore', icon: Compass },
    { to: '/library', label: 'Library', icon: Library },
    { to: '/liked', label: 'Liked', icon: Heart, badge: likedSongs.length }
  ];

  return (
    <nav
      className="mobile-only mobile-bottom-nav echo-floating-mobile-nav"
      style={{
        height: 'var(--mobile-nav-height)',
        display: 'grid',
        gridTemplateColumns: 'repeat(5, 1fr)',
        alignItems: 'center',
        position: 'sticky',
        bottom: '8px',
        zIndex: 25,
        userSelect: 'none',
        padding: '0 6px'
      }}
    >
      {links.map(({ to, label, icon: Icon, badge }) => {
        const isActive = location.pathname === to;
        return (
          <NavLink
            key={to}
            to={to}
            style={{
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '3px',
              height: '50px',
              borderRadius: 'var(--radius-full)',
              backgroundColor: isActive ? 'var(--glass-pill-active)' : 'transparent',
              color: isActive ? 'var(--text-primary)' : 'var(--text-muted)',
              fontSize: '0.66rem',
              fontWeight: isActive ? 700 : 550,
              position: 'relative',
              transition: 'background var(--transition-fast), color var(--transition-fast)'
            }}
          >
            <div style={{ position: 'relative', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <Icon size={19} style={{ color: isActive ? 'var(--echo-accent)' : 'currentColor' }} />
              {badge !== undefined && badge > 0 && (
                <span
                  style={{
                    position: 'absolute',
                    top: '-3px',
                    right: '-7px',
                    width: '7px',
                    height: '7px',
                    borderRadius: '50%',
                    backgroundColor: 'var(--echo-accent)'
                  }}
                />
              )}
            </div>
            <span>{label}</span>
          </NavLink>
        );
      })}
    </nav>
  );
}
