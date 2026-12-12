# Arhitectura PhygitalHub

Documentul descrie arhitectura de pornire și deciziile luate. Se actualizează odată cu codul.

## Principii

1. **Multi-tenant din prima zi.** Fiecare firmă client (tenant) își vede doar datele proprii. Nicio tabelă de
   business nu există fără `tenant_id`.
2. **White-label.** Branding-ul și modulele active stau în baza de date, nu în cod. Aplicațiile le citesc la pornire.
3. **Monolit modular acum, microservicii când e nevoie.** Un singur serviciu deployabil, împărțit în pachete cu
   granițe clare. Un modul se extrage ca serviciu separat doar când are un motiv real (scalare, alt limbaj,
   ex. AI în Python, sau gateway-ul IoT).
4. **Fără date sau secrete din Barlog.** PhygitalHub reia conceptele (monede, XP, quest-uri, ghilde, turnee),
   nu baza de date sau cheile aplicației Barlog loyalty.

## Vedere de ansamblu (ținta)

```
                 ┌──────────────────────┐     ┌──────────────────────────┐
                 │ Dashboard B2B (React)│     │ Aplicație white-label    │
                 │ proprietar locație   │     │ client final (PWA/mobil) │
                 └──────────┬───────────┘     └────────────┬─────────────┘
                            │  HTTPS, <tenant>.phygitalhub.app                │
                            ▼                              ▼
                 ┌─────────────────────────────────────────────────────┐
                 │ phygitalhub-api (Spring Boot, monolit modular)      │
                 │  tenancy · identity · loyalty · gamification ·      │
                 │  catalog/menu · orders · lockers · tables · xr      │
                 └───────┬──────────────────┬───────────────┬──────────┘
                         │                  │               │
                  PostgreSQL         Broker MQTT       Serviciu AI (Python)
                  (date pe tenant)   (EMQX/Mosquitto)  recomandări cross-sell
                                            ▲
                                  Edge node în locație
                                            ▲
                          ESP32 + RFID/NFC (mese), controlere lockere,
                          senzori escape room, căști VR
```

## Ce există acum

### Backend (`backend/`)

- Spring Boot 4.2, Java 21, PostgreSQL, Flyway, Hibernate 7.
- Pachete:
  - `tenancy`: entitatea `Tenant` (slug, nume, status, plan, branding, module), rezolvarea tenantului, endpoint-urile platformei.
  - `location`: locațiile unui tenant, primul exemplu de entitate izolată pe tenant.
  - `config`: CORS.

### Frontend (`frontend/`)

- Vite + React 19 + TypeScript: dashboard-ul B2B minimal care aplică branding-ul tenantului și gestionează locațiile.

## Modelul de tenant

| Tabel | Rol |
|---|---|
| `tenants` | Firma client: `slug` unic (folosit în subdomeniu), `name`, `status` (`PENDING`/`ACTIVE`/`SUSPENDED`), `plan` (`STARTER`/`PRO`/`ENTERPRISE`), branding (`app_name`, `logo_url`, `primary_color`, `secondary_color`). |
| `tenant_modules` | Modulele activate: `LOYALTY`, `GAMIFICATION`, `MENU_ORDERS`, `AI_RECOMMENDATIONS`, `SMART_TABLES`, `SMART_LOCKERS`, `XR`, `ESCAPE_ROOM`. |
| `locations` | Locațiile fizice ale tenantului (un abonament se plătește per locație). |

### Cum se găsește tenantul unei cereri

`TenantResolverFilter` rulează pe `/api/**` (fără `/api/platform/**`):

1. headerul `X-Tenant: <slug>` (dezvoltare, integrări, aplicația mobilă);
2. altfel subdomeniul: `la-barlog.phygitalhub.app` → `la-barlog` (`PHYGITALHUB_BASE_DOMAIN`).

Fără tenant: `400`. Tenant necunoscut sau suspendat: `404`. Tenantul găsit se pune în `TenantContext` pe durata cererii.

### Cum sunt izolate datele

Strategia: **o singură bază, schemă comună, coloană `tenant_id`**, aplicată de Hibernate prin `@TenantId`:

- la citire, Hibernate adaugă singur `where tenant_id = :tenantCurent` pe entitățile marcate;
- la scriere, completează singur `tenant_id`;
- fără tenant în context se folosește un id nul (`00000000-...`) care nu se potrivește cu nimic, deci o
  interogare uitată fără tenant nu vede datele nimănui.

Testul `TenantIsolationTest` verifică asta: un tenant nu vede locațiile altuia.

De ce această strategie și nu o schemă sau o bază per tenant: e cea mai ieftină de operat pentru zeci sau sute de
locații mici, migrațiile Flyway rulează o singură dată, iar rapoartele de platformă sunt simple. Pentru un client
mare care cere izolare fizică se poate adăuga ulterior o bază dedicată.

**Plasă de siguranță planificată:** Row-Level Security în PostgreSQL (`SET app.tenant_id` per tranzacție + politici
pe fiecare tabel), ca o greșeală în cod (ex. SQL nativ) să nu poată scurge date între tenanți.

### Reguli pentru orice entitate nouă

- tabelul are `tenant_id UUID NOT NULL REFERENCES tenants(id)` și un index pe el;
- entitatea are un câmp `@TenantId`;
- interogările native (`nativeQuery = true`) filtrează explicit după tenant, fiindcă `@TenantId` nu se aplică lor;
- unicitatea e per tenant (ex. `UNIQUE (tenant_id, code)`), nu globală.

## Securitate (stadiul actual)

- `/api/platform/**` e protejat temporar cu `X-Platform-Key` (`PHYGITALHUB_PLATFORM_KEY`); fără cheie configurată e închis.
- **Nu există încă autentificare de utilizatori.** Endpoint-urile tenantului (ex. crearea de locații) sunt deschise.
  Nu se deployează public până la PR-ul de autentificare.
- Secretele vin doar din variabile de mediu; `.env` e în `.gitignore`.

## Roadmap

1. **Identitate și roluri:** utilizatori de platformă, administratori/personal de tenant, clienți finali (JWT; un
   utilizator poate fi client la mai mulți tenanți). Login Google ca în Barlog.
2. **Row-Level Security** în PostgreSQL.
3. **Modul loyalty:** portofel (monede), tranzacții, recompense, scanare QR la casă.
4. **Modul gamification:** XP, niveluri, quest-uri, insigne, clasamente, turnee, ghilde.
5. **Catalog și comenzi:** meniu, inventar de jocuri.
6. **Aplicația white-label** pentru clientul final.
7. **IoT:** broker MQTT, edge node, mese smart, lockere.
8. **AI:** colectarea telemetriei, apoi serviciul de recomandări în Python.
9. **Deploy:** imagine Docker, mediu de staging, CI.

## Decizii deschise

- **Aplicația clientului final:** PDF-ul propune Flutter. Alternativa este o PWA React care împarte codul cu dashboard-ul.
- **Cloud:** PDF-ul menționează AWS sau Azure; Barlog rulează azi pe Railway + Netlify.
- **Broker MQTT** și găzduirea serviciului AI.
