#!/usr/bin/env bash
# Smoke test del flujo completo contra la API de Cómplice.
# Requisitos: bash + curl (funciona en Git Bash de Windows, no usa jq).
# Uso: ./scripts/smoke-test.sh   (BASE_URL se puede sobreescribir por variable de entorno)

BASE_URL="${BASE_URL:-http://localhost:8080}"
TIMESTAMP="$(date +%s)"
PASSWORD="secret123"
EMAIL_A="smoke-a-${TIMESTAMP}@test.com"
EMAIL_B="smoke-b-${TIMESTAMP}@test.com"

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
    if [ -n "$data" ]; then
        args+=(-H "Content-Type: application/json" -d "$data")
    fi

    local status
    status="$(curl "${args[@]}")"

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

# Extrae el valor string de un campo JSON de la última respuesta (sin jq)
extract_field() {
    sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p" "$BODY_FILE"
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

run_step "POST /proposals (A)" 201 POST "/proposals?lat=-34.6037&lng=-58.3816" "$TOKEN_A" "" '"placeName"'
echo "    lugar propuesto: $(extract_field placeName) - $(extract_field placeAddress)"

run_step "GET /proposals/history (B)" 200 GET /proposals/history "$TOKEN_B" "" '"placeName"'

echo
echo "Resultado: ${PASSED} OK, ${FAILED} FAIL"
[ "$FAILED" -eq 0 ]
