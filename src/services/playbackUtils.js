export const isRadioTrack = (track, options = {}) => {
  if (options && (options.isRadio === true || options.playbackSource === 'radio')) return true;
  if (options && options.isRadio === false) return false;
  if (!track) return false;
  if (track.isRadio === true || track.playbackSource === 'radio' || track.type === 'radio') return true;
  if (track.isRadio === false) return false;

  const title = String(track.title || '').toLowerCase();
  const artist = String(track.artist || '').toLowerCase();
  const album = String(track.album || '').toLowerCase();
  const genre = String(track.genre || '').toLowerCase();

  // Explicit check for Lo-Fi Radio station patterns
  if (
    title.includes('radio') &&
    (title.includes('lofi') ||
      title.includes('lo-fi') ||
      title.includes('chill') ||
      title.includes('synthwave') ||
      artist.includes('lofi') ||
      album.includes('radio'))
  ) {
    return true;
  }

  if (genre.includes('radio') || (genre.includes('lo-fi') && title.includes('radio'))) {
    return true;
  }

  return false;
};

export const isLoFiOrInstrumentalTrack = (track) => {
  if (!track) return false;
  const title = String(track.title || '').toLowerCase();
  const artist = String(track.artist || '').toLowerCase();
  const album = String(track.album || '').toLowerCase();
  const genre = String(track.genre || '').toLowerCase();

  const lofiTerms = [
    'lo-fi', 'lofi', 'chillhop', 'chill lofi', 'study beats',
    'gaming music', 'valorant', 'synthwave', 'lofi hip hop', 'relaxing beats'
  ];

  return lofiTerms.some(term =>
    title.includes(term) || artist.includes(term) || album.includes(term) || genre.includes(term)
  );
};

export const LANGUAGE_CLUSTERS = {
  hindi_belt: ['hindi', 'haryanvi', 'bhojpuri', 'rajasthani', 'urdu', 'awadhi', 'maithili'],
  punjabi: ['punjabi'],
  south_indian: ['tamil', 'telugu', 'kannada', 'malayalam'],
  bengali_east: ['bengali', 'assamese', 'odia'],
  western: ['english', 'spanish', 'french', 'german', 'italian', 'latin'],
  korean: ['korean'],
  japanese: ['japanese']
};

export const getLanguageCluster = (lang = '') => {
  const clean = String(lang).toLowerCase().trim();
  for (const [cluster, members] of Object.entries(LANGUAGE_CLUSTERS)) {
    if (members.includes(clean)) return cluster;
  }
  return clean || 'unknown';
};

export const areLanguagesCompatible = (seedLang = '', candidateLang = '') => {
  if (!seedLang || !candidateLang) return true;
  const seedCluster = getLanguageCluster(seedLang);
  const candCluster = getLanguageCluster(candidateLang);

  if (seedCluster === candCluster) return true;
  if ((seedCluster === 'hindi_belt' && candCluster === 'punjabi') ||
      (seedCluster === 'punjabi' && candCluster === 'hindi_belt')) {
    return true;
  }
  return false;
};

export const getCleanTrackTitleStem = (rawTitle = '') => {
  let title = String(rawTitle ?? '')
    .normalize('NFKD')
    .replace(/[\u0300-\u036f]/g, '');

  // 1. Remove bracketed / parenthetical qualifiers: (feat. X), (From "Film"), (Duet Version), etc.
  title = title.replace(/\s*\([^)]*\)/g, ' ');
  title = title.replace(/\s*\[[^\]]*\]/g, ' ');

  // 2. Remove common version delimiters: " - Duet Version", " - Female Version", " - Lofi Mix"
  title = title.replace(/\s*[-–—:]\s*(?:duet|female|male|acoustic|unplugged|live|reprise|lofi|lo-fi|slowed|reverb|remix|mix|edit|version|soundtrack|film|audio).*$/i, ' ');

  // 3. Handle mashups / x-overs: "Bairan X Ishq Risk"
  const crossMatch = title.match(/^(.*?)\s+[xX×]\s+(.*)$/);
  if (crossMatch && crossMatch[1].trim().length >= 3) {
    title = crossMatch[1];
  }

  // 4. Strip leftover version descriptors
  title = title.replace(/\b(?:duet|version|original|remix|remastered|re-mastered|live|acoustic|unplugged|cover|reprise|slowed|reverb|sped up|speed up|nightcore|radio edit|extended mix|lofi mix)\b/gi, ' ');

  return title
    .toLowerCase()
    .replace(/[^a-z0-9]/g, '')
    .trim();
};

