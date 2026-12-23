// Viste grafiche sugli album filtrati: linea del tempo, calendario, colori e mappe dei generi.

const TIMELINE_ROW = 30;
let timelineMode = 'release';
const expandedRows = new Set();

document.addEventListener('DOMContentLoaded', () => byId('exploreContent').addEventListener('click', e => {
    const mode = e.target.closest('[data-timeline]');
    const more = e.target.closest('[data-expand]');
    if (mode) timelineMode = mode.dataset.timeline;
    if (more) expandedRows.add(more.dataset.expand);
    if (mode || more) byId('timelineBody').outerHTML = timelineBody(filteredAlbums);
    if (mode) byId('exploreContent').querySelectorAll('[data-timeline]').forEach(chip =>
        chip.setAttribute('aria-pressed', chip.dataset.timeline === timelineMode));
}));

function renderExplore() {
    const albums = filteredAlbums;
    if (albums.length === 0) {
        byId('exploreContent').innerHTML = '<p class="card py-16 text-center text-sm text-slate-400">Nessun album con questi filtri</p>';
        return;
    }
    const chip = (mode, label) => `<button type="button" class="chip" data-timeline="${mode}" aria-pressed="${timelineMode === mode}">${label}</button>`;
    byId('exploreContent').innerHTML = [
        panel('Linea del tempo', 'Le copertine, dal voto più alto. Tocca un album per aprirlo', timelineBody(albums),
            `<div class="flex gap-2">${chip('release', 'Per uscita')}${chip('listen', 'Per ascolto')}</div>`),
        panel('Calendario degli ascolti', 'Un quadratino per giorno: più è pieno, più album hai ascoltato', listenCalendar(albums)),
        panel('Mappa dei generi', 'Area proporzionale al numero di album, con i colori dei tuoi generi', genreTreemap(albums)),
        panel('Album per colore', colorSubtitle(albums), colorMosaic(albums)),
        panel('Generi e decenni', 'Numero di album per genere e decennio di uscita, primi 15 generi', genreDecades(albums)),
        panel('Generi nel tempo', 'I 5 generi più ascoltati in ogni trimestre con almeno 5 album', genreSeasons(albums))
    ].join('');
}

function timelineBody(albums) {
    const byRelease = timelineMode === 'release';
    const groups = byRelease
        ? decadeGroups(albums).filter(g => g.albums.length).map(g => ({ ...g, name: `Anni ${g.decade}` }))
        : groupAlbums(albums.filter(a => a.listenDate), a => a.listenDate.slice(0, 7))
            .sort((a, b) => a.name.localeCompare(b.name)).map(g => ({ ...g, name: periodNames(g.name).label }));

    const rows = groups.reverse().map(group => {
        const key = `${timelineMode}-${group.name}`;
        const sorted = [...group.albums].sort((a, b) => (b.mark ?? -1) - (a.mark ?? -1));
        const shown = expandedRows.has(key) ? sorted : sorted.slice(0, TIMELINE_ROW);
        return `<div class="grid sm:grid-cols-[7rem_minmax(0,1fr)] gap-x-4 gap-y-2 py-3 border-t border-borderBg">
            <div><p class="text-sm font-semibold text-heading">${group.name}</p><p class="text-[11px] text-slate-400">${groupDetail(group)}</p></div>
            <div class="flex flex-wrap gap-1.5">${shown.map(a => coverTile(a)).join('')}
                ${sorted.length > shown.length ? `<button type="button" class="h-12 px-2 rounded-md bg-slate-800 text-xs font-semibold text-slate-300 hover:text-heading cursor-pointer" data-expand="${key}">+${sorted.length - shown.length}</button>` : ''}
            </div></div>`;
    }).join('');
    return `<div id="timelineBody">${rows || '<p class="py-8 text-center text-sm text-slate-400">Nessuna data disponibile per questi album</p>'}</div>`;
}

function listenCalendar(albums) {
    const byDay = new Map();
    albums.filter(a => a.listenDate).forEach(a => byDay.set(a.listenDate, [...(byDay.get(a.listenDate) || []), a]));
    if (byDay.size === 0) return '<p class="py-8 text-center text-sm text-slate-400">Nessuna data di ascolto</p>';
    const max = Math.max(...[...byDay.values()].map(list => list.length));
    const years = [...new Set([...byDay.keys()].map(day => day.slice(0, 4)))].sort().reverse();

    return `<div class="overflow-x-auto space-y-3">${years.map(year => {
        const cells = [];
        const start = new Date(`${year}-01-01`);
        for (let i = 0; i < weekdayOf(`${year}-01-01`); i++) cells.push('<span></span>');
        let total = 0;
        for (const day = start; day.toISOString().startsWith(year); day.setUTCDate(day.getUTCDate() + 1)) {
            const key = day.toISOString().slice(0, 10);
            const list = byDay.get(key) || [];
            total += list.length;
            const tip = `${formatDateDisplay(key)}: ${list.length} album\n${list.slice(0, 6).map(a => a.albumName).join('\n')}${list.length > 6 ? '\n...' : ''}`;
            cells.push(heatCell(list.length, max, tip, 'h-3 w-3 rounded-sm block'));
        }
        return `<div class="flex items-center gap-3"><div class="w-20 shrink-0"><p class="text-sm font-semibold text-heading">${year}</p><p class="text-[11px] text-slate-400">${total} album</p></div>
            <div class="grid grid-flow-col gap-[3px]" style="grid-template-rows: repeat(7, 0.75rem)">${cells.join('')}</div></div>`;
    }).join('')}</div>`;
}

