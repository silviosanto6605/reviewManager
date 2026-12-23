const colors = require('tailwindcss/colors');
const plugin = require('tailwindcss/plugin');

// Ogni colore è una variabile CSS con un valore per tema: le pagine usano le stesse classi in entrambi.
const SHADES = [50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 950];
const FAMILIES = ['slate', 'indigo', 'rose', 'emerald', 'amber', 'purple', 'sky'];
// Nel tema chiaro i toni si invertono: testi scuri su fondi chiari. L'accento pieno (500 e 600) resta uguale.
const LIGHT_SLATE = { 50: 950, 100: 900, 200: 800, 300: 700, 400: 600, 500: 500, 600: 400, 700: 300, 800: 200, 900: 50, 950: 50 };
const LIGHT_ACCENT = { 50: 950, 100: 900, 200: 800, 300: 700, 400: 600, 500: 500, 600: 600, 700: 300, 800: 200, 900: 100, 950: 50 };
const SURFACES = {
    darkBg: ['#0b0f19', '#eef1f6'], cardBg: ['#131b2e', '#ffffff'], cardInner: ['#1a233a', '#f8fafc'],
    borderBg: ['#1e293b', '#dbe2ea'], heading: ['#ffffff', '#0f172a']
};

const channels = hex => hex.match(/\w\w/g).map(part => parseInt(part, 16)).join(' ');
const variable = name => `rgb(var(--${name}) / <alpha-value>)`;
const dark = {}, light = {}, palette = {};

FAMILIES.forEach(family => {
    const lightMap = family === 'slate' ? LIGHT_SLATE : LIGHT_ACCENT;
    palette[family] = {};
    SHADES.forEach(shade => {
        dark[`--${family}-${shade}`] = channels(colors[family][shade]);
        light[`--${family}-${shade}`] = channels(colors[family][lightMap[shade]]);
        palette[family][shade] = variable(`${family}-${shade}`);
    });
});
Object.entries(SURFACES).forEach(([name, [darkHex, lightHex]]) => {
    dark[`--${name}`] = channels(darkHex);
    light[`--${name}`] = channels(lightHex);
    palette[name] = variable(name);
});

module.exports = {
    content: ['../src/main/resources/static/*.{html,js}'],
    theme: { extend: { colors: palette } },
    plugins: [plugin(({ addBase }) => addBase({
        ':root': { ...dark, 'color-scheme': 'dark' },
        ':root.light': { ...light, 'color-scheme': 'light' }
    }))]
};
