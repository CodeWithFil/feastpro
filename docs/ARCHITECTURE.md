# FestPro: architettura

## Schema
```
telefoni (Wi-Fi) ---------\
PC/monitor cucina e bar ---+--REST + SSE--> server: Spring Boot --> MySQL
browser di cassa ----------/                 (sul PC di cassa)
```
Due modi di installarlo, con lo stesso codice (vedi `docs/DEPLOY.md`):
- **A, PC in sagra**: un solo server sul PC di cassa. Internet non serve durante il festival.
- **C, istanza ospitata**: una istanza per festival su un server dell'azienda, dietro un proxy inverso con HTTPS.
  Qui internet serve a tutti i dispositivi.
Un'unica applicazione (monolite). Thymeleaf fornisce solo la struttura delle pagine; tutti i
dati passano dalle API REST sotto `/api`. Nessun client accede al database.
Per le postazioni fisse è preferibile il cavo Ethernet.

## Rete
- Router dedicato, Wi-Fi WPA2/WPA3, non condiviso con il pubblico.
- IP fisso (o prenotato in DHCP) per il PC di cassa.
- In produzione HTTPS: certificato valido per un sottodominio proprio (challenge DNS) e
  record DNS locale sul router verso il PC. Rinnovare prima del festival.
  HTTP in chiaro solo in sviluppo.
- Firewall: aperta solo la porta dell'app; MySQL raggiungibile solo dal PC.

## Sicurezza
- Spring Security con sessione e cookie HttpOnly, Secure, SameSite=Strict. Niente JWT.
  Solo nel profilo `dev` il flag Secure è disattivato, per provare in HTTP da un telefono.
- La sessione scade 12 ore dopo il login.
- CSRF attivo anche sulle chiamate fetch.
- PIN e password con BCrypt. Nessun blocco. Dopo 5 errori consecutivi, un solo tentativo ogni
  5 secondi, contato per utente e indirizzo del dispositivo; il controllo vale anche per le
  richieste parallele. Così chi sbaglia apposta da un altro dispositivo non rallenta il cameriere.
- Autorizzazione per ruolo lato server su URL e metodi.
- Registro (audit) di login, storni, sconti, chiusure e riaperture di conto, modifiche a
  prezzi e utenti.
- Primo ADMIN creato da variabile d'ambiente, con cambio password obbligato.

