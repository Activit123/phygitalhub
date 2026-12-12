# PhygitalHub

Platformă **B2B SaaS multi-tenant și white-label** prin care orice afacere din HoReCa și entertainment fizic
(cafenele de board games, escape room-uri, hub-uri VR) își lansează propria platformă de gamificare și
loialitate, cu aplicație proprie pentru clienți și hardware inteligent în locație.

Proiect Roro Software SRL, propus pentru finanțare PoCIDIF 2021-2027, Acțiunea 2.1. Pilotul se face
în locația **La Bârlog**, unde aplicația Barlog loyalty rulează deja.

## Problema

Spațiile de entertainment fizic funcționează pe interacțiuni manuale, meniuri tipărite și sisteme de gestiune
fragmentate. Asta limitează scalarea și retenția clienților.

## Soluția

| Componentă | Ce face |
|---|---|
| **Dashboard B2B** (web, React) | Proprietarul locației configurează branding-ul (logo, culori), meniul, inventarul de jocuri și programele de loialitate. |
| **Aplicație white-label** (PWA / iOS / Android) | Aplicația clientului final, care preia automat designul și modulele setate în dashboard. |
| **Motor de gamificare** | Monede, XP, niveluri, quest-uri, insigne, clasamente, turnee (pornind de la conceptele din Barlog loyalty). |
| **AI de recomandări** | Analizează telemetria (ce se joacă, cât timp, ce se comandă) și propune cross-sell („Dacă îți place Catan, încearcă Ticket to Ride, cu 10% reducere la un cocktail”). |
| **Mese smart** (IoT) | Plăci ESP32 cu NFC/RFID sub mese. Cutia de joc pusă pe masă e recunoscută prin MQTT; se afișează regulamentul, scorul și pornește sesiunea de facturare. |
| **Lockere Click & Collect** (IoT) | Comanzi un joc sau un suvenir din aplicație, primești un cod QR, iar scanarea lui deschide ușa lockerului. |
| **XR și Escape Room** | SDK pentru căști VR (Meta Quest) plătite din portofelul digital și un controller tip SCADA pentru senzorii din escape room. |

## Model de business

- Abonamente SaaS pe niveluri: **100-500 EUR / locație / lună**, în funcție de modulele activate.
- **Hardware-as-a-Service**: închirierea echipamentelor IoT.
- Ținta de comercializare: contractul cu pilotul La Bârlog și cel puțin 2 abonamente cu alte locații.

## Etape (TRL 4 → TRL 8, 24 de luni)

1. **Cercetare industrială** (lunile 1-6, TRL 4/5): algoritmi AI de recomandare, protocoale MQTT pentru RFID, teste de încărcare.
2. **Dezvoltare experimentală** (lunile 7-15, TRL 6): integrarea SaaS + mobil + AI cu IoT și lockere; primele prototipuri de escape room hibrid.
3. **Pilotare și validare** (lunile 16-24, TRL 7/8): tot sistemul la La Bârlog, peste 1.500 de utilizatori unici.

## Starea repository-ului

Acum există fundația multi-tenant:

- `backend/`: API Spring Boot 4 (Java 21, PostgreSQL, Flyway), organizat ca **monolit modular**.
  Conține modelul de tenant (firmă client, branding, plan, module active), rezolvarea tenantului din
  subdomeniu sau din headerul `X-Tenant` și izolarea automată a datelor pe tenant.
- `frontend/`: dashboard B2B (Vite + React + TypeScript) care aplică branding-ul tenantului și gestionează locațiile.
- `docs/architecture.md`: arhitectura și deciziile luate.

Autentificarea există: administratori de platformă, administratori și personal de firmă, clienți finali.
Urmează Row-Level Security, deploy de test, apoi modulele de loialitate și gamificare. Vezi [Roadmap](docs/architecture.md#roadmap).

## Pornire locală

Cerințe: Java 21, Maven 3.9+, Node 20+, Docker (pentru PostgreSQL).

```bash
# 1. Baza de date
docker compose up -d

# 2. Backend (http://localhost:8080)
cd backend
PHYGITALHUB_ADMIN_EMAIL=admin@local.test PHYGITALHUB_ADMIN_PASSWORD=parola-admin-locala \
  mvn spring-boot:run

# 3. Dashboard (http://localhost:5173)
cd ../frontend
cp .env.example .env
npm install
npm run dev
# Schimbi firma din URL: http://localhost:5173/?tenant=escape-x
# Administrarea platformei: http://localhost:5173/?platform
# (te autentifici cu adminul de mai sus și creezi o firmă împreună cu administratorul ei)
```

Deploy de test pe Railway + Netlify: vezi [docs/deploy.md](docs/deploy.md).

Teste backend: `cd backend && mvn test` (rulează pe H2 în modul PostgreSQL; testul de Row-Level Security rulează pe PostgreSQL real când există Docker, ex. în CI).
