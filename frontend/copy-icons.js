// Copia Font Awesome (CSS, font e licenza) tra le risorse servite dall'app.
const fs = require('fs');
const path = require('path');

const source = path.join(__dirname, 'node_modules/@fortawesome/fontawesome-free');
const target = path.join(__dirname, '../src/main/resources/static/vendor/fontawesome');

for (const file of ['css/all.min.css', 'webfonts/fa-solid-900.woff2', 'webfonts/fa-regular-400.woff2',
    'webfonts/fa-brands-400.woff2', 'LICENSE.txt']) {
    fs.mkdirSync(path.dirname(path.join(target, file)), { recursive: true });
    fs.copyFileSync(path.join(source, file), path.join(target, file));
}
