// Report stampabile. Il PDF lo crea il browser ("Salva come PDF"): niente librerie, e funziona offline.

const PERIODS = {
    year: { one: 'Anno per anno', previous: "l'anno prima" },
    quarter: { one: 'Trimestre per trimestre', previous: 'il trimestre prima' },
    month: { one: 'Mese per mese', previous: 'il mese prima' },
    week: { one: 'Settimana per settimana', previous: 'la settimana prima' },
    day: { one: 'Giorno per giorno' }
};
/** Livelli di dettaglio per ogni tipo di report: il primo è quello proposto. */
const REPORT_DETAILS = {
    all: ['year', 'quarter', 'month'], filtered: ['year', 'quarter', 'month', 'week'], year: ['month', 'quarter', 'week'],
    quarter: ['month', 'week', 'day'], month: ['week', 'day'], week: ['day']
};
let reportKind = 'year';

document.addEventListener('DOMContentLoaded', () => {
    byId('reportKinds').addEventListener('click', e => {
        const chip = e.target.closest('[data-kind]');
        if (!chip) return;
        reportKind = chip.dataset.kind;
        byId('reportPeriod').replaceChildren();
        byId('reportDetail').replaceChildren();
        renderReport();
    });
    ['reportPeriod', 'reportDetail', 'reportFullList'].forEach(id => byId(id).addEventListener('change', renderReport));
    byId('reportOlderBtn').addEventListener('click', () => stepReport(1));
    byId('reportNewerBtn').addEventListener('click', () => stepReport(-1));
    byId('reportPrintBtn').addEventListener('click', printReport);
});

/* ---------- Periodi: ogni data "2026-12-23" appartiene a una chiave, che in ordine alfabetico è in ordine di tempo ---------- */

function shiftDay(date, days) {
    const result = new Date(date);
    result.setUTCDate(result.getUTCDate() + days);
    return result.toISOString().slice(0, 10);
}

function periodKey(kind, date) {
    if (kind === 'year') return date.slice(0, 4);
    if (kind === 'quarter') return `${date.slice(0, 4)}-T${Math.ceil(Number(date.slice(5, 7)) / 3)}`;
    if (kind === 'month') return date.slice(0, 7);
    return kind === 'week' ? shiftDay(date, -weekdayOf(date)) : date;
}

function periodStartDate(kind, key) {
    if (kind === 'year') return `${key}-01-01`;
    if (kind === 'quarter') return `${key.slice(0, 4)}-${String(key.slice(-1) * 3 - 2).padStart(2, '0')}-01`;
    return kind === 'month' ? `${key}-01` : key;
}

const previousPeriod = (kind, key) => periodKey(kind, shiftDay(periodStartDate(kind, key), -1));