export const normalizeTrackTitle = (title = '') => getCleanTrackTitleStem(title);

export const createSingleTrackQueue = (track) => track ? [track] : [];

export const buildTrackSearchQuery = (track) => {
  const title = typeof track?.title === 'string' ? track.title.trim() : '';
  if (!title) return '';
  const artist = typeof track.artist === 'string' ? track.artist.trim() : '';
  return [title, artist].filter(Boolean).join(' ');
};

export const appendQueueTrack = (queue, track) => [...(Array.isArray(queue) ? queue : []), track];

export const insertPlayNextTrack = (queue, queueIndex, track) => {
  const list = Array.isArray(queue) ? queue.filter(Boolean) : [];
  if (!track || !track.id) {
    return { queue: list, queueIndex: typeof queueIndex === 'number' ? queueIndex : 0 };
  }
  if (list.length === 0) {
    return { queue: [track], queueIndex: 0 };
  }

  const safeIdx = typeof queueIndex === 'number' && queueIndex >= 0 && queueIndex < list.length
    ? queueIndex
    : 0;
  const activeTrack = list[safeIdx];

  // If the requested track is already the currently playing item, leave the queue untouched.
  if (activeTrack && activeTrack.id === track.id) {
    return { queue: list, queueIndex: safeIdx };
  }

  let adjustedIdx = safeIdx;
  const filtered = [];
  list.forEach((item, idx) => {
    if (item?.id === track.id) {
      if (idx < safeIdx) adjustedIdx -= 1;
      return;
    }
    filtered.push(item);
  });

  const clampedIdx = Math.max(0, Math.min(filtered.length - 1, adjustedIdx));
  const insertAt = filtered.length > 0 ? clampedIdx + 1 : 0;
  const nextQueue = [
    ...filtered.slice(0, insertAt),
    track,
    ...filtered.slice(insertAt)
  ];

  return { queue: nextQueue, queueIndex: filtered.length > 0 ? clampedIdx : 0 };
};

export const getNextQueuedTrack = (queue, queueIndex) => {
  const nextIndex = queueIndex + 1;
  return Array.isArray(queue) && nextIndex >= 0 && nextIndex < queue.length
    ? queue[nextIndex] || null
    : null;
};

export const getPreviousQueueIndex = (queue, queueIndex) => {
  if (!Array.isArray(queue) || queue.length === 0) return -1;
  return queueIndex > 0 ? queueIndex - 1 : queue.length - 1;
};

export const shuffleQueuePreservingCurrent = (queue, currentTrack, queueIndex, random = Math.random) => {
  const remaining = Array.isArray(queue) ? queue.filter((_, index) => index !== queueIndex) : [];
  for (let index = remaining.length - 1; index > 0; index -= 1) {
    const randomValue = Number(random());
    const safeRandomValue = Number.isFinite(randomValue)
      ? Math.min(Math.max(randomValue, 0), 1 - Number.EPSILON)
      : 0;
    const swapIndex = Math.floor(safeRandomValue * (index + 1));
    [remaining[index], remaining[swapIndex]] = [remaining[swapIndex], remaining[index]];
  }
  return currentTrack ? [currentTrack, ...remaining] : remaining;
};

export const getNextRepeatMode = (mode) => {
  if (mode === 'off') return 'all';
  if (mode === 'all') return 'one';
  return 'off';
};

