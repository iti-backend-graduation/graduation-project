# Free demo deployment

This config deploys the Spring Boot API to Render and the static UI to Vercel,
with Neon providing PostgreSQL and pgvector. It is for a public educational
demo only: use synthetic data, expect free services to sleep or have quotas,
and do not use it for production banking or real customer information.

## 1. Create the database

1. Create a free PostgreSQL project on [Neon](https://neon.tech/).
2. Select the Frankfurt region if available, then copy the pooled connection
   host, database name, username, and password from Neon.
3. Keep the connection host and credentials private. Render will receive them
   as environment variables in the next step. The app runs its Flyway
   migrations, including the pgvector extension, on startup.

Use Neon's pooled connection for Render's `SPRING_DATASOURCE_URL` and its
direct (unpooled) connection for `SPRING_FLYWAY_URL`. The app uses the pooled
connection for requests; Flyway uses the direct one for startup migrations:

```text
jdbc:postgresql://<pooled-neon-host>/<database>?sslmode=require
jdbc:postgresql://<direct-neon-host>/<database>?sslmode=require
```

Set `DB_USER` and `DB_PASSWORD` to the corresponding Neon credentials.

The Neon CLI-generated `copilot/.env.local` is Git-ignored and imported by
Spring Boot. It keeps both original Neon URLs and the Spring JDBC mappings.
Starting the backend locally with this file runs Flyway against the selected
Neon branch; use a development branch for local schema work unless production
migrations are intentional.

## 2. Deploy the API

1. In Render, create a **Blueprint** from the
   `iti-backend-graduation/graduation-project` GitHub repository. Render reads
   the root `render.yaml`; the service builds from `copilot/Dockerfile`.
2. Enter the JDBC URL, `DB_USER`, `DB_PASSWORD`, and a newly rotated
   `GEMINI_API_KEY` when prompted. Render generates `JWT_SECRET`.
3. Deploy and wait for `/actuator/health/readiness` to report healthy.

The blueprint sets `SPRING_PROFILES_ACTIVE=prod`, disabling Swagger, and
explicitly enables the project's synthetic demo-account seeder so the UI can
be exercised. The public demo credentials are `employee1` / `Employee#123`
and `supervisor1` / `Supervisor#123`. Anyone can use these accounts; never
put real or private data in this shared instance.

The configured Render service name produces
`https://iti-bm-copilot-api.onrender.com`. If Render requires a different
available service name, update the API URL in the UI repository's
`vercel.json` to match the URL Render assigns.

## 3. Deploy the UI

1. In Vercel, import
   `iti-backend-graduation/graduation-project-ui`.
2. Use the repository root as the project root and the **Other** framework
   preset. Leave the build command and output directory empty; the UI is static
   HTML, CSS, and JavaScript.
3. Deploy. `vercel.json` forwards `/api/**` and `/actuator/health**` to the
   Render service over HTTPS, so the browser uses the UI's origin and no
   backend CORS configuration is needed.
4. Open the Vercel URL and sign in with one of the synthetic demo accounts.

## Free-tier behavior and secrets

Free Render services spin down when idle, so the first request after a quiet
period may take a while. Free database and AI-provider quotas also apply.
Rotate any API key that has been shared in chat or committed previously before
deployment; enter the replacement only in Render's secret environment
variables. Never add keys, database passwords, or JWT secrets to either Git
repository.
