import {
  isRadioTrack,
  normalizeTrackTitle,
  getCleanTrackTitleStem,
  areLanguagesCompatible,
  isLoFiOrInstrumentalTrack,
  getLanguageCluster
} from './playbackUtils.js';

const GENRES = {
  'hip-hop': {
    label: 'Hip-hop',
    aliases: ['hip-hop', 'hip hop', 'hiphop', 'rap', 'trap', 'drill', 'grime', 'boom bap'],
    searches: ['hip-hop rap songs', 'trap songs', 'drill songs'],
    related: ['r&b', 'reggae']
  },
  'r&b': {
    label: 'R&B',
    aliases: ['r&b', 'rnb', 'rhythm and blues', 'soul', 'neo-soul', 'neosoul'],
    searches: ['r&b soul songs', 'neo-soul songs'],
    related: ['hip-hop', 'pop']
  },
  electronic: {
    label: 'Electronic',
    aliases: ['electronic', 'edm', 'dance music', 'house', 'techno', 'trance', 'dubstep', 'electro', 'drum and bass', 'dnb'],
    searches: ['electronic dance music', 'EDM songs', 'house music'],
    related: ['pop', 'hip-hop']
  },
  'lo-fi': {
    label: 'Lo-fi',
    aliases: ['lo-fi', 'lofi', 'chillhop', 'downtempo', 'study beats'],
    searches: ['lo-fi chillhop beats', 'downtempo songs'],
    related: ['ambient', 'r&b']
  },
  ambient: {
    label: 'Ambient',
    aliases: ['ambient', 'new age', 'soundscape'],
    searches: ['ambient relaxing music'],
    related: ['lo-fi', 'classical']
  },
  pop: {
    label: 'Pop',
    aliases: ['pop', 'synth-pop', 'synthpop', 'dance-pop', 'indie pop'],
    searches: ['pop songs', 'indie pop songs'],
    related: ['r&b', 'electronic', 'rock']
  },
  rock: {
    label: 'Rock',
    aliases: ['rock', 'alternative rock', 'alt rock', 'indie rock', 'punk'],
    searches: ['rock songs', 'alternative rock songs'],
    related: ['pop', 'metal']
  },
  metal: {
    label: 'Metal',
    aliases: ['metal', 'heavy metal', 'metalcore'],
    searches: ['metal songs', 'heavy metal songs'],
    related: ['rock']
  },
  jazz: {
    label: 'Jazz',
    aliases: ['jazz', 'smooth jazz', 'bebop'],
    searches: ['jazz songs', 'smooth jazz'],
    related: ['r&b', 'classical']
  },
  classical: {
    label: 'Classical',
    aliases: ['classical', 'orchestral', 'instrumental'],
    searches: ['classical instrumental music'],
    related: ['ambient', 'jazz']
  },
  country: {
    label: 'Country',
    aliases: ['country', 'bluegrass'],
    searches: ['country songs'],
    related: ['folk', 'rock']
  },
  folk: {
    label: 'Folk',
    aliases: ['folk', 'singer songwriter', 'acoustic folk', 'regional folk'],
    searches: ['folk acoustic songs', 'regional folk songs'],
    related: ['haryanvi', 'indie', 'country', 'pop']
  },
  haryanvi: {
    label: 'Haryanvi',
    aliases: ['haryanvi', 'haryana', 'ragni', 'haryanvi folk', 'haryanvi pop'],
    searches: ['Haryanvi songs', 'Haryanvi folk songs', 'Haryanvi hits'],
    related: ['folk', 'indie', 'bollywood', 'punjabi']
  },
  indie: {
    label: 'Indie Folk / Acoustic',
    aliases: ['indie', 'hindi indie', 'indie folk', 'independent', 'acoustic folk', 'folk pop'],
    searches: ['Hindi indie songs', 'indie folk acoustic songs', 'acoustic indie songs'],
    related: ['folk', 'haryanvi', 'bollywood', 'pop']
  },
  sufi: {
    label: 'Sufi / Ghazal',
    aliases: ['sufi', 'qawwali', 'ghazal', 'sufiana'],
    searches: ['Sufi songs', 'Qawwali songs', 'Ghazal songs'],
    related: ['bollywood', 'folk']
  },
  bhojpuri: {
    label: 'Bhojpuri',
    aliases: ['bhojpuri', 'purvanchal'],
    searches: ['Bhojpuri songs', 'Bhojpuri hits'],
    related: ['folk', 'haryanvi']
  },
  reggae: {
    label: 'Reggae',
    aliases: ['reggae', 'dancehall', 'ska'],
    searches: ['reggae songs', 'dancehall songs'],
    related: ['hip-hop', 'r&b']
  },
  latin: {
    label: 'Latin',
    aliases: ['latin', 'reggaeton', 'salsa', 'bachata'],
    searches: ['latin songs', 'reggaeton songs'],
    related: ['pop', 'electronic']
  },
  bollywood: {
    label: 'Bollywood',
    aliases: ['bollywood', 'hindi film', 'hindi soundtrack', 'filmi'],
    searches: ['Bollywood songs', 'Hindi film songs'],
    related: ['pop', 'r&b', 'indie']
  },
  punjabi: {
    label: 'Punjabi',
    aliases: ['punjabi', 'bhangra', 'punjabi pop'],
    searches: ['Punjabi songs', 'Punjabi pop', 'Punjabi hits'],
    related: ['hip-hop', 'pop', 'haryanvi']
  },
  'south-indian': {
    label: 'South Indian',
    aliases: ['tamil', 'telugu', 'kannada', 'malayalam', 'kollywood', 'tollywood'],
    searches: ['Tamil songs', 'Telugu songs', 'Malayalam songs'],
    related: ['bollywood', 'pop']
  },
  'k-pop': {
    label: 'K-pop',
    aliases: ['k-pop', 'kpop', 'korean pop'],
    searches: ['K-pop songs'],
    related: ['pop', 'electronic']
  }
};

