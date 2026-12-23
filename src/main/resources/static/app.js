const FALLBACK_COVER = "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 300 300' width='300' height='300'%3E%3Crect width='300' height='300' fill='%23101218'/%3E%3Ccircle cx='150' cy='150' r='115' fill='%231e212a' stroke='%23334155' stroke-width='4'/%3E%3Ccircle cx='150' cy='150' r='85' fill='none' stroke='%23334155' stroke-dasharray='4,4' stroke-width='2'/%3E%3Ccircle cx='150' cy='150' r='45' fill='%23101218' stroke='%23475569' stroke-width='3'/%3E%3Ccircle cx='150' cy='150' r='12' fill='%238b5cf6'/%3E%3Cpath d='M150 70 A80 80 0 0 1 220 120' fill='none' stroke='%23ffffff' stroke-width='4' stroke-linecap='round' opacity='0.2'/%3E%3C/svg%3E";

const byId = id => document.getElementById(id);
const NO_GENRE = '__none__';
const NEW_GENRE = '__new__';
const NO_RELEASE = 'none';

let currentPage = 0;
let pageSize = 15;
let allLoadedAlbums = [];
let filteredAlbums = [];
let allLoadedGenres = [];

let activeSortChain = [
    { field: 'listenDate', dir: 'desc', label: 'Ascolto', defaultDir: 'desc' }
];

const albumsGrid = document.getElementById('albumsGrid');
const emptyState = document.getElementById('emptyState');
const pageInfo = document.getElementById('pageInfo');
const prevPageBtn = document.getElementById('prevPageBtn');
const nextPageBtn = document.getElementById('nextPageBtn');
const pageSelect = document.getElementById('pageSelect');
const pageSizeSelect = document.getElementById('pageSizeSelect');

const searchInput = document.getElementById('searchInput');
const genreSelect = document.getElementById('genreSelect');
const formatSelect = document.getElementById('formatSelect');
const decadeSelect = document.getElementById('decadeSelect');
const minMarkInput = document.getElementById('minMarkInput');
const maxMarkInput = document.getElementById('maxMarkInput');
const startDateInput = document.getElementById('startDateInput');
const endDateInput = document.getElementById('endDateInput');
const resetFiltersBtn = document.getElementById('resetFiltersBtn');

const toggleAdvancedFiltersBtn = document.getElementById('toggleAdvancedFiltersBtn');
const advancedFiltersPanel = document.getElementById('advancedFiltersPanel');

const openNewAlbumBtn = document.getElementById('openNewAlbumBtn');
const albumModal = document.getElementById('albumModal');
const closeModalBtn = document.getElementById('closeModalBtn');
const cancelModalBtn = document.getElementById('cancelModalBtn');
const albumForm = document.getElementById('albumForm');
const modalTitle = document.getElementById('modalTitle');
const modalAlbumId = document.getElementById('modalAlbumId');
const modalAlbumName = document.getElementById('modalAlbumName');
const modalArtistName = document.getElementById('modalArtistName');
const modalGenreSelect = document.getElementById('modalGenreSelect');
const modalNewGenre = document.getElementById('modalNewGenre');
const modalMark = document.getElementById('modalMark');
const modalListenDate = document.getElementById('modalListenDate');
const modalCopies = document.getElementById('modalCopies');
const modalUrlCover = document.getElementById('modalUrlCover');
const modalReleaseDate = document.getElementById('modalReleaseDate');

// Elementi Manutenzione
const openMaintenanceBtn = document.getElementById('openMaintenanceBtn');
const maintenanceModal = document.getElementById('maintenanceModal');
const closeMaintenanceBtn = document.getElementById('closeMaintenanceBtn');
const closeMaintenanceFooterBtn = document.getElementById('closeMaintenanceFooterBtn');
const resetDbBtn = document.getElementById('resetDbBtn');
const csvFileInput = document.getElementById('csvFileInput');
const exportCsvBtn = document.getElementById('exportCsvBtn');
const genresCsvFileInput = document.getElementById('genresCsvFileInput');
const exportGenresCsvBtn = document.getElementById('exportGenresCsvBtn');

// Modale Generi
const openGenresListBtn = document.getElementById('openGenresListBtn');
const genresModal = document.getElementById('genresModal');
const closeGenresModalBtn = document.getElementById('closeGenresModalBtn');
const closeGenresModalFooterBtn = document.getElementById('closeGenresModalFooterBtn');
const genresListContainer = document.getElementById('genresListContainer');

const notificationAlert = document.getElementById('notificationAlert');
const notificationMessage = document.getElementById('notificationMessage');

