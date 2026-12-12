# Deploy de test (staging): Railway + Netlify

API-ul și baza de date rulează pe Railway, dashboard-ul pe Netlify. Totul e separat de Barlog:
proiect Railway nou, site Netlify nou, fără date sau secrete din Barlog.

## 1. Railway: baza de date

1. Proiect nou în Railway (ex. `phygitalhub-staging`) → **Add service → Database → PostgreSQL**.
2. Din tab-ul **Data → Query** al bazei, creează utilizatorul aplicației. Nu folosim utilizatorul `postgres`:
   e superuser și ar ocoli Row-Level Security.

   ```sql
   CREATE ROLE phygitalhub_app LOGIN PASSWORD '<parolă generată, min. 24 caractere>';
   GRANT ALL ON SCHEMA public TO phygitalhub_app;
   ```

## 2. Railway: API-ul

1. **Add service → GitHub repo → Activit123/phygitalhub**. În **Settings**: *Root Directory* = `backend`
   (Railway folosește `backend/Dockerfile`), *Branch* = `main`.
2. **Variables**:

   | Variabilă | Valoare |
   |---|---|
   | `DATABASE_URL` | `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}` |
   | `DATABASE_USERNAME` | `phygitalhub_app` |
   | `DATABASE_PASSWORD` | parola de la pasul 1.2 |
   | `PHYGITALHUB_JWT_SECRET` | șir aleator, min. 32 de caractere (ex. `openssl rand -base64 48`) |
   | `PHYGITALHUB_ADMIN_EMAIL` | emailul tău de administrator |
   | `PHYGITALHUB_ADMIN_PASSWORD` | parolă de min. 12 caractere (o poți șterge după primul start) |
   | `PHYGITALHUB_CORS_ORIGINS` | URL-ul site-ului Netlify, ex. `https://phygitalhub-staging.netlify.app` |

3. **Settings → Networking → Generate Domain**. Verifică `https://<domeniu>/actuator/health` → `{"status":"UP"}`.
   În log nu trebuie să apară avertismentul despre superuser.

## 3. Netlify: dashboard-ul

1. **Add new site → Import from Git → Activit123/phygitalhub**. `netlify.toml` din rădăcină setează build-ul
   (`frontend/`, `npm run build`, `dist`).
2. **Environment variables**: `VITE_API_URL` = domeniul Railway al API-ului (ex. `https://phygitalhub-api-staging.up.railway.app`).
3. Deploy. Apoi:
   - `https://<site>.netlify.app/?platform` → login cu adminul de la pasul 2.2 → creezi o firmă și administratorul ei;
   - `https://<site>.netlify.app/?tenant=<slug>` → dashboard-ul firmei.

## Mai târziu

- Domeniu propriu și subdomenii per firmă (`<slug>.phygitalhub.app`, `PHYGITALHUB_BASE_DOMAIN`), ca `?tenant=` să nu mai fie necesar.
- Backup automat al bazei (ca la Barlog).
