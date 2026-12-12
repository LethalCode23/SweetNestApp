# 🏨 SweetNest: API de reservas de alojamiento

![Logo SweetNest](https://raw.githubusercontent.com/LethalCode23/SweetNestUI/main/src/assets/SweetNestLogo.ico)

Backend REST de **SweetNest**, una plataforma para buscar alojamientos por destino y fechas, reservarlos y gestionarlos.
Los huéspedes reservan y reciben la confirmación por correo, los anfitriones confirman las reservas de sus hoteles y
el administrador gestiona el catálogo y los permisos.

> Frontend (React): [LethalCode23/SweetNestUI](https://github.com/LethalCode23/SweetNestUI)
> Proyecto Final: Certified Professional Developer (Digital House).

---

## 📑 Contenido

- [🛠️ Tecnologías](#️-tecnologías)
- [📦 Instalación local](#-instalación-local)
- [⚙️ Configuración del backend](#️-configuración-del-backend)
- [🔌 Endpoints principales](#-endpoints-principales)
- [🗄️ Diagrama de base de datos](#️-diagrama-de-base-de-datos)
- [🧪 Testing](#-testing)
- [🚀 Deploy](#-deploy)
- [💡 Decisiones técnicas](#-decisiones-técnicas)
- [📁 Estructura del proyecto](#-estructura-del-proyecto)

---

## 🛠️ Tecnologías

| Tecnología | Versión | Uso |
| --- | --- | --- |
| Java | 17 | Lenguaje |
| Spring Boot | 4.0.2 | Web, Data JPA, Security, Validation, Mail |
| JJWT | 0.11.5 | Autenticación con tokens JWT |
| H2 Database | (gestionada por Spring Boot) | Base de datos en memoria |
| Lombok | 1.18.34 | Menos código repetitivo en entidades y DTOs |
| springdoc-openapi | 2.6.0 | Swagger UI / OpenAPI |
| JUnit 5 + Mockito + MockMvc | (spring-boot-starter-test) | Tests |
| Maven Wrapper | incluido (`mvnw`) | Build, no hace falta instalar Maven |

**Frontend** (repo aparte): React 19 · Vite 7 · MUI 7 · axios. Ver [SweetNestUI](https://github.com/LethalCode23/SweetNestUI).

---

## 📦 Instalación local

### Requisitos previos

- **JDK 17 o superior**: verificar con `java -version`.
- **Git**.
- No hace falta instalar una base de datos ni Maven.

### Pasos

1. **Clonar el repositorio**

   ```bash
   git clone https://github.com/LethalCode23/SweetNestApp.git
   cd SweetNestApp
   ```

2. **(Opcional) Configurar las variables de entorno.** Ver [Variables de entorno](#variables-de-entorno). Sin
   configurar nada, la app arranca igual; solo no envía correos.

3. **Levantar el backend**

   ```bash
   # Windows
   mvnw.cmd spring-boot:run

   # macOS / Linux
   ./mvnw spring-boot:run
   ```

   > Si `java -version` muestra una versión menor a 17, apunta `JAVA_HOME` a un JDK 17+ antes de ejecutar.

4. **Verificar que está corriendo:** abrir Swagger UI en <http://localhost:8080/swagger-ui.html>.

5. **Levantar el frontend** siguiendo el README de [SweetNestUI](https://github.com/LethalCode23/SweetNestUI). Corre en
   <http://localhost:5173>, que es el origen que acepta el CORS del backend.

---

## ⚙️ Configuración del backend

### Base de datos

Se usa **H2 en memoria** con el nombre **`SweetNestDB`**:

```properties
spring.datasource.url=jdbc:h2:mem:SweetNestDB
spring.jpa.hibernate.ddl-auto=create-drop
```

- **No hay que ejecutar `CREATE DATABASE`:** la base se crea sola al arrancar y JPA genera las tablas desde las
  entidades. Al apagar la app se borra (`create-drop`), así que cada arranque empieza limpio.
- **Consola H2:** <http://localhost:8080/h2-console>. Usar JDBC URL `jdbc:h2:mem:SweetNestDB`, usuario `sa` y
  contraseña `sa`.

### Datos iniciales

Al arrancar, `config/DataInitializer.java` carga la base con estos datos:

- perfiles, módulos y permisos (RBAC);
- países, departamentos y ciudades;
- tipos de alojamiento, categorías y características;
- hoteles con imágenes, políticas y unidades;
- reservas de ejemplo con su historial, favoritos y reseñas.

**Usuarios de prueba:**

| Email | Contraseña | Perfil |
| --- | --- | --- |
| `admin@sweetnest.com` | `Admin123` | Administrador |
| `usuario@sweetnest.com` | `Usuario123` | Usuario (huésped) |
| `anfitrion@sweetnest.com` | `Anfitrion123` | Usuario anfitrión de hoteles |
| `viajera@sweetnest.com` | `Usuario123` | Usuario con estadías pasadas y reseñas |

### Variables de entorno

Las credenciales y URLs se leen de variables de entorno. Todas tienen un valor por defecto para desarrollo local.
La plantilla con valores ficticios está en **[`.env.example`](./.env.example)**.

| Variable | Para qué sirve | Valor por defecto |
| --- | --- | --- |
| `JWT_SECRET` | Clave para firmar los JWT (Base64, 256 bits). Generar con `openssl rand -base64 32` | Clave de desarrollo: **cambiar fuera de local** |
| `MAIL_USERNAME` | Cuenta de Gmail que envía los correos (registro y confirmación de reserva) | vacío (no se envían correos) |
| `MAIL_PASSWORD` | [Contraseña de aplicación](https://myaccount.google.com/apppasswords) de esa cuenta | vacío |
| `FRONTEND_URL` | URL del frontend para los links de los correos | `http://localhost:5173` |
| `CORS_ORIGINS` | Origen permitido por CORS (la URL del frontend) | `http://localhost:5173` |

Spring Boot no lee el archivo `.env` automáticamente. Hay que exportar las variables en la misma terminal antes de
arrancar:

```powershell
# Windows (PowerShell)
$env:MAIL_USERNAME="tu-correo@gmail.com"
$env:MAIL_PASSWORD="abcd efgh ijkl mnop"
$env:JWT_SECRET="pega-aqui-una-clave-base64"
.\mvnw.cmd spring-boot:run
```

```bash
# macOS / Linux
export MAIL_USERNAME="tu-correo@gmail.com"
export MAIL_PASSWORD="abcd efgh ijkl mnop"
export JWT_SECRET="pega-aqui-una-clave-base64"
./mvnw spring-boot:run
```

En IntelliJ o VS Code también se pueden cargar en la configuración de ejecución (*Environment variables*).

> ⚠️ Nunca subas tu `.env` ni credenciales reales: `.env` está en `.gitignore`.

---

## 🔌 Endpoints principales

**Auth:** ❌ público · ✅ requiere sesión (JWT) · 🔒 solo administrador.
El token se obtiene en `POST /api/auth/login` y se envía como `Authorization: Bearer <token>`.

### Autenticación

| Método | Endpoint | Descripción | Auth |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Registro de usuario (envía un correo de bienvenida) | ❌ |
| POST | `/api/auth/login` | Login, devuelve el JWT | ❌ |

### Hoteles (búsqueda y detalle)

| Método | Endpoint | Descripción | Auth |
| --- | --- | --- | --- |
| GET | `/api/hotel/findByHotel` | Búsqueda paginada por destino, fechas, categoría y precio | ❌ |
| GET | `/api/hotel/findDetailById/{id}` | Detalle: imágenes, características, políticas, ubicación y valoración | ❌ |
| GET | `/api/hotel/suggestions?q=` | Autocompletado de destino (ciudades y hoteles) | ❌ |
| GET | `/api/hotel/{hotSec}/unavailable-dates` | Días sin unidades libres (calendario) | ❌ |
| GET | `/api/hotel-unit/hotel/{hotSec}/available` | Unidades libres en un rango de fechas | ❌ |
| GET | `/api/hotel-types/actives` | Tipos de alojamiento activos | ❌ |
| POST / PUT / DELETE | `/api/hotel/save` · `/update/{id}` · `/delete/{id}` | Gestión de hoteles | 🔒 |
| POST / PUT / DELETE | `/api/hotel-unit` · `/api/hotel-types` | Gestión de unidades y tipos | 🔒 |

### Reservas

| Método | Endpoint | Descripción | Auth |
| --- | --- | --- | --- |
| POST | `/api/reservations` | Crear una reserva y enviar el **correo de confirmación** | ✅ |
| GET | `/api/reservations/me` | Mis reservas | ✅ |
| GET | `/api/reservations/{id}` | Detalle (dueño, anfitrión o admin) | ✅ |
| GET | `/api/reservations/{id}/history` | Historial de eventos de la reserva | ✅ |
| GET | `/api/reservations/incoming` | Reservas de los hoteles del anfitrión | ✅ |
| PATCH | `/api/reservations/{id}/confirm` | Confirmar (admin o anfitrión del hotel) | ✅ |
| PATCH | `/api/reservations/{id}/cancel` | Cancelar (dueño o admin) | ✅ |
| GET | `/api/reservations` | Todas las reservas | 🔒 |

### Favoritos, reseñas y contacto

| Método | Endpoint | Descripción | Auth |
| --- | --- | --- | --- |
| GET | `/api/favorites` | Mis hoteles favoritos | ✅ |
| PUT / DELETE | `/api/favorites/{hotSec}` | Marcar o quitar un favorito | ✅ |
| GET | `/api/reviews/hotel/{hotSec}` | Reseñas de un hotel | ❌ |
| PUT | `/api/reviews/hotel/{hotSec}` | Valorar un hotel (exige una estadía terminada) | ✅ |
| GET | `/api/contact` | WhatsApp y correo de soporte | ❌ |

### Administración

| Método | Endpoint | Descripción | Auth |
| --- | --- | --- | --- |
| GET / PUT / DELETE | `/api/users/...` | Gestión de usuarios (incluye marcar anfitrión) | 🔒 |
| CRUD | `/api/category`, `/api/feature`, `/api/city`, `/api/department`, `/api/country` | Catálogos | 🔒 (los `GET` de listas, con sesión) |
| CRUD | `/api/profile`, `/api/PermissionProMod`, `/api/PermissionProModPer` | Perfiles y permisos | 🔒 |
| GET | `/api/profiles/{profileId}/modules` | Menú y permisos del perfil (lo usa el front al hacer login) | ✅ |
| POST | `/api/emails/send-simple-email` | Envío manual de correo | 🔒 |

📖 La lista completa, con body, respuestas y ejemplos cURL, está en **[API.md](./API.md)**. También se puede usar
**Swagger UI**: <http://localhost:8080/swagger-ui.html>.

---

## 🗄️ Diagrama de base de datos

El modelo completo está en **[docs/DIAGRAMA_BD.md](./docs/DIAGRAMA_BD.md)**, como diagrama Mermaid que GitHub dibuja
solo. El mismo modelo en formato dbdiagram.io está en [`docs/diagrama-bd.dbml`](./docs/diagrama-bd.dbml).

En resumen:

```text
pais → department → city → hotel ← hotel_types
                             │  ├── hotel_units ──< reservations >── users
                             │  ├── hotelImages, hotel_policies      │
                             │  ├── hotel_category / hotel_feature   └── reservation_history
                             │  └── favorites, reviews >── users
users → profile → permisos RBAC (modules → submodules → acciones R/C/U/D)
```

---

## 🧪 Testing

```bash
# Windows
mvnw.cmd test

# macOS / Linux
./mvnw test
```

- **Resultado actual:** 239 tests, todos en verde.
- **Tests de integración** (la mayoría): `@SpringBootTest` + MockMvc contra la API real con H2. Cubren autenticación,
  autorización por perfil (401/403), CRUD de catálogos, búsqueda, reservas, concurrencia (dos reservas simultáneas de
  la misma unidad), historial, favoritos, reseñas y políticas.
- **Tests unitarios:** con Mockito; por ejemplo, la plantilla HTML del correo de reserva (`ReservationEmailTests`).
- El servicio de correo se reemplaza por un mock (`@MockitoBean IEmailService`), así que los tests no usan SMTP.
- **Pruebas manuales:** plan con casos cURL en [PLAN_DE_PRUEBAS.md](./PLAN_DE_PRUEBAS.md).

---

## 🚀 Deploy

El proyecto **no está desplegado**: se ejecuta en local siguiendo la [instalación](#-instalación-local). Para
desplegarlo habría que definir las [variables de entorno](#variables-de-entorno) (sobre todo `JWT_SECRET`,
`FRONTEND_URL` y `CORS_ORIGINS`) y cambiar H2 por una base persistente.

---

## 💡 Decisiones técnicas

- **DTOs y mappers:** las entidades JPA nunca salen en las respuestas. Los mappers están escritos a mano (`mapper/`).
- **Respuesta uniforme** `ApiResponse { success, message, code, data }`, con códigos de error de negocio en
  `ApiResponseCode` (por ejemplo `409/1011` si la unidad ya está ocupada). Los errores se manejan en un solo lugar
  (`GlobalExceptionHandler`).
- **Mensajes claros al usuario:** los textos de respuesta salen de `messages*.properties` (i18n, español por defecto).
- **Seguridad:** JWT sin estado y contraseñas con BCrypt. Hay RBAC por perfil → módulo → submódulo → acción, y los
  endpoints de escritura están restringidos al admin en `SecurityConfiguration`.
- **Reservas consistentes:**
  - Se reserva la **unidad**, no el hotel.
  - `SELECT … FOR UPDATE` evita la doble reserva simultánea.
  - El precio por noche queda congelado y el backend calcula el total.
  - Las reservas nunca se borran: cada cambio queda en `reservation_history`.
- **Correo de confirmación:** se envía **después del commit** (`@TransactionalEventListener`) y de forma asíncrona
  (`@Async`). Si la reserva falla no sale ningún correo, y si falla el correo la reserva no se pierde. Es HTML
  responsive y trae los datos de la reserva y el contacto del anfitrión.
- **Secretos fuera del código:** JWT y SMTP se leen de variables de entorno (ver `.env.example`).

Más detalle: [docs/RBAC.md](./docs/RBAC.md) (permisos) · [docs/BITACORA.md](./docs/BITACORA.md) (registro de cambios)
· [CLAUDE.md](./CLAUDE.md) (reglas de negocio).

---

## 📁 Estructura del proyecto

```text
src/main/java/com/dh/demo/
├── authentication/   # AuthController, login y registro
├── common/           # ApiResponseCode
├── config/           # Seguridad (JWT, CORS), i18n, archivos, DataInitializer
├── controller/       # Controladores REST
├── dto/              # DTOs de entrada (request/) y salida (response/)
├── entity/           # Entidades JPA (+ enums/)
├── event/            # Eventos de dominio (ReservationCreatedEvent)
├── exception/        # Excepciones propias y GlobalExceptionHandler
├── mapper/           # Conversión entidad ↔ DTO
├── openApi/          # Configuración de Swagger/OpenAPI
├── repository/       # Repositorios Spring Data JPA
├── service/          # Lógica de negocio (interfaces + impl/)
├── specification/    # Filtros dinámicos de búsqueda
└── validator/        # Validaciones de negocio
docs/
├── DIAGRAMA_BD.md    # Diagrama de base de datos
├── RBAC.md           # Arquitectura de permisos
├── BITACORA.md       # Registro cronológico de cambios
└── planes/           # Planes de implementación por estado
```

---

## 🎨 Diseño

Paleta de colores del proyecto:

![Paleta de Colores](https://raw.githubusercontent.com/LethalCode23/SweetNestUI/main/src/assets/PaletadeColores.png)