document.addEventListener('DOMContentLoaded', () => {
    fetchGenres();
    fetchAlbums();
    initMultiSort();
    initPageSize();
    modalGenreSelect.addEventListener('change', toggleNewGenre);

    if (toggleAdvancedFiltersBtn && advancedFiltersPanel) {
        toggleAdvancedFiltersBtn.addEventListener('click', () => {
            advancedFiltersPanel.classList.toggle('hidden');
        });
    }

    let debounceTimer = null;
    searchInput.addEventListener('input', () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(() => applyFiltersAndRender(true), 150);
    });

    genreSelect.addEventListener('change', () => applyFiltersAndRender(true));
    formatSelect.addEventListener('change', () => applyFiltersAndRender(true));
    decadeSelect.addEventListener('change', () => applyFiltersAndRender(true));
    minMarkInput.addEventListener('input', () => applyFiltersAndRender(true));
    maxMarkInput.addEventListener('input', () => applyFiltersAndRender(true));
    startDateInput.addEventListener('change', () => applyFiltersAndRender(true));
    endDateInput.addEventListener('change', () => applyFiltersAndRender(true));

    resetFiltersBtn.addEventListener('click', () => {
        searchInput.value = '';
        genreSelect.value = '';
        formatSelect.value = '';
        decadeSelect.value = '';
        minMarkInput.value = '';
        maxMarkInput.value = '';
        startDateInput.value = '';
        endDateInput.value = '';
        applyFiltersAndRender(true);
    });

    if (pageSelect) {
        pageSelect.addEventListener('change', (e) => {
            currentPage = parseInt(e.target.value, 10);
            renderPage();
            window.scrollTo({ top: 0, behavior: 'smooth' });
        });
    }

    prevPageBtn.addEventListener('click', () => {
        if (currentPage > 0) {
            currentPage--;
            renderPage();
            window.scrollTo({ top: 0, behavior: 'smooth' });
        }
    });

    nextPageBtn.addEventListener('click', () => {
        const totalPages = Math.ceil(filteredAlbums.length / pageSize);
        if (currentPage < totalPages - 1) {
            currentPage++;
            renderPage();
            window.scrollTo({ top: 0, behavior: 'smooth' });
        }
    });

    // Eventi Modale Album
    openNewAlbumBtn.addEventListener('click', () => openModal());
    byId('addCopyBtn').addEventListener('click', () => addCopyRow());
    closeModalBtn.addEventListener('click', closeModal);
    cancelModalBtn.addEventListener('click', closeModal);
    albumForm.addEventListener('submit', handleFormSubmit);

    // Eventi Modale Manutenzione
    if (openMaintenanceBtn) openMaintenanceBtn.addEventListener('click', () => maintenanceModal.classList.remove('hidden'));
    if (closeMaintenanceBtn) closeMaintenanceBtn.addEventListener('click', () => maintenanceModal.classList.add('hidden'));
    if (closeMaintenanceFooterBtn) closeMaintenanceFooterBtn.addEventListener('click', () => maintenanceModal.classList.add('hidden'));
    if (resetDbBtn) resetDbBtn.addEventListener('click', handleResetDatabase);

    // Eventi Modale Generi
    if (openGenresListBtn) {
        openGenresListBtn.addEventListener('click', () => {
            renderGenresList();
            genresModal.classList.remove('hidden');
        });
    }
    if (closeGenresModalBtn) closeGenresModalBtn.addEventListener('click', () => genresModal.classList.add('hidden'));
    if (closeGenresModalFooterBtn) closeGenresModalFooterBtn.addEventListener('click', () => genresModal.classList.add('hidden'));

    // Eventi Import / Export
    if (csvFileInput) csvFileInput.addEventListener('change', handleCsvUpload);
    if (exportCsvBtn) exportCsvBtn.addEventListener('click', () => window.location.href = '/api/albums/export/csv');
    if (genresCsvFileInput) genresCsvFileInput.addEventListener('change', handleGenresCsvUpload);
    if (exportGenresCsvBtn) exportGenresCsvBtn.addEventListener('click', () => window.location.href = '/api/genres/export/csv');
});

async function fetchGenres() {
    try {
        const response = await fetch('/api/genres');
        if (!response.ok) return;
        allLoadedGenres = await response.json();

        allLoadedGenres.sort((a, b) => a.name.localeCompare(b.name, 'it'));

        // Le scelte fatte restano, se il genere esiste ancora
        fillGenreSelect(genreSelect, [['', 'Tutti i generi'], [NO_GENRE, 'Senza genere']], []);
        fillGenreSelect(modalGenreSelect, [['', 'Nessun genere']], [[NEW_GENRE, '+ Aggiungi genere...']]);
    } catch (err) {
        console.error("Errore fetch generi:", err);
    }
}

