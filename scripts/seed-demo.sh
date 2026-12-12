#!/usr/bin/env bash
# Seed de la cuenta demo: crea dos usuarios, los arma como pareja, les carga gustos
# y guarda dos lugares reales en el historial. Todo pasa por la API (las contraseñas
# se guardan con BCrypt como cualquier registro), así que no toca la base directamente.
#
# Requisitos: bash + curl (funciona en Git Bash de Windows, no usa jq).
#
# Uso:
#   DEMO_PASSWORD='...' DEMO_PARTNER_PASSWORD='...' ./scripts/seed-demo.sh
#
# Variables:
#   DEMO_PASSWORD          contraseña de la cuenta principal (la que se publica en el README). Obligatoria.
#   DEMO_PARTNER_PASSWORD  contraseña de la pareja (NO se publica). Obligatoria y distinta de la anterior.
#   BASE_URL               por defecto http://localhost:8080. Para producción hay que pasarla a mano.
#   DEMO_EMAIL             por defecto demo@example.com
#   DEMO_PARTNER_EMAIL     por defecto demo.partner@example.com
#   DEMO_LAT / DEMO_LNG    ubicación desde la que se buscan los lugares del historial
#                          (por defecto el centro de Buenos Aires).
#
# Se puede correr más de una vez: si las cuentas ya existen se loguea con ellas,
# si ya son pareja no la vuelve a armar, y los gustos se pisan (upsert).

set -u

BASE_URL="${BASE_URL:-http://localhost:8080}"
DEMO_NAME="Alex Demo"
DEMO_PARTNER_NAME="Sam Demo"
DEMO_EMAIL="${DEMO_EMAIL:-demo@example.com}"
DEMO_PARTNER_EMAIL="${DEMO_PARTNER_EMAIL:-demo.partner@example.com}"
DEMO_LAT="${DEMO_LAT:--34.6037}"
DEMO_LNG="${DEMO_LNG:--58.3816}"

# Gustos de cada uno; en común: CAFE, BEACH y CINEMA (así "Sorpréndanos" usa gustos compartidos)
ALEX_FOOD='["CAFE","PIZZA","ICE_CREAM"]'
ALEX_OUTDOOR='["PARK","BEACH"]'
ALEX_CULTURE='["MUSEUM","CINEMA"]'
SAM_FOOD='["CAFE","BAR","SUSHI"]'
SAM_OUTDOOR='["BEACH","VIEWPOINT"]'
SAM_CULTURE='["CINEMA","THEATRE"]'

# Cuántos lugares se guardan en el historial
HISTORY_PLACES=2

BODY_FILE="$(mktemp)"
trap 'rm -f "$BODY_FILE"' EXIT

fail() {
    printf 'ERROR: %s\n' "$1" >&2
    if [ -s "$BODY_FILE" ]; then
        printf '    respuesta: %s\n' "$(head -c 300 "$BODY_FILE")" >&2
    fi
    exit 1
}

# --- Validaciones antes de tocar nada ---
if [ -z "${DEMO_PASSWORD:-}" ] || [ -z "${DEMO_PARTNER_PASSWORD:-}" ]; then
    fail "Faltan DEMO_PASSWORD y/o DEMO_PARTNER_PASSWORD (las contraseñas no se guardan en el repo)."
fi
if [ "$DEMO_PASSWORD" = "$DEMO_PARTNER_PASSWORD" ]; then
    fail "DEMO_PARTNER_PASSWORD tiene que ser distinta de DEMO_PASSWORD (la de la pareja no se publica)."
fi
case "$DEMO_PASSWORD$DEMO_PARTNER_PASSWORD" in
    *\"*|*\\*) fail "Las contraseñas no pueden tener comillas dobles ni barras invertidas (el script arma el JSON a mano)." ;;
esac

