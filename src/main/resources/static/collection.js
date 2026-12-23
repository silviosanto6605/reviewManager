// La collezione fisica: tutti i supporti posseduti, sempre su tutto l'archivio.

function renderCollection() {
    const owned = allLoadedAlbums.filter(isOwned);
    const content = byId('collectionContent');
    if (owned.length === 0) {
        content.innerHTML = '<p class="card py-16 px-4 text-center text-sm text-slate-400">Nessun supporto fisico. Aggiungine uno dalla scheda di un album per vederlo qui.</p>';
        return;
    }
    const multiple = owned.filter(a => a.copies.length > 1).sort((a, b) => b.copies.length - a.copies.length || byMark(a, b));
    content.innerHTML = `
        <div class="grid grid-cols-2 sm:grid-cols-4 gap-2.5">${collectionTiles(owned)}</div>
        <div class="grid lg:grid-cols-2 gap-4">${collectionCharts(owned)}</div>
        ${multiple.length ? panel('Più copie dello stesso album', 'Album che possiedi su più supporti o in più edizioni', multipleList(multiple)) : ''}
        ${formatsIn(owned).map(format => {
            const albums = owned.filter(a => hasFormat(a, format)).sort(byMark);
            const copies = countCopies(albums, format);
            return panel(mediaOf(format)[0], `${groupDetail(groupAlbums(albums, () => format)[0])}${copies > albums.length ? `, ${copies} copie` : ''}`, coverWall(albums));
        }).join('')}
        ${panel('Da mettere sullo scaffale', 'Gli album con il voto più alto che non possiedi', coverWall(allLoadedAlbums.filter(a => isRated(a) && !isOwned(a)).sort(byMark).slice(0, 24)))}`;
}

const byMark = (a, b) => (b.mark ?? -1) - (a.mark ?? -1) || a.albumName.localeCompare(b.albumName, 'it');

function coverWall(albums, lazy = true) {
    return `<div class="grid grid-cols-3 sm:grid-cols-6 lg:grid-cols-8 print:grid-cols-8 gap-3">${albums.map(a => `
        <div class="min-w-0">${coverTile(a, 'w-full aspect-square', lazy)}
            <p class="mt-1.5 text-[11px] font-semibold text-slate-200 truncate">${escapeHtml(a.albumName)}</p>
            <p class="text-[11px] text-slate-400 truncate">${isRated(a) ? `${formatNumber(a.mark)}, ` : ''}${escapeHtml(a.artistName)}</p></div>`).join('')}</div>`;
}

function multipleList(albums) {
    return `<ul class="grid sm:grid-cols-2 gap-x-6 gap-y-3">${albums.map(a => `
        <li class="flex items-center gap-3 min-w-0">${coverTile(a, 'h-12 w-12')}<span class="min-w-0">
            <span class="block text-sm font-semibold text-heading truncate">${escapeHtml(a.albumName)}</span>
            <span class="block text-xs text-slate-400">${escapeHtml(copiesText(a))}</span></span></li>`).join('')}</ul>`;
}

function collectionTiles(owned) {
    const total = countCopies(owned);
    const count = format => countCopies(owned, format);
    const others = total - count('Vinyl') - count('CD');
    const mean = albums => { const rated = albums.filter(isRated); return rated.length ? averageOf(rated.map(a => a.mark)) : null; };
    const text = value => value === null ? 'N/D' : formatNumber(value);
    const released = owned.filter(a => a.releaseDate).sort((a, b) => a.releaseDate.localeCompare(b.releaseDate));
    const favourites = allLoadedAlbums.filter(a => a.mark >= 9);
    const topArtist = topGroups(owned, a => a.artistName, 1)[0];
    const share = part => `${formatNumber(part * 100, 1)}%`;
    return [
        statTile('Supporti posseduti', formatNumber(total), `${formatNumber(owned.length)} album, ${share(owned.length / allLoadedAlbums.length)} dell'archivio`),
        statTile('Vinili', formatNumber(count('Vinyl')), `${share(count('Vinyl') / total)} della collezione`),
        statTile('CD', formatNumber(count('CD')), `${share(count('CD') / total)} della collezione${others ? `, ${others} altri supporti` : ''}`),
        statTile('Voto medio', text(mean(owned)), `${text(mean(allLoadedAlbums.filter(a => !isOwned(a))))} per gli altri album`),
        statTile('Voti da 9 in su', formatNumber(favourites.filter(isOwned).length), `posseduti su ${formatNumber(favourites.length)}`),
        statTile('Artista più presente', topArtist.label, `${topArtist.value} album`),
        statTile('Disco più vecchio', released.length ? String(releaseYear(released[0])) : 'N/D', released[0]?.albumName),
        statTile('Disco più recente', released.length ? String(releaseYear(released.at(-1))) : 'N/D', released.at(-1)?.albumName)
    ].join('');
}

function collectionCharts(owned) {
    // Quota posseduta: solo generi con abbastanza album, altrimenti uno su uno farebbe 100%.
    const shares = groupAlbums(allLoadedAlbums, a => a.genreName || NO_GENRE_LABEL).filter(g => g.albums.length >= 5)
        .map(g => ({ label: g.name, value: g.albums.filter(isOwned).length / g.albums.length * 100, detail: `${g.albums.filter(isOwned).length} posseduti su ${g.albums.length}` }))
        .filter(d => d.value > 0).sort((a, b) => b.value - a.value).slice(0, 10);
    return [CHARTS.genres(owned), chartCard('Generi più collezionati', 'Percentuale di album posseduti, generi con almeno 5 album', barChart(shares, 100), shares, ['Genere', '% posseduta', 'Dettaglio']),
        CHARTS.decades(owned), CHARTS.artists(owned), CHARTS.marks(owned), CHARTS.artistMeans(owned)].join('');
}