function fillGenreSelect(select, before, after) {
    const selected = select.value;
    const genres = allLoadedGenres.map(g => [g.name, g.name]);
    select.replaceChildren(...[...before, ...genres, ...after].map(([value, label]) => new Option(label, value)));
    if ([...select.options].some(option => option.value === selected)) select.value = selected;
}

/** Il campo di testo compare solo scegliendo "Aggiungi genere". */
function toggleNewGenre() {
    const isNew = modalGenreSelect.value === NEW_GENRE;
    modalNewGenre.classList.toggle('hidden', !isNew);
    modalNewGenre.required = isNew;
    if (isNew) modalNewGenre.focus();
    else modalNewGenre.value = '';
}

function initPageSize() {
    const saved = localStorage.getItem('pageSize');
    if ([...pageSizeSelect.options].some(option => option.value === saved)) pageSizeSelect.value = saved;
    const apply = () => { pageSize = pageSizeSelect.value === 'all' ? Number.MAX_SAFE_INTEGER : Number(pageSizeSelect.value); };
    apply();
    pageSizeSelect.addEventListener('change', () => {
        localStorage.setItem('pageSize', pageSizeSelect.value);
        apply();
        currentPage = 0;
        renderPage();
    });
}

function renderGenresList() {
    genresListContainer.innerHTML = '';
    if (allLoadedGenres.length === 0) {
        genresListContainer.innerHTML = '<p class="text-xs text-slate-500">Nessun genere presente.</p>';
        return;
    }

    allLoadedGenres.forEach(genre => {
        const row = document.createElement('div');
        row.className = 'p-3 bg-slate-900 border border-slate-800 rounded-xl flex items-center justify-between gap-2.5';

        const isDefault = genre.name.trim().toLowerCase() === 'altro';
        const currentColor = genre.color || '#6366f1';

        row.innerHTML = `
            <div class="flex items-center gap-2 flex-1 min-w-0">
                <input type="color" id="genre-color-${genre.id}" value="${currentColor}" 
                       class="w-8 h-8 rounded border border-slate-700 bg-transparent cursor-pointer shrink-0" title="Colore Genere" />
                <input type="text" id="genre-input-${genre.id}" value="${escapeHtml(genre.name)}" 
                       class="bg-slate-800 border border-slate-700 text-slate-200 text-xs rounded-lg px-2.5 py-1.5 w-full focus:outline-none focus:border-indigo-500" />
            </div>
            <div class="flex items-center gap-1.5 shrink-0">
                <button onclick="saveGenreDetails(${genre.id})" class="px-2.5 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold rounded-lg transition cursor-pointer" title="Salva">
                    <i class="fa-solid fa-check"></i>
                </button>
                ${!isDefault ? `
                    <button onclick="deleteGenre(${genre.id})" class="px-2.5 py-1.5 bg-rose-950 hover:bg-rose-900 text-rose-300 text-xs rounded-lg transition cursor-pointer" title="Elimina (assegna ad 'Altro')">
                        <i class="fa-solid fa-trash"></i>
                    </button>
                ` : '<span class="text-[10px] text-slate-500 italic px-2">Default</span>'}
            </div>
        `;
        genresListContainer.appendChild(row);
    });
}

