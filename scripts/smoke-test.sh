#!/usr/bin/env bash
# Smoke test del flujo completo contra la API de Cómplice.
# Requisitos: bash + curl (funciona en Git Bash de Windows, no usa jq).
# Uso: ./scripts/smoke-test.sh   (BASE_URL se puede sobreescribir por variable de entorno)

BASE_URL="${BASE_URL:-http://localhost:8080}"
TIMESTAMP="$(date +%s)"
PASSWORD="secret123"
EMAIL_A="smoke-a-${TIMESTAMP}@test.com"
EMAIL_B="smoke-b-${TIMESTAMP}@test.com"
EMAIL_C="smoke-c-${TIMESTAMP}@test.com"
EMAIL_D="smoke-d-${TIMESTAMP}@test.com"
LAT="-34.6037"
LNG="-58.3816"

BODY_FILE="$(mktemp)"
trap 'rm -f "$BODY_FILE"' EXIT

PASSED=0
FAILED=0

# Ejecuta un request y reporta el resultado.
# Uso: run_step "nombre" status_esperado METODO /path "token" 'body json' "texto esperado en la respuesta"
# El body de la respuesta queda en $BODY_FILE para extraer datos después.
run_step() {
    local name="$1" expected="$2" method="$3" path="$4" token="$5" data="$6" expected_text="$7"
    local args=(-s -o "$BODY_FILE" -w "%{http_code}" -X "$method" "${BASE_URL}${path}")

    if [ -n "$token" ]; then
        args+=(-H "Authorization: Bearer ${token}")
    fi
    local status
    if [ -n "$data" ]; then
        # El body va por stdin: pasado como argumento, el curl de Git Bash en Windows rompe los acentos (UTF-8)
        args+=(-H "Content-Type: application/json" --data-binary @-)
        status="$(printf '%s' "$data" | curl "${args[@]}")"
    else
        status="$(curl "${args[@]}")"
    fi

    local result="OK"
    if [ "$status" != "$expected" ]; then
        result="FAIL"
    elif [ -n "$expected_text" ] && ! grep -q "$expected_text" "$BODY_FILE"; then
        result="FAIL (falta ${expected_text} en la respuesta)"
    fi

    if [ "$result" = "OK" ]; then
        PASSED=$((PASSED + 1))
    else
        FAILED=$((FAILED + 1))
    fi

    printf '%-40s esperado=%s obtenido=%s  %s\n' "$name" "$expected" "$status" "$result"
    if [ "$result" != "OK" ]; then
        printf '    respuesta: %s\n' "$(head -c 300 "$BODY_FILE")"
    fi
}

# Extrae el valor string de un campo JSON de la última respuesta (sin jq).
# Si la respuesta es un array, devuelve el del último elemento.
extract_field() {
    sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p" "$BODY_FILE"
}

# Igual que extract_field pero para campos numéricos
extract_number() {
    sed -n "s/.*\"$1\":\([0-9]*\).*/\1/p" "$BODY_FILE"
}

# Verifica que un texto NO aparezca en la última respuesta
check_absent() {
    local name="$1" text="$2"
    if grep -qF "$text" "$BODY_FILE"; then
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "$name" "FAIL (aparece ${text} en la respuesta)"
    else
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "$name" "OK"
    fi
}

# Verifica que todas las opciones de la última respuesta sean de la categoría esperada (lista vacía = OK)
check_categories() {
    local name="$1" expected="$2"
    local found
    found="$(grep -o '"category":"[A-Z]*"' "$BODY_FILE" | sort -u | tr '\n' ' ')"
    if [ -z "$found" ] || [ "$found" = "\"category\":\"${expected}\" " ]; then
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "$name" "OK ($(grep -o '"placeId"' "$BODY_FILE" | wc -l | tr -d ' ') opciones)"
    else
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "$name" "FAIL (categorías: ${found})"
    fi
}

# Verifica que ninguna opción esté más cerca que el mínimo (en metros)
check_min_distance() {
    local name="$1" min="$2"
    local closer
    closer="$(grep -o '"distanceMeters":[0-9]*' "$BODY_FILE" | cut -d: -f2 | awk -v min="$min" '$1 < min' | head -1)"
    if [ -z "$closer" ]; then
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "$name" "OK"
    else
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "$name" "FAIL (hay una opción a ${closer} m)"
    fi
}

# placeIds de la última respuesta, uno por línea y ordenados (para comparar respuestas con comm)
extract_place_ids() {
    grep -o '"placeId":"[^"]*"' "$BODY_FILE" | sort
}

# Registra, loguea y deja el token en la variable cuyo nombre se pasa como tercer parámetro
register_and_login() {
    local label="$1" email="$2" token_var="$3"
    run_step "Register ${label}" 201 POST /users/register "" \
        "{\"name\":\"Smoke ${label}\",\"email\":\"${email}\",\"password\":\"${PASSWORD}\"}"
    run_step "Login ${label}" 200 POST /users/login "" \
        "{\"email\":\"${email}\",\"password\":\"${PASSWORD}\"}" '"token"'
    printf -v "$token_var" '%s' "$(extract_field token)"
}

