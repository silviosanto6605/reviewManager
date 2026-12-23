// Grafici in HTML semplice, senza librerie: funzionano offline. Ogni grafico ha anche la sua tabella.
// I dati sono liste di { label, value, detail }; detail compare nel riquadro al passaggio del mouse.

const chartTooltip = document.getElementById('chartTooltip');

['mouseover', 'focusin'].forEach(type => document.addEventListener(type, e => {
    const mark = e.target.closest?.('[data-tip]');
    if (!mark) return chartTooltip.classList.add('hidden');
    chartTooltip.innerText = mark.dataset.tip;
    chartTooltip.classList.remove('hidden');
    const box = mark.getBoundingClientRect(), tip = chartTooltip.getBoundingClientRect();
    const left = box.left + box.width / 2 - tip.width / 2;
    chartTooltip.style.left = `${Math.max(8, Math.min(left, window.innerWidth - tip.width - 8))}px`;
    chartTooltip.style.top = `${Math.max(8, box.top - tip.height - 6)}px`;
}));

const formatNumber = (value, decimals = 2) => value.toLocaleString('it-IT', { maximumFractionDigits: decimals });

function chartCard(title, subtitle, body, data, headers) {
    const rows = data.map(d => `<tr class="border-t border-borderBg"><td class="py-1.5 pr-3">${escapeHtml(d.label)}</td>
        <td class="py-1.5 pr-3 text-right tabular-nums">${formatNumber(d.value)}</td>${headers[2] ? `<td class="py-1.5 text-slate-400">${escapeHtml(d.detail)}</td>` : ''}</tr>`).join('');
    return `
        <article class="card p-4 min-w-0">
            <h2 class="text-sm font-semibold text-heading">${escapeHtml(title)}</h2>
            <p class="text-xs text-slate-400 mb-4">${escapeHtml(subtitle)}</p>
            ${data.length ? body : '<p class="py-10 text-center text-sm text-slate-400">Nessun dato con questi filtri</p>'}
            ${data.length ? `<details class="mt-3 text-xs text-slate-300">
                <summary class="cursor-pointer text-slate-400 hover:text-heading">Mostra tabella</summary>
                <div class="max-h-64 overflow-auto mt-2"><table class="w-full text-left">
                    <thead class="text-slate-400"><tr>${headers.map((h, i) => `<th class="py-1.5 pr-3 font-medium ${i === 1 ? 'text-right' : ''}">${escapeHtml(h)}</th>`).join('')}</tr></thead>
                    <tbody>${rows}</tbody></table></div>
            </details>` : ''}
        </article>`;
}

/** Colonne: distribuzioni e andamenti nel tempo. L'asse parte sempre da zero. */
function columnChart(data, fixedMax) {
    const max = fixedMax || Math.max(...data.map(d => d.value), 1);
    const step = axisStep(max);
    const top = Math.ceil(max / step) * step;
    const ticks = Array.from({ length: Math.round(top / step) + 1 }, (_, i) => i * step);
    const every = Math.ceil(data.length / 8);

    return `
        <div class="flex gap-2">
            <div class="relative w-8 h-44 shrink-0 text-[11px] text-slate-400 tabular-nums" aria-hidden="true">
                ${ticks.map(t => `<span class="absolute right-0 translate-y-1/2" style="bottom:${t / top * 100}%">${t}</span>`).join('')}
            </div>
            <div class="flex-1 min-w-0">
                <div class="relative h-44">
                    ${ticks.map(t => `<div class="absolute inset-x-0 border-t border-borderBg" style="bottom:${t / top * 100}%"></div>`).join('')}
                    <div class="absolute inset-0 flex">
                        ${data.map(d => `
                            <div class="group flex-1 min-w-0 h-full px-px flex items-end justify-center outline-none" tabindex="0" data-tip="${escapeHtml(tipText(d))}" aria-label="${escapeHtml(tipText(d))}">
                                <div class="w-full max-w-[24px] rounded-t bg-indigo-500 group-hover:bg-indigo-400 group-focus:bg-indigo-300" style="height:${d.value / top * 100}%"></div>
                            </div>`).join('')}
                    </div>
                </div>
                <div class="flex mt-2 text-[11px] text-slate-400" aria-hidden="true">
                    ${data.map((d, i) => `<span class="flex-1 min-w-0 flex justify-center"><span class="whitespace-nowrap">${i % every === 0 ? escapeHtml(d.short ?? d.label) : ''}</span></span>`).join('')}
                </div>
            </div>
        </div>`;
}