async function saveGenreDetails(id) {
    const nameInput = document.getElementById(`genre-input-${id}`);
    const colorInput = document.getElementById(`genre-color-${id}`);

    const newName = nameInput ? nameInput.value.trim() : '';
    const newColor = colorInput ? colorInput.value : '#6366f1';

    if (!newName) {
        showNotification("Il nome del genere non può essere vuoto", "error");
        return;
    }

    try {
        const response = await fetch(`/api/genres/${id}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ name: newName, color: newColor })
        });
        if (!response.ok) throw new Error("Errore durante l'aggiornamento del genere");

        showNotification("Genere aggiornato con successo!", "success");
        await fetchGenres();
        await fetchAlbums();
        renderGenresList();
    } catch (e) {
        showNotification(e.message, "error");
    }
}

async function deleteGenre(id) {
    if (!confirm("Sei sicuro di voler eliminare questo genere? Gli album collegati verranno associati ad 'Altro'.")) return;

    try {
        const response = await fetch(`/api/genres/${id}`, { method: 'DELETE' });
        if (!response.ok) throw new Error("Errore durante l'eliminazione del genere");

        showNotification("Genere eliminato. Album collegati assegnati ad 'Altro'.", "success");
        await fetchGenres();
        await fetchAlbums();
        renderGenresList();
    } catch (e) {
        showNotification(e.message, "error");
    }
}

function fillDecades() {
    const selected = decadeSelect.value;
    const decades = [...new Set(allLoadedAlbums.map(decadeOf).filter(Boolean))].sort();
    decadeSelect.replaceChildren(new Option('Tutti', ''),
        ...decades.map(decade => new Option(`${decade}-${decade + 9}`, decade)), new Option('Data sconosciuta', NO_RELEASE));
    decadeSelect.value = [...decadeSelect.options].some(option => option.value === selected) ? selected : '';
}

/** resetPage falso: aggiorna i dati in sottofondo senza spostare l'utente dalla pagina in cui si trova. */
async function fetchAlbums(resetPage = true) {
    try {
        const response = await fetch('/api/albums?page=0&size=100000&sort=listenDate,desc');
        if (!response.ok) throw new Error('Errore durante il caricamento dei record');

        const data = await response.json();
        allLoadedAlbums = data.content || [];
        fillDecades();
        applyFiltersAndRender(resetPage);
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

async function handleResetDatabase() {
    const confirmFirst = confirm("Sei sicuro di voler azzerare l'intero database? Tutti gli album e i generi verranno eliminati definitivamente.");
    if (!confirmFirst) return;

    const confirmSecond = confirm("ATTENZIONE: Operazione irreversibile. Procedere con la cancellazione totale?");
    if (!confirmSecond) return;

    try {
        showNotification("Azzeramento del database in corso...", "info");
        const response = await fetch('/api/albums/reset', { method: 'DELETE' });

        if (response.ok) {
            showNotification("Database azzerato con successo!", "success");
            maintenanceModal.classList.add('hidden');
            allLoadedAlbums = [];
            filteredAlbums = [];
            await fetchGenres();
            applyFiltersAndRender(true);
        } else {
            showNotification(`Errore durante l'azzeramento (Status ${response.status})`, "error");
        }
    } catch (err) {
        console.error("Errore azzeramento:", err);
        showNotification("Impossibile contattare il server per l'azzeramento.", "error");
    }
}

function initMultiSort() {
    document.querySelectorAll('.multi-sort-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const field = btn.dataset.field;
            const defaultDir = btn.dataset.default || 'asc';
            const label = btn.dataset.label;
            toggleSortCriterion(field, defaultDir, label);
        });
    });

    const resetSortBtn = document.getElementById('resetSortBtn');
    if (resetSortBtn) {
        resetSortBtn.addEventListener('click', () => {
            activeSortChain = [];
            updateSortButtonsUI();
            applySort();
            renderPage();
        });
    }

    updateSortButtonsUI();
}

function toggleSortCriterion(field, defaultDir, label) {
    const index = activeSortChain.findIndex(c => c.field === field);

    if (index === -1) {
        activeSortChain.push({ field, dir: defaultDir, label, defaultDir });
    } else {
        const item = activeSortChain[index];
        if (item.dir === item.defaultDir) {
            item.dir = (item.defaultDir === 'desc') ? 'asc' : 'desc';
        } else {
            activeSortChain.splice(index, 1);
        }
    }

    updateSortButtonsUI();
    applySort();
    renderPage();
}

function updateSortButtonsUI() {
    document.querySelectorAll('.multi-sort-btn').forEach(btn => {
        const field = btn.dataset.field;
        const index = activeSortChain.findIndex(c => c.field === field);
        const label = btn.dataset.label;
        btn.setAttribute('aria-pressed', index !== -1);

        if (index !== -1) {
            const crit = activeSortChain[index];
            const arrow = crit.dir === 'asc' ? '▲' : '▼';
            const priority = activeSortChain.length > 1 ? ` ${index + 1}` : '';
            btn.innerText = `${label} ${arrow}${priority}`;
        } else {
            btn.innerText = label;
        }
    });
}

