// Navigazione tra le sezioni. L'indirizzo (#stats, #listening...) mantiene la sezione dopo un ricaricamento.

const VIEWS = ['reviews', 'stats', 'explore', 'collection', 'report', 'listening', 'statsfm'];
let currentView = 'reviews';

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('[data-open-view]').forEach(tab =>
        tab.addEventListener('click', () => { window.location.hash = tab.dataset.openView; }));
    window.addEventListener('hashchange', showCurrentView);
    document.addEventListener('click', e => {
        if (!byId('profileMenu').contains(e.target)) byId('profileMenu').open = false;
    });

    const outcome = new URLSearchParams(window.location.search).get('spotify');
    if (SPOTIFY_OUTCOMES[outcome]) {
        showNotification(...SPOTIFY_OUTCOMES[outcome]);
        history.replaceState(null, '', '/#listening');
    }
    showCurrentView();
    loadProfile();
});

function showCurrentView() {
    const hash = window.location.hash.slice(1);
    const view = VIEWS.includes(hash) ? hash : 'reviews';
    currentView = view;
    document.querySelectorAll('[data-view]').forEach(section =>
        section.classList.toggle('view-hidden', !section.dataset.view.split(' ').includes(view)));
    document.querySelectorAll('[data-open-view]').forEach(tab => {
        if (tab.dataset.openView === view) tab.setAttribute('aria-current', 'page');
        else tab.removeAttribute('aria-current');
    });
    // Ricarica sempre: nel frattempo può essere stata aggiunta una recensione.
    if (view === 'listening') loadListening();
    if (view === 'statsfm') loadStatsFm();
    renderAnalysis();
}

/** Disegna solo la sezione aperta: con centinaia di album rifarle tutte a ogni filtro sarebbe lento. */
function renderAnalysis() {
    if (currentView === 'stats') renderStats();
    if (currentView === 'explore') renderExplore();
    if (currentView === 'collection') renderCollection();
    if (currentView === 'report') renderReport();
}
