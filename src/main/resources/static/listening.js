// Sezione "Da ascoltare". Usa showNotification, escapeHtml e FALLBACK_COVER di app.js.

const LISTENING_PAGE_SIZE = 30;
const LISTENING_TABS = [
    { key: 'NEVER_LISTENED', label: 'Mai sentiti', empty: 'Nessun album mai sentito.' },
    { key: 'LISTENED', label: 'Ascoltati, da recensire', empty: 'Nessun album in attesa di recensione.' },
    { key: 'REVIEWED', label: 'Già recensiti', empty: 'Nessun album salvato ha già una recensione.' },
    { key: 'UNKNOWN', label: 'Ascolti non disponibili', empty: '', hideWhenEmpty: true },
    { key: 'TO_CONFIRM', label: 'Da confermare', empty: 'Nessun abbinamento dubbio.', hideWhenEmpty: true }
];
const SPOTIFY_OUTCOMES = {
    'connected': ['Spotify collegato. Premi "Aggiorna" per importare gli album.', 'success'],
    'denied': ['Accesso a Spotify annullato.', 'info'],
    'invalid-state': ['Login Spotify non valido o scaduto, riprova.', 'error'],
    'error': ['Login Spotify non riuscito, riprova.', 'error'],
    'not-configured': ['Spotify non è configurato: completa le variabili SPOTIFY_* nel file .env.', 'error'],
    'wrong-host': ['Indirizzo non valido per il login Spotify: usa il link qui sotto.', 'error']
};

let listeningAlbums = [];
let activeListeningTab = 'NEVER_LISTENED';
let listeningVisible = LISTENING_PAGE_SIZE;

document.addEventListener('DOMContentLoaded', () => {
    byId('spotifySyncBtn').addEventListener('click', syncListening);
    byId('spotifyDisconnectBtn').addEventListener('click', disconnectSpotify);
    byId('listeningSearch').addEventListener('input', () => {
        listeningVisible = LISTENING_PAGE_SIZE;
        renderListening();
    });
    byId('listeningMoreBtn').addEventListener('click', () => {
        listeningVisible += LISTENING_PAGE_SIZE;
        renderListening();
    });
    byId('listeningGrid').addEventListener('click', handleListeningClick);
    byId('linkSearch').addEventListener('input', renderLinkResults);
    byId('linkResults').addEventListener('click', event => {
        const button = event.target.closest('button[data-review]');
        if (button) linkReview(Number(button.dataset.review));
    });
});

async function loadProfile() {
    try {
        renderProfile(await callApi('/api/spotify/status'));
    } catch (err) {
        console.error('Profilo non caricato:', err);
    }
}

/** Avatar in alto a destra. Senza collegamento, o senza internet, resta l'icona. */
function renderProfile(status) {
    const avatar = byId('profileAvatar');
    const showAvatar = visible => {
        avatar.classList.toggle('hidden', !visible);
        byId('profileIcon').classList.toggle('hidden', visible);
    };
    avatar.onload = () => showAvatar(true);
    avatar.onerror = () => showAvatar(false);
    showAvatar(false);
    if (status.avatarUrl) avatar.src = status.avatarUrl;
    else avatar.removeAttribute('src');
    byId('profileName').innerText = status.displayName || 'Archivio personale';
    byId('profileDetail').innerText = status.connected ? 'Spotify collegato' : 'Spotify non collegato';
}

async function callApi(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.message || `Operazione non riuscita (Status ${response.status})`);
    }
    return response.status === 204 ? null : response.json();
}