function applyFiltersAndRender(resetPage = false) {
    if (resetPage) currentPage = 0;

    const query = searchInput.value.trim().toLowerCase();
    const selectedGenre = genreSelect.value.trim().toLowerCase();
    const selectedFormat = formatSelect.value.trim();
    const minM = minMarkInput.value !== '' ? parseFloat(minMarkInput.value) : null;
    const maxM = maxMarkInput.value !== '' ? parseFloat(maxMarkInput.value) : null;
    const startD = startDateInput.value ? new Date(startDateInput.value) : null;
    const endD = endDateInput.value ? new Date(endDateInput.value) : null;

    filteredAlbums = allLoadedAlbums.filter(album => {
        if (query) {
            const matchName = album.albumName && album.albumName.toLowerCase().includes(query);
            const matchArtist = album.artistName && album.artistName.toLowerCase().includes(query);
            if (!matchName && !matchArtist) return false;
        }

        if (selectedGenre) {
            const g = (album.genreName || '').trim().toLowerCase();
            if (selectedGenre === NO_GENRE ? g !== '' : g !== selectedGenre) return false;
        }

        if (selectedFormat === 'possessed' && !isOwned(album)) return false;
        if (selectedFormat === 'none' && isOwned(album)) return false;
        if (selectedFormat === 'multiple' && album.copies.length < 2) return false;
        if (selectedFormat && !['possessed', 'none', 'multiple'].includes(selectedFormat) && !hasFormat(album, selectedFormat)) return false;

        if (decadeSelect.value) {
            const decade = decadeOf(album);
            if (decadeSelect.value === NO_RELEASE ? decade !== null : decade !== Number(decadeSelect.value)) return false;
        }

        const mark = album.mark !== null && album.mark !== undefined ? parseFloat(album.mark) : null;
        if (minM !== null && (mark === null || mark < minM)) return false;
        if (maxM !== null && (mark === null || mark > maxM)) return false;

        if (startD || endD) {
            if (!album.listenDate) return false;
            const albumDate = new Date(album.listenDate);
            if (startD && albumDate < startD) return false;
            if (endD && albumDate > endD) return false;
        }

        return true;
    });

    applySort();
    renderPage();
    renderSummary();
    renderAnalysis();
}

function applySort() {
    filteredAlbums.sort((a, b) => {
        if (activeSortChain.length === 0) {
            const timeA = a.listenDate ? new Date(a.listenDate).getTime() : 0;
            const timeB = b.listenDate ? new Date(b.listenDate).getTime() : 0;
            if (timeB !== timeA) return timeB - timeA;
            return (b.id || 0) - (a.id || 0);
        }

        for (const crit of activeSortChain) {
            const isAsc = crit.dir === 'asc';
            let valA = a[crit.field];
            let valB = b[crit.field];
            let diff = 0;

            if (crit.field === 'listenDate') {
                const timeA = valA ? new Date(valA).getTime() : 0;
                const timeB = valB ? new Date(valB).getTime() : 0;
                diff = isAsc ? timeA - timeB : timeB - timeA;
            } else if (crit.field === 'releaseDate') {
                // Chi non ha la data sta sempre in fondo
                if (!valA || !valB) diff = (valA ? 0 : 1) - (valB ? 0 : 1);
                else diff = isAsc ? valA.localeCompare(valB) : valB.localeCompare(valA);
            } else if (crit.field === 'mark') {
                const numA = (valA !== null && valA !== undefined) ? parseFloat(valA) : -1;
                const numB = (valB !== null && valB !== undefined) ? parseFloat(valB) : -1;
                diff = isAsc ? numA - numB : numB - numA;
            } else {
                const strA = (valA || '').toString().toLowerCase();
                const strB = (valB || '').toString().toLowerCase();
                diff = isAsc ? strA.localeCompare(strB) : strB.localeCompare(strA);
            }

            if (diff !== 0) return diff;
        }
        return 0;
    });
}

