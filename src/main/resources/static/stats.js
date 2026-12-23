// Calcoli sugli album, usati da riepilogo, statistiche, esplora, collezione e report.

const NO_GENRE_LABEL = 'Senza genere';
const WEEKDAYS = ['lun', 'mar', 'mer', 'gio', 'ven', 'sab', 'dom'];
const plural = (n, one, many) => `${formatNumber(n)} ${n === 1 ? one : many}`;
const averageOf = values => values.reduce((sum, v) => sum + v, 0) / values.length;
const isRated = album => album.mark !== null && album.mark !== undefined;
const releaseYear = album => album.releaseDate ? Number(album.releaseDate.slice(0, 4)) : null;
const decadeOf = album => album.releaseDate ? Math.floor(releaseYear(album) / 10) * 10 : null;
/** "1973-03-28" -> "28/03/1973", "1973" -> "1973" */
const releaseText = album => album.releaseDate.split('-').reverse().join('/');

/** Tipi di supporto: nome mostrato, icona e colori dell'etichetta. */
const MEDIA = {
    Vinyl: ['Vinile', 'fa-record-vinyl', 'bg-purple-950/80 text-purple-300 border-purple-800/80'],
    CD: ['CD', 'fa-compact-disc', 'bg-sky-950/80 text-sky-300 border-sky-800/80'],
    Cassette: ['Musicassetta', 'fa-tape', 'bg-amber-950/80 text-amber-300 border-amber-800/80'],
    DVD: ['DVD / Blu-ray', 'fa-film', 'bg-emerald-950/80 text-emerald-300 border-emerald-800/80'],
    Other: ['Altro supporto', 'fa-box', 'bg-slate-800 text-slate-300 border-slate-700']
};
const mediaOf = format => MEDIA[format] || [format, ...MEDIA.Other.slice(1)];
const isOwned = album => album.copies.length > 0;
const hasFormat = (album, format) => album.copies.some(copy => copy.format === format);
const countCopies = (albums, format) => albums.reduce((sum, a) => sum + a.copies.filter(c => !format || c.format === format).length, 0);
/** Tipi presenti in un elenco di album: prima quelli noti, nell'ordine di MEDIA. */
const formatsIn = albums => {
    const found = new Set(albums.flatMap(a => a.copies.map(copy => copy.format)));
    return [...Object.keys(MEDIA).filter(format => found.has(format)), ...[...found].filter(format => !MEDIA[format])];
};
const copiesText = album => album.copies.map(copy => mediaOf(copy.format)[0] + (copy.edition ? ` (${copy.edition})` : '')).join(', ');

/** Media, mediana e moda. Se più voti sono ugualmente frequenti, le mode sono più di una. */
function describeMarks(marks) {
    if (marks.length === 0) return null;
    const sorted = [...marks].sort((a, b) => a - b);
    const middle = Math.floor(sorted.length / 2);
    const counts = new Map();
    sorted.forEach(m => counts.set(m, (counts.get(m) || 0) + 1));
    const modeCount = Math.max(...counts.values());
    return {
        mean: averageOf(sorted),
        median: sorted.length % 2 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2,
        modes: [...counts].filter(([, count]) => count === modeCount).map(([mark]) => mark),
        modeCount,
        min: sorted[0],
        max: sorted[sorted.length - 1]
    };
}

function groupAlbums(albums, keyOf) {
    const groups = new Map();
    albums.forEach(album => {
        const name = String(keyOf(album)).trim();
        const key = name.toLowerCase();
        if (!groups.has(key)) groups.set(key, { name, albums: [] });
        groups.get(key).albums.push(album);
    });
    return [...groups.values()].map(group => {
        const marks = group.albums.filter(isRated).map(a => a.mark);
        return { ...group, rated: marks.length, mean: marks.length ? averageOf(marks) : null };
    });
}

function groupDetail(group) {
    return `${group.albums.length} album${group.mean === null ? '' : `, media ${formatNumber(group.mean)}`}`;
}

/* ---------- Riepilogo ---------- */

const summaryPanel = byId('summaryPanel');
summaryPanel.open = localStorage.getItem('summaryOpen') !== 'false';
summaryPanel.addEventListener('toggle', () => localStorage.setItem('summaryOpen', summaryPanel.open));

function renderSummary() {
    const total = allLoadedAlbums.length;
    byId('statsScope').innerText = filteredAlbums.length === total
        ? `Tutto l'archivio: ${plural(total, 'album', 'album')}`
        : `Risultati filtrati: ${formatNumber(filteredAlbums.length)} album su ${formatNumber(total)}`;
    byId('statsTiles').innerHTML = summaryTiles(filteredAlbums);
}

