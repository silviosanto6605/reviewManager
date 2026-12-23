# Review Manager

Review Manager is a full-stack web app to keep track of music albums, ratings, genres, listening dates, and owned formats. It includes a Spring Boot backend, a simple web interface served by the same app, and CSV import/export features for bulk updates.


This project is designed as a personal music review archive with a practical workflow: add albums one by one, filter and sort them, edit genres, and perform maintenance operations such as CSV backup/restore and database reset from the UI.

At API level, the core endpoints are exposed under `/api/albums` and `/api/genres`, with built-in pagination and filtering for the album collection.

## Tech Stack

On the backend, the application uses Java 21, Spring Boot, Spring Web MVC, Spring Data JPA, and Spring Security (form login). Data is persisted on MySQL in the default runtime setup, while H2 is available for test scenarios.

The frontend is server-hosted static HTML + vanilla JavaScript, styled with TailwindCSS and Font Awesome. Both are served by the app itself, so the review archive works without internet access. Only remote cover images, Spotify and stats.fm need a connection.

Docker support is included through a multi-stage Dockerfile and a Docker Compose setup with three services: the app, MySQL, and phpMyAdmin.

## Run Locally (Maven)

From the project root:

```bash
./mvnw spring-boot:run
```

By default, the app listens on `http://localhost:8080`.

Default credentials come from environment variables in `application.properties`:

- `APP_ADMIN_USER` (default: `admin`)
- `APP_ADMIN_PASSWORD` (default value is configured in the project)

If MySQL is running on a different host or with custom credentials, override:

- `DB_URL`
- `DB_USER`
- `DB_PASSWORD`

## Run with Docker Compose

From the project root:

```bash
docker compose up --build
```

Services exposed by default:

- App: `http://localhost:8080`
- MySQL: `localhost:3306`
- phpMyAdmin: `http://localhost:8081`

You can customize ports and credentials via environment variables such as `APP_PORT`, `DB_PORT`, `PMA_PORT`, `DB_ROOT_PASSWORD`, `APP_ADMIN_USER`, and `APP_ADMIN_PASSWORD`.

## Spotify ("Da ascoltare")

The "Da ascoltare" section imports the albums saved on Spotify and splits them into reviewed, listened but not reviewed, and never listened. Listening counts come from the public stats.fm profile, through an API that is not officially documented. Saved albums live in their own table: the review archive is never modified by a sync.

1. Create a Personal app in the [Spotify Dashboard](https://developer.spotify.com/dashboard) and register the redirect URI `http://127.0.0.1:8080/callback`.
2. Copy the `SPOTIFY_*` and `STATSFM_USER` entries from `.env.example` to `.env` and fill them in. Generate `SPOTIFY_TOKEN_KEY` with `openssl rand -base64 32`.
3. Open the app at `http://127.0.0.1:8080` (not `localhost`), then choose "Da ascoltare" and "Collega Spotify".

If the app runs on another machine, open an SSH tunnel first, replacing the second `8080` with its `APP_PORT`:

```bash
ssh -L 8080:127.0.0.1:8080 user@host
```

Editions of the same album (deluxe, remaster) share one card. "Correggi" on each card fixes mistakes: reject a wrong review, link one by hand, mark the album as listened or not, separate or join editions. These choices survive every sync, but "Scollega" deletes them and the CSV backups do not include them.

Spotify authorizations last 180 days, so the login (and the tunnel) is needed again about every six months. The refresh token is stored encrypted; changing `SPOTIFY_TOKEN_KEY` also requires a new login. "Scollega" deletes the token and all imported Spotify data, but not the reviews.

## Release Dates and Cover Colors

The app fills in the original release date of every album by itself. A background job looks for albums without a date once a minute, asks [MusicBrainz](https://musicbrainz.org) first and iTunes Search when MusicBrainz has no answer, and accepts a date only when both title and artist match. No account or key is needed. The first run on a large archive takes a while (roughly one hour for 700 to 800 albums, more when MusicBrainz is overloaded) and can be interrupted at any time.

- Dates can be partial: `1973`, `03/1973` or `28/03/1973`.
- A date typed in the album form or imported from CSV is never overwritten. Clearing the field starts a new search.
- "Manutenzione database" shows the progress and retries the albums that were not found. To list them, choose "Data sconosciuta" under "Altri filtri".
- Album titles and artists are sent to the two services. Set `ENRICHMENT_ENABLED=false` to turn the search off.
- The same job downloads each cover once to compute its dominant color. The image is not stored.

## Statistics, Collection and Reports

- **Riepilogo**: a collapsible panel with mean, median, mode, minimum, maximum and first and last listening date of the filtered albums.
- **Statistiche**: marks, genres, artists, release decades and listening habits, on the current filters.
- **Esplora**: cover timeline, listening calendar, genre map, covers sorted by color, genres by decade and by quarter.
- **Collezione**: the physical media you own, plus the best rated albums you do not own. An album can have any number of copies (vinyl, CD, cassette, DVD/Blu-ray, other), each with an optional edition such as "Ristampa 2016, 180 g".
- **Report**: a printable summary of the whole archive, a year, a quarter, a month, a week or the current filters. It can be broken down by smaller periods and compares each period with the previous one. The browser creates the PDF ("Save as PDF"), so it also works offline.
- **stats.fm**: listening data from the profile set in `STATSFM_USER`, including the most played albums that are not in the archive yet.

The button next to the profile switches between dark and light theme.

## Running on a Raspberry Pi

The app, MySQL and phpMyAdmin images are available for 64-bit ARM, so `docker compose up -d --build` works unchanged on a 64-bit Raspberry Pi OS. MySQL 8 does not support 32-bit systems.

To update an existing installation, from the project folder on the Raspberry Pi, save the database first and then install the new version:

```bash
mkdir -p backups
docker compose exec -T mysql-db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --databases review_manager' > backups/review_manager_$(date +%F).sql
git pull
docker compose up -d --build
```

Keep the existing `.env` and do not rename the folder: Compose uses its name to find the database. New settings are listed in `.env.example`.

To restore a backup (everything added after it is lost):

```bash
docker compose stop review-manager
docker compose exec -T mysql-db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < backups/FILE.sql
docker compose start review-manager
```

## Frontend styles

`app.css` and `vendor/` are generated and committed, so running the app does not require Node. After using new Tailwind classes in the HTML or JavaScript files, rebuild them:

```bash
cd frontend
npm install
npm run build
```

## Backup

"Manutenzione Database" exports and imports two CSV files: `albums.csv` (reviews and release dates; files exported by older versions are still accepted; several copies are written as `Vinyl [Ristampa 2016] | CD`) and `genres.csv` (genre names and colors). The albums file only contains genre names, so keep both for a full backup. They can be imported in any order: importing genres updates the colors of existing ones and never deletes any. Genre files exported from phpMyAdmin (CSV with column names in the first row) are accepted too: only the `name` and `color` columns are read.

## API Docs

Once the app is running, OpenAPI docs are available at:

- `http://localhost:8080/swagger-ui/index.html`

## Tests

Run tests with:

```bash
./mvnw test
```