function renderPage() {
    albumsGrid.innerHTML = '';
    const total = filteredAlbums.length;

    if (total === 0) {
        emptyState.classList.remove('hidden');
        pageInfo.innerText = 'Nessun album trovato';
        if (pageSelect) {
            pageSelect.innerHTML = '';
            pageSelect.disabled = true;
        }
        prevPageBtn.disabled = true;
        nextPageBtn.disabled = true;
        return;
    }

    emptyState.classList.add('hidden');

    const totalPages = Math.ceil(total / pageSize) || 1;
    if (currentPage >= totalPages) currentPage = totalPages - 1;

    const start = currentPage * pageSize;
    const end = Math.min(start + pageSize, total);
    const currentSlice = filteredAlbums.slice(start, end);

    currentSlice.forEach(album => {
        const card = document.createElement('div');
        card.className = 'card hover:border-slate-600 overflow-hidden flex flex-col justify-between shadow-md transition duration-200 group';

        const coverSrc = album.urlCover ? album.urlCover : FALLBACK_COVER;

        card.innerHTML = `
            <div class="relative aspect-square overflow-hidden bg-slate-900">
                <img src="${escapeHtml(coverSrc)}" alt="" loading="lazy" onerror="this.onerror=null;this.src=FALLBACK_COVER"
                     class="w-full h-full object-cover group-hover:scale-105 transition duration-300">
                <div class="absolute top-2.5 right-2.5 drop-shadow-md">${getMarkBadge(album.mark)}</div>
            </div>
            <div class="p-3.5 space-y-1 flex-1">
                <h3 class="font-bold text-sm text-heading line-clamp-1 group-hover:text-indigo-400 transition" title="${escapeHtml(album.albumName)}">${escapeHtml(album.albumName)}</h3>
                <p class="text-xs text-slate-400 line-clamp-1 font-medium" title="${escapeHtml(album.artistName)}">${escapeHtml(album.artistName)}</p>
                <div class="pt-1.5 flex flex-wrap items-center justify-between gap-x-2 gap-y-1 text-[11px] text-slate-400 font-mono">
                    <span class="flex items-center gap-1.5" title="Data di ascolto"><i class="fa-regular fa-calendar text-indigo-400"></i> ${formatDateDisplay(album.listenDate)}</span>
                    ${album.releaseDate ? `<span title="Uscito: ${releaseText(album)}">Uscito nel ${releaseYear(album)}</span>` : ''}
                </div>
            </div>
            <div class="p-3 pt-2 border-t border-borderBg space-y-2">
                ${getGenreBadge(album.genreName)}
                <div class="flex items-end justify-between gap-1 pt-1">
                    <div class="flex flex-wrap gap-1 min-w-0">${getFormatBadges(album)}</div>
                    <div class="flex items-center gap-1 shrink-0">
                        <button type="button" onclick="editAlbum(${album.id})" class="p-2 text-slate-400 hover:text-heading bg-slate-800 hover:bg-slate-700 rounded-lg transition cursor-pointer flex" title="Modifica" aria-label="Modifica"><i class="fa-solid fa-pen-to-square text-xs"></i></button>
                        <button type="button" onclick="deleteAlbum(${album.id})" class="p-2 text-rose-400 hover:text-heading bg-rose-950/40 hover:bg-rose-700 rounded-lg transition cursor-pointer flex" title="Elimina" aria-label="Elimina"><i class="fa-solid fa-trash text-xs"></i></button>
                    </div>
                </div>
            </div>
        `;
        albumsGrid.appendChild(card);
    });

    updatePaginationControls(total, totalPages);
}

function updatePaginationControls(total, totalPages) {
    if (!pageSelect) return;

    pageSelect.innerHTML = '';
    for (let i = 0; i < totalPages; i++) {
        const opt = document.createElement('option');
        opt.value = i;
        opt.innerText = `Pagina ${i + 1}`;
        if (i === currentPage) opt.selected = true;
        pageSelect.appendChild(opt);
    }

    pageSelect.disabled = totalPages <= 1;
    pageInfo.innerText = `Pagina ${currentPage + 1} di ${totalPages} (${total} album)`;
    prevPageBtn.disabled = currentPage <= 0;
    nextPageBtn.disabled = currentPage >= totalPages - 1;
}

// Badge genere: solo testo con colore esadecimale letto da DB
function getGenreBadge(genreName) {
    const name = genreName || 'Senza genere';
    const color = genreColor(genreName);
    // I colori molto scuri o molto chiari vengono avvicinati al testo, così il nome si legge in entrambi i temi.
    return `
        <span class="flex items-center justify-center px-2.5 py-1 text-[11px] font-semibold rounded-lg w-full border tracking-wide"
              style="background-color: ${color}22; border-color: ${color}77; color: color-mix(in srgb, ${color} 55%, rgb(var(--heading)));" title="${escapeHtml(name)}">
            <span class="truncate">${escapeHtml(name)}</span>
        </span>
    `;
}

function genreColor(genreName) {
    const key = (genreName || '').trim().toLowerCase();
    const color = allLoadedGenres.find(g => g.name.toLowerCase() === key)?.color;
    return /^#[0-9a-f]{6}$/i.test(color || '') ? color : '#64748b';
}

// Un'etichetta per tipo di supporto, con il numero di copie se sono più di una. Le edizioni compaiono al passaggio del mouse.
function getFormatBadges(album) {
    const badge = (icon, label, colors, title = '') => `
        <span class="inline-flex items-center gap-1.5 text-[11px] font-semibold px-2 py-0.5 rounded-md border ${colors}" title="${escapeHtml(title)}">
            <i class="${icon}"></i> ${escapeHtml(label)}
        </span>`;

    if (!isOwned(album)) return badge('fa-regular fa-circle text-[9px]', 'Non posseduto', 'bg-slate-900 text-slate-400 border-slate-700/80');
    return formatsIn([album]).map(format => {
        const [label, icon, colors] = mediaOf(format);
        const count = countCopies([album], format);
        const editions = album.copies.filter(c => c.format === format && c.edition).map(c => c.edition).join('\n');
        return badge(`fa-solid ${icon}`, count > 1 ? `${label} x${count}` : label, colors, editions);
    }).join('');
}