function genreTreemap(albums) {
    return treemap(groupAlbums(albums, a => a.genreName || NO_GENRE_LABEL)
        .sort((a, b) => b.albums.length - a.albums.length)
        .map(g => ({ ...toBar(g), color: genreColor(g.albums[0].genreName) })));
}

function colorSubtitle(albums) {
    const missing = albums.filter(a => !coverColor(a)).length;
    return `Il colore dominante di ogni copertina, in ordine di tinta${missing ? `; ${missing} non disponibili` : ''}`;
}

function colorMosaic(albums) {
    const order = album => {
        const [r, g, b] = coverColor(album).match(/\w\w/g).map(part => parseInt(part, 16));
        const max = Math.max(r, g, b), min = Math.min(r, g, b), range = max - min;
        // I grigi vanno in fondo, dal più chiaro al più scuro.
        if (range < 24) return 1000 - max;
        const hue = max === r ? ((g - b) / range + 6) % 6 : max === g ? (b - r) / range + 2 : (r - g) / range + 4;
        return Math.floor(hue * 6) + (1 - max / 256);
    };
    const colored = albums.filter(coverColor).sort((a, b) => order(a) - order(b));
    if (colored.length === 0) return '<p class="py-8 text-center text-sm text-slate-400">I colori non sono ancora stati calcolati</p>';
    return `<div class="grid gap-0.5" style="grid-template-columns: repeat(auto-fill, minmax(1.1rem, 1fr))">${colored.map(a => `
        <button type="button" class="aspect-square rounded-sm cursor-pointer hover:scale-125 transition outline-none focus-visible:ring-2 focus-visible:ring-indigo-400" style="background-color:${coverColor(a)}"
                data-album="${a.id}" data-tip="${escapeHtml(albumTip(a))}" aria-label="${escapeHtml(a.albumName)}"></button>`).join('')}</div>`;
}

function genreDecades(albums) {
    const dated = albums.filter(a => a.releaseDate);
    if (dated.length === 0) return '<p class="py-8 text-center text-sm text-slate-400">Le date di uscita non sono ancora disponibili</p>';
    const genres = groupAlbums(dated, a => a.genreName || NO_GENRE_LABEL).sort((a, b) => b.albums.length - a.albums.length).slice(0, 15);
    const cells = new Map(genres.map(g => [g.name, groupBy(g.albums, decadeOf)]));
    return heatGrid(genres.map(g => ({ key: g.name, label: g.name })), decadeGroups(dated).map(d => ({ key: d.decade, label: d.short })),
        (genre, decade) => cells.get(genre).get(decade)?.length || 0,
        (row, column, value) => `${row.label}, anni ${column.label}\n${value} album`);
}

function genreSeasons(albums) {
    const dated = albums.filter(a => a.listenDate);
    if (dated.length === 0) return '<p class="py-8 text-center text-sm text-slate-400">Nessuna data di ascolto</p>';
    const quarters = [...groupBy(dated, a => `${a.listenDate.slice(0, 4)}-${Math.ceil(Number(a.listenDate.slice(5, 7)) / 3)}`)].filter(([, list]) => list.length >= 5).sort(([a], [b]) => a.localeCompare(b));
    if (quarters.length === 0) return '<p class="py-8 text-center text-sm text-slate-400">Servono almeno 5 album in un trimestre</p>';
    return `<div class="space-y-2">${quarters.map(([key, list]) => {
        const top = groupAlbums(list, a => a.genreName || NO_GENRE_LABEL).sort((a, b) => b.albums.length - a.albums.length);
        const others = top.slice(5).reduce((sum, g) => sum + g.albums.length, 0);
        const parts = top.slice(0, 5).map(g => ({ label: g.name, value: g.albums.length, color: genreColor(g.albums[0].genreName) }));
        if (others) parts.push({ label: 'Altri generi', value: others, color: null });
        const [year, quarter] = key.split('-');
        return `<div class="grid grid-cols-[5.5rem_minmax(0,1fr)] items-center gap-3">
            <span class="text-xs text-slate-300">${['gen-mar', 'apr-giu', 'lug-set', 'ott-dic'][quarter - 1]} ${year.slice(2)}</span>
            <div class="flex gap-0.5 h-7">${parts.map(p => `<span class="min-w-0 rounded-sm px-1.5 flex items-center text-[11px] font-semibold ${p.color ? '' : 'bg-slate-700 text-slate-200'}" tabindex="0"
                style="flex:${p.value} 1 0;${p.color ? `background-color:${p.color};color:${inkOn(p.color)}` : ''}" data-tip="${escapeHtml(`${p.label}\n${p.value} album su ${list.length}`)}"><span class="truncate">${p.value / list.length >= 0.1 ? escapeHtml(p.label) : ''}</span></span>`).join('')}</div>
        </div>`;
    }).join('')}</div>`;
}

function groupBy(items, keyOf) {
    const groups = new Map();
    items.forEach(item => {
        const key = keyOf(item);
        if (!groups.has(key)) groups.set(key, []);
        groups.get(key).push(item);
    });
    return groups;
}