function summaryTiles(albums) {
    const rated = albums.filter(isRated);
    const dated = albums.filter(a => a.listenDate).sort((a, b) => a.listenDate.localeCompare(b.listenDate));
    const stats = describeMarks(rated.map(a => a.mark));
    const withMark = mark => {
        const found = rated.filter(a => a.mark === mark);
        return found.length === 1 ? found[0].albumName : `${found.length} album`;
    };
    const modes = !stats ? 'N/D' : stats.modeCount === 1 && rated.length > 1 ? 'Nessuna'
        : stats.modes.slice(0, 3).map(m => formatNumber(m)).join(' / ') + (stats.modes.length > 3 ? '...' : '');

    return [
        statTile('Album', formatNumber(albums.length), `${formatNumber(rated.length)} con voto`),
        statTile('Media', stats ? formatNumber(stats.mean) : 'N/D'),
        statTile('Mediana', stats ? formatNumber(stats.median) : 'N/D'),
        statTile('Moda', modes, stats && stats.modeCount > 1 ? `${stats.modeCount} volte` : ''),
        statTile('Voto minimo', stats ? formatNumber(stats.min) : 'N/D', stats ? withMark(stats.min) : ''),
        statTile('Voto massimo', stats ? formatNumber(stats.max) : 'N/D', stats ? withMark(stats.max) : ''),
        statTile('Primo ascolto', dated.length ? formatDateDisplay(dated[0].listenDate) : 'N/D', dated[0]?.albumName),
        statTile('Ultimo ascolto', dated.length ? formatDateDisplay(dated.at(-1).listenDate) : 'N/D', dated.at(-1)?.albumName)
    ].join('');
}

/* ---------- Dati per i grafici ---------- */

const toBar = group => ({ label: group.name, value: group.albums.length, detail: groupDetail(group) });
const toMeanBar = group => ({ label: group.name, value: group.mean, detail: groupDetail(group) });
const topGroups = (albums, keyOf, limit = 10) => groupAlbums(albums, keyOf)
    .sort((a, b) => b.albums.length - a.albums.length || (b.mean ?? 0) - (a.mean ?? 0)).slice(0, limit).map(toBar);
const bestGroups = (albums, keyOf, minimum, limit = 10) => groupAlbums(albums.filter(isRated), keyOf)
    .filter(g => g.rated >= minimum).sort((a, b) => b.mean - a.mean || b.rated - a.rated).slice(0, limit).map(toMeanBar);

function markDistribution(albums) {
    const marks = albums.filter(isRated).map(a => a.mark);
    if (marks.length === 0) return [];
    return Array.from({ length: 21 }, (_, i) => {
        const from = i / 2;
        const value = marks.filter(m => Math.floor(m * 2) === i).length;
        const label = from === 10 ? '10' : `${formatNumber(from)} - ${formatNumber(from + 0.49)}`;
        return { label, short: formatNumber(from), value, detail: `${value} album` };
    });
}

/** Un gruppo per ogni decennio di uscita, compresi quelli senza album in mezzo. */
function decadeGroups(albums) {
    const dated = albums.filter(a => a.releaseDate);
    if (dated.length === 0) return [];
    const groups = new Map(groupAlbums(dated, decadeOf).map(g => [Number(g.name), g]));
    const first = Math.min(...groups.keys()), last = Math.max(...groups.keys());
    return Array.from({ length: (last - first) / 10 + 1 }, (_, i) => first + i * 10)
        .map(decade => ({ ...(groups.get(decade) || { albums: [], rated: 0, mean: null }), name: `${decade}-${decade + 9}`, short: `${decade}`, decade }));
}

/** Per giorno, mese o anno a seconda dell'intervallo. I periodi vuoti valgono zero, non spariscono. */
function listenTimeline(albums) {
    const dates = albums.filter(a => a.listenDate).map(a => a.listenDate).sort();
    if (dates.length === 0) return ['mese', []];
    const first = dates[0], last = dates[dates.length - 1];
    const days = (new Date(last) - new Date(first)) / 86400000;
    const [unit, length] = days <= 45 ? ['giorno', 10] : days <= 2600 ? ['mese', 7] : ['anno', 4];

    const counts = new Map();
    // Le date sono a mezzanotte UTC: qui l'ora legale non può saltare un giorno.
    for (const day = new Date(length === 10 ? first : `${first.slice(0, 7)}-01`); ;) {
        const key = day.toISOString().slice(0, length);
        if (key > last.slice(0, length)) break;
        counts.set(key, 0);
        if (length === 10) day.setUTCDate(day.getUTCDate() + 1);
        else day.setUTCMonth(day.getUTCMonth() + 1);
    }
    dates.forEach(date => counts.set(date.slice(0, length), counts.get(date.slice(0, length)) + 1));
    return [unit, [...counts].map(([key, value]) => ({ ...periodNames(key), value, detail: `${value} album` }))];
}

