# Backend — Sistema Semillitas

API REST con Spring Boot 3, Java 17 y MySQL (Aiven) para la gestión integral de matrículas, salones, asistencia, salud infantil y seguimiento académico del colegio inicial Semillitas.

## Módulos y Endpoints Principales

| Módulo | Endpoints | Roles permitidos |
|---|---|---|
| Autenticación | `POST /api/auth/login` | Público (bloqueo anti fuerza bruta tras 5 intentos fallidos) |
| Matrículas y Apoderados | `GET/POST /api/matriculas`, `GET /api/matriculas/ninos`, `GET/POST /api/matriculas/apoderados` | `DIRECTORA` |
| Salones | `GET /api/salones`, `GET /api/salones/{id}`, `POST /api/salones` | Lectura: `DIRECTORA`, `DOCENTE` · Creación: `DIRECTORA` |
| Gestión Académica | `GET /api/academico/docentes`, `GET /api/academico/salones/{id}/ninos`, `GET /api/academico/ninos/{id}`, `PATCH /api/academico/ninos/{id}/asignacion`, `GET/POST /api/academico/evaluaciones`, `PUT /api/academico/evaluaciones/{id}` | `DIRECTORA` y `DOCENTE` (restringido a su propio salón) |
| Portal Familiar | `GET /api/familia/hijos`, `GET /api/familia/hijos/{ninoId}/asistencias`, `GET /api/familia/hijos/{ninoId}/evaluaciones` | `PADRE` (exclusivo para sus propios hijos) |
| Asistencia | `POST /api/asistencias/ninos`, `GET /api/asistencias/salon/{salonId}`, `GET /api/asistencias/nino/{ninoId}`, `POST /api/asistencias/docente`, `GET /api/asistencias/docente/hoy` | `DIRECTORA`, `DOCENTE` (y `PADRE` en consulta de hijo propio) |
| Control de Salud | `POST /api/salud`, `GET /api/salud/nino/{ninoId}`, `GET /api/salud/alertas`, `GET /api/salud/proximos` | `DIRECTORA`, `DOCENTE` (y `PADRE` en historial de hijo propio) |
| Auditoría y Salud del Servicio | `GET /api/auditoria`, `GET /actuator/health` | `DIRECTORA` / Público en `/actuator/health` |

## Zona Horaria

Toda la aplicación opera explícitamente con zona horaria **`America/Lima`** (`UTC-5`):
- `Dockerfile`: `-Duser.timezone=America/Lima`
- `application.yaml`: `spring.jackson.time-zone: America/Lima` y `hibernate.jdbc.time_zone: America/Lima`
- `BackendApplication.java`: `TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"))`
- `RelojLima.java`: fuente centralizada para fechas y horas de matrícula, asistencia, evaluación, salud y auditoría.

## Variables de Entorno (Render / Producción)

| Variable | Descripción |
|---|---|
| `DB_URL` | Cadena JDBC MySQL con `sslMode=REQUIRED&serverTimezone=America/Lima` |
| `DB_USER` / `DB_PASSWORD` | Credenciales de conexión MySQL |
| `JWT_SECRET` | Clave secreta HMAC-SHA256 de al menos 32 caracteres |
| `CORS_ORIGINS` | Orígenes permitidos separados por coma (ej. URL de Vercel y `http://localhost:5173`) |
| `SEED_ENABLED` / `SEED_PASSWORD` | Activar solo para carga inicial de usuarios demo (`false` en operación normal) |
| `PORT` | Puerto HTTP en Render (`8080` por defecto) |

## Base de Datos y Scripts

- Esquema principal: `db/schema.sql` (11 tablas con llaves foráneas, `UNIQUE`, `CHECK` e índices compuestos).
- Migración histórica de zona horaria en asistencias: `db/migrations/02-fix-asistencia-utc-to-lima.sql`.
- Verificación no destructiva de integridad referencial: `db/checks/01-integrity-verification.sql`.

> Nunca re-ejecutar `db/schema.sql` sobre una base con datos en producción porque contiene sentencias `DROP`.

## Pruebas Locales

```bash
cd backend
./mvnw test "-Dtest=!LoginSeleniumTest"
```