const SIMILAR_ARTISTS = {
  // Haryanvi / Regional Folk / Indie
  banjaare: ['Masoom Sharma', 'Renuka Panwar', 'Diler Kharkiya', 'Swati Sharma', 'Anuv Jain', 'Raju Punjabi'],
  'masoom sharma': ['Banjaare', 'Renuka Panwar', 'Diler Kharkiya', 'Raju Punjabi'],
  'renuka panwar': ['Banjaare', 'Masoom Sharma', 'Diler Kharkiya', 'Swati Sharma'],
  'diler kharkiya': ['Banjaare', 'Masoom Sharma', 'Renuka Panwar', 'Gulzaar Chhaniwala'],
  'gulzaar chhaniwala': ['Diler Kharkiya', 'Masoom Sharma', 'Banjaare'],
  'anuv jain': ['Prateek Kuhad', 'Jasleen Royal', 'Zaeden', 'The Local Train', 'Banjaare', 'Bayaan'],
  'prateek kuhad': ['Anuv Jain', 'Jasleen Royal', 'When Chai Met Toast', 'The Local Train'],
  'jasleen royal': ['Anuv Jain', 'Prateek Kuhad', 'Bayaan', 'The Local Train'],

  // Bollywood Romantic / Melodic
  'arijit singh': ['Atif Aslam', 'Mohit Chauhan', 'Jubin Nautiyal', 'Shreya Ghoshal', 'KK', 'Papon', 'Pritam'],
  'atif aslam': ['Arijit Singh', 'Mohit Chauhan', 'Mustafa Zahid', 'KK', 'Jubin Nautiyal'],
  'mohit chauhan': ['Arijit Singh', 'Atif Aslam', 'KK', 'Papon', 'Lucky Ali'],
  'shreya ghoshal': ['Sunidhi Chauhan', 'Arijit Singh', 'Alka Yagnik', 'Sonu Nigam', 'Shankar Mahadevan'],
  'sonu nigam': ['Udit Narayan', 'Kumar Sanu', 'Shaan', 'Alka Yagnik', 'Kavita Krishnamurthy'],
  'udit narayan': ['Kumar Sanu', 'Alka Yagnik', 'Sonu Nigam', 'Abhijeet Bhattacharya'],
  'kumar sanu': ['Udit Narayan', 'Alka Yagnik', 'Sonu Nigam', 'Anuradha Paudwal'],
  'lata mangeshkar': ['Kishore Kumar', 'Mohammed Rafi', 'Mukesh', 'Asha Bhosle'],
  'kishore kumar': ['R.D. Burman', 'Mohammed Rafi', 'Lata Mangeshkar', 'Asha Bhosle', 'Mukesh'],

  // Punjabi Pop / Bhangra
  'ap dhillon': ['Gurinder Gill', 'Shubh', 'Diljit Dosanjh', 'Karan Aujla', 'Sidhu Moose Wala'],
  'diljit dosanjh': ['Karan Aujla', 'AP Dhillon', 'Ammy Virk', 'Jassie Gill', 'Sidhu Moose Wala'],
  'sidhu moose wala': ['Karan Aujla', 'Amrit Maan', 'Prem Dhillon', 'Diljit Dosanjh'],
  'karan aujla': ['Diljit Dosanjh', 'AP Dhillon', 'Sidhu Moose Wala', 'Shubh'],

  // Western Pop / Rock
  'taylor swift': ['Olivia Rodrigo', 'Gracie Abrams', 'Sabrina Carpenter', 'Phoebe Bridgers', 'Lorde'],
  'elvis presley': ['Chuck Berry', 'Buddy Holly', 'Johnny Cash', 'Roy Orbison'],
  'the weeknd': ['Post Malone', 'Dua Lipa', 'Bruno Mars', 'Frank Ocean'],
  'billie eilish': ['FINNEAS', 'Lorde', 'Olivia Rodrigo', 'Melanie Martinez']
};