function periodNames(key) {
    const [y, m, d] = key.split('-');
    if (d) return { label: `${d}/${m}/${y}`, short: `${d}/${m}` };
    return m ? { label: `${MONTHS_SHORT[m - 1]} ${y}`, short: `${MONTHS_SHORT[m - 1]} ${y.slice(2)}` } : { label: y, short: y };
}

/** Quanti anni dopo l'uscita è stato ascoltato ogni album. */
function listeningDelay(albums) {
    const ranges = [['Stesso anno', 0], ['1-2 anni', 2], ['3-10 anni', 10], ['11-25 anni', 25], ['26-50 anni', 50], ['Oltre 50', Infinity]];
    const delays = albums.filter(a => a.releaseDate && a.listenDate).map(a => Math.max(0, Number(a.listenDate.slice(0, 4)) - releaseYear(a)));
    if (delays.length === 0) return [];
    return ranges.map(([label, max], i) => {
        const value = delays.filter(d => d <= max && (i === 0 || d > ranges[i - 1][1])).length;
        return { label, value, detail: `${value} album, ${formatNumber(value / delays.length * 100, 1)}%` };
    });
}

const weekdayOf = date => (new Date(date).getUTCDay() + 6) % 7;

/* ---------- Grafici riutilizzati anche dal report ---------- */

const CHARTS = {
    marks: albums => { const d = markDistribution(albums); return chartCard('Distribuzione dei voti', 'Numero di album per fascia di mezzo punto', columnChart(d), d, ['Voto', 'Album']); },
    time: albums => { const [unit, d] = listenTimeline(albums); return chartCard('Album ascoltati nel tempo', `Numero di album per ${unit}`, columnChart(d), d, ['Periodo', 'Album']); },
    genres: albums => { const d = topGroups(albums, a => a.genreName || NO_GENRE_LABEL); return chartCard('Generi più presenti', 'Numero di album, primi 10 generi', barChart(d), d, ['Genere', 'Album', 'Dettaglio']); },
    genreMeans: albums => { const d = bestGroups(albums, a => a.genreName || NO_GENRE_LABEL, 3); return chartCard('Generi con la media più alta', 'Voto medio, solo generi con almeno 3 album votati', barChart(d, 10), d, ['Genere', 'Media', 'Dettaglio']); },
    artists: albums => { const d = topGroups(albums, a => a.artistName); return chartCard('Artisti più presenti', 'Numero di album, primi 10 artisti', barChart(d), d, ['Artista', 'Album', 'Dettaglio']); },
    artistMeans: albums => { const d = bestGroups(albums, a => a.artistName, 2); return chartCard('Artisti con la media più alta', 'Voto medio, solo artisti con almeno 2 album votati', barChart(d, 10), d, ['Artista', 'Media', 'Dettaglio']); },
    decades: albums => { const d = decadeGroups(albums).map(g => ({ ...toBar(g), short: g.short })); return chartCard('Album per decennio di uscita', releaseCoverage(albums), columnChart(d), d, ['Decennio', 'Album', 'Dettaglio']); },
    decadeMeans: albums => { const d = decadeGroups(albums).filter(g => g.mean !== null).map(g => ({ ...toMeanBar(g), short: g.short })); return chartCard('Voto medio per decennio di uscita', 'Scala da 0 a 10', columnChart(d, 10), d, ['Decennio', 'Media', 'Dettaglio']); },
    delay: albums => { const d = listeningDelay(albums); return chartCard('Distanza tra uscita e ascolto', 'Quanti anni aveva il disco quando è stato ascoltato', barChart(d), d, ['Distanza', 'Album', 'Dettaglio']); },
    weekdays: albums => {
        const dated = albums.filter(a => a.listenDate);
        const d = dated.length ? WEEKDAYS.map((label, i) => { const value = dated.filter(a => weekdayOf(a.listenDate) === i).length; return { label, value, detail: `${value} album` }; }) : [];
        return chartCard('Giorni di ascolto', 'Numero di album per giorno della settimana', columnChart(d), d, ['Giorno', 'Album']);
    }
};

function releaseCoverage(albums) {
    const missing = albums.filter(a => !a.releaseDate).length;
    return missing ? `Numero di album; ${formatNumber(missing)} senza data di uscita` : 'Numero di album';
}

function renderStats() {
    byId('statsCharts').innerHTML = ['marks', 'time', 'decades', 'decadeMeans', 'genres', 'genreMeans', 'artists', 'artistMeans', 'delay', 'weekdays']
        .map(name => CHARTS[name](filteredAlbums)).join('');
}
