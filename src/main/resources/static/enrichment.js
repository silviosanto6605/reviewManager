// Avanzamento della ricerca automatica di date di uscita e colori, che gira sul server.

const ENRICHMENT_POLL_MS = 20000;
let enrichmentTimer = null;
let lastEnrichment = null;

document.addEventListener('DOMContentLoaded', () => {
    byId('enrichmentRetryBtn').addEventListener('click', async () => {
        try {
            await callApi('/api/enrichment/retry', { method: 'POST' });
            showNotification('Ricerca riavviata: riparte entro un minuto.', 'success');
            watchEnrichment();
        } catch (err) {
            showNotification(err.message, 'error');
        }
    });
    watchEnrichment();
});

/** Controlla ogni tanto finché c'è lavoro in corso e, se sono arrivati dati nuovi, ricarica gli album. */
async function watchEnrichment() {
    clearTimeout(enrichmentTimer);
    let status;
    try {
        status = await callApi('/api/enrichment');
    } catch (err) {
        return console.error('Stato della ricerca non disponibile:', err);
    }
    renderEnrichment(status);
    const progress = `${status.withReleaseDate}/${status.colorPending}`;
    const changed = lastEnrichment !== null && lastEnrichment !== progress;
    lastEnrichment = progress;
    // Non ridisegna sotto le mani dell'utente mentre compila un modulo.
    if (changed && !document.querySelector('.modal:not(.hidden)')) await fetchAlbums(false);
    if (status.enabled && status.releasePending + status.colorPending > 0) enrichmentTimer = setTimeout(watchEnrichment, ENRICHMENT_POLL_MS);
}

function renderEnrichment(status) {
    const known = `${formatNumber(status.withReleaseDate)} date di uscita su ${formatNumber(status.total)} album`;
    const missing = status.releaseNotFound ? `, ${formatNumber(status.releaseNotFound)} non trovate` : '';
    const waiting = !status.enabled ? 'Ricerca disattivata.' : status.offline ? 'In attesa della connessione.' : 'Ricerca in corso.';
    const pending = status.releasePending + status.colorPending > 0;
    byId('enrichmentStatus').innerText = `${known}${missing}.${pending ? ` ${waiting}` : ''}`;
    const notice = byId('enrichmentNotice');
    notice.classList.toggle('hidden', !pending || !status.enabled);
    notice.innerText = `${waiting} Finora ${known}${missing}.`;
}