function getMarkBadge(mark) {
    if (mark === null || mark === undefined) return '';

    const num = parseFloat(mark);
    const displayValue = num % 1 === 0 ? num.toFixed(1) : num.toString();

    const stops = [
        [180, 0, 30],
        [212, 0, 40],
        [236, 10, 12],
        [243, 55, 9],
        [248, 117, 1],
        [248, 179, 0],
        [250, 220, 0],
        [204, 222, 14],
        [138, 211, 33],
        [68, 188, 55],
        [19, 174, 72]
    ];

    const clamped = Math.max(0, Math.min(10, num));
    const idx = Math.floor(clamped);
    const frac = clamped - idx;

    let r, g, b;
    if (idx >= 10) {
        [r, g, b] = stops[10];
    } else {
        const c1 = stops[idx];
        const c2 = stops[idx + 1];
        r = Math.round(c1[0] + (c2[0] - c1[0]) * frac);
        g = Math.round(c1[1] + (c2[1] - c1[1]) * frac);
        b = Math.round(c1[2] + (c2[2] - c1[2]) * frac);
    }

    const rgbColor = `rgb(${r}, ${g}, ${b})`;
    const luminance = (0.299 * r + 0.587 * g + 0.114 * b);
    const textColor = luminance > 170 ? '#0f172a' : '#ffffff';

    if (num >= 10.0) {
        return `
            <span class="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-black rounded-lg shadow-lg border border-emerald-300" style="background-color: ${rgbColor}; color: ${textColor};">
                <span>🏅</span> 10.0
            </span>
        `;
    }

    return `
        <span class="inline-flex items-center justify-center px-2 py-0.5 text-xs font-bold rounded-md shadow-sm" style="background-color: ${rgbColor}; color: ${textColor};">
            ${displayValue}
        </span>
    `;
}

function formatDateDisplay(dateStr) {
    if (!dateStr) return 'N/D';
    if (dateStr.includes('-')) {
        const parts = dateStr.split('-');
        if (parts.length === 3) return `${parts[2]}/${parts[1]}/${parts[0]}`;
    }
    return dateStr;
}

function formatDateForInput(dateStr) {
    if (!dateStr) return '';
    if (dateStr.includes('/')) {
        const parts = dateStr.split('/');
        if (parts.length === 3) return `${parts[2]}-${parts[1]}-${parts[0]}`;
    }
    return dateStr;
}

function openModal(album = null) {
    if (album) {
        modalTitle.innerText = 'Modifica album';
        modalAlbumId.value = album.id;
        modalAlbumName.value = album.albumName || '';
        modalArtistName.value = album.artistName || '';
        modalGenreSelect.value = album.genreName || '';
        modalMark.value = album.mark !== null && album.mark !== undefined ? album.mark : '';
        modalListenDate.value = formatDateForInput(album.listenDate);
        modalUrlCover.value = album.urlCover || '';
        modalReleaseDate.value = album.releaseDate ? releaseText(album) : '';
    } else {
        modalTitle.innerText = 'Nuovo album';
        albumForm.reset();
        modalAlbumId.value = '';
    }
    modalCopies.replaceChildren();
    (album?.copies || []).forEach(addCopyRow);
    toggleNewGenre();
    albumModal.classList.remove('hidden');
}

/** Una riga per ogni copia posseduta: nessuna riga vuol dire "non posseduto". */
function addCopyRow(copy = { format: 'Vinyl', edition: '' }) {
    const row = document.createElement('div');
    row.className = 'flex gap-2';
    row.innerHTML = `
        <select class="field w-36 shrink-0 cursor-pointer" aria-label="Tipo di supporto"></select>
        <input type="text" class="field min-w-0" maxlength="120" aria-label="Edizione" placeholder="Edizione (facoltativa)">
        <button type="button" class="btn btn-ghost shrink-0" aria-label="Togli questo supporto"><i class="fa-solid fa-trash"></i></button>`;
    const formats = MEDIA[copy.format] ? Object.keys(MEDIA) : [...Object.keys(MEDIA), copy.format];
    const select = row.querySelector('select');
    select.replaceChildren(...formats.map(format => new Option(mediaOf(format)[0], format)));
    select.value = copy.format;
    row.querySelector('input').value = copy.edition || '';
    row.querySelector('button').addEventListener('click', () => row.remove());
    modalCopies.appendChild(row);
}

