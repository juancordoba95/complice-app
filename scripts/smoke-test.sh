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

# Verifica que todas las opciones tengan uno de los gustos esperados (lista separada por espacios; vacía = OK)
check_tastes() {
    local name="$1" expected=" $2 "
    local taste bad=""
    for taste in $(grep -o '"taste":"[A-Z_]*"' "$BODY_FILE" | cut -d'"' -f4 | sort -u); do
        case "$expected" in
            *" ${taste} "*) ;;
            *) bad="${bad} ${taste}" ;;
        esac
    done
    if [ -z "$bad" ]; then
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "$name" "OK"
    else
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "$name" "FAIL (gustos inesperados:${bad})"
    fi
}

# Verifica que haya como mucho 3 opciones y que ninguna esté más lejos que el radio (en km)
check_count_and_radius() {
    local name="$1" radius_km="$2"
    local count farther
    count="$(grep -o '"placeId"' "$BODY_FILE" | wc -l | tr -d ' ')"
    farther="$(grep -o '"distanceMeters":[0-9]*' "$BODY_FILE" | cut -d: -f2 | awk -v max="$((radius_km * 1000))" '$1 > max' | head -1)"
    if [ "$count" -le 3 ] && [ -z "$farther" ]; then
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "$name" "OK (${count} opciones)"
    else
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "$name" "FAIL (${count} opciones, más lejana fuera del radio: ${farther:-no})"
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
run_step "Health sin token -> 200" 200 GET /actuator/health "" "" '"status":"UP"'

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

# Sorpréndanos (default) necesita gustos cargados; una categoría elegida no
run_step "Opciones SURPRISE sin gustos -> 409" 409 GET "$OPTIONS_PATH" "$TOKEN_A" ""
run_step "Opciones FOOD sin gustos -> 200" 200 GET "${OPTIONS_PATH}&category=FOOD" "$TOKEN_A" ""
run_step "Opciones radiusKm 0 -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&radiusKm=0" "$TOKEN_A" ""
run_step "Opciones radiusKm 51 -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&radiusKm=51" "$TOKEN_A" ""
run_step "Opciones budget inválido -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&budget=CARO" "$TOKEN_A" ""
run_step "Opciones gusto de otra categoría -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&tastes=PARK" "$TOKEN_A" ""
run_step "Opciones sushi económico -> 400" 400 GET "${OPTIONS_PATH}&category=FOOD&tastes=SUSHI&budget=LOW" "$TOKEN_A" ""

# Gustos: una fila por usuario + categoría; lista vacía = sin gustos en esa categoría
run_step "Gusto inexistente -> 400" 400 POST /preferences "$TOKEN_A" '{"category":"FOOD","tastes":["CAVIAR"]}'
run_step "Gusto de otra categoría -> 400" 400 POST /preferences "$TOKEN_A" '{"category":"FOOD","tastes":["PARK"]}'
run_step "Categoría BUDGET -> 400" 400 POST /preferences "$TOKEN_A" '{"category":"BUDGET","tastes":[]}'

# A y B solo tienen PIZZA en común: Sorpréndanos tiene que devolver pizzerías
run_step "Gustos FOOD A" 200 POST /preferences "$TOKEN_A" '{"category":"FOOD","tastes":["CAFE","PIZZA","SUSHI"]}' '"PIZZA"'
run_step "Gustos OUTDOOR A" 200 POST /preferences "$TOKEN_A" '{"category":"OUTDOOR","tastes":["PARK"]}'
run_step "Gustos CULTURE A" 200 POST /preferences "$TOKEN_A" '{"category":"CULTURE","tastes":["MUSEUM"]}'
run_step "Gustos FOOD B" 200 POST /preferences "$TOKEN_B" '{"category":"FOOD","tastes":["PIZZA","BAR"]}'
run_step "Gustos OUTDOOR B" 200 POST /preferences "$TOKEN_B" '{"category":"OUTDOOR","tastes":["VIEWPOINT"]}'
run_step "Gustos CULTURE B (vacío)" 200 POST /preferences "$TOKEN_B" '{"category":"CULTURE","tastes":[]}'
run_step "GET /preferences A" 200 GET /preferences "$TOKEN_A" "" '"MUSEUM"'
# Editar: el upsert reemplaza la lista
run_step "Editar gustos CULTURE A" 200 POST /preferences "$TOKEN_A" '{"category":"CULTURE","tastes":["CINEMA"]}'
run_step "GET /preferences A (editado)" 200 GET /preferences "$TOKEN_A" "" '"CINEMA"'
check_absent "  -> ya no tiene MUSEUM" '"MUSEUM"'

# Un caso por categoría; una lista vacía es válida (depende de lo que haya en Geoapify)
run_step "Opciones FOOD café 3 km económico" 200 GET "${OPTIONS_PATH}&category=FOOD&tastes=CAFE&radiusKm=3&budget=LOW" "$TOKEN_A" ""
check_categories "  -> todas FOOD" FOOD
check_tastes "  -> todas CAFE" "CAFE"
check_count_and_radius "  -> hasta 3, dentro de 3 km" 3
run_step "Opciones OUTDOOR 10 km" 200 GET "${OPTIONS_PATH}&category=OUTDOOR&radiusKm=10" "$TOKEN_A" ""
check_categories "  -> todas OUTDOOR" OUTDOOR
check_count_and_radius "  -> hasta 3, dentro de 10 km" 10
run_step "Opciones CULTURE 30 km sin límite" 200 GET "${OPTIONS_PATH}&category=CULTURE&radiusKm=30&budget=HIGH" "$TOKEN_A" ""
check_categories "  -> todas CULTURE" CULTURE
check_count_and_radius "  -> hasta 3, dentro de 30 km" 30
run_step "Opciones SURPRISE (en común: PIZZA)" 200 GET "${OPTIONS_PATH}&category=SURPRISE" "$TOKEN_A" "" '"placeId"'
check_tastes "  -> todas PIZZA" "PIZZA"

# Mismos filtros salvo la categoría: no puede haber ningún lugar en común (un restaurante no es un parque).
# Las opciones se eligen al azar, así que "listas distintas" no alcanza: se exige que no se crucen.
run_step "Opciones FOOD 10 km intermedio" 200 GET "${OPTIONS_PATH}&category=FOOD&radiusKm=10&budget=MEDIUM" "$TOKEN_A" ""
check_categories "  -> todas FOOD" FOOD
IDS_FOOD="$(extract_place_ids)"
run_step "Opciones OUTDOOR 10 km intermedio" 200 GET "${OPTIONS_PATH}&category=OUTDOOR&radiusKm=10&budget=MEDIUM" "$TOKEN_A" ""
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

run_step "GET /proposals/options (A, otra vez)" 200 GET "$OPTIONS_PATH" "$TOKEN_A" ""
check_absent "Opciones sin el lugar ya elegido" "$PLACE_ID"

run_step "GET /proposals/history (B)" 200 GET /proposals/history "$TOKEN_B" "" "$PLACE_ID"

# Asistente: se valida la estructura, no el texto de la IA (sin GEMINI_API_KEY o sin cuota responde el respaldo)
CHAT_BODY="{\"messages\":[{\"role\":\"user\",\"text\":\"Queremos comer pizza cerca, algo económico\"}],\"lat\":${LAT},\"lng\":${LNG}}"
run_step "POST /assistant/chat (A)" 200 POST /assistant/chat "$TOKEN_A" "$CHAT_BODY" '"reply"'
for field in '"options":' '"aiAvailable":' '"search":'; do
    if grep -qF "$field" "$BODY_FILE"; then
        PASSED=$((PASSED + 1))
        printf '%-40s %s\n' "  -> tiene ${field%:}" "OK"
    else
        FAILED=$((FAILED + 1))
        printf '%-40s %s\n' "  -> tiene ${field%:}" "FAIL"
    fi
done
check_count_and_radius "  -> hasta 3 opciones" 50
echo "    aiAvailable: $(grep -o '"aiAvailable":[a-z]*' "$BODY_FILE" | cut -d: -f2)"
run_step "Chat sin mensajes -> 400" 400 POST /assistant/chat "$TOKEN_A" '{"messages":[]}'
run_step "Chat role inválido -> 400" 400 POST /assistant/chat "$TOKEN_A" '{"messages":[{"role":"system","text":"hola"}]}'
run_step "Chat JSON mal formado -> 400" 400 POST /assistant/chat "$TOKEN_A" '{"messages":'

# Otra pareja (C + D) no puede borrar la propuesta de A + B
register_and_login C "$EMAIL_C" TOKEN_C
run_step "Chat sin pareja (C) -> 409" 409 POST /assistant/chat "$TOKEN_C" "$CHAT_BODY"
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