/** Barre orizzontali: classifiche con nomi lunghi. */
function barChart(data, max = Math.max(...data.map(d => d.value), 1)) {
    return `<div class="space-y-1.5">${data.map(d => `
        <div class="group grid grid-cols-[minmax(0,2fr)_minmax(0,3fr)_3.5rem] items-center gap-3 text-xs outline-none" tabindex="0" data-tip="${escapeHtml(tipText(d))}" aria-label="${escapeHtml(tipText(d))}">
            <span class="truncate text-slate-200">${escapeHtml(d.label)}</span>
            <span class="h-4 block"><span class="block h-full rounded-r bg-indigo-500 group-hover:bg-indigo-400 group-focus:bg-indigo-300" style="width:${d.value / max * 100}%"></span></span>
            <span class="text-right tabular-nums text-slate-300">${formatNumber(d.value)}</span>
        </div>`).join('')}</div>`;
}

function tipText(d) {
    return d.detail ? `${d.label}\n${d.detail}` : `${d.label}: ${formatNumber(d.value)}`;
}

/** Griglia righe x colonne: più il colore è pieno, più il valore è alto. */
function heatGrid(rows, columns, valueOf, tip) {
    const max = Math.max(1, ...rows.flatMap(row => columns.map(column => valueOf(row.key, column.key))));
    return `<div class="overflow-x-auto"><div class="grid gap-0.5 text-[11px] text-slate-400" style="grid-template-columns: minmax(7rem, 14rem) repeat(${columns.length}, minmax(2.25rem, 1fr))">
        <span></span>${columns.map(column => `<span class="text-center pb-1">${escapeHtml(column.label)}</span>`).join('')}
        ${rows.map(row => `<span class="truncate pr-2 py-1.5 text-slate-200">${escapeHtml(row.label)}</span>` + columns.map(column => {
            const value = valueOf(row.key, column.key);
            return heatCell(value, max, tip(row, column, value), 'h-7 rounded flex items-center justify-center text-[11px] tabular-nums', value || '');
        }).join('')).join('')}
    </div></div>`;
}

/** Da quasi trasparente a pieno: un solo colore, così l'ordine si legge anche senza distinguere le tinte. */
function heatCell(value, max, tip, classes, text = '') {
    const strength = value ? 0.22 + 0.78 * value / max : 0;
    const style = value ? `background-color: rgb(var(--indigo-500) / ${strength.toFixed(2)}); color: ${strength > 0.6 ? '#fff' : 'rgb(var(--heading))'}` : '';
    return `<span class="${classes} ${value ? '' : 'bg-slate-800/50'}" style="${style}" ${value ? `tabindex="0" data-tip="${escapeHtml(tip)}"` : ''}>${text}</span>`;
}

/** Rettangoli proporzionali al valore. Le posizioni sono in percentuale, quindi si adattano alla larghezza. */
function treemap(items, ratio = window.innerWidth < 640 ? 0.8 : 2.4) {
    const total = items.reduce((sum, item) => sum + item.value, 0);
    const place = (list, x, y, w, h) => {
        if (list.length === 0) return [];
        if (list.length === 1) return [{ ...list[0], x, y, w, h }];
        // Divide l'elenco in due metà di peso simile, tagliando sempre il lato più lungo.
        const sum = list.reduce((s, item) => s + item.value, 0);
        let split = 0, first = 0;
        while (split < list.length - 1 && (split === 0 || first + list[split].value <= sum / 2)) first += list[split++].value;
        const share = first / sum;
        const wide = w * ratio >= h;
        return wide
            ? [...place(list.slice(0, split), x, y, w * share, h), ...place(list.slice(split), x + w * share, y, w * (1 - share), h)]
            : [...place(list.slice(0, split), x, y, w, h * share), ...place(list.slice(split), x, y + h * share, w, h * (1 - share))];
    };
    return `<div class="relative w-full" style="aspect-ratio: ${ratio}">${place(items, 0, 0, 100, 100).map(item => `
        <div class="absolute p-px" style="left:${item.x}%;top:${item.y}%;width:${item.w}%;height:${item.h}%">
            <div class="h-full w-full rounded overflow-hidden p-1.5 text-[11px] leading-tight font-semibold" tabindex="0" data-tip="${escapeHtml(tipText(item))}"
                 style="background-color:${item.color};color:${inkOn(item.color)}">${item.w > 9 && item.h > 9 ? `${escapeHtml(item.label)}<br><span class="font-normal">${formatNumber(item.value / total * 100, 1)}%</span>` : ''}</div>
        </div>`).join('')}</div>`;
}