function closeModal() {
    albumModal.classList.add('hidden');
    albumForm.reset();
}

async function handleFormSubmit(e) {
    e.preventDefault();

    const id = modalAlbumId.value;
    const markVal = modalMark.value !== '' ? parseFloat(modalMark.value) : null;

    const payload = {
        albumName: modalAlbumName.value.trim(),
        artistName: modalArtistName.value.trim(),
        genreName: (modalGenreSelect.value === NEW_GENRE ? modalNewGenre.value : modalGenreSelect.value).trim() || null,
        mark: markVal,
        listenDate: modalListenDate.value ? modalListenDate.value : null,
        copies: [...modalCopies.children].map(row => ({
            format: row.querySelector('select').value, edition: row.querySelector('input').value.trim() || null
        })),
        urlCover: modalUrlCover.value.trim() ? modalUrlCover.value.trim() : null,
        releaseDate: modalReleaseDate.value.trim()
    };

    try {
        const url = id ? `/api/albums/${id}` : '/api/albums';
        const method = id ? 'PUT' : 'POST';

        const response = await fetch(url, {
            method,
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            const err = await response.json();
            throw new Error(err.message || 'Errore durante il salvataggio');
        }

        showNotification(id ? 'Album aggiornato con successo!' : 'Album creato con successo!', 'success');
        closeModal();
        await fetchGenres();
        await fetchAlbums(!id);
        watchEnrichment();
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

async function editAlbum(id) {
    try {
        const response = await fetch(`/api/albums/${id}`);
        if (!response.ok) throw new Error('Impossibile reperire i dati dell\'album');
        const album = await response.json();
        openModal(album);
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

async function deleteAlbum(id) {
    if (!confirm('Sei sicuro di voler eliminare questo album?')) return;

    try {
        const response = await fetch(`/api/albums/${id}`, { method: 'DELETE' });
        if (!response.ok) throw new Error('Errore durante l\'eliminazione');

        showNotification('Album eliminato!', 'success');
        fetchAlbums();
    } catch (err) {
        showNotification(err.message, 'error');
    }
}

async function handleCsvUpload(e) {
    const file = e.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append('file', file);

    try {
        showNotification('Importazione CSV in corso...', 'info');
        const response = await fetch('/api/albums/import/csv', {
            method: 'POST',
            body: formData
        });

        if (!response.ok) {
            const err = await response.json();
            throw new Error(err.message || 'Errore durante l\'importazione del CSV');
        }

        const imported = await response.json();
        showNotification(`Importati con successo ${imported.length} album!`, 'success');
        csvFileInput.value = '';
        maintenanceModal.classList.add('hidden');
        await fetchGenres();
        await fetchAlbums();
        watchEnrichment();
    } catch (err) {
        showNotification(err.message, 'error');
        csvFileInput.value = '';
    }
}

async function handleGenresCsvUpload(e) {
    const file = e.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append('file', file);

    try {
        const response = await fetch('/api/genres/import/csv', { method: 'POST', body: formData });
        if (!response.ok) {
            const err = await response.json();
            throw new Error(err.message || 'Errore durante l\'importazione dei generi');
        }

        const imported = await response.json();
        showNotification(`Generi importati: ${imported.length}`, 'success');
        await fetchGenres();
        renderPage();
    } catch (err) {
        showNotification(err.message, 'error');
    } finally {
        genresCsvFileInput.value = '';
        maintenanceModal.classList.add('hidden');
    }
}

function showNotification(msg, type = 'info') {
    notificationAlert.className = 'fixed bottom-4 inset-x-4 sm:left-auto sm:max-w-md z-[60] p-3.5 rounded-xl text-sm font-medium flex items-center justify-between border shadow-2xl';
    if (type === 'success') {
        notificationAlert.classList.add('bg-emerald-950', 'text-emerald-300', 'border-emerald-700');
    } else if (type === 'error') {
        notificationAlert.classList.add('bg-rose-950', 'text-rose-300', 'border-rose-700');
    } else {
        notificationAlert.classList.add('bg-indigo-950', 'text-indigo-300', 'border-indigo-700');
    }
    notificationMessage.innerText = msg;
    notificationAlert.classList.remove('hidden');

    setTimeout(() => {
        notificationAlert.classList.add('hidden');
    }, 4500);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}