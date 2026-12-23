// Filtri rapidi per periodo di ascolto: compilano le date "dal / al" usate dai filtri.

const MONTHS_SHORT = ['gen', 'feb', 'mar', 'apr', 'mag', 'giu', 'lug', 'ago', 'set', 'ott', 'nov', 'dic'];
let activePeriod = '';
let periodStart = null;

document.addEventListener('DOMContentLoaded', () => {
    byId('periodChips').addEventListener('click', e => {
        const chip = e.target.closest('[data-period]');
        if (chip) selectPeriod(chip.dataset.period, new Date());
    });
    byId('periodPrevBtn').addEventListener('click', () => stepPeriod(-1));
    byId('periodNextBtn').addEventListener('click', () => stepPeriod(1));
    // Date scritte a mano o filtri azzerati: nessun periodo rapido è più attivo.
    startDateInput.addEventListener('change', forgetPeriod);
    endDateInput.addEventListener('change', forgetPeriod);
    resetFiltersBtn.addEventListener('click', forgetPeriod);
    renderPeriod();
});

function periodBounds(period, date) {
    const y = date.getFullYear(), m = date.getMonth(), d = date.getDate();
    if (period === 'week') {
        const monday = d - (date.getDay() + 6) % 7;
        return [new Date(y, m, monday), new Date(y, m, monday + 6)];
    }
    if (period === 'month') return [new Date(y, m, 1), new Date(y, m + 1, 0)];
    return [new Date(y, 0, 1), new Date(y, 11, 31)];
}

function selectPeriod(period, date) {
    activePeriod = period;
    const [start, end] = period ? periodBounds(period, date) : [null, null];
    periodStart = start;
    startDateInput.value = start ? toIsoDate(start) : '';
    endDateInput.value = end ? toIsoDate(end) : '';
    renderPeriod();
    applyFiltersAndRender(true);
}

function stepPeriod(direction) {
    const date = new Date(periodStart);
    if (activePeriod === 'week') date.setDate(date.getDate() + 7 * direction);
    if (activePeriod === 'month') date.setMonth(date.getMonth() + direction);
    if (activePeriod === 'year') date.setFullYear(date.getFullYear() + direction);
    selectPeriod(activePeriod, date);
}

function forgetPeriod() {
    activePeriod = startDateInput.value || endDateInput.value ? null : '';
    renderPeriod();
}

function renderPeriod() {
    byId('periodChips').querySelectorAll('[data-period]').forEach(chip =>
        chip.setAttribute('aria-pressed', chip.dataset.period === activePeriod));
    byId('periodStepper').classList.toggle('hidden', !activePeriod);
    if (activePeriod) byId('periodLabel').innerText = periodLabel(activePeriod, periodStart);
}

function periodLabel(period, start) {
    if (period === 'year') return `${start.getFullYear()}`;
    if (period === 'month') return start.toLocaleDateString('it-IT', { month: 'long', year: 'numeric' });
    const end = periodBounds('week', start)[1];
    const short = date => `${date.getDate()} ${MONTHS_SHORT[date.getMonth()]}`;
    return `${short(start)} - ${short(end)} ${end.getFullYear()}`;
}

function toIsoDate(date) {
    const pad = n => String(n).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}
