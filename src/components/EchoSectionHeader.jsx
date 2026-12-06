import React from 'react';
import { ChevronRight } from 'lucide-react';

/**
 * Shared Echo Music section header with optional micro-artwork, uppercase eyebrow,
 * display heading, and trailing pill action.
 */
export default function EchoSectionHeader({ art, eyebrow, title, actionLabel, onAction }) {
  return (
    <div className="echo-section-header">
      <div className="echo-section-title-group">
        {art && (
          <img
            src={art}
            alt=""
            className="echo-section-micro-art"
            loading="lazy"
          />
        )}
        <div style={{ minWidth: 0 }}>
          {eyebrow && <span className="echo-section-eyebrow">{eyebrow}</span>}
          <h2 className="echo-section-title">{title}</h2>
        </div>
      </div>

      {actionLabel && onAction && (
        <button
          type="button"
          onClick={onAction}
          className="echo-chip"
          style={{ padding: '6px 12px', fontSize: '0.76rem' }}
        >
          <span>{actionLabel}</span>
          <ChevronRight size={14} />
        </button>
      )}
    </div>
  );
}
