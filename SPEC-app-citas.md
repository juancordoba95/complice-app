# SPEC — Cómplice (nombre interno) — App de Citas para Parejas (MVP)

## 1. Objetivo
"Cómplice" es una aplicación que propone ideas de citas para una pareja, combinando la ubicación actual con los gustos declarados por cada uno de los dos integrantes. Pensada primero para uso real de Juan Diego y su novia, diseñada desde el modelo de datos para escalar a múltiples parejas, y armada como pieza de portfolio backend (Java/Spring) con integración real de IA y de una API externa. *Nombre interno/de trabajo — si se lanza al público, se define un nombre nuevo que no exista aún en el mercado.*

## 2. Stack tecnológico
- **Backend**: Java 17, Spring Boot, Spring Data JPA, MySQL.
- **Frontend**: React (simple, funcional — no es el foco del proyecto, pero sirve para poder demostrar y usar la app de punta a punta).
- **Formato de la app**: web app responsive (funciona en el navegador del celular) — NO app móvil nativa. Se accede desde el navegador tanto en PC como en el teléfono; no requiere instalación ni tiendas de apps. Esto evita meterse en un stack completamente distinto (Kotlin/Swift o React Native) que no aporta al objetivo de mostrar backend Java/Spring.
- **Integraciones externas**: Google Places API.
- **Control de versiones**: Git + GitHub.

## 3. Alcance del MVP (qué SÍ entra)
- Registro y autenticación básica de usuarios.
- Emparejamiento de dos usuarios como "pareja" mediante código de invitación.
- Carga de gustos por categorías fijas (no texto libre todavía).
- Pedido de propuesta de cita **bajo demanda** (el usuario lo solicita, no se genera solo).
- Búsqueda de lugares reales cercanos vía Google Places API.
- Cruce simple entre gustos cargados y categoría de lugares para armar 2-3 propuestas.
- Modelo de datos preparado para multi-pareja y para un futuro plan FREE/PREMIUM, aunque no se implemente la monetización todavía.

## 4. Fuera de alcance (explícitamente, por ahora)
- Propuestas recurrentes/automáticas (scheduling) — queda anotado para fase 2.
- Interpretación de gustos por texto libre con IA — queda anotado para fase 2 (el diseño ya lo contempla vía interfaz desacoplada).
- Monetización real (pagos, ads) — solo se deja el campo `plan` preparado en el modelo.
- Notificaciones push/email.
- App móvil nativa — el MVP es API backend (+ frontend simple si se decide más adelante).

## 5. Modelo de datos (entidades principales)

**User**
- id
- name
- email
- password (hasheado)
- plan (enum: FREE, PREMIUM) — default FREE, sin lógica de cobro todavía

**Couple**
- id
- inviteCode (único, de un solo uso o con expiración — a definir)
- user1Id
- user2Id (nulo hasta que se una la segunda persona)
- createdAt

**Preference**
- id
- userId
- category (enum: FOOD, OUTDOORS, CULTURE, BUDGET)
- level (ej: 1-5, qué tanto le interesa esa categoría)

**DateProposal**
- id
- coupleId
- placeName, placeAddress, placeCategory (datos traídos de Google Places en el momento, no necesariamente persistidos a largo plazo — a definir si se cachean)
- createdAt

## 6. Endpoints principales
| Método | Ruta | Descripción |
|---|---|---|
| POST | /auth/register | Alta de usuario |
| POST | /auth/login | Login, devuelve token |
| POST | /couples/invite | Genera código de invitación para el usuario autenticado |
| POST | /couples/join | Une al usuario autenticado a una pareja existente mediante código |
| POST | /users/me/preferences | Carga/actualiza gustos por categoría |
| GET | /couples/{id}/proposals | Genera y devuelve 2-3 propuestas de cita bajo demanda |

## 7. Reglas de negocio
- No se puede pedir una propuesta (`GET /couples/{id}/proposals`) si al menos uno de los dos integrantes no cargó gustos.
- Un usuario solo puede pertenecer a una pareja activa a la vez (para el MVP).
- El código de invitación es de un solo uso (se invalida al ser usado, o expira — a definir en el punto 9).
- Las propuestas se calculan cruzando las categorías de mayor `level` de cada integrante con las categorías de lugares devueltas por Google Places.

## 8. Flujos completos

**Flujo 1 — Alta y emparejamiento**
1. Usuario A se registra (`/auth/register`) y hace login.
2. Usuario A pide un código de invitación (`/couples/invite`).
3. Usuario A comparte el código con su pareja (fuera del sistema, por WhatsApp por ejemplo).
4. Usuario B se registra y usa el código (`/couples/join`) → queda formada la `Couple`.

**Flujo 2 — Carga de gustos**
1. Cada usuario, ya logueado, carga sus categorías de interés (`/users/me/preferences`).

**Flujo 3 — Pedido de propuesta**
1. Un integrante de la pareja pide una propuesta (`/couples/{id}/proposals`).
2. El sistema valida que ambos tengan gustos cargados (si no, error claro).
3. El sistema llama a Google Places con la ubicación actual y una categoría relevante.
4. El sistema cruza los resultados con los gustos de ambos y devuelve 2-3 propuestas ordenadas.

## 9. Supuestos y dudas abiertas (a definir antes de programar)
No quedan dudas abiertas pendientes — las 5 que existían (ubicación, expiración del código, fallback de Google Places, autenticación, persistencia de historial) ya se resolvieron y sus decisiones están reflejadas en las secciones correspondientes (2, 6, 7 y 8).