# Ejecuta un request y deja el status en $STATUS y el body en $BODY_FILE.
# Uso: request METODO /path "token" 'body json'
request() {
    local method="$1" path="$2" token="$3" data="${4:-}"
    local args=(-s -o "$BODY_FILE" -w "%{http_code}" -X "$method" "${BASE_URL}${path}")
    if [ -n "$token" ]; then
        args+=(-H "Authorization: Bearer ${token}")
    fi
    if [ -n "$data" ]; then
        # El body va por stdin: pasado como argumento, el curl de Git Bash en Windows rompe los acentos (UTF-8)
        args+=(-H "Content-Type: application/json" --data-binary @-)
        STATUS="$(printf '%s' "$data" | curl "${args[@]}")"
    else
        STATUS="$(curl "${args[@]}")"
    fi
}

# Valor string de un campo JSON de la última respuesta (sin jq)
extract_field() {
    sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p" "$BODY_FILE" | head -1
}

# Todos los valores de un campo string, tal cual vienen en el JSON (con sus escapes), uno por línea.
# Se reusan sin des-escapar para armar el body del POST, así los acentos y comillas llegan iguales.
extract_all_raw() {
    grep -o "\"$1\":\"\\([^\"\\\\]\\|\\\\.\\)*\"" "$BODY_FILE" | sed "s/^\"$1\":\"//; s/\"\$//"
}

# Registra la cuenta (o sigue si ya existe) y deja el token en la variable cuyo nombre se pasa
register_and_login() {
    local name="$1" email="$2" password="$3" token_var="$4"

    request POST /users/register "" "{\"name\":\"${name}\",\"email\":\"${email}\",\"password\":\"${password}\"}"
    case "$STATUS" in
        201) printf '%-45s creada\n' "Cuenta ${email}" ;;
        409) printf '%-45s ya existía, se usa la misma\n' "Cuenta ${email}" ;;
        *) fail "No se pudo registrar ${email} (status ${STATUS})." ;;
    esac

    request POST /users/login "" "{\"email\":\"${email}\",\"password\":\"${password}\"}"
    [ "$STATUS" = "200" ] || fail "No se pudo loguear ${email} (status ${STATUS}). ¿La cuenta existía con otra contraseña?"
    local token
    token="$(extract_field token)"
    [ -n "$token" ] || fail "El login de ${email} no devolvió token."
    printf -v "$token_var" '%s' "$token"
}

save_preference() {
    local token="$1" category="$2" tastes="$3" label="$4"
    request POST /preferences "$token" "{\"category\":\"${category}\",\"tastes\":${tastes}}"
    [ "$STATUS" = "200" ] || fail "No se pudieron guardar los gustos ${category} de ${label} (status ${STATUS})."
}

printf 'Seed de la cuenta demo contra %s\n\n' "$BASE_URL"

# --- 1. Cuentas ---
register_and_login "$DEMO_NAME" "$DEMO_EMAIL" "$DEMO_PASSWORD" TOKEN_ALEX
register_and_login "$DEMO_PARTNER_NAME" "$DEMO_PARTNER_EMAIL" "$DEMO_PARTNER_PASSWORD" TOKEN_SAM

# --- 2. Pareja ---
request GET /users/me "$TOKEN_ALEX"
[ "$STATUS" = "200" ] || fail "No se pudo leer /users/me de Alex (status ${STATUS})."
ALEX_STATUS="$(extract_field coupleStatus)"
PARTNER_NAME="$(extract_field partnerName)"

if [ "$ALEX_STATUS" = "ACTIVE" ]; then
    if [ "$PARTNER_NAME" != "$DEMO_PARTNER_NAME" ]; then
        fail "Alex ya está en pareja con otra cuenta (${PARTNER_NAME}). No se toca nada más."
    fi
    printf '%-45s ya estaban en pareja\n' "Pareja"
