// NOIR Listening Statistics & Weekly Vibe Summary Service
// Inspired by Echo Music's StatsViewModel & ListeningSummaryViewModel.
// Stores per-user listening durations, deduplicated play counts, and vibe categorization locally.

const STATS_KEY_PREFIX = 'noir_listening_stats';
const MAX_EVENTS = 500;
const DAY_MS = 24 * 60 * 60 * 1000;

export function classifyTrackVibe(trackOrTitle = '', maybeArtist = '', maybeGenre = '') {
  const track = typeof trackOrTitle === 'object' && trackOrTitle !== null
    ? trackOrTitle
    : { title: trackOrTitle, artist: maybeArtist, genre: maybeGenre };

  const text = `${track.title || ''} ${track.artist || ''} ${track.genre || ''} ${track.mood || ''}`.toLowerCase();

  if (text.includes('phonk') || text.includes('drift')) return 'Phonk';
  if (text.includes('lofi') || text.includes('lo-fi') || text.includes('chill') || text.includes('slowed') || text.includes('reverb') || text.includes('sleep')) return 'Chill';
  if (text.includes('sad') || text.includes('broken') || text.includes('lonely') || text.includes('tears') || text.includes('dard') || text.includes('judai')) return 'Melancholic';
  if (text.includes('love') || text.includes('romantic') || text.includes('ishq') || text.includes('pyaar') || text.includes('heart')) return 'Romantic';
  if (text.includes('bass') || text.includes('remix') || text.includes('hardstyle') || text.includes('edm') || text.includes('dance') || text.includes('party')) return 'Energetic';
  if (text.includes('sufi') || text.includes('qawwali') || text.includes('ghazal')) return 'Sufi & Soul';
  if (text.includes('rock') || text.includes('metal') || text.includes('punk')) return 'Rock';
  if (text.includes('rap') || text.includes('hip-hop') || text.includes('hip hop') || text.includes('trap')) return 'Hip-Hop';
  if (text.includes('indie') || text.includes('folk') || text.includes('acoustic') || text.includes('haryanvi')) return 'Indie & Folk';
  if (text.includes('jazz') || text.includes('blues')) return 'Jazz';
  if (text.includes('classical') || text.includes('piano') || text.includes('orchestra')) return 'Classical';
  if (text.includes('punjabi') || text.includes('bhangra')) return 'Punjabi Vibes';
  if (text.includes('bollywood') || text.includes('hindi')) return 'Bollywood';
  return 'Eclectic';
}

function getEmptyStats() {
  return {
    events: [],
    tracks: {}
  };
}

export function loadListeningStats(userId = 'guest') {
  try {
    const raw = localStorage.getItem(`${STATS_KEY_PREFIX}_${userId}`);
    if (!raw) return getEmptyStats();
    const parsed = JSON.parse(raw);
    return {
      events: Array.isArray(parsed?.events) ? parsed.events : [],
      tracks: parsed?.tracks && typeof parsed.tracks === 'object' ? parsed.tracks : {}
    };
  } catch {
    return getEmptyStats();
  }
}

export function saveListeningStats(stats, userId = 'guest') {
  try {
    localStorage.setItem(`${STATS_KEY_PREFIX}_${userId}`, JSON.stringify(stats));
  } catch {}
}

/**
 * Records incremental listened milliseconds and deduplicated play counts for a playback session.
 * A track's playCount only increments once per sessionId, preventing duplicate counting on progress ticks.
 */