## Modello dati
| Tabella | Campi principali |
|---|---|
| user | username, secret_hash, role, department (solo STATION), active, must_change_password |
| festival | name, starts_on, ends_on, cover_cents, bill_header, paper_format, paper_width_mm, paper_height_mm (null = variabile), active, active_slot |
| area | festival_id, name |
| dining_table | festival_id, area_id, number, seats; unico (festival_id, number) |
| category | festival_id, name, sort_order; unico (festival_id, name) |
| product | category_id, name, price_cents, department, available, sort_order; unico (category_id, name) |
| product_allergen | product_id, allergen (uno dei 14 dell'elenco fisso); si cancella con il prodotto |
| bill | festival_id, table_id (null = banco), counter_number (solo banco), covers, status, discount_cents, cover_cents_snapshot, opened_by, opened_at, closed_by, closed_at, version, open_slot |
| customer_order | bill_id, client_uuid (unique), waiter_id, created_at |
| department_ticket | order_id, department, status (PENDING, DELIVERED), created_at, delivered_at, delivered_by, version |
| order_line | ticket_id, product_id, name_snapshot, price_cents_snapshot, qty, note |
| line_void | order_line_id, qty, reason, voided_by, voided_at |
| audit_log | user_id, action, details, created_at |

Stati del conto: OPEN -> BILL_REQUESTED -> PAID, oppure CANCELLED. Un nuovo ordine riporta
BILL_REQUESTED a OPEN; la riapertura (ADMIN) riporta PAID a OPEN.
Reparti fissi: KITCHEN, BAR. La somma dei line_void non supera la qty della riga.
Lo stato del tavolo è derivato dal conto, non salvato a parte.
Ogni ordine genera un ticket per reparto coinvolto. La coda è: ticket PENDING del reparto,
ordinati per ora di creazione del server, poi per id. PAID è l'archivio: nessuna copia in
altre tabelle, solo filtri.

Un solo conto non chiuso per tavolo: va garantito dal database (blocco in transazione
sul tavolo), non solo dall'interfaccia.

## API principali
| Metodo e percorso | Ruolo minimo |
|---|---|
| GET /api/me | qualsiasi utente autenticato |
| POST /api/me/password | CASHIER, STATION (ADMIN incluso) |
| GET /api/tables, GET /api/menu | WAITER |
| POST /api/tables/{id}/bill | WAITER |
| POST /api/bills/{id}/orders (con client_uuid) | WAITER |
| POST /api/bills/{id}/move | WAITER |
| GET /api/bills/{id}, POST /api/bills/{id}/request | WAITER (solo conti non chiusi; CASHIER tutti) |
| PUT /api/bills/{id}/covers | WAITER (ridurre: CASHIER) |
| POST /api/bills/{id}/cancel | WAITER (con ordini: CASHIER) |
| GET /api/tickets/pending | WAITER |
| PATCH /api/products/{id}/availability | CASHIER |
| POST /api/counter-sales (con client_uuid) | CASHIER |
| PUT /api/bills/{id}/discount | ADMIN |
| POST /api/bills/{id}/reopen | ADMIN |
| GET /api/stations/{department}/tickets | STATION (solo il proprio) |
| POST /api/tickets/{id}/deliver, /undo | STATION (solo il proprio) o WAITER |
| GET /api/archive/bills | CASHIER |
| GET /api/reports/festival/{id} | ADMIN |
| POST /api/order-lines/{id}/void | CASHIER |
| POST /api/bills/{id}/close | CASHIER |
| GET /api/bills/{id}/pdf | CASHIER |
| GET /api/stream (SSE) | qualsiasi utente autenticato |
| /api/admin/** | ADMIN |

Configurazione (milestone 2), tutte sotto `/api/admin`:

| Percorso | Funzione |
|---|---|
| GET, POST /festivals; PUT, DELETE /festivals/{id}; POST /festivals/{id}/activate | festival; `copyFromFestivalId` nella creazione duplica tavoli e menù |
| GET, POST /festivals/{id}/areas; PUT, DELETE /areas/{id} | zone |
| GET, POST /festivals/{id}/tables; POST /festivals/{id}/tables/bulk; PUT, DELETE /tables/{id} | tavoli |
| GET /festivals/{id}/menu; POST /festivals/{id}/categories; PUT, DELETE /categories/{id}; POST /categories/{id}/move | categorie |
| POST /categories/{id}/products; PUT, DELETE /products/{id}; POST /products/{id}/move | prodotti |

`active_slot` vale 1 se il festival è attivo e NULL altrimenti, con indice unico: il database
non lascia due festival attivi. I prezzi sono in centesimi, interi; la modifica di un prezzo
finisce nel registro (`PRICE_CHANGED`). L'enum `Department` sta nel package `stations`.

CASHIER e ADMIN includono i permessi di WAITER; STATION no.

Errori in formato ProblemDetail. Conflitti di concorrenza: 409 con messaggio chiaro.

Telefono (milestone 3), tutte per WAITER e ruoli superiori:

| Percorso | Funzione |
|---|---|
| GET /api/tables | tavoli del festival attivo con stato FREE, OPEN, BILL_REQUESTED |
| GET /api/menu | menù del festival attivo, con disponibilità e allergeni |
| POST /api/tables/{id}/bill | apre il conto (409 se il tavolo è già aperto) |
| GET /api/bills/{id} | conto con ordini, schede e totale (404 al cameriere se chiuso) |
| PUT /api/bills/{id}/covers | coperti (il cameriere solo in aumento) |
| POST /api/bills/{id}/orders | ordine idempotente: 201 nuovo, 200 ripetuto |
| POST /api/bills/{id}/request, /move, /cancel | richiesta del conto, spostamento, annullamento |

`open_slot` vale l'id del tavolo finché il conto non è chiuso e NULL dopo, con indice unico: due
conti aperti sullo stesso tavolo non esistono. Le scritture su un conto bloccano la sua riga,
così due invii dello stesso `client_uuid` si mettono in fila e il secondo trova il primo.

## Tempo reale
Server-Sent Events su `GET /api/stream` (package `realtime`): il server notifica "è cambiato X", il
client rilegge i dati. Alla riconnessione rilegge tutto.
- Eventi `changed` con dati `{"kind":"TABLES"}` (un conto è cambiato) o
  `{"kind":"TICKETS","department":"KITCHEN"}` (una scheda è comparsa o ha cambiato stato).
- I servizi pubblicano l'evento nella loro transazione; l'hub lo spedisce solo dopo il commit, così
  chi rilegge trova i dati già salvati.
- Una postazione riceve solo le schede del proprio reparto; gli altri ruoli ricevono tutto.
- Ogni 15 secondi l'hub controlla che ogni flusso abbia ancora una sessione valida (utente attivo,
  stessa password, entro 12 ore dal login): se no, lo chiude. Un utente ha al massimo 5 flussi aperti,
  il più vecchio si chiude. Lo stesso controllo vale per le richieste normali (`SessionRules`).

Reparti (milestone 4):

| Percorso | Funzione |
|---|---|
| GET /api/stations/{department}/tickets | coda del reparto e ora del server; STATION solo il proprio, ADMIN entrambi |
| GET /api/tickets/pending | schede non consegnate di entrambi i reparti (WAITER e sopra) |
| POST /api/tickets/{id}/deliver, /undo | consegna e annullo, 204; STATION solo il proprio, WAITER e sopra qualsiasi |
| GET /station/{kitchen|bar} | pagina a schermo intero della postazione |
| GET /waiter/pending | pagina "Da consegnare" del telefono |

Consegna e annullo bloccano la riga della scheda e si possono ripetere senza effetto. La risposta porta
`serverTime`: i minuti di attesa si calcolano con l'ora del server, non con quella del monitor.

Cassa (milestone 5):

| Percorso | Funzione |
|---|---|
| POST /api/order-lines/{id}/void | storno di una riga, con quantità e motivo (CASHIER) |
| POST /api/bills/{id}/close | segna pagato; risponde con `pendingTickets` (CASHIER) |
| PUT /api/bills/{id}/discount, POST /api/bills/{id}/reopen | sconto e riapertura (ADMIN) |
| POST /api/bills/{id}/cancel | il cameriere solo senza ordini; la cassa anche se ogni riga è stornata |
| GET /api/cashier/bills, GET /api/archive/bills?day= | conti aperti e archivio di una giornata (CASHIER) |
| PATCH /api/products/{id}/availability | esaurito sì/no (CASHIER) |
| POST /api/counter-sales | vendita al banco idempotente: 201 nuova, 200 ripetuta (CASHIER) |
| GET /cashier, /cashier/bills/{id}, /cashier/counter, /cashier/archive, /cashier/availability | pagine della cassa |

La migrazione V8 aggiunge `line_void` e `bill.business_day`, con unico (festival_id, business_day,
counter_number). La giornata (`BusinessDay`) finisce alle 04:00 nel fuso `festpro.zone` (predefinito
Europe/Rome). Le vendite al banco si mettono in fila bloccando la riga del festival attivo, così i
numeri non si ripetono. Totale = righe non stornate + coperti × coperto del conto − sconto.

## Conto in PDF
- Interfaccia `BillRenderer`; implementazione v1 `PdfBillRenderer`.
- Template Thymeleaf (XHTML + CSS 2.1, niente flexbox o grid) convertito con openhtmltopdf,
  artefatti `io.github.openhtmltopdf` (non i vecchi `com.openhtmltopdf`). Licenza LGPL.
- Dimensione pagina con la regola CSS `@page`, generata dal formato configurato.
- Altezza variabile (rotolo): misurare il contenuto con un primo passaggio di layout, poi
  generare la pagina con quell'altezza.
- Font incorporato nel PDF, con accenti e simbolo euro.
- Nomi e note degli utenti sempre con escape nel template.
- Il PDF si genera al momento, dai dati del conto, senza salvarlo.
- Test: estrarre il testo con PDFBox e controllare tavolo, righe, totale e misure pagina
  per ogni formato.
- Una stampante fisica sarà una nuova implementazione, senza toccare ordini e conti.

Conto in PDF (milestone 6), package `printing`:

| Percorso | Funzione |
|---|---|
| GET /api/bills/{id}/pdf | PDF del conto, anche pagato o annullato; `inline`, `no-store` (CASHIER) |
| GET /api/admin/festivals/{id}/paper-preview | conto di prova di 40 righe nel formato salvato (ADMIN) |

`BillPdfService` costruisce un `BillDocument` dal conto e dal suo festival (solo letture, righe con
quantità rimasta) e lo passa al `BillRenderer`. `PdfBillRenderer` usa un template XML Thymeleaf in
`templates/printing/bill.html`, openhtmltopdf, e il font DejaVu Sans in `resources/fonts/`. Altezza
variabile: il primo passaggio impagina su un foglio molto alto e misura il contenuto. Un errore diventa
`PdfException` e una risposta 500 «Non riesco a generare il PDF».

Riepiloghi e report (milestone 7), package `reports`:

| Percorso | Funzione |
|---|---|
| GET /api/reports/day?day= | riepilogo della giornata del festival attivo (CASHIER, ADMIN) |
| GET /api/reports/day/csv?day= | lo stesso in CSV (CASHIER, ADMIN) |
| GET /api/reports/festival/{id}, /csv | report finale e CSV (ADMIN) |
| GET /cashier/summary, /admin/report | pagine |

`ReportService` legge con `JdbcClient` solo i conti PAID; i totali sono interi in centesimi, raggruppati
per giornata con `BusinessDay`. `CsvWriter` produce UTF-8 con BOM, `;`, CRLF e protegge dalle formule.

## Esercizio
Profili: `dev` (HTTP, sviluppo), `prod` (A: HTTPS diretto da PKCS12) e `hosted` (C: HTTP dietro proxy).
Il profilo `hosted` ascolta in HTTP sulla porta `FESTPRO_PORT` (8080), si fida di `X-Forwarded-For` e
`X-Forwarded-Proto` (`server.forward-headers-strategy: framework`, così il limite dei tentativi resta per
dispositivo), tiene il cookie `Secure` e scrive i log solo sulla console. Il database arriva da
`FESTPRO_DB_HOST` (predefinito `db`), `FESTPRO_DB_PORT` e `FESTPRO_DB_PASSWORD`. Il flusso `/api/stream` manda
`X-Accel-Buffering: no`, perché il proxy non trattenga gli eventi.
`compose.hosted.yaml` avvia app e MySQL sulla stessa rete privata, senza porte del database pubblicate, e
pubblica l'app solo su `127.0.0.1:${FESTPRO_HTTP_PORT}`. Una cartella, un `.env` e un `COMPOSE_PROJECT_NAME`
per festival. Backup e ripristino su Linux: `scripts/backup.sh` e `scripts/restore.sh`.
La versione è 1.0.0; `scripts/package.ps1` costruisce `dist/festpro-<versione>.zip` con la sua impronta SHA-256.

Installazione A:
- Avvio con uno script unico (`scripts/start.ps1`): MySQL in Docker, applicazione come jar con il profilo
  `prod`. Il profilo serve HTTPS da un file PKCS12 (`FESTPRO_SSL_KEYSTORE`, `FESTPRO_SSL_KEYSTORE_PASSWORD`),
  porta `FESTPRO_PORT` (443), cookie Secure; senza certificato l'app non parte.
- Backup automatico del database ogni 15 minuti (`scripts/backup.ps1` con `install-backup-task.ps1`):
  `mysqldump --single-transaction` nel container, file scritto con nome temporaneo e rinominato a fine copia,
  tenuti gli ultimi 96 e l'ultimo di ogni giorno per 30 giorni. Ripristino con `scripts/restore.ps1`, provato.
- Gruppo di continuità (UPS) per PC, e router.
- Log su file con rotazione: `logs/festpro.log`, 10 MB per file, 14 giorni, 1 GB in tutto.