function periodTitle(kind, key) {
    if (kind === 'year') return key;
    if (kind === 'quarter') return `${['Gennaio-marzo', 'Aprile-giugno', 'Luglio-settembre', 'Ottobre-dicembre'][key.slice(-1) - 1]} ${key.slice(0, 4)}`;
    const date = new Date(`${periodStartDate(kind, key)}T00:00`);
    if (kind === 'week') return periodLabel('week', date);
    const text = date.toLocaleDateString('it-IT', kind === 'month' ? { month: 'long', year: 'numeric' } : { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    return text[0].toUpperCase() + text.slice(1);
}

/* ---------- Documento ---------- */

function updateReportControls() {
    byId('reportKinds').querySelectorAll('[data-kind]').forEach(chip => chip.setAttribute('aria-pressed', chip.dataset.kind === reportKind));
    const hasPeriod = reportKind !== 'all' && reportKind !== 'filtered';
    byId('reportPeriodBox').classList.toggle('hidden', !hasPeriod);
    if (hasPeriod) {
        const counts = groupBy(allLoadedAlbums.filter(a => a.listenDate), a => periodKey(reportKind, a.listenDate));
        fillOptions(byId('reportPeriod'), [...counts].sort(([a], [b]) => b.localeCompare(a))
            .map(([key, list]) => [key, `${periodTitle(reportKind, key)} (${list.length})`]));
    }
    fillOptions(byId('reportDetail'), [...REPORT_DETAILS[reportKind].map(kind => [kind, PERIODS[kind].one]), ['none', 'Nessuno']]);
    const period = byId('reportPeriod');
    byId('reportNewerBtn').disabled = period.selectedIndex <= 0;
    byId('reportOlderBtn').disabled = period.selectedIndex >= period.options.length - 1;
}

/** Ricrea le voci mantenendo la scelta, se esiste ancora. */
function fillOptions(select, entries) {
    const selected = select.value;
    select.replaceChildren(...entries.map(([value, label]) => new Option(label, value)));
    if (entries.some(([value]) => value === selected)) select.value = selected;
}

function stepReport(direction) {
    byId('reportPeriod').selectedIndex += direction;
    renderReport();
}

function reportAlbums(kind, key) {
    if (kind === 'all') return allLoadedAlbums;
    if (kind === 'filtered') return filteredAlbums;
    return allLoadedAlbums.filter(a => a.listenDate && periodKey(kind, a.listenDate) === key);
}

function reportTitle() {
    if (reportKind === 'all') return 'Il mio archivio musicale';
    return reportKind === 'filtered' ? 'Selezione di album' : `In musica: ${periodTitle(reportKind, byId('reportPeriod').value)}`;
}

function renderReport() {
    updateReportControls();
    const key = byId('reportPeriod').value;
    const detail = byId('reportDetail').value;
    const albums = reportAlbums(reportKind, key);
    const owned = albums.filter(isOwned);
    const short = reportKind === 'month' || reportKind === 'week';
    const best = [...albums].filter(isRated).sort(byMark);
    // Con pochi album le medie per genere o decennio non dicono nulla.
    const charts = short ? ['genres', 'marks', 'decades', 'delay'] : ['time', 'marks', 'genres', 'genreMeans', 'decades', 'decadeMeans', 'artists', 'delay', 'weekdays', 'artistMeans'];

    byId('reportContent').innerHTML = albums.length === 0 ? '<p class="card py-16 text-center text-sm text-slate-400">Nessun album da mostrare</p>' : `
        <div class="flex items-center gap-4 py-2">
            <img src="/logo.svg" alt="" class="h-12 w-12">
            <div><h2 class="text-2xl font-bold text-heading">${escapeHtml(reportTitle())}</h2>
            <p class="text-sm text-slate-400">${albums.length} album, report del ${new Date().toLocaleDateString('it-IT')}</p></div>
        </div>
        <div class="grid grid-cols-2 sm:grid-cols-4 print:grid-cols-4 gap-2.5">${summaryTiles(albums)}</div>
        ${PERIODS[reportKind] ? comparison(reportKind, key, albums) : ''}
        ${panel('In evidenza', 'I dati più interessanti', highlights(albums))}
        ${short ? panel('Tutti gli album', 'Dal voto più alto', coverWall([...albums].sort(byMark), false)) : panel('I migliori', 'I 10 album con il voto più alto', topList(best.slice(0, 10)))}
        ${detail === 'none' ? '' : breakdown(albums, detail)}
        <div class="grid lg:grid-cols-2 print:grid-cols-2 gap-4">${charts.map(name => CHARTS[name](albums)).join('')}</div>
        ${short ? '' : panel('Mappa dei generi', 'Area proporzionale al numero di album', genreTreemap(albums))}
        ${owned.length && !short ? panel('Collezione fisica', `${plural(owned.length, 'disco posseduto', 'dischi posseduti')}, dal voto più alto${owned.length > 16 ? ': i primi 16' : ''}`, coverWall([...owned].sort(byMark).slice(0, 16), false)) : ''}
        ${byId('reportFullList').checked ? fullList(albums) : ''}`;
}

/** Differenze con il periodo di calendario precedente, anche se vuoto. */
function comparison(kind, key, albums) {
    const before = reportAlbums(kind, previousPeriod(kind, key));
    const start = periodStartDate(kind, key);
    const running = periodKey(kind, toIsoDate(new Date())) === key;
    // "Nuovi" sono gli artisti mai ascoltati prima dell'inizio del periodo.
    const newArtists = (list, from) => {
        const known = new Set(allLoadedAlbums.filter(a => a.listenDate && a.listenDate < from).map(a => a.artistName.toLowerCase()));
        return new Set(list.map(a => a.artistName.toLowerCase()).filter(name => !known.has(name))).size;
    };
    const mean = list => { const marks = list.filter(isRated).map(a => a.mark); return marks.length ? averageOf(marks) : null; };
    const row = (label, now, then) => {
        const text = value => value === null ? 'N/D' : formatNumber(value);
        const difference = now === null || then === null ? null : (Math.round(now * 100) - Math.round(then * 100)) / 100;
        const icon = !difference ? 'fa-equals' : difference > 0 ? 'fa-arrow-up' : 'fa-arrow-down';
        return `<div><p class="text-xs text-slate-400">${label}</p><p class="text-lg font-semibold text-heading">${text(now)}</p>
            <p class="text-xs text-slate-300">${difference === null ? '' : `<i class="fa-solid ${icon} text-[10px]"></i> ${difference > 0 ? '+' : ''}${formatNumber(difference)}`} <span class="text-slate-400">(era ${text(then)})</span></p></div>`;
    };
    const genres = list => new Set(list.map(a => a.genreName).filter(Boolean)).size;
    return panel(`Confronto con ${PERIODS[kind].previous}`, `${periodTitle(kind, previousPeriod(kind, key))}${running ? '. Il periodo attuale non è ancora finito' : ''}`,
        `<div class="grid grid-cols-2 sm:grid-cols-4 print:grid-cols-4 gap-4">${[
            row('Album', albums.length, before.length), row('Voto medio', mean(albums), mean(before)),
            row('Artisti nuovi', newArtists(albums, start), newArtists(before, periodStartDate(kind, previousPeriod(kind, key)))),
            row('Generi diversi', genres(albums), genres(before))].join('')}</div>`);
}

/** Una riga per periodo: quanti album, media, migliore, genere prevalente e copertine. */
function breakdown(albums, kind) {
    const groups = [...groupBy(albums.filter(a => a.listenDate), a => periodKey(kind, a.listenDate))].sort(([a], [b]) => a.localeCompare(b));
    if (groups.length === 0) return '';
    const most = Math.max(...groups.map(([, list]) => list.length));
    // Non è un "article": in stampa deve poter continuare sulla pagina successiva.
    return `<section class="card p-4"><h2 class="text-sm font-semibold text-heading">${PERIODS[kind].one}</h2>
        <p class="text-xs text-slate-400 mb-3">Copertine in ordine di voto. La barra confronta il numero di album</p>
        ${groups.map(([key, list]) => {
            const sorted = [...list].sort(byMark);
            const genre = topGroups(list, a => a.genreName || NO_GENRE_LABEL, 1)[0];
            const summary = groupAlbums(list, () => key)[0];
            const shown = sorted.slice(0, 8);
            return `<div class="keep-together grid sm:grid-cols-[11rem_minmax(0,1fr)] print:grid-cols-[11rem_minmax(0,1fr)] gap-x-4 gap-y-2 py-3 border-t border-borderBg">
                <div class="min-w-0"><p class="text-sm font-semibold text-heading">${escapeHtml(periodTitle(kind, key))}</p>
                    <p class="text-xs text-slate-400">${groupDetail(summary)}</p>
                    <span class="block mt-1.5 h-1.5 rounded-r bg-indigo-500" style="width:${list.length / most * 100}%"></span></div>
                <div class="min-w-0 space-y-1.5">
                    <div class="flex flex-wrap gap-1.5 items-center">${shown.map(a => coverTile(a, 'h-10 w-10', false)).join('')}${list.length > shown.length ? `<span class="text-xs text-slate-400 pl-1">+${list.length - shown.length}</span>` : ''}</div>
                    <p class="text-xs text-slate-300"><span class="text-slate-400">Migliore:</span> ${escapeHtml(sorted[0].albumName)}, ${escapeHtml(sorted[0].artistName)}${isRated(sorted[0]) ? ` (${formatNumber(sorted[0].mark)})` : ''}</p>
                    <p class="text-xs text-slate-300"><span class="text-slate-400">Genere più ascoltato:</span> ${escapeHtml(genre.label)}, ${genre.value} su ${list.length}</p>
                </div></div>`;
        }).join('')}</section>`;
}

function highlights(albums) {
    const facts = [];
    const add = (label, value, detail) => facts.push(`<div class="keep-together"><p class="text-xs text-slate-400">${label}</p><p class="text-sm font-semibold text-heading">${escapeHtml(value)}</p><p class="text-xs text-slate-400">${escapeHtml(detail || '')}</p></div>`);
    const listened = albums.filter(a => a.listenDate);
    const released = albums.filter(a => a.releaseDate).sort((a, b) => a.releaseDate.localeCompare(b.releaseDate));

    if (listened.length) {
        const month = groupAlbums(listened, a => a.listenDate.slice(0, 7)).sort((a, b) => b.albums.length - a.albums.length)[0];
        add('Mese con più ascolti', periodNames(month.name).label, groupDetail(month));
        const day = groupAlbums(listened, a => a.listenDate).sort((a, b) => b.albums.length - a.albums.length)[0];
        add('Giorno con più ascolti', formatDateDisplay(day.name), groupDetail(day));
        const streak = longestStreak([...new Set(listened.map(a => a.listenDate))].sort());
        add('Serie più lunga', plural(streak.length, 'giorno di fila', 'giorni di fila'), `dal ${formatDateDisplay(streak.from)}`);
    }
    const artist = topGroups(albums, a => a.artistName, 1)[0];
    add('Artista più ascoltato', artist.label, artist.detail);
    const genre = bestGroups(albums, a => a.genreName || NO_GENRE_LABEL, 3, 1)[0];
    if (genre) add('Genere preferito', genre.label, genre.detail);
    if (released.length) {
        add('Album più vecchio', released[0].albumName, `${released[0].artistName}, ${releaseYear(released[0])}`);
        add('Album più recente', released.at(-1).albumName, `${released.at(-1).artistName}, ${releaseYear(released.at(-1))}`);
        const decade = decadeGroups(albums).filter(g => g.rated >= 3).sort((a, b) => b.mean - a.mean)[0];
        if (decade) add('Decennio migliore', decade.name, groupDetail(decade));
    }
    return `<div class="grid grid-cols-2 sm:grid-cols-4 print:grid-cols-4 gap-x-4 gap-y-5">${facts.join('')}</div>`;
}

function longestStreak(days) {
    let best = { length: 1, from: days[0] }, current = { ...best };
    for (let i = 1; i < days.length; i++) {
        const consecutive = (new Date(days[i]) - new Date(days[i - 1])) === 86400000;
        current = consecutive ? { ...current, length: current.length + 1 } : { length: 1, from: days[i] };
        if (current.length > best.length) best = current;
    }
    return best;
}

function topList(albums) {
    if (albums.length === 0) return '<p class="text-sm text-slate-400">Nessun album con voto</p>';
    return `<ol class="grid sm:grid-cols-2 print:grid-cols-2 gap-x-6 gap-y-2.5">${albums.map((a, i) => `
        <li class="flex items-center gap-3 min-w-0 keep-together"><span class="w-5 text-right text-sm font-bold text-slate-400 tabular-nums">${i + 1}</span>${coverTile(a, 'h-11 w-11', false)}
            <span class="min-w-0 flex-1"><span class="block text-sm font-semibold text-heading truncate">${escapeHtml(a.albumName)}</span>
            <span class="block text-xs text-slate-400 truncate">${escapeHtml(a.artistName)}${a.releaseDate ? `, ${releaseYear(a)}` : ''}</span></span>${getMarkBadge(a.mark)}</li>`).join('')}</ol>`;
}

function fullList(albums) {
    const sorted = [...albums].sort((a, b) => (a.listenDate || '9999').localeCompare(b.listenDate || '9999') || a.id - b.id);
    // Senza "panel": un riquadro che non si può spezzare non va bene per un elenco di molte pagine.
    return `<section class="card p-4 overflow-x-auto"><h2 class="text-sm font-semibold text-heading mb-3">Elenco completo</h2>
        <table class="w-full text-left text-[11px]"><thead class="text-slate-400"><tr>${['Ascolto', 'Album', 'Artista', 'Uscita', 'Genere', 'Formato', 'Voto'].map(h => `<th class="py-1 pr-3 font-medium">${h}</th>`).join('')}</tr></thead>
        <tbody class="text-slate-200">${sorted.map(a => `<tr class="border-t border-borderBg" style="break-inside:avoid">${[a.listenDate ? formatDateDisplay(a.listenDate) : '', a.albumName, a.artistName,
            a.releaseDate ? releaseText(a) : '', a.genreName || '', copiesText(a), isRated(a) ? formatNumber(a.mark) : ''].map(v => `<td class="py-1 print:py-0 pr-3">${escapeHtml(v)}</td>`).join('')}</tr>`).join('')}</tbody></table></section>`;
}

async function printReport() {
    const button = byId('reportPrintBtn');
    button.disabled = true;
    showNotification('Preparazione delle copertine...', 'info');
    // Le copertine devono essere pronte prima della stampa, ma un sito lento non deve bloccarla.
    const images = [...byId('reportContent').querySelectorAll('img')].filter(img => !img.complete);
    await Promise.race([Promise.all(images.map(img => new Promise(done => { img.addEventListener('load', done); img.addEventListener('error', () => { if (!img.isConnected) done(); }); }))), new Promise(done => setTimeout(done, 20000))]);
    button.disabled = false;
    // Il browser propone il titolo della pagina come nome del file PDF.
    const title = document.title;
    document.title = `Report - ${reportTitle()}`;
    window.addEventListener('afterprint', () => { document.title = title; }, { once: true });
    window.print();
}

// Stampa sempre su fondo chiaro, poi torna al tema scelto.
let themeBeforePrint = null;
window.addEventListener('beforeprint', () => {
    themeBeforePrint = document.documentElement.classList.contains('light');
    document.documentElement.classList.add('light');
});
window.addEventListener('afterprint', () => document.documentElement.classList.toggle('light', themeBeforePrint));