export function recordListeningSlice({
  userId = 'guest',
  track,
  deltaMs = 0,
  sessionId = '',
  countAsPlay = false,
  now = Date.now()
}) {
  if (!track || !track.id) return loadListeningStats(userId);
  const safeDeltaMs = Math.max(0, Math.min(60_000, Math.round(Number(deltaMs) || 0)));
  if (safeDeltaMs === 0 && !countAsPlay) return loadListeningStats(userId);

  const stats = loadListeningStats(userId);
  const existing = stats.tracks[track.id] || {
    id: track.id,
    title: track.title || 'Unknown Title',
    artist: track.artist || 'Unknown Artist',
    thumbnail: track.thumbnail || '',
    genre: track.genre || '',
    playCount: 0,
    totalMs: 0,
    lastPlayedAt: now,
    lastSessionId: ''
  };

  const isNewSessionPlay = countAsPlay && (!sessionId || existing.lastSessionId !== sessionId);
  const nextTrackEntry = {
    ...existing,
    title: track.title || existing.title,
    artist: track.artist || existing.artist,
    thumbnail: track.thumbnail || existing.thumbnail,
    genre: track.genre || existing.genre,
    playCount: existing.playCount + (isNewSessionPlay ? 1 : 0),
    totalMs: existing.totalMs + safeDeltaMs,
    lastPlayedAt: now,
    lastSessionId: sessionId || existing.lastSessionId
  };

  stats.tracks[track.id] = nextTrackEntry;

  if (safeDeltaMs > 0 || isNewSessionPlay) {
    // Merge into the latest event if same sessionId within 5 minutes to keep history compact
    const lastEvent = stats.events[stats.events.length - 1];
    if (lastEvent && sessionId && lastEvent.sessionId === sessionId && (now - lastEvent.ts) < 5 * 60_000) {
      lastEvent.durationMs += safeDeltaMs;
      lastEvent.ts = now;
    } else {
      stats.events.push({
        trackId: track.id,
        title: track.title || 'Unknown Title',
        artist: track.artist || 'Unknown Artist',
        vibe: classifyTrackVibe(track),
        durationMs: safeDeltaMs,
        ts: now,
        sessionId: sessionId || `${track.id}-${now}`
      });
      if (stats.events.length > MAX_EVENTS) {
        stats.events = stats.events.slice(-MAX_EVENTS);
      }
    }
  }

  saveListeningStats(stats, userId);
  return stats;
}

export function computeListeningSummary(userId = 'guest', { now = Date.now(), days = 7 } = {}) {
  const stats = loadListeningStats(userId);
  const trackEntries = Object.values(stats.tracks || {});
  const cutoffMs = days > 0 ? now - (days * DAY_MS) : 0;

  const startOfToday = new Date(now);
  startOfToday.setHours(0, 0, 0, 0);
  const todayCutoff = startOfToday.getTime();

  let todayPlayMs = 0;
  let periodPlayMs = 0;
  const vibeTotals = new Map();
  const periodArtistCounts = new Map();

  for (const ev of stats.events) {
    const dur = Number(ev.durationMs) || 0;
    if (ev.ts >= todayCutoff) todayPlayMs += dur;
    if (ev.ts >= cutoffMs) {
      periodPlayMs += dur;
      const vibe = ev.vibe || 'Eclectic';
      vibeTotals.set(vibe, (vibeTotals.get(vibe) || 0) + Math.max(dur, 1000));

      const primaryArtist = String(ev.artist || '').split(',')[0].trim();
      if (primaryArtist) {
        periodArtistCounts.set(primaryArtist, (periodArtistCounts.get(primaryArtist) || 0) + Math.max(dur, 1000));
      }
    }
  }

  const totalPlayMs = trackEntries.reduce((sum, item) => sum + (item.totalMs || 0), 0);
  const totalPlays = trackEntries.reduce((sum, item) => sum + (item.playCount || 0), 0);

  const artistMap = new Map();
  for (const item of trackEntries) {
    const primary = String(item.artist || '').split(',')[0].trim();
    if (!primary) continue;
    const prev = artistMap.get(primary) || { name: primary, playCount: 0, totalMs: 0, thumbnail: item.thumbnail || '' };
    prev.playCount += item.playCount || 0;
    prev.totalMs += item.totalMs || 0;
    if (!prev.thumbnail && item.thumbnail) prev.thumbnail = item.thumbnail;
    artistMap.set(primary, prev);
  }

  const topSongs = [...trackEntries]
    .sort((a, b) => (b.playCount - a.playCount) || (b.totalMs - a.totalMs))
    .slice(0, 5);

  const topArtists = [...artistMap.values()]
    .sort((a, b) => (b.playCount - a.playCount) || (b.totalMs - a.totalMs))
    .slice(0, 5);

  let dominantVibe = 'Eclectic';
  let bestVibeScore = -1;
  for (const [vibe, score] of vibeTotals.entries()) {
    if (score > bestVibeScore) {
      bestVibeScore = score;
      dominantVibe = vibe;
    }
  }

  return {
    todayPlayMs,
    periodPlayMs,
    totalPlayMs,
    totalPlays,
    uniqueSongsCount: trackEntries.length,
    uniqueArtistsCount: artistMap.size,
    dominantVibe,
    topSongs,
    topArtists
  };
}

export function clearListeningStats(userId = 'guest') {
  try {
    localStorage.removeItem(`${STATS_KEY_PREFIX}_${userId}`);
  } catch {}
}
