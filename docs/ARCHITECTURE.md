# FestPro: architettura

## Schema
```
telefoni (Wi-Fi) ---------\
PC/monitor cucina e bar ---+--REST + SSE--> server: Spring Boot --> MySQL
browser di cassa ----------/                 (sul PC di cassa)
```
Un solo server sul PC di cassa. Internet non serve durante il festival.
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
- CSRF attivo anche sulle chiamate fetch.
- PIN e password con BCrypt. Blocco dopo tentativi errati.
- Autorizzazione per ruolo lato server su URL e metodi.
- Registro (audit) di login, storni, sconti, chiusure di conto, modifiche a prezzi e utenti.
- Primo ADMIN creato da variabile d'ambiente, con cambio password obbligato.

## Modello dati
| Tabella | Campi principali |
|---|---|
| user | username, secret_hash, role, department (solo STATION), active, failed_attempts, locked_until |
| festival | name, starts_on, ends_on, cover_cents, bill_header, paper_format, paper_width_mm, paper_height_mm (null = variabile), active |
| area | festival_id, name |
| dining_table | area_id, number, seats |
| category | festival_id, name, sort_order |
| product | category_id, name, price_cents, department, available, allergens |
| bill | table_id (null = banco), covers, status, discount_cents, cover_cents_snapshot, opened_by, opened_at, closed_by, closed_at, version |
| customer_order | bill_id, client_uuid (unique), waiter_id, created_at |
| department_ticket | order_id, department, status (PENDING, DELIVERED), delivered_at, delivered_by, version |
| order_line | ticket_id, product_id, name_snapshot, price_cents_snapshot, qty, note, voided_at, void_reason |
| audit_log | user_id, action, details, created_at |

Stati del conto: OPEN -> BILL_REQUESTED -> PAID, oppure CANCELLED.
Lo stato del tavolo è derivato dal conto, non salvato a parte.
Ogni ordine genera un ticket per reparto coinvolto. La coda è: ticket PENDING del reparto,
ordinati per ora di creazione del server, poi per id. PAID è l'archivio: nessuna copia in
altre tabelle, solo filtri.

Un solo conto non chiuso per tavolo: va garantito dal database (blocco in transazione
sul tavolo), non solo dall'interfaccia.

## API principali
| Metodo e percorso | Ruolo minimo |
|---|---|
| GET /api/tables, GET /api/menu | WAITER |
| POST /api/tables/{id}/bill | WAITER |
| POST /api/bills/{id}/orders (con client_uuid) | WAITER |
| POST /api/bills/{id}/move | WAITER |
| GET /api/bills/{id}, POST /api/bills/{id}/request | WAITER |
| GET /api/stations/{department}/tickets | STATION (solo il proprio) |
| POST /api/tickets/{id}/deliver, /undo | STATION o WAITER |
| GET /api/archive/bills | CASHIER |
| GET /api/reports/festival/{id} | ADMIN |
| POST /api/order-lines/{id}/void | CASHIER |
| POST /api/bills/{id}/close | CASHIER |
| GET /api/bills/{id}/pdf | CASHIER |
| GET /api/stream (SSE) | qualsiasi utente autenticato |
| /api/admin/** | ADMIN |

CASHIER e ADMIN includono i permessi di WAITER; STATION no.

Errori in formato ProblemDetail. Conflitti di concorrenza: 409 con messaggio chiaro.

## Tempo reale
Server-Sent Events: il server notifica "è cambiato X", il client rilegge i dati.
Alla riconnessione rilegge tutto.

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

## Esercizio
- Avvio con uno script unico: MySQL in Docker, applicazione come jar.
- Backup automatico del database ogni 15 minuti, con ripristino provato prima del festival.
- Gruppo di continuità (UPS) per PC, e router.
- Log su file con rotazione.