async function loadListening() {
    try {
        const [status, albums] = await Promise.all([callApi('/api/spotify/status'), callApi('/api/listening')]);
        listeningAlbums = albums;
        renderSpotifyStatus(status);
        renderProfile(status);
        renderListening();
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

function renderSpotifyStatus(status) {
    const hasData = status.connected || status.lastSyncAt || listeningAlbums.length > 0;
    const needsLogin = status.configured && (!status.connected || expiresSoon(status));
    // Il login funziona solo dall'indirizzo del redirect URI: altrove, al posto del pulsante, c'è il link.
    const rightHost = !status.configured || new URL(status.loginUrl).origin === window.location.origin;
    byId('spotifyConnectBtn').classList.toggle('hidden', !needsLogin || !rightHost);
    byId('spotifyWrongHost').classList.toggle('hidden', !needsLogin || rightHost);
    byId('spotifyLoginLink').href = status.loginUrl || '#';
    byId('spotifyLoginLink').innerText = status.loginUrl || '';
    byId('spotifyConnectLabel').innerText = hasData ? 'Ricollega Spotify' : 'Collega Spotify';
    byId('spotifySyncBtn').classList.toggle('hidden', !status.connected);
    byId('spotifyDisconnectBtn').classList.toggle('hidden', !hasData);

    const lastSync = status.lastSyncAt ? `Ultimo aggiornamento: ${formatInstant(status.lastSyncAt)}.` : 'Mai aggiornato.';
    let text;
    if (!status.configured) text = 'Spotify non è configurato: completa le variabili SPOTIFY_* nel file .env.';
    else if (!status.connected) text = hasData ? `Collegamento a Spotify scaduto o revocato. ${lastSync}` : 'Collega Spotify per importare gli album salvati.';
    else text = `Spotify collegato fino al ${formatInstant(status.expiresAt, false)}. ${lastSync}`;
    byId('spotifyStatus').innerText = text;
}

function expiresSoon(status) {
    return new Date(status.expiresAt) - Date.now() < 14 * 24 * 60 * 60 * 1000;
}

function formatInstant(value, withTime = true) {
    const options = { day: '2-digit', month: '2-digit', year: 'numeric' };
    if (withTime) Object.assign(options, { hour: '2-digit', minute: '2-digit' });
    return new Date(value).toLocaleString('it-IT', options);
}

function albumsInTab(tab) {
    return listeningAlbums.filter(a => tab === 'TO_CONFIRM' ? a.candidates.length > 0 : a.category === tab);
}

function renderListening() {
    const tabs = LISTENING_TABS.filter(tab => !tab.hideWhenEmpty || albumsInTab(tab.key).length > 0);
    if (!tabs.some(tab => tab.key === activeListeningTab)) activeListeningTab = tabs[0].key;

    const tabsBar = byId('listeningTabs');
    tabsBar.innerHTML = '';
    tabs.forEach(tab => {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'chip';
        button.innerText = `${tab.label} (${albumsInTab(tab.key).length})`;
        button.setAttribute('aria-pressed', tab.key === activeListeningTab);
        button.addEventListener('click', () => {
            activeListeningTab = tab.key;
            listeningVisible = LISTENING_PAGE_SIZE;
            renderListening();
        });
        tabsBar.appendChild(button);
    });

    const search = byId('listeningSearch').value.trim().toLowerCase();
    const albums = albumsInTab(activeListeningTab)
        .filter(a => `${a.albumName} ${a.artistName}`.toLowerCase().includes(search));

    byId('listeningGrid').innerHTML = albums.slice(0, listeningVisible).map(listeningCard).join('');
    byId('listeningMoreBtn').classList.toggle('hidden', albums.length <= listeningVisible);

    const empty = byId('listeningEmpty');
    empty.classList.toggle('hidden', albums.length > 0);
    if (listeningAlbums.length === 0) empty.innerText = 'Nessun album importato da Spotify.';
    else if (search) empty.innerText = 'Nessun album corrisponde alla ricerca.';
    else empty.innerText = tabs.find(tab => tab.key === activeListeningTab).empty;
}

function listeningCard(album) {
    return `
        <article class="card overflow-hidden flex flex-col">
            <a href="https://open.spotify.com/album/${encodeURIComponent(album.spotifyId)}" target="_blank" rel="noopener noreferrer" title="Apri su Spotify">
                <img src="${escapeHtml(album.urlCover || FALLBACK_COVER)}" alt="${escapeHtml(album.albumName)}" loading="lazy"
                     onerror="this.onerror=null;this.src=FALLBACK_COVER" class="w-full aspect-square object-cover bg-slate-900">
            </a>
            <div class="p-3.5 space-y-1.5 flex-1">
                <h3 class="font-bold text-sm text-heading line-clamp-2">${escapeHtml(album.albumName)}</h3>
                <p class="text-xs text-slate-400 line-clamp-1">${escapeHtml(album.artistName)}</p>
                <p class="text-[11px] text-slate-400">${streamsText(album)}</p>
                ${editionsText(album)}
                ${matchPanel(album)}
                ${correctionPanel(album)}
            </div>
        </article>`;
}

function streamsText(album) {
    const tracks = `${album.totalTracks} ${album.totalTracks === 1 ? 'brano' : 'brani'}`;
    if (album.streamCount === null) return `${tracks}, ascolti non disponibili`;
    return `${tracks}, ${album.streamCount} ${album.streamCount === 1 ? 'ascolto' : 'ascolti'}`;
}

function matchPanel(album) {
    const button = (action, label, reviewId) => listeningButton(album, action, label, reviewId);
    if (album.candidates.length > 0) {
        return `<div class="pt-2 space-y-1.5 border-t border-slate-800">
            <p class="text-[11px] text-amber-300 font-semibold">È uno di questi album recensiti?</p>
            ${album.candidates.map(c => button('confirm', `Sì: ${escapeHtml(c.albumName)} (${escapeHtml(c.artistName)})`, c.id)).join('')}
            ${button('reject', 'No, è un altro album')}
        </div>`;
    }
    return album.review
        ? `<p class="text-[11px] text-emerald-300">In archivio: ${escapeHtml(album.review.albumName)}${album.review.mark === null ? ', senza voto' : `, voto ${album.review.mark}`}</p>` : '';
}

function listeningButton(album, action, label, reviewId = '') {
    return `<button type="button" data-action="${action}" data-id="${album.id}" data-review="${reviewId}"
        class="w-full text-left px-2 py-1.5 bg-slate-800 hover:bg-slate-700 rounded-lg text-[11px] text-slate-200 transition cursor-pointer">${label}</button>`;
}

/** Più edizioni salvate dello stesso disco stanno in una scheda sola. */
function editionsText(album) {
    if (album.otherEditions.length === 0) return '';
    const links = album.otherEditions.map(e => `<a href="https://open.spotify.com/album/${encodeURIComponent(e.spotifyId)}" target="_blank" rel="noopener noreferrer"
        class="underline hover:text-heading">${escapeHtml(e.albumName)}</a>`).join(', ');
    return `<p class="text-[11px] text-slate-400 break-words">Salvato anche come: ${links}</p>`;
}

function correctionPanel(album) {
    const button = (action, label) => listeningButton(album, action, label);
    const actions = [];
    if (album.review) actions.push(button('reject', 'Non è questo album'));
    actions.push(button('link', album.review ? 'Collega a un\'altra recensione' : 'L\'ho già recensito: collega'));
    if (!album.review) {
        if (album.listenedOverride !== null) actions.push(button('auto', 'Usa gli ascolti di stats.fm'));
        else if (album.category === 'LISTENED') actions.push(button('unheard', 'Non l\'ho ascoltato'));
        else actions.push(button('heard', 'L\'ho già ascoltato'));
    }
    if (album.otherEditions.length > 0) actions.push(button('separate', 'Sono dischi diversi: separa'));
    if (album.keptSeparate) actions.push(button('join', 'Riunisci le edizioni'));
    if (album.matchDecision) actions.push(button('clear', 'Annulla la scelta sull\'abbinamento'));
    return `<details class="pt-1">
        <summary class="text-[11px] text-slate-400 hover:text-heading cursor-pointer">Correggi</summary>
        <div class="pt-1.5 space-y-1.5">${actions.join('')}</div>
    </details>`;
}

let linkingAlbum = null;

function openLinkDialog(album) {
    linkingAlbum = album;
    byId('linkTitle').innerText = `${album.albumName}, ${album.artistName}`;
    byId('linkSearch').value = album.artistName.split(',')[0];
    renderLinkResults();
    byId('linkDialog').showModal();
}

/** Ogni parola cercata deve comparire nel titolo o nell'artista. */
function renderLinkResults() {
    const words = byId('linkSearch').value.toLowerCase().split(/\s+/).filter(Boolean);
    const found = allLoadedAlbums.filter(a => {
        const text = `${a.albumName} ${a.artistName}`.toLowerCase();
        return words.length > 0 && words.every(word => text.includes(word));
    });
    byId('linkResults').innerHTML = found.slice(0, 30).map(a => `
        <button type="button" data-review="${a.id}" class="w-full text-left px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 cursor-pointer">
            ${escapeHtml(a.albumName)} <span class="text-slate-400">${escapeHtml(a.artistName)}</span></button>`).join('')
        || '<p class="text-sm text-slate-400 py-4 text-center">Nessuna recensione trovata.</p>';
}

async function linkReview(reviewId) {
    byId('linkDialog').close();
    try {
        await callApi(`/api/listening/${linkingAlbum.id}/match`, jsonPut({ albumId: reviewId }));
        await loadListening();
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

const jsonPut = body => ({ method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });

const LISTENING_ACTIONS = {
    confirm: review => ['match', jsonPut({ albumId: Number(review) })],
    reject: () => ['match', jsonPut({ albumId: null })],
    clear: () => ['match', { method: 'DELETE' }],
    heard: () => ['listened', jsonPut({ listened: true })],
    unheard: () => ['listened', jsonPut({ listened: false })],
    auto: () => ['listened', jsonPut({ listened: null })],
    separate: () => ['separate', { method: 'PUT' }],
    join: () => ['separate', { method: 'DELETE' }]
};

async function handleListeningClick(event) {
    const button = event.target.closest('button[data-action]');
    if (!button) return;
    const { action, id, review } = button.dataset;
    if (action === 'link') {
        openLinkDialog(listeningAlbums.find(a => a.id === Number(id)));
        return;
    }
    const [path, options] = LISTENING_ACTIONS[action](review);
    button.disabled = true;
    try {
        await callApi(`/api/listening/${id}/${path}`, options);
        await loadListening();
    } catch (err) {
        button.disabled = false;
        showNotification(err.message, 'error');
    }
}

async function syncListening() {
    const button = byId('spotifySyncBtn');
    button.disabled = true;
    byId('spotifySyncLabel').innerText = 'Aggiornamento in corso...';
    try {
        const result = await callApi('/api/listening/sync', { method: 'POST' });
        const summary = `${result.saved} album salvati, ${result.added} nuovi, ${result.removed} rimossi.`;
        showNotification(result.warning ? `${summary} ${result.warning}` : summary, result.warning ? 'info' : 'success');
    } catch (err) {
        showNotification(err.message, 'error');
    } finally {
        button.disabled = false;
        byId('spotifySyncLabel').innerText = 'Aggiorna';
        await loadListening();
    }
}

async function disconnectSpotify() {
    if (!confirm('Scollegare Spotify? Verranno cancellati gli album importati e le conferme sugli abbinamenti. Le recensioni restano.')) return;
    try {
        await callApi('/api/spotify/connection', { method: 'DELETE' });
        showNotification('Spotify scollegato.', 'success');
        await loadListening();
    } catch (err) {
        showNotification(err.message, 'error');
    }
}