function inkOn(hex) {
    const [r, g, b] = hex.match(/\w\w/g).map(part => {
        const c = parseInt(part, 16) / 255;
        return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.19 ? '#0f172a' : '#ffffff';
}

/** Scheda senza tabella, per le viste che non sono un grafico a barre. */
function panel(title, subtitle, body, actions = '') {
    return `<article class="card p-4 min-w-0">
        <div class="flex flex-wrap items-start justify-between gap-3 mb-4">
            <div><h2 class="text-sm font-semibold text-heading">${escapeHtml(title)}</h2><p class="text-xs text-slate-400">${escapeHtml(subtitle)}</p></div>${actions}
        </div>${body}</article>`;
}

/** Copertina cliccabile: apre la scheda dell'album. Finché l'immagine non arriva si vede il suo colore. */
function coverTile(album, size = 'h-12 w-12', lazy = true) {
    const color = coverColor(album);
    return `<button type="button" class="cover ${size}" data-album="${album.id}" data-tip="${escapeHtml(albumTip(album))}" aria-label="${escapeHtml(`${album.albumName}, ${album.artistName}`)}" ${color ? `style="background-color:${color}"` : ''}>
        ${album.urlCover ? `<img src="${thumbnailUrl(album)}" data-original="${escapeHtml(album.urlCover)}" alt="" ${lazy ? 'loading="lazy"' : ''} decoding="async" onerror="useOriginalCover(this)">` : ''}</button>`;
}

/** Il numero finale cambia con la copertina: così il browser non mostra quella vecchia dalla cache. */
function thumbnailUrl(album) {
    let version = 0;
    for (const char of album.urlCover) version = (version * 31 + char.charCodeAt(0)) % 1000000007;
    return `/api/albums/${album.id}/cover?v=${version}`;
}

/** Alcuni formati li legge solo il browser: in quel caso si usa l'immagine originale. */
function useOriginalCover(image) {
    const original = image.dataset.original;
    delete image.dataset.original;
    if (original) image.src = original;
    else image.remove();
}

function coverColor(album) {
    return /^#[0-9a-f]{6}$/.test(album.coverColor || '') ? album.coverColor : null;
}

function albumTip(album) {
    return [album.albumName, album.artistName,
        album.releaseDate ? `Uscito: ${releaseText(album)}` : '', album.listenDate ? `Ascoltato: ${formatDateDisplay(album.listenDate)}` : '',
        album.mark === null ? '' : `Voto: ${formatNumber(album.mark)}`].filter(Boolean).join('\n');
}

document.addEventListener('click', e => {
    const tile = e.target.closest('[data-album]');
    if (tile) editAlbum(tile.dataset.album);
});

/** Passo dell'asse tra 1, 2, 5, 10, 20, 50... con al massimo 5 intervalli. */
function axisStep(max) {
    for (let power = 1; ; power *= 10) {
        for (const unit of [1, 2, 5]) if (max / (unit * power) <= 5) return unit * power;
    }
}

function statTile(label, value, detail = '') {
    return `<div class="tile"><p class="text-xs text-slate-400">${escapeHtml(label)}</p>
        <p class="text-lg font-semibold text-heading truncate" title="${escapeHtml(value)}">${escapeHtml(value)}</p>
        <p class="text-[11px] text-slate-400 truncate" title="${escapeHtml(detail)}">${escapeHtml(detail) || '&nbsp;'}</p></div>`;
}