export const pickAutoplayCandidate = (
  tracks,
  { currentTrack, queue = [], recentlyPlayed = [], random = Math.random } = {}
) => {
  const currentTitle = normalizeTrackTitle(currentTrack?.title);
  const queuedTracks = Array.isArray(queue) ? queue : [];
  const recentTracks = Array.isArray(recentlyPlayed) ? recentlyPlayed : [];
  const excludedIds = new Set(
    [...queuedTracks, ...recentTracks]
      .map(track => track?.id)
      .filter(Boolean)
  );

  const candidates = (Array.isArray(tracks) ? tracks : []).filter(track => {
    const normalizedTitle = normalizeTrackTitle(track?.title);
    return Boolean(
      track?.id &&
      typeof track.title === 'string' &&
      track.title.trim() &&
      normalizedTitle &&
      track.id !== currentTrack?.id &&
      !excludedIds.has(track.id) &&
      (!currentTitle || normalizedTitle !== currentTitle)
    );
  });

  if (candidates.length === 0) return null;

  const randomValue = Number(random());
  const safeRandomValue = Number.isFinite(randomValue)
    ? Math.min(Math.max(randomValue, 0), 1 - Number.EPSILON)
    : 0;
  return candidates[Math.floor(safeRandomValue * candidates.length)] || null;
};

export const searchForAutoplayCandidate = async (search, query, options, onError = null) => {
  if (typeof search !== 'function' || !query) return null;
  try {
    const response = await search(query);
    return pickAutoplayCandidate(response?.results, options);
  } catch (error) {
    if (onError) onError(error);
    return null;
  }
};

export const getUpcomingQueueCount = (queue, queueIndex) => {
  if (!Array.isArray(queue) || queue.length === 0) return 0;
  const currentIdx = typeof queueIndex === 'number' && queueIndex >= 0 ? queueIndex : 0;
  return Math.max(0, queue.length - 1 - currentIdx);
};

export const shouldReplenishQueue = ({
  queue,
  queueIndex,
  targetBuffer = 5,
  autoplayEnabled = true,
  isRadio = false
} = {}) => {
  if (!autoplayEnabled || isRadio) return false;
  const upcoming = getUpcomingQueueCount(queue, queueIndex);
  return upcoming < targetBuffer;
};

export const filterEligibleRecommendationTracks = (
  candidates,
  { queue = [], currentTrack = null, recentlyPlayed = [], skippedTracks = [] } = {}
) => {
  const currentStem = getCleanTrackTitleStem(currentTrack?.title);
  const queuedTracks = Array.isArray(queue) ? queue : [];
  const recentTracks = Array.isArray(recentlyPlayed) ? recentlyPlayed : [];
  const skippedList = Array.isArray(skippedTracks) ? skippedTracks : [];

  const allExcluded = [...queuedTracks, ...recentTracks, ...skippedList];
  if (currentTrack) allExcluded.push(currentTrack);

  const excludedIds = new Set(
    allExcluded
      .flatMap(track => [track?.id, track?.saavnId])
      .filter(Boolean)
  );

  const excludedStems = new Set(
    allExcluded
      .map(track => getCleanTrackTitleStem(track?.title))
      .filter(Boolean)
  );

  if (currentStem) excludedStems.add(currentStem);
  if (currentTrack?.id) excludedIds.add(currentTrack.id);
  if (currentTrack?.saavnId) excludedIds.add(currentTrack.saavnId);

  const seedLang = currentTrack?.language || '';
  const seedIsLoFi = isRadioTrack(currentTrack) || isLoFiOrInstrumentalTrack(currentTrack);

  const seenBatchIds = new Set();
  const seenBatchStems = new Set();

  return (Array.isArray(candidates) ? candidates : []).filter(track => {
    if (!track || !track.id || typeof track.title !== 'string') return false;
    if (isRadioTrack(track)) return false;

    // Disallow Lo-Fi / Gaming Instrumental tracks when listening to normal music
    if (!seedIsLoFi && isLoFiOrInstrumentalTrack(track)) return false;

    // Disallow conflicting language tracks when seed language is known
    if (seedLang && track.language && !areLanguagesCompatible(seedLang, track.language)) return false;

    if (excludedIds.has(track.id) || (track.saavnId && excludedIds.has(track.saavnId))) return false;

    const stem = getCleanTrackTitleStem(track.title);
    if (!stem || excludedStems.has(stem)) return false;

    if (seenBatchIds.has(track.id) || (track.saavnId && seenBatchIds.has(track.saavnId))) return false;
    if (seenBatchStems.has(stem)) return false;

    seenBatchIds.add(track.id);
    if (track.saavnId) seenBatchIds.add(track.saavnId);
    seenBatchStems.add(stem);
    return true;
  });
};