const MOODS = {
  sad: {
    label: 'Sad / emotional',
    aliases: ['sad', 'emotional', 'heartbreak', 'heartbroken', 'melancholy', 'melancholic', 'slow', 'lonely', 'pain', 'dard', 'bewafa', 'judaai', 'tanha'],
    searches: ['sad emotional heartbreak slow songs', 'melancholic songs']
  },
  romantic: {
    label: 'Romantic',
    aliases: ['romantic', 'romance', 'love song', 'love songs', 'lover', 'ishq', 'pyaar', 'pyar', 'mohabbat'],
    searches: ['romantic love songs', 'love songs']
  },
  energetic: {
    label: 'Energetic / party',
    aliases: ['party', 'energetic', 'high energy', 'dance', 'club', 'workout', 'celebration'],
    searches: ['energetic party dance songs', 'club dance music']
  },
  chill: {
    label: 'Chill / relaxing',
    aliases: ['chill', 'relaxing', 'relax', 'calm', 'mellow', 'lo-fi', 'lofi', 'sleep', 'peaceful'],
    searches: ['chill relaxing lo-fi songs', 'calm mellow songs']
  },
  happy: {
    label: 'Upbeat / happy',
    aliases: ['happy', 'feel good', 'upbeat', 'joyful', 'cheerful'],
    searches: ['happy feel-good upbeat songs']
  }
};

const ENERGY_TERMS = {
  low: ['low', 'calm', 'slow', 'relaxed', 'chill', 'soft'],
  medium: ['medium', 'moderate'],
  high: ['high', 'energetic', 'upbeat', 'intense', 'party']
};

const normalizeMusicText = (value) => String(value ?? '')
  .normalize('NFKD')
  .replace(/[\u0300-\u036f]/g, '')
  .toLowerCase()
  .replace(/&/g, ' and ')
  .replace(/[^a-z0-9]+/g, ' ')
  .trim();

const includesPhrase = (text, phrase) => {
  const haystack = ` ${normalizeMusicText(text)} `;
  const needle = ` ${normalizeMusicText(phrase)} `;
  return needle !== '  ' && haystack.includes(needle);
};

const addSignal = (signals, id, source) => {
  if (!id) return;
  const current = signals.get(id);
  const rank = { metadata: 4, query: 3, inferred: 2 };
  if (!current || rank[source] > rank[current.source]) signals.set(id, { id, source });
};

const collectGenreSignals = (track, searchQuery = '') => {
  const signals = new Map();
  const rawGenres = [track?.genre, track?.primaryGenre, track?.genres, track?.tags]
    .flatMap(value => Array.isArray(value) ? value : [value])
    .filter(value => typeof value === 'string' && value.trim());

  for (const value of rawGenres) {
    const known = Object.keys(GENRES).filter(id => GENRES[id].aliases.some(alias => includesPhrase(value, alias)));
    if (known.length > 0) known.forEach(id => addSignal(signals, id, 'metadata'));
    else {
      value.split(/[,/|;]+/).map(normalizeMusicText).filter(Boolean)
        .forEach(id => addSignal(signals, id, 'metadata'));
    }
  }

  for (const [id, definition] of Object.entries(GENRES)) {
    if (definition.aliases.some(alias => includesPhrase(searchQuery, alias))) addSignal(signals, id, 'query');
  }

  const descriptiveText = `${track?.title || ''} ${track?.album || ''}`;
  for (const [id, definition] of Object.entries(GENRES)) {
    if (definition.aliases.some(alias => includesPhrase(descriptiveText, alias))) addSignal(signals, id, 'inferred');
  }

  // Infer genre from track language and primary artist profile if metadata genre is empty
  if (signals.size === 0) {
    const language = String(track?.language || '').trim().toLowerCase();
    if (language === 'haryanvi') {
      addSignal(signals, 'haryanvi', 'inferred');
      addSignal(signals, 'folk', 'inferred');
    } else if (language === 'hindi') {
      addSignal(signals, 'bollywood', 'inferred');
      addSignal(signals, 'indie', 'inferred');
    } else if (language === 'punjabi') {
      addSignal(signals, 'punjabi', 'inferred');
    } else if (language === 'bhojpuri' || language === 'rajasthani') {
      addSignal(signals, 'folk', 'inferred');
    } else if (['tamil', 'telugu', 'kannada', 'malayalam'].includes(language)) {
      addSignal(signals, 'south-indian', 'inferred');
    }

    const artistText = normalizeMusicText(track?.artist || '');
    const isBollywoodArtist = /(?:shreya ghoshal|udit narayan|arijit singh|sonu nigam|lata mangeshkar|kishore kumar|alka yagnik|sunidhi chauhan|pritam|kumar sanu|neha kakkar|badshah|jubin nautiyal)/i.test(artistText);
    if (isBollywoodArtist) addSignal(signals, 'bollywood', 'inferred');

    const isFolkOrIndieArtist = /(?:banjaare|masoom sharma|renuka panwar|diler kharkiya|raju punjabi|gulzaar chhaniwala|anuv jain|prateek kuhad|jasleen royal|the local train|when chai met toast)/i.test(artistText);
    if (isFolkOrIndieArtist) {
      addSignal(signals, 'indie', 'inferred');
      addSignal(signals, 'folk', 'inferred');
    }
  }

  return [...signals.values()];
};

