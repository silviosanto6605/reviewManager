// Tema chiaro o scuro. Caricato prima della pagina, così non c'è un lampo del tema sbagliato.

document.documentElement.classList.toggle('light', localStorage.getItem('theme') === 'light');

document.addEventListener('DOMContentLoaded', () => {
    const button = document.getElementById('themeToggle');
    if (!button) return;
    const update = () => {
        const light = document.documentElement.classList.contains('light');
        button.title = light ? 'Passa al tema scuro' : 'Passa al tema chiaro';
        button.setAttribute('aria-label', button.title);
        button.innerHTML = `<i class="fa-solid ${light ? 'fa-moon' : 'fa-sun'}"></i>`;
    };
    button.addEventListener('click', () => {
        const light = document.documentElement.classList.toggle('light');
        localStorage.setItem('theme', light ? 'light' : 'dark');
        update();
    });
    update();
});