echo "Smoke test contra ${BASE_URL}"
echo "Usuario A: ${EMAIL_A}"
echo "Usuario B: ${EMAIL_B}"
echo

run_step "Sin token -> GET /users/me" 401 GET /users/me "" ""

run_step "Register A" 201 POST /users/register "" \
    "{\"name\":\"Smoke A\",\"email\":\"${EMAIL_A}\",\"password\":\"${PASSWORD}\"}"
run_step "Register B" 201 POST /users/register "" \
    "{\"name\":\"Smoke B\",\"email\":\"${EMAIL_B}\",\"password\":\"${PASSWORD}\"}"

run_step "Login A" 200 POST /users/login "" \
    "{\"email\":\"${EMAIL_A}\",\"password\":\"${PASSWORD}\"}" '"token"'
TOKEN_A="$(extract_field token)"
run_step "Login B" 200 POST /users/login "" \
    "{\"email\":\"${EMAIL_B}\",\"password\":\"${PASSWORD}\"}" '"token"'
TOKEN_B="$(extract_field token)"

if [ -z "$TOKEN_A" ] || [ -z "$TOKEN_B" ]; then
    echo
    echo "No se pudieron obtener los tokens, se corta el test."
    exit 1
fi

run_step "GET /users/me A (sin pareja)" 200 GET /users/me "$TOKEN_A" "" '"coupleStatus":"NONE"'
run_step "GET /users/me B (sin pareja)" 200 GET /users/me "$TOKEN_B" "" '"coupleStatus":"NONE"'

run_step "Invite A" 201 POST /couples/invite "$TOKEN_A" "" '"inviteCode"'
INVITE_CODE="$(extract_field inviteCode)"

run_step "Join B" 200 POST /couples/join "$TOKEN_B" "{\"inviteCode\":\"${INVITE_CODE}\"}"

run_step "GET /users/me A (pareja activa)" 200 GET /users/me "$TOKEN_A" "" '"partnerName":"Smoke B"'
run_step "GET /users/me B (pareja activa)" 200 GET /users/me "$TOKEN_B" "" '"partnerName":"Smoke A"'

OPTIONS_PATH="/proposals/options?lat=${LAT}&lng=${LNG}"

# Sorpréndanos (default) y el presupuesto por defecto necesitan preferencias; una categoría explícita con budget no
run_step "Opciones SURPRISE sin preferencias -> 409" 409 GET "$OPTIONS_PATH" "$TOKEN_A" ""
run_step "Opciones FOOD sin budget ni prefs -> 409" 409 GET "${OPTIONS_PATH}&category=FOOD" "$TOKEN_A" ""
run_step "Opciones FOOD+budget sin prefs -> 200" 200 GET "${OPTIONS_PATH}&category=FOOD&budget=MEDIUM" "$TOKEN_A" ""
run_step "Opciones distance inválida -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&budget=LOW&distance=LUNA" "$TOKEN_A" ""
run_step "Opciones budget inválido -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&budget=CARO" "$TOKEN_A" ""

# FOOD/OUTDOOR/CULTURE llevan un entero; BUDGET lleva LOW, MEDIUM o HIGH
for user in A B; do
    if [ "$user" = "A" ]; then
        token="$TOKEN_A"; food=8; outdoor=3; culture=5; budget=MEDIUM
    else
        token="$TOKEN_B"; food=6; outdoor=7; culture=2; budget=LOW
    fi
    run_step "Preferencia FOOD ${user}" 200 POST /preferences "$token" "{\"category\":\"FOOD\",\"value\":\"${food}\"}"
    run_step "Preferencia OUTDOOR ${user}" 200 POST /preferences "$token" "{\"category\":\"OUTDOOR\",\"value\":\"${outdoor}\"}"
    run_step "Preferencia CULTURE ${user}" 200 POST /preferences "$token" "{\"category\":\"CULTURE\",\"value\":\"${culture}\"}"
    run_step "Preferencia BUDGET ${user}" 200 POST /preferences "$token" "{\"category\":\"BUDGET\",\"value\":\"${budget}\"}"
done