const collectMoodSignals = (track, searchQuery = '') => {
  const signals = new Map();
  const explicitMoods = [track?.mood, track?.moods, track?.genre, track?.genres, track?.tags]
    .flatMap(value => Array.isArray(value) ? value : [value])
    .filter(value => typeof value === 'string' && value.trim());

  for (const value of explicitMoods) {
    for (const [id, definition] of Object.entries(MOODS)) {
      if (definition.aliases.some(alias => includesPhrase(value, alias))) addSignal(signals, id, 'metadata');
    }
  }

  for (const [id, definition] of Object.entries(MOODS)) {
    if (definition.aliases.some(alias => includesPhrase(searchQuery, alias))) addSignal(signals, id, 'query');
  }

  const descriptiveText = `${track?.title || ''} ${track?.album || ''}`;
  for (const [id, definition] of Object.entries(MOODS)) {
    if (definition.aliases.some(alias => includesPhrase(descriptiveText, alias))) addSignal(signals, id, 'inferred');
  }

  return [...signals.values()];
};

const inferEnergy = (track, genres, moods) => {
  const raw = track?.energy ?? track?.energyLevel;
  const numeric = Number(raw);
  if (raw !== undefined && raw !== null && raw !== '' && Number.isFinite(numeric)) {
    return { level: numeric >= 0.67 ? 'high' : numeric <= 0.33 ? 'low' : 'medium', source: 'metadata' };
  }
  if (typeof raw === 'string') {
    const level = Object.entries(ENERGY_TERMS)
      .find(([, terms]) => terms.some(term => includesPhrase(raw, term)))?.[0];
    if (level) return { level, source: 'metadata' };
  }
  if (moods.some(signal => signal.id === 'energetic' || signal.id === 'happy')) return { level: 'high', source: 'inferred' };
  if (moods.some(signal => signal.id === 'sad' || signal.id === 'chill')) return { level: 'low', source: 'inferred' };
  if (genres.some(signal => ['lo-fi', 'ambient', 'classical'].includes(signal.id))) return { level: 'low', source: 'inferred' };
  if (genres.some(signal => signal.id === 'electronic')) return { level: 'high', source: 'inferred' };
  return { level: 'unknown', source: 'unknown' };
};

export const classifyTrackVibe = (track = {}, searchQuery = '') => {
  const genres = collectGenreSignals(track, searchQuery);
  const moods = collectMoodSignals(track, searchQuery);
  const rawArtist = typeof track.artist === 'string' ? track.artist.trim() : '';
  const primaryArtist = rawArtist ? rawArtist.split(/[,/|;&]| feat\.? | ft\.? /i)[0].trim() : '';

  let language = typeof track.language === 'string' ? track.language.trim().toLowerCase() : '';
  if (!language) {
    const textToCheck = `${track.title || ''} ${track.artist || ''}`;
    if (/[\u0900-\u097F]/.test(textToCheck)) language = 'hindi';
    else if (/[\u0A00-\u0A7F]/.test(textToCheck)) language = 'punjabi';
    else if (/(?:banjaare|masoom sharma|renuka panwar|diler kharkiya)/i.test(textToCheck)) language = 'haryanvi';
    else if (/(?:shreya ghoshal|arijit singh|udit narayan|sonu nigam|lata mangeshkar|kishore kumar|alka yagnik|pritam|kumar sanu)/i.test(textToCheck)) language = 'hindi';
    else if (/(?:ap dhillon|diljit dosanjh|sidhu moose wala|karan aujla)/i.test(textToCheck)) language = 'punjabi';
  }

  return {
    genres,
    moods,
    genreIds: genres.map(signal => signal.id),
    moodIds: moods.map(signal => signal.id),
    energy: inferEnergy(track, genres, moods),
    language,
    artist: rawArtist,
    primaryArtist,
    title: typeof track.title === 'string' ? track.title.trim() : '',
    album: typeof track.album === 'string' ? track.album.trim() : ''
  };
};

export const createRecommendationContext = (track, searchQuery = '') => {
  const vibe = classifyTrackVibe(track, searchQuery);
  return {
    ...vibe,
    seedTrackId: track?.id || null,
    searchQuery: String(searchQuery || '').trim(),
    source: searchQuery ? 'track-and-search-context' : 'track-metadata'
  };
};

