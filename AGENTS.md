# Reglas del proyecto — Cómplice

## Stack
- Java 17, Spring Boot, Spring Data JPA, MySQL 8.0
- Maven como gestor de dependencias
- Auth: JWT con Spring Security mínimo (sin roles/RBAC)

## Convenciones
- Código (clases, variables, métodos) en inglés
- Comentarios en español
- Mensajes de commit en inglés
- Paquetes en minúscula, sin guiones ni camelCase
- Base package: com.juancordoba.complice_app

## Estructura del proyecto
- Entidades en `entity/`
- Repositorios en `repository/`
- Servicios en `service/`
- Controladores en `controller/`

## Decisiones de arquitectura (no cuestionar, ya están cerradas)
- `User`: id, name, email (unique), password, enum Plan (FREE/PREMIUM)
- `Couple` usa `user1Id` / `user2Id`, sin tabla intermedia
- `Couple` se crea al generar el invite (con `user2Id` en null hasta el join)
- Regla "una pareja activa por usuario" se valida en el service, no en la base de datos
- Invite code: un solo uso, expira a las 24-48hs (campos `used` + `expiresAt`)
- `Preference`: una fila por usuario+categoría, con upsert
- `DateProposal`: se persiste, es entidad JPA real (no efímero)
- Ubicación: Geolocation API del navegador, mandada como query params en cada request
- Búsqueda de lugares: Geoapify Places API (no Google Places), con
  categorías mapeadas (FOOD->catering.restaurant, OUTDOOR->leisure.park,
  CULTURE->entertainment.museum)

## Alcance del MVP — no salirse de esto sin que Juan Diego lo pida
Incluye: registro/login (JWT), crear pareja por invite code, cargar preferencias
(categorías fijas), pedir propuesta de cita on-demand, historial de propuestas.

También incluye interpretación de texto libre con IA, solo para el asistente de citas
(`/assistant/chat`, Gemini): la IA propone filtros de búsqueda y los lugares salen de Geoapify.

Fuera de alcance por ahora (no implementar aunque parezca "fácil" agregarlo):
propuestas recurrentes, roles/RBAC, pagos reales, notificaciones,
editar/eliminar propuestas, interpretación de texto libre con IA fuera del asistente de citas.

## Variables de entorno
- `DB_PASSWORD`: contraseña de MySQL (usuario root, base complice_db)
- `JWT_SECRET`: clave para firmar los JWT
- `GEOAPIFY_API_KEY`: key de Geoapify Places API
- `GROQ_API_KEY`: key de la API de Groq (plan gratuito), proveedor principal del asistente
  (`ai.provider=groq`). Opcional
- `GEMINI_API_KEY`: key de la API de Gemini (plan gratuito), proveedor de respaldo del asistente. Opcional.
  Sin ninguna de las dos keys el asistente responde un mensaje de respaldo que sugiere la pantalla de pedir cita

## Cómo trabajar conmigo (Juan Diego)
- Pedime tareas chicas y aisladas, una por vez — no generes varias entidades o servicios en un solo pedido
- Explicame brevemente qué hiciste y por qué después de cada tarea
- Si una decisión no está en este archivo ni en el spec, preguntame antes de asumir

## Qué NO hacer sin que se lo pida explícitamente
- No hacer `git commit` ni `git push`
- No crear tests automáticamente
- No instalar dependencias nuevas
  - No modificar archivos fuera de lo pedido en el mensaje