# Un caso por categoría; una lista vacía es válida (depende de lo que haya en Geoapify)
run_step "Opciones FOOD cerca económico" 200 GET "${OPTIONS_PATH}&category=FOOD&distance=NEAR&budget=LOW" "$TOKEN_A" ""
check_categories "  -> todas FOOD" FOOD
run_step "Opciones OUTDOOR ciudad (budget prefs)" 200 GET "${OPTIONS_PATH}&category=OUTDOOR&distance=CITY" "$TOKEN_A" ""
check_categories "  -> todas OUTDOOR" OUTDOOR
run_step "Opciones CULTURE escapada sin límite" 200 GET "${OPTIONS_PATH}&category=CULTURE&distance=GETAWAY&budget=HIGH" "$TOKEN_A" ""
check_categories "  -> todas CULTURE" CULTURE
check_min_distance "  -> todas a 10 km o más" 10000
# Mismos filtros salvo la categoría: no puede haber ningún lugar en común (un restaurante no es un parque).
# Las opciones se eligen al azar, así que "listas distintas" no alcanza: se exige que no se crucen.
run_step "Opciones FOOD ciudad intermedio" 200 GET "${OPTIONS_PATH}&category=FOOD&distance=CITY&budget=MEDIUM" "$TOKEN_A" ""
check_categories "  -> todas FOOD" FOOD
IDS_FOOD="$(extract_place_ids)"
run_step "Opciones OUTDOOR ciudad intermedio" 200 GET "${OPTIONS_PATH}&category=OUTDOOR&distance=CITY&budget=MEDIUM" "$TOKEN_A" ""
check_categories "  -> todas OUTDOOR" OUTDOOR
IDS_OUTDOOR="$(extract_place_ids)"
SHARED="$(comm -12 <(echo "$IDS_FOOD") <(echo "$IDS_OUTDOOR") | grep -c placeId)"
if [ -n "$IDS_FOOD" ] && [ -n "$IDS_OUTDOOR" ] && [ "$SHARED" -eq 0 ]; then
    PASSED=$((PASSED + 1))
    printf '%-40s %s\n' "  -> FOOD y OUTDOOR sin lugares en común" "OK"
else
    FAILED=$((FAILED + 1))
    printf '%-40s %s\n' "  -> FOOD y OUTDOOR sin lugares en común" "FAIL (${SHARED} en común o alguna vacía)"
fi

# Con las preferencias cargadas arriba gana FOOD (8+6 contra 3+7 y 5+2)
run_step "Opciones SURPRISE" 200 GET "${OPTIONS_PATH}&category=SURPRISE" "$TOKEN_A" ""
check_categories "  -> matcheo de prefs = FOOD" FOOD

# Opciones: no se guardan; se elige una (la última del array) y recién ahí se persiste
run_step "GET /proposals/options (A)" 200 GET "$OPTIONS_PATH" "$TOKEN_A" "" '"placeId"'
PLACE_ID="$(extract_field placeId)"
PLACE_NAME="$(extract_field placeName)"
PLACE_ADDRESS="$(extract_field placeAddress)"
PLACE_CATEGORY="$(extract_field category)"
echo "    opción elegida: ${PLACE_NAME} - ${PLACE_ADDRESS}"

if [ -z "$PLACE_ID" ]; then
    echo
    echo "Geoapify no devolvió opciones, se corta el test."
    exit 1
fi

SELECTED_BODY="{\"placeId\":\"${PLACE_ID}\",\"placeName\":\"${PLACE_NAME}\",\"placeAddress\":\"${PLACE_ADDRESS}\",\"category\":\"${PLACE_CATEGORY}\"}"

run_step "POST /proposals sin placeId -> 400" 400 POST /proposals "$TOKEN_A" \
    "{\"placeName\":\"${PLACE_NAME}\",\"placeAddress\":\"${PLACE_ADDRESS}\",\"category\":\"${PLACE_CATEGORY}\"}"
run_step "POST /proposals (A elige)" 201 POST /proposals "$TOKEN_A" "$SELECTED_BODY" '"placeId"'
PROPOSAL_ID="$(extract_number id)"
run_step "POST /proposals repetido -> 409" 409 POST /proposals "$TOKEN_B" "$SELECTED_BODY"

run_step "GET /proposals/options (A, otra vez)" 200 GET "/proposals/options?lat=${LAT}&lng=${LNG}" "$TOKEN_A" ""
check_absent "Opciones sin el lugar ya elegido" "$PLACE_ID"

run_step "GET /proposals/history (B)" 200 GET /proposals/history "$TOKEN_B" "" "$PLACE_ID"

# Otra pareja (C + D) no puede borrar la propuesta de A + B
register_and_login C "$EMAIL_C" TOKEN_C
register_and_login D "$EMAIL_D" TOKEN_D
run_step "Invite C" 201 POST /couples/invite "$TOKEN_C" "" '"inviteCode"'
INVITE_CODE_C="$(extract_field inviteCode)"
run_step "Join D" 200 POST /couples/join "$TOKEN_D" "{\"inviteCode\":\"${INVITE_CODE_C}\"}"

run_step "DELETE propuesta ajena (C) -> 403" 403 DELETE "/proposals/${PROPOSAL_ID}" "$TOKEN_C" ""
run_step "DELETE inexistente (A) -> 404" 404 DELETE /proposals/999999999 "$TOKEN_A" ""
run_step "DELETE /proposals/{id} (B)" 204 DELETE "/proposals/${PROPOSAL_ID}" "$TOKEN_B" ""

run_step "GET /proposals/history (A)" 200 GET /proposals/history "$TOKEN_A" ""
check_absent "Historial sin la propuesta borrada" "$PLACE_ID"

echo
echo "Resultado: ${PASSED} OK, ${FAILED} FAIL"
[ "$FAILED" -eq 0 ]
