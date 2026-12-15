# FestPro

Web-app per ordini e cassa dei festival locali (sagre). Riscrittura da zero di un sistema precedente.

Leggi prima di scrivere codice:
- @docs/SPEC.md : cosa deve fare
- @docs/ARCHITECTURE.md : come è fatta
- docs/ROADMAP.md : ordine di lavoro e setup

## Stack
Java 21, Spring Boot 4.2 (Maven), Spring Security, Spring Data JPA, Flyway, MySQL 8,
Thymeleaf + JavaScript senza framework, CSS proprio, openhtmltopdf (io.github.openhtmltopdf), JUnit + Testcontainers.

## Comandi
- `docker compose up -d --wait db` : database
- `./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"` : app (le virgolette servono in PowerShell)
- `./mvnw verify` : test
- `scripts/package.ps1` : pacchetto di installazione `dist/festpro-<versione>.zip`
- `docker compose -f compose.hosted.yaml up -d --build` : istanza ospitata (profilo `hosted`, dietro proxy)

## Regole
- Solo il server accede al database. Ogni client (telefono, cassa, cucina, bar) legge e scrive
  esclusivamente tramite le API REST. Nessun software desktop, nessun database condiviso.
- Codice, nomi di classi, tabelle e commit in inglese. Testi dell'interfaccia in italiano.
- Package base `it.codewithfil.festpro`. Il prodotto si chiama FestPro (il repository è `feastpro`).
- Package per funzionalità: auth, menu, tables, orders (conti compresi), printing, festival, realtime,
  stations, reports, audit.
- Importi sempre in centesimi (interi). Mai float o double.
- Prezzi e totali calcolati solo dal server.
- Schema modificato solo con migrazioni Flyway.
- Ogni endpoint ha un controllo di ruolo e un test che verifica il rifiuto.
- La stampa non blocca e non annulla mai il salvataggio di un ordine o di un conto.
- Per ora la stampa è simulata: si genera un PDF. Nessun codice per stampanti fisiche.
- Nessuna risorsa da CDN: l'app deve funzionare senza internet.
- Nessuna password, PIN o IP reale nel repository.
- Non copiare codice, schema o asset dal vecchio progetto.
- Nessuna funzione fiscale: spetta all'organizzatore. Il PDF del conto riporta "Documento non fiscale".
- Nel dominio, nel codice e nell'interfaccia si dice "festival", non "sagra".

## Manuale e testi
- Il manuale d'uso è un sito statico in `docs/manual/` (HTML, CSS e JavaScript, senza framework
  né risorse esterne), scritto in italiano.
- A ogni modifica del codice che cambia l'uso, l'avvio o la configurazione, aggiorna il manuale
  nello stesso lavoro.
- Tutti i testi in italiano (manuale, interfaccia, messaggi nel codice, documenti) passano dalla
  skill `humanizer-it`. Identificatori, commenti e commit restano in inglese.

## Metodo
Skill da GitHub (Superpowers + Spring Boot), non quelle native.
Per ogni milestone: brainstorming -> piano scritto -> TDD -> verifica -> review.
Se la specifica è ambigua o un'ipotesi diventa vincolante, chiedi: non inventare.
Una milestone alla volta, su un branch dedicato.
