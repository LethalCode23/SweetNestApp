# 🗄️ Diagrama de base de datos: SweetNest

Base **H2 en memoria** (`SweetNestDB`). JPA genera el esquema desde las entidades de `com.dh.demo.entity`
(`ddl-auto=create-drop`), así que no hay scripts SQL ni migraciones.

- GitHub dibuja el diagrama de abajo (Mermaid) automáticamente.
- [`diagrama-bd.dbml`](diagrama-bd.dbml) tiene el mismo modelo, con todas las columnas, para pegar en
  [dbdiagram.io](https://dbdiagram.io) y exportarlo como imagen.

## Núcleo del negocio

```mermaid
erDiagram
    pais ||--o{ department : "tiene"
    department ||--o{ city : "tiene"
    city ||--o{ hotel : "ubica"
    hotel_types ||--o{ hotel : "clasifica"
    users |o--o{ hotel : "es anfitrión de"
    profile ||--o{ users : "asigna rol"

    hotel ||--|{ hotel_units : "tiene (≥1)"
    hotel ||--o{ hotelImages : "tiene"
    hotel ||--o{ hotel_policies : "tiene"
    hotel }o--o{ Category : "hotel_category"
    hotel }o--o{ Feature : "hotel_feature"

    users ||--o{ reservations : "hace"
    hotel_units ||--o{ reservations : "se reserva en"
    reservations ||--|{ reservation_history : "registra eventos"

    users ||--o{ favorites : "marca"
    hotel ||--o{ favorites : "es favorito"
    users ||--o{ reviews : "escribe"
    hotel ||--o{ reviews : "recibe"

    pais {
        int paiSec PK
        string paiName
        char paiState
    }
    department {
        int depSec PK
        string depName
        int depPaiSec FK
        char depState
    }
    city {
        int citSec PK
        string citName
        int citDepSec FK
        char citState
    }
    profile {
        bigint id PK
        string name
        char state
        char is_default
        char has_control_access
    }
    users {
        bigint userSec PK
        string userEmail UK
        string userFirstName
        string userLastName
        string userPass "BCrypt"
        bigint profile_id FK
        char userHost "S = anfitrion"
    }
    hotel_types {
        int typSec PK
        string typName
        char typMultiUnit
        char typState
    }
    hotel {
        int hotSec PK
        string hotName
        string hotDescription
        string hotAddress
        int hotCost
        int hotCitSec FK
        int hotTypSec FK
        bigint hotUserSec FK "anfitrion, nullable"
        char hotConfirmReq "S = nace PENDING"
        char hotState
        double hotRatingAvg
        int hotRatingCount
    }
    hotel_units {
        int uniSec PK
        int uniHotSec FK
        string uniName
        int uniCapacity
        int uniPrice "por noche"
        char uniState
    }
    hotelImages {
        int hotImgSec PK
        int hotImgHotSec FK
        string hotImgUrl
        int hotImgPri
    }
    hotel_policies {
        int polSec PK
        int polHotSec FK
        string polTitle
        string polDescription
        int polOrder
    }
    Category {
        int CatSec PK
        string CatName
        char CatEst
    }
    Feature {
        int FeaSec PK
        string FeaName
        string FeaIcon
        char FeaEst
    }
    reservations {
        int resSec PK
        bigint resUserSec FK
        int resUniSec FK
        date resCheckIn
        date resCheckOut
        int resGuests
        int resPrice "congelado"
        int resTotal
        string resStatus "PENDING CONFIRMED CANCELLED COMPLETED"
        timestamp resCreatedAt
        time resArrivalTime
        string resComments
    }
    reservation_history {
        int rhiSec PK
        int rhiResSec FK
        string rhiEvent
        string rhiStatus
        bigint rhiActorSec
        string rhiActorName
        string rhiActorRole "GUEST HOST ADMIN SYSTEM"
        timestamp rhiAt
    }
    favorites {
        int favSec PK
        bigint favUserSec FK
        int favHotSec FK
        timestamp favCreatedAt
    }
    reviews {
        int revSec PK
        bigint revUserSec FK
        int revHotSec FK
        int revStars
        string revComment
        timestamp revCreatedAt
        timestamp revUpdatedAt
    }
```

## Permisos (RBAC)

```mermaid
erDiagram
    profile ||--o{ permission_profiles : "accede a"
    modules ||--o{ permission_profiles : ""
    modules ||--o{ submodules : "contiene"
    permission_profiles ||--o{ permission_profiles_module : "habilita submódulos"
    submodules ||--o{ permission_profiles_module : ""
    permission_profiles_module ||--o{ permission_profiles_module_per : "acciones R C U D"

    modules {
        bigint id PK
        string name
        string url
        char state
    }
    submodules {
        bigint id PK
        bigint module_id FK
        string name
        string url
        char state
    }
    permission_profiles {
        bigint profile_id PK, FK
        bigint module_id PK, FK
        char entry_allowed
    }
    permission_profiles_module {
        bigint profile_id PK, FK
        bigint module_id PK, FK
        bigint submodule_id PK, FK
    }
    permission_profiles_module_per {
        bigint profile_id PK, FK
        bigint module_id PK, FK
        bigint submodule_id PK, FK
        char code PK "R C U D"
        string action_name
        char check_allowed
    }
```

## Reglas que se ven en el modelo

- Se reserva la **unidad** (`hotel_units`), nunca el hotel. Todo hotel tiene al menos una unidad.
- `reservations.resPrice` congela el precio por noche al reservar, y el backend calcula `resTotal`.
- Las reservas no se borran: cada cambio de estado agrega una fila en `reservation_history`.
- `favorites` y `reviews` son únicos por **usuario + hotel**.
- `hotel.hotRatingAvg` y `hotRatingCount` son una copia que se recalcula en cada reseña.