const genreSearchTerms = (genreId) => GENRES[genreId]?.searches || [`${genreId} songs`];
const moodSearchTerms = (moodId) => MOODS[moodId]?.searches || [`${moodId} songs`];
const moodQuery = (moodIds) => moodIds.length > 0 ? moodSearchTerms(moodIds[0])[0] : '';

const makeQuery = (query, genreIds = [], moodIds = []) => ({
  query: query.trim(),
  genreIds,
  moodIds
});

export const getRelatedGenreIds = (genreIds = []) => [...new Set(
  genreIds.flatMap(id => GENRES[id]?.related || [])
)];

const uniqueQueries = (queries) => {
  const seen = new Set();
  return queries.filter(item => {
    const key = normalizeMusicText(item.query);
    if (!key || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
};

export const buildAutoplaySearchTiers = (context, { userPreferences = {}, recentTracks = [] } = {}) => {
  const genreIds = context?.genreIds || context?.genres?.map(signal => signal.id) || [];
  const moodIds = context?.moodIds || context?.moods?.map(signal => signal.id) || [];
  const primaryGenre = genreIds[0];
  const primaryMood = moodIds[0];
  const sameVibeQueries = [];

  const lang = context?.language || '';
  const langCluster = getLanguageCluster(lang);

  // 1. Same Vibe / Genre Queries
  if (primaryGenre) {
    const baseTerms = genreSearchTerms(primaryGenre);
    sameVibeQueries.push(...baseTerms.slice(0, 2).map(query => makeQuery(query, genreIds, [])));
    if (primaryMood) {
      sameVibeQueries.push(makeQuery(`${GENRES[primaryGenre]?.label || primaryGenre} ${moodQuery([primaryMood])}`, genreIds, moodIds));
    }
    if (lang && !['english', 'western'].includes(langCluster)) {
      sameVibeQueries.push(makeQuery(`${lang} ${GENRES[primaryGenre]?.label || primaryGenre} songs`, genreIds, moodIds));
    }
  } else if (lang) {
    sameVibeQueries.push(makeQuery(`${lang} songs`, [], moodIds));
  } else if (primaryMood) {
    sameVibeQueries.push(...moodSearchTerms(primaryMood).map(query => makeQuery(query, [], moodIds)));
  }

  // 2. Related Genres Queries
  const relatedIds = getRelatedGenreIds(genreIds);
  const relatedQueries = relatedIds.slice(0, 3).flatMap(id => {
    const base = genreSearchTerms(id).slice(0, 1).map(query => makeQuery(
      primaryMood ? `${query} ${moodQuery([primaryMood])}` : query,
      [id],
      primaryMood ? moodIds : []
    ));
    return base;
  });

  // 3. Artist Style Queries
  const vibeSuffix = [
    primaryGenre ? GENRES[primaryGenre]?.label || primaryGenre : '',
    primaryMood ? moodQuery([primaryMood]) : ''
  ].filter(Boolean).join(' ');

  const fallbackGenres = (userPreferences?.genres || [])
    .map(genre => classifyTrackVibe({ genre }).genreIds[0])
    .filter(Boolean)
    .filter(gId => {
      if (['hindi_belt', 'punjabi', 'south_indian'].includes(langCluster)) {
        return ['bollywood', 'haryanvi', 'indie', 'sufi', 'bhojpuri', 'punjabi', 'south-indian'].includes(gId);
      }
      return true;
    });

  const queryGenres = genreIds.length ? genreIds : fallbackGenres.slice(0, 1);

  const artistQueries = [];
  const addArtistQuery = (artist) => {
    if (typeof artist !== 'string' || !artist.trim()) return;
    const cleanArtist = artist.trim();
    artistQueries.push(makeQuery(`${cleanArtist} ${vibeSuffix || 'songs'}`, queryGenres, moodIds));

    // When artist is a composite string, also search primary artist
    const parts = cleanArtist.split(/[,/|;&]+/).map(s => s.trim()).filter(Boolean);
    if (parts.length > 1 && parts[0]) {
      artistQueries.push(makeQuery(`${parts[0]} ${vibeSuffix || 'songs'}`, queryGenres, moodIds));
    }
  };

  addArtistQuery(context?.artist);

  // Look up known similar artists in same language/genre
  const normArtist = normalizeMusicText(context?.primaryArtist || context?.artist || '');
  const knownSimilar = SIMILAR_ARTISTS[normArtist] || [];
  for (const similar of knownSimilar.slice(0, 3)) {
    addArtistQuery(similar);
  }

  // Filter external artists so unrelated languages (e.g. Elvis Presley or Valorant) never pollute Hindi/Haryanvi queues
  const isArtistCompatible = (art = '') => {
    const norm = normalizeMusicText(art);
    const isWestern = /(?:elvis|presley|taylor|swift|post malone|valorant|gaming|lofi|weeknd|beatles|queen|eminem|drake|billie eilish|coldplay|maroon)/i.test(norm);
    const isDesi = /(?:shreya|arijit|udit|sonu|lata|kishore|alka|sunidhi|pritam|kumar|neha|badshah|jubin|anuv|prateek|jasleen|banjaare|masoom|renuka|diler|raju|gulzaar|dhillon|diljit|moose|aujla|bhojpuri|shiva choudhary)/i.test(norm);

    if (['hindi_belt', 'punjabi', 'south_indian'].includes(langCluster)) {
      if (isWestern) return false;
    }
    if (langCluster === 'western') {
      if (isDesi) return false;
    }
    return true;
  };

  (userPreferences?.artists || [])
    .filter(isArtistCompatible)
    .slice(0, 2)
    .forEach(addArtistQuery);

  (recentTracks || [])
    .filter(track => track?.artist && track.artist.toLowerCase() !== context?.artist?.toLowerCase())
    .map(track => track.artist)
    .filter(isArtistCompatible)
    .slice(0, 2)
    .forEach(addArtistQuery);

  if (artistQueries.length === 0 && fallbackGenres.length > 0) {
    const fallbackGenre = fallbackGenres[0];
    const fallbackTerms = genreSearchTerms(fallbackGenre);
    artistQueries.push(...fallbackTerms.slice(0, 2).map(query => makeQuery(query, [fallbackGenre], moodIds)));
  }

  return [
    { id: 'same-vibe', queries: uniqueQueries(sameVibeQueries) },
    { id: 'related-genres', queries: uniqueQueries(relatedQueries) },
    { id: 'artist-style', queries: uniqueQueries(artistQueries) },
    { id: 'broader', queries: [] }
  ];
};

const isRelatedGenre = (target, candidate) =>
  (GENRES[target]?.related || []).includes(candidate) || (GENRES[candidate]?.related || []).includes(target);

const artistMatches = (left = '', right = '') => {
  const a = normalizeMusicText(left);
  const b = normalizeMusicText(right);
  return Boolean(a && b && (a === b || a.includes(b) || b.includes(a)));
};

const sourceWeight = (source) => source === 'metadata' ? 1 : source === 'query' ? 0.75 : 0.6;

export const scoreRecommendationCandidate = (track, context, {
  retrievedFor = {},
  userPreferences = {},
  likedTracks = [],
  recentTracks = []
} = {}) => {
  // 1. Unrelated Radio stations must never score or enter normal music queues
  if (!isRadioTrack(context) && isRadioTrack(track)) {
    return {
      track,
      score: -1000,
      genreMatch: false,
      relatedGenreMatch: false,
      moodMatch: false,
      queryGenreMatch: false,
      queryMoodMatch: false,
      artistMatch: false,
      genreConflict: true,
      moodConflict: true,
      hasVibeMatch: false,
      languageConflict: false,
      isLoFiConflict: true,
      isDuplicateStem: false,
      verifiedGenreMatch: false,
      verifiedMoodMatch: false
    };
  }

  // 2. Lo-Fi / Gaming Instrumental segregation
  const seedIsLoFi = isRadioTrack(context) || isLoFiOrInstrumentalTrack(context);
  const candIsLoFi = isRadioTrack(track) || isLoFiOrInstrumentalTrack(track);
  if (!seedIsLoFi && candIsLoFi) {
    return {
      track,
      score: -1000,
      genreMatch: false,
      relatedGenreMatch: false,
      moodMatch: false,
      queryGenreMatch: false,
      queryMoodMatch: false,
      artistMatch: false,
      genreConflict: true,
      moodConflict: false,
      hasVibeMatch: false,
      languageConflict: false,
      isLoFiConflict: true,
      isDuplicateStem: false,
      verifiedGenreMatch: false,
      verifiedMoodMatch: false
    };
  }
  if (seedIsLoFi && !candIsLoFi) {
    return {
      track,
      score: -1000,
      genreMatch: false,
      relatedGenreMatch: false,
      moodMatch: false,
      queryGenreMatch: false,
      queryMoodMatch: false,
      artistMatch: false,
      genreConflict: true,
      moodConflict: false,
      hasVibeMatch: false,
      languageConflict: false,
      isLoFiConflict: true,
      isDuplicateStem: false,
      verifiedGenreMatch: false,
      verifiedMoodMatch: false
    };
  }

  // 3. Language Compatibility Gating: Incompatible language clusters are immediately rejected
  const seedLang = context?.language || '';
  const candidate = classifyTrackVibe(track);
  const candLang = candidate.language || track?.language || '';

  if (seedLang && candLang && !areLanguagesCompatible(seedLang, candLang)) {
    return {
      track,
      score: -1000,
      genreMatch: false,
      relatedGenreMatch: false,
      moodMatch: false,
      queryGenreMatch: false,
      queryMoodMatch: false,
      artistMatch: false,
      genreConflict: true,
      moodConflict: false,
      hasVibeMatch: false,
      languageConflict: true,
      isLoFiConflict: false,
      isDuplicateStem: false,
      verifiedGenreMatch: false,
      verifiedMoodMatch: false
    };
  }

  // 4. Duplicate Title Stem Check
  const seedStem = getCleanTrackTitleStem(context?.title);
  const candStem = getCleanTrackTitleStem(track?.title);
  if (seedStem && candStem && seedStem === candStem) {
    return {
      track,
      score: -1000,
      genreMatch: false,
      relatedGenreMatch: false,
      moodMatch: false,
      queryGenreMatch: false,
      queryMoodMatch: false,
      artistMatch: false,
      genreConflict: false,
      moodConflict: false,
      hasVibeMatch: false,
      languageConflict: false,
      isLoFiConflict: false,
      isDuplicateStem: true,
      verifiedGenreMatch: false,
      verifiedMoodMatch: false
    };
  }

  const targetGenres = context?.genreIds || context?.genres?.map(signal => signal.id) || [];
  const targetMoods = context?.moodIds || context?.moods?.map(signal => signal.id) || [];
  const targetGenreSignals = context?.genres || [];
  const targetMoodSignals = context?.moods || [];
  let score = 0;
  let genreMatch = false;
  let relatedGenreMatch = false;
  let moodMatch = false;
  let queryGenreMatch = false;
  let queryMoodMatch = false;
  let moodConflict = false;
  const artistMatch = artistMatches(context?.artist, track?.artist);

  // Genre Matching
  for (const target of targetGenres) {
    const targetSignal = targetGenreSignals.find(signal => signal.id === target);
    for (const found of candidate.genres) {
      if (found.id === target) {
        genreMatch = true;
        score += Math.round(66 * sourceWeight(found.source) * sourceWeight(targetSignal?.source || 'metadata'));
      } else if (isRelatedGenre(target, found.id)) {
        relatedGenreMatch = true;
        score += Math.round(38 * sourceWeight(found.source));
      }
    }
  }

  // Mood Matching
  for (const target of targetMoods) {
    const targetSignal = targetMoodSignals.find(signal => signal.id === target);
    const found = candidate.moods.find(signal => signal.id === target);
    if (found) {
      moodMatch = true;
      score += Math.round(54 * sourceWeight(found.source) * sourceWeight(targetSignal?.source || 'metadata'));
    } else if (candidate.moods.length > 0) {
      moodConflict = true;
      score -= 14;
    }
  }

  // Query Genre/Mood Match
  const queryGenreIds = retrievedFor.genreIds || [];
  for (const target of targetGenres) {
    if (queryGenreIds.includes(target)) {
      queryGenreMatch = true;
      score += 24;
    } else if (queryGenreIds.some(id => isRelatedGenre(target, id))) {
      relatedGenreMatch = true;
      score += 14;
    }
  }
  if (targetGenres.length === 0 && queryGenreIds.length > 0) {
    queryGenreMatch = true;
    score += 20;
  }
  if (targetMoods.some(id => (retrievedFor.moodIds || []).includes(id))) {
    queryMoodMatch = true;
    score += 20;
  }

  const genreConflict = targetGenres.length > 0 && candidate.genres.length > 0 && !genreMatch && !relatedGenreMatch;
  if (genreConflict) score -= 35;
  if (artistMatch) score += 40;
  if (context?.album && candidate.album && normalizeMusicText(context.album) === normalizeMusicText(candidate.album)) score += 8;

  // Language Matching Bonus / Penalty
  if (seedLang && candLang) {
    if (seedLang === candLang) score += 35;
    else if (areLanguagesCompatible(seedLang, candLang)) score += 20;
    else score -= 100;
  }

  if (context?.energy?.level && context.energy.level !== 'unknown' && candidate.energy.level !== 'unknown') {
    if (context.energy.level === candidate.energy.level) score += 12;
    else if ((context.energy.level === 'high' && candidate.energy.level === 'low') || (context.energy.level === 'low' && candidate.energy.level === 'high')) score -= 12;
  }

  const preferenceVibe = classifyTrackVibe({ genres: userPreferences?.genres || [] });
  if (preferenceVibe.genreIds.some(id => candidate.genreIds.includes(id))) score += 7;
  if ((userPreferences?.artists || []).some(artist => artistMatches(artist, track?.artist))) score += 8;

  const hasVibeMatch = genreMatch || relatedGenreMatch || moodMatch || queryGenreMatch || queryMoodMatch;
  if (likedTracks.some(liked => liked?.id === track?.id) && (hasVibeMatch || targetGenres.length + targetMoods.length === 0)) score += 12;
  if (recentTracks.some(recent => artistMatches(recent?.artist, track?.artist)) && (hasVibeMatch || targetGenres.length + targetMoods.length === 0)) score += 8;
  if (track?.audioUrl) score += 8;
  else if (track?.artist) score += 2;

  return {
    track,
    score,
    genreMatch,
    relatedGenreMatch,
    moodMatch,
    queryGenreMatch,
    queryMoodMatch,
    artistMatch,
    genreConflict,
    moodConflict,
    hasVibeMatch,
    languageConflict: false,
    isLoFiConflict: false,
    isDuplicateStem: false,
    verifiedGenreMatch: genreMatch && candidate.genres.some(signal => signal.source === 'metadata'),
    verifiedMoodMatch: moodMatch && candidate.moods.some(signal => signal.source === 'metadata')
  };
};

export const rankRecommendationCandidates = (candidates, context, options = {}) => {
  const excludedTracks = [
    ...(options.excludedTracks || []),
    ...(options.skippedTracks || [])
  ];
  const excludedIds = new Set(
    excludedTracks.flatMap(track => [track?.id, track?.saavnId]).filter(Boolean)
  );
  if (context?.id) excludedIds.add(context.id);
  if (context?.saavnId) excludedIds.add(context.saavnId);

  const excludedStems = new Set(
    [context?.title, ...excludedTracks.map(track => track?.title)]
      .map(getCleanTrackTitleStem)
      .filter(Boolean)
  );

  const seedLang = context?.language || '';
  const seedIsLoFi = isRadioTrack(context) || isLoFiOrInstrumentalTrack(context);

  const ranked = (Array.isArray(candidates) ? candidates : [])
    .map(entry => entry?.track ? entry : { track: entry, retrievedFor: {} })
    .filter(({ track }) => {
      if (!track || !track.id || typeof track.title !== 'string' || !track.title.trim()) return false;
      if (isRadioTrack(context) === false && isRadioTrack(track)) return false;
      if (!seedIsLoFi && isLoFiOrInstrumentalTrack(track)) return false;
      if (seedLang && track.language && !areLanguagesCompatible(seedLang, track.language)) return false;

      if (excludedIds.has(track.id) || (track.saavnId && excludedIds.has(track.saavnId))) return false;
      const stem = getCleanTrackTitleStem(track.title);
      if (!stem || excludedStems.has(stem)) return false;

      return true;
    })
    .map(entry => ({
      ...scoreRecommendationCandidate(entry.track, context, { ...options, retrievedFor: entry.retrievedFor }),
      retrievedFor: entry.retrievedFor
    }))
    .sort((a, b) => b.score - a.score);

  const unique = [];
  const seenIds = new Set();
  const seenStems = new Set();
  for (const result of ranked) {
    const stem = getCleanTrackTitleStem(result.track.title);
    if (seenIds.has(result.track.id) || (result.track.saavnId && seenIds.has(result.track.saavnId))) continue;
    if (stem && seenStems.has(stem)) continue;

    seenIds.add(result.track.id);
    if (result.track.saavnId) seenIds.add(result.track.saavnId);
    if (stem) seenStems.add(stem);
    unique.push(result);
  }
  return unique;
};

export const selectRecommendationForTier = (ranked, tierId, context) => {
  const hasStrongVibe = Boolean(context?.genreIds?.length || context?.moodIds?.length || context?.genres?.length || context?.moods?.length);
  return (ranked || []).find(result => {
    if (result.genreConflict || result.moodConflict || result.languageConflict || result.isLoFiConflict || result.isDuplicateStem) return false;
    if (tierId === 'same-vibe') return result.score >= 35 && result.hasVibeMatch;
    if (tierId === 'related-genres') return result.score >= 28 && (result.genreMatch || result.relatedGenreMatch);
    if (tierId === 'artist-style') return result.score >= (hasStrongVibe ? 28 : 25) && (result.artistMatch || result.hasVibeMatch);
    if (tierId === 'broader') return hasStrongVibe
      ? (result.verifiedGenreMatch || result.verifiedMoodMatch || result.relatedGenreMatch) && result.score >= 25
      : result.score >= 25;
    return false;
  }) || null;
};

export const getRealPlayableSaavnTracks = (response) =>
  response?.source === 'saavn_cdn' && Array.isArray(response.results)
    ? response.results.filter(track => track?.id && track?.title && track?.audioUrl)
    : [];

export const getRecommendationVibeLabel = (context) => {
  const labels = [
    ...(context?.genres || []).map(signal => `${GENRES[signal.id]?.label || signal.id}${signal.source === 'metadata' ? '' : ' (inferred)'}`),
    ...(context?.moods || []).map(signal => `${MOODS[signal.id]?.label || signal.id}${signal.source === 'metadata' ? '' : ' (inferred)'}`)
  ];
  return labels.join(' · ');
};

export const getGenreDefinitions = () => GENRES;
export const getMoodDefinitions = () => MOODS;