else
    request POST /couples/invite "$TOKEN_ALEX"
    [ "$STATUS" = "201" ] || fail "No se pudo generar el código de invitación (status ${STATUS})."
    INVITE_CODE="$(extract_field inviteCode)"
    [ -n "$INVITE_CODE" ] || fail "La respuesta del invite no trae inviteCode."

    request POST /couples/join "$TOKEN_SAM" "{\"inviteCode\":\"${INVITE_CODE}\"}"
    [ "$STATUS" = "200" ] || fail "Sam no se pudo unir con el código (status ${STATUS}). ¿Sam ya tiene otra pareja?"
    printf '%-45s armada\n' "Pareja"
fi

# --- 3. Gustos ---
save_preference "$TOKEN_ALEX" FOOD "$ALEX_FOOD" Alex
save_preference "$TOKEN_ALEX" OUTDOOR "$ALEX_OUTDOOR" Alex
save_preference "$TOKEN_ALEX" CULTURE "$ALEX_CULTURE" Alex
save_preference "$TOKEN_SAM" FOOD "$SAM_FOOD" Sam
save_preference "$TOKEN_SAM" OUTDOOR "$SAM_OUTDOOR" Sam
save_preference "$TOKEN_SAM" CULTURE "$SAM_CULTURE" Sam
printf '%-45s cargados (en común: CAFE, BEACH, CINEMA)\n' "Gustos"

# --- 4. Historial: lugares reales de Geoapify, como lo haría la app ---
request GET /proposals/history "$TOKEN_ALEX"
[ "$STATUS" = "200" ] || fail "No se pudo leer el historial (status ${STATUS})."
CURRENT_HISTORY="$(grep -o '"placeId"' "$BODY_FILE" | wc -l | tr -d ' ')"

if [ "$CURRENT_HISTORY" -ge "$HISTORY_PLACES" ]; then
    printf '%-45s ya tenía %s lugares, no se agregan más\n' "Historial" "$CURRENT_HISTORY"
else
    request GET "/proposals/options?lat=${DEMO_LAT}&lng=${DEMO_LNG}&category=SURPRISE&radiusKm=10&budget=MEDIUM" "$TOKEN_ALEX"
    [ "$STATUS" = "200" ] || fail "No se pudieron pedir opciones (status ${STATUS}). ¿Está configurada GEOAPIFY_API_KEY?"

    mapfile -t PLACE_IDS < <(extract_all_raw placeId)
    mapfile -t PLACE_NAMES < <(extract_all_raw placeName)
    mapfile -t PLACE_ADDRESSES < <(extract_all_raw placeAddress)
    mapfile -t PLACE_CATEGORIES < <(extract_all_raw category)

    TO_ADD=$((HISTORY_PLACES - CURRENT_HISTORY))
    ADDED=0
    for i in "${!PLACE_IDS[@]}"; do
        [ "$ADDED" -lt "$TO_ADD" ] || break
        BODY="{\"placeId\":\"${PLACE_IDS[$i]}\",\"placeName\":\"${PLACE_NAMES[$i]}\",\"placeAddress\":\"${PLACE_ADDRESSES[$i]}\",\"category\":\"${PLACE_CATEGORIES[$i]}\"}"
        request POST /proposals "$TOKEN_ALEX" "$BODY"
        case "$STATUS" in
            201) ADDED=$((ADDED + 1)); printf '%-45s %s\n' "Historial + lugar" "${PLACE_NAMES[$i]}" ;;
            409) ;; # ya estaba en el historial
            *) fail "No se pudo guardar un lugar en el historial (status ${STATUS})." ;;
        esac
    done

    if [ "$ADDED" -lt "$TO_ADD" ]; then
        printf 'AVISO: solo se agregaron %s lugares (Geoapify devolvió pocas opciones). Probá otra ubicación con DEMO_LAT/DEMO_LNG.\n' "$ADDED"
    fi
fi

printf '\nListo. Cuenta para publicar: %s (la contraseña es la de DEMO_PASSWORD).\n' "$DEMO_EMAIL"
printf 'Probá el login en una ventana de incógnito antes de ponerla en el README.\n'
