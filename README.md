# FeastPro

Web-app locale per ordini, cucina, bar e conti di un festival.

- [Manuale](docs/manual/index.html) (da aprire nel browser)
- [Specifica](docs/SPEC.md)
- [Architettura](docs/ARCHITECTURE.md)
- [Setup e roadmap](docs/ROADMAP.md)

## In produzione
Servono un certificato HTTPS in un file `.p12` (fuori dal repository) e le variabili in `.env`
(`FESTPRO_SSL_KEYSTORE`, `FESTPRO_SSL_KEYSTORE_PASSWORD`, `FESTPRO_DB_PASSWORD`, opzionale `FESTPRO_PORT`).
Poi `./mvnw package -DskipTests` e `./scripts/start.ps1`. Backup e ripristino: `scripts/backup.ps1`,
`scripts/restore.ps1`, `scripts/install-backup-task.ps1`. Dettagli nel manuale.
I criteri di accettazione e come sono verificati: [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md). La prova generale: [docs/REHEARSAL.md](docs/REHEARSAL.md).

## Requisiti di sviluppo
JDK 21, Docker Desktop, Git.

## Avvio in sviluppo
Copia `.env.example` in `.env` e scrivi una password per il database in `FESTPRO_DB_PASSWORD`.
Se la porta 3306 è occupata, cambia `FESTPRO_DB_PORT`.

```
docker compose up -d --wait db
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
./mvnw verify
```

Il primo comando avvia il database, il secondo l'app, il terzo esegue i test (serve Docker
acceso). Maven usa il JDK indicato da `JAVA_HOME`, che deve essere il 21.

Per il primo accesso scrivi in `.env` anche `FESTPRO_ADMIN_USERNAME` e `FESTPRO_ADMIN_PASSWORD`
(almeno 8 caratteri): servono solo finché non esiste un admin, che alla prima entrata deve cambiare
la password. Senza login l'app risponde `401` alle API e rimanda alla pagina di accesso.

## Versione 1.0.0 e installazione
`scripts/package.ps1` costruisce `dist/festpro-1.0.0.zip` (jar, Dockerfile, compose, script, manuale). Due modi
di installarlo, PC in sagra o istanza sul server, descritti in `docs/DEPLOY.md`. Per chi riceve il progetto:
`docs/HANDOVER.md`. Licenze di terze parti: `THIRD_PARTY_NOTICES.md`.
