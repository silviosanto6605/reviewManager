// Ascolti dal profilo stats.fm. Serve internet; il resto dell'app funziona anche senza.

const statsFmCache = {};
const STATSFM_DAYS = { weeks: 28, months: 182 };
let statsFmRange = 'weeks';

document.addEventListener('DOMContentLoaded', () => {
    byId('statsFmRanges').addEventListener('click', e => {
        const chip = e.target.closest('[data-range]');
        if (chip) loadStatsFm(chip.dataset.range);
    });
});

async function loadStatsFm(range = statsFmRange) {
    statsFmRange = range;
    byId('statsFmRanges').querySelectorAll('[data-range]').forEach(chip =>
        chip.setAttribute('aria-pressed', chip.dataset.range === range));

    if (!statsFmCache[range]) {
        clearStatsFm('Caricamento degli ascolti...');
        try {
            statsFmCache[range] = await callApi(`/api/statsfm?range=${range}`);
        } catch (err) {
            if (range === statsFmRange) clearStatsFm(`${err.message} Questa sezione richiede internet.`);
            return;
        }
    }
    // Nel frattempo può essere stato scelto un altro periodo.
    if (range === statsFmRange) renderStatsFm(statsFmCache[range], range);
}

function clearStatsFm(message) {
    byId('statsFmMessage').innerText = message;
    byId('statsFmTiles').innerHTML = '';
    byId('statsFmCharts').innerHTML = '';
}

function renderStatsFm(summary, range) {
    clearStatsFm('');
    const days = STATSFM_DAYS[range];
    const perAlbum = summary.streams / summary.albums;
    byId('statsFmTiles').innerHTML = [
        statTile('Ascolti', formatNumber(summary.streams), days ? `${formatNumber(summary.streams / days, 0)} al giorno` : ''),
        statTile('Ore', formatNumber(summary.hours), days ? `${formatNumber(summary.hours * 60 / days, 0)} minuti al giorno` : `${formatNumber(summary.hours / 24, 0)} giorni interi`),
        statTile('Brani diversi', formatNumber(summary.tracks), `${formatNumber(summary.streams / summary.tracks, 1)} ascolti ciascuno`),
        statTile('Artisti diversi', formatNumber(summary.artists), `${formatNumber(summary.streams / summary.artists, 1)} ascolti ciascuno`),
        statTile('Album diversi', formatNumber(summary.albums), `${formatNumber(perAlbum, 1)} ascolti ciascuno`),
        statTile('Ora preferita', peak(summary.byHour, hour => `${hour}:00`), peak(summary.byWeekday, day => `soprattutto ${WEEKDAYS[day - 1]}`))
    ].join('');

    const toData = items => items.map(item => ({
        label: item.name, value: item.streams,
        detail: `${item.detail ? `${item.detail}, ` : ''}${plural(item.streams, 'ascolto', 'ascolti')}`
    }));
    const slots = (counts, keys, label) => keys.map(key => ({ label: label(key), value: counts[key] || 0, detail: plural(counts[key] || 0, 'ascolto', 'ascolti') }));
    const hours = slots(summary.byHour, [...Array(24).keys()], hour => `${hour}`);
    const week = slots(summary.byWeekday, [1, 2, 3, 4, 5, 6, 7], day => WEEKDAYS[day - 1]);
    const chart = (title, subtitle, draw, data, name) => chartCard(title, subtitle, draw(data), data, [name, 'Ascolti']);
    const charts = [
        chart('Artisti più ascoltati', 'Ascolti di brani, primi 10', barChart, toData(summary.topArtists), 'Artista'),
        chart('Album più ascoltati', 'Ascolti di brani, primi 10', barChart, toData(summary.topAlbums.slice(0, 10)), 'Album'),
        chart('Brani più ascoltati', 'Numero di ascolti, primi 10', barChart, toData(summary.topTracks), 'Brano'),
        chart('Generi più ascoltati', 'Generi di stats.fm, primi 10. Un brano può averne più di uno', barChart, toData(summary.topGenres), 'Genere'),
        chart('Ore della giornata', 'Numero di ascolti per ora', data => columnChart(data), hours, 'Ora'),
        chart('Giorni della settimana', 'Numero di ascolti per giorno', data => columnChart(data), week, 'Giorno')
    ];
    if (range === 'lifetime') {
        const years = Object.keys(summary.byYear).map(Number).sort();
        charts.push(chart('Ascolti per anno', 'Numero di ascolti', data => columnChart(data), slots(summary.byYear, years, String), 'Anno'),
            chart('Ascolti per mese', 'Tutti gli anni insieme', data => columnChart(data), slots(summary.byMonth, [...Array(12).keys()].map(i => i + 1), m => MONTHS_SHORT[m - 1]), 'Mese'));
    }
    charts.push(simpleList('Da recensire', 'Tra i 100 album più ascoltati del periodo, quelli che non sono nel tuo archivio',
        summary.topAlbums.filter(item => !inArchive(item)).slice(0, 12).map(item => [item.name, item.detail, plural(item.streams, 'ascolto', 'ascolti')]), 'Li hai recensiti tutti'));
    charts.push(simpleList('Ultimi ascolti', 'Gli ultimi brani registrati da stats.fm',
        summary.recent.map(item => [item.name, item.artist, formatInstant(item.endTime)]), 'Nessun ascolto recente'));
    byId('statsFmCharts').innerHTML = charts.join('');
}

function peak(counts, label) {
    const best = Object.entries(counts).sort((a, b) => b[1] - a[1])[0];
    return best ? label(Number(best[0])) : 'N/D';
}

function simpleList(title, subtitle, rows, empty) {
    return panel(title, subtitle, rows.length === 0 ? `<p class="py-8 text-center text-sm text-slate-400">${empty}</p>` : `<ul class="divide-y divide-borderBg">${rows.map(([name, detail, value]) => `
        <li class="py-2 flex items-center justify-between gap-3 text-xs"><span class="min-w-0"><span class="block font-semibold text-slate-200 truncate">${escapeHtml(name)}</span>
        <span class="block text-slate-400 truncate">${escapeHtml(detail)}</span></span><span class="shrink-0 text-slate-400">${escapeHtml(value)}</span></li>`).join('')}</ul>`);
}

const looseKey = text => (text || '').normalize('NFKD').replace(/\p{M}/gu, '').toLowerCase()
    .replace(/\([^)]*\)|\[[^\]]*]/g, '').replace(/ - .*$/, '').replace(/[^\p{L}\p{N}]/gu, '');

function inArchive(item) {
    const title = looseKey(item.name), artist = looseKey(item.detail);
    return allLoadedAlbums.some(a => {
        const other = looseKey(a.artistName);
        return looseKey(a.albumName) === title && (other.includes(artist) || artist.includes(other));
    });
}
