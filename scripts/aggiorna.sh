#!/usr/bin/env bash
# Aggiorna un'installazione esistente (per esempio sul Raspberry Pi), dalla cartella del progetto:
#
#   bash scripts/aggiorna.sh --controlla   controlli soltanto, non cambia nulla
#   bash scripts/aggiorna.sh               backup, aggiornamento e verifica
#   bash scripts/aggiorna.sh --indietro    torna alla versione precedente dell'app
#
# Se l'aggiornamento non riesce, la versione precedente viene ripristinata da sola.
# Il database non viene mai cancellato né sovrascritto.

set -euo pipefail
cd "$(dirname "$0")/.."

DB=mysql-db
APP=review-manager
OLD_IMAGE=review-manager:precedente
WAIT_SECONDS=${WAIT_SECONDS:-240}

say() { printf '\n== %s\n' "$*"; }
fail() { printf '\nERRORE: %s\n' "$*" >&2; exit 1; }

# La password resta dentro il container: non compare qui né nell'elenco dei processi.
mysql_query() {
    docker compose exec -T "$DB" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot -N review_manager' <<< "$1"
}

count_rows() {
    mysql_query 'SELECT CONCAT((SELECT COUNT(*) FROM albums), " album e ", (SELECT COUNT(*) FROM generi), " generi");'
}

app_image() {
    docker inspect -f '{{.Config.Image}}' "$(docker compose ps -aq "$APP")"
}

layers() {
    docker image inspect -f '{{json .RootFS.Layers}}' "$1"
}

wait_for_app() {
    local deadline=$((SECONDS + WAIT_SECONDS))
    until docker compose exec -T "$APP" wget -q -T 5 -O /dev/null http://127.0.0.1:8080/login.html 2>/dev/null; do
        (( SECONDS < deadline )) || return 1
        sleep 3
    done
}

check() {
    say 'Controlli'
    docker info >/dev/null 2>&1 || fail 'Docker non risponde. È avviato, e il tuo utente può usarlo?'
    docker compose version >/dev/null 2>&1 || fail 'Manca Docker Compose v2 (comando "docker compose").'
    case "$(docker info -f '{{.Architecture}}')" in
        aarch64|arm64|x86_64|amd64) ;;
        *) fail 'Serve un sistema a 64 bit: MySQL 8 non esiste per quelli a 32 bit.' ;;
    esac
    [ -f .env ] || fail 'Manca il file .env: copialo dalla vecchia installazione.'
    grep -q $'\r' .env && fail 'Il file .env ha i fine riga di Windows. Correggilo con: sed -i "s/\r$//" .env'
    docker compose config -q || fail 'docker-compose.yaml o .env non sono validi.'

    # Compose riconosce database e volume dal nome del progetto, che di solito è quello della cartella.
    # Con un nome diverso creerebbe un database nuovo e vuoto.
    local container expected actual
    container=$(docker compose config | sed -n "/^  $DB:/,/^  [a-z]/s/^    container_name: //p")
    docker inspect "$container" >/dev/null 2>&1 || fail "Il database ($container) non esiste su questo computer. Per una prima installazione usa: docker compose up -d --build"
    expected=$(docker compose config | sed -n 's/^name: //p')
    actual=$(docker inspect -f '{{index .Config.Labels "com.docker.compose.project"}}' "$container")
    [ "$expected" = "$actual" ] || fail "Il database esistente appartiene al progetto \"$actual\", ma da questa cartella si userebbe \"$expected\". Aggiungi a .env la riga: COMPOSE_PROJECT_NAME=$actual"

    [ -n "$(docker compose ps -aq "$APP")" ] || fail "L'app non è mai stata avviata da questa cartella. Per una prima installazione usa: docker compose up -d --build"
    [ -n "$(docker compose ps -q --status running "$DB")" ] || fail "Il database è spento. Avvialo con: docker compose start $DB"
    # MySQL imposta la password solo alla prima creazione: cambiarla in .env bloccherebbe l'app.
    docker compose run --rm --no-deps -T --entrypoint sh "$DB" -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -h '"$DB"' -uroot -e "SELECT 1"' >/dev/null 2>&1 \
        || fail 'DB_ROOT_PASSWORD in .env non è quella del database esistente. Rimetti quella usata finora.'

    local free
    free=$(df -Pk . | awk 'NR==2 {print int($4 / 1024)}')
    [ "$free" -ge 2000 ] || fail "Spazio libero insufficiente: ${free} MB, ne servono almeno 2000."
    grep -qE '^SPOTIFY_CLIENT_ID=.+' .env || echo 'Nota: SPOTIFY_* non è compilato in .env, "Da ascoltare" resterà disattivato.'
    grep -qE '^STATSFM_USER=.+' .env || echo 'Nota: STATSFM_USER non è compilato in .env, la sezione stats.fm resterà vuota.'
    echo "Tutto a posto. Nel database ci sono $(count_rows)."
}

backup() {
    say 'Backup del database'
    mkdir -p backups
    BACKUP="backups/prima_dell_aggiornamento_$(date +%Y-%m-%d_%H%M%S).sql"
    ( umask 077; docker compose exec -T "$DB" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --databases review_manager' > "$BACKUP" ) \
        || fail 'Backup non riuscito: non ho cambiato nulla.'
    tail -n 1 "$BACKUP" | grep -q 'Dump completed' || fail 'Backup incompleto: non ho cambiato nulla.'
    echo "Salvato in $BACKUP ($(du -h "$BACKUP" | cut -f1)). Contiene dati personali: tienilo per te."
}

go_back() {
    docker image inspect "$OLD_IMAGE" >/dev/null 2>&1 || fail 'Non c'\''è una versione precedente salvata.'
    docker tag "$OLD_IMAGE" "$(app_image)"
    docker compose up -d --no-build --no-deps --force-recreate "$APP"
    wait_for_app || fail "Anche la versione precedente non risponde. Guarda: docker compose logs $APP"
    echo "La versione precedente è attiva, con $(count_rows)."
}

update() {
    check
    local before after
    before=$(count_rows)
    backup

    say 'Preparazione della nuova versione (sul Raspberry può richiedere diversi minuti, intanto l'\''app resta attiva)'
    docker tag "$(docker inspect -f '{{.Image}}' "$(docker compose ps -aq "$APP")")" review-manager:attuale
    docker compose build "$APP" || fail 'Preparazione non riuscita: è ancora attiva la versione di prima.'
    # Ripetendo un aggiornamento già fatto, "precedente" deve restare quella vecchia.
    # Si confronta il contenuto: l'identificativo cambia a ogni preparazione, anche a parità di file.
    [ "$(layers review-manager:attuale)" = "$(layers "$(app_image)")" ] || docker tag review-manager:attuale "$OLD_IMAGE"

    say 'Avvio'
    if ! docker compose up -d --no-build || ! wait_for_app; then
        docker compose logs --tail 40 "$APP" || true
        say 'La nuova versione non parte: torno alla precedente'
        go_back
        exit 1
    fi

    after=$(count_rows)
    if [ "$before" != "$after" ]; then
        say "I conteggi non coincidono (prima $before, dopo $after): torno alla versione precedente"
        go_back
        fail "Il backup è in $BACKUP."
    fi
    say 'Aggiornamento riuscito'
    echo "Nel database ci sono sempre $after."
    echo 'Se qualcosa non ti convince: bash scripts/aggiorna.sh --indietro'
}

case "${1:-}" in
    '') update ;;
    --controlla) check ;;
    --indietro) say 'Ritorno alla versione precedente'; go_back ;;
    *) fail "Opzione sconosciuta: $1" ;;
esac
