# Milestone 7: riepiloghi, report finale, CSV, backup, HTTPS

## Intent
La cassa e l'admin devono poter chiudere una serata e un festival con numeri affidabili ed esportabili.
Il sistema deve poter girare in produzione sul PC di cassa: HTTPS, log, avvio unico e backup
automatico con ripristino provato. La milestone chiude i criteri di accettazione di docs/SPEC.md.

## Goals
- Riepilogo serata (CASHIER, ADMIN) e report finale del festival (ADMIN), con export CSV.
- Il report coincide con i conti pagati: totale = righe + coperti − sconti.
- Profilo `prod` con HTTPS da file PKCS12, log con rotazione, avvio con uno script.
- Backup ogni 15 minuti e ripristino provato davvero.
- Ogni criterio di accettazione ha un test o un controllo manuale scritto.

## Non-goals
Certificato vero (lo emette l'organizzatore per un proprio sottodominio), Linux e macOS, proxy,
rinnovo automatico del certificato, aspetti fiscali, grafici.

## Constraints
CLAUDE.md e docs/SPEC.md. Importi in centesimi interi, nessun segreto o IP reale nel repository,
nessuna risorsa da CDN, schema solo con Flyway (qui non cambia), ruolo e test di rifiuto su ogni
endpoint, testi italiani con `humanizer-it`.

## Approaches
HTTPS: (A) l'app serve HTTPS con un file PKCS12 indicato da variabili d'ambiente; (B) proxy Caddy
con rinnovo DNS. Scelta dell'utente: **A** (un solo processo, nessun segreto nel repository, rinnovo =
sostituire il file e riavviare).
Report: query di sola lettura con `JdbcClient` e raggruppamento in Java con `BusinessDay` (evita
dipendenze dal fuso del database) contro viste SQL (richiederebbero una migrazione e fanno il taglio
alle 04:00 in SQL). Scelto il primo.

## Design
**Report** (package `reports`).
- Contano solo i conti PAID (anche vendite al banco). Le quantità sono le righe al netto degli storni, al
  prezzo fissato all'invio, assegnate alla giornata dell'ordine (`customer_order.created_at`).
- Gli incassi sono i conti PAID assegnati alla giornata di chiusura (`bill.closed_at`), divisi in righe,
  coperti e sconti; totale = righe + coperti − sconti.
- Gli storni sono assegnati alla giornata dello storno (`line_void.voided_at`), con prodotto, reparto,
  quantità, valore e motivo. (Scelta dell'implementatore, da dichiarare nei documenti.)
- La giornata finisce alle 04:00 (`BusinessDay`).
- Riepilogo serata: `GET /api/reports/day?day=` (CASHIER; oggi se manca; festival attivo) con quantità per
  prodotto (e reparto), incassi della giornata e storni.
- Report finale: `GET /api/reports/festival/{id}` (ADMIN): quantità per prodotto, per reparto e per giornata,
  incassi giorno per giorno e totali, storni.
- CSV: `GET /api/reports/day/csv` e `GET /api/reports/festival/{id}/csv`. UTF-8 con BOM, separatore `;`,
  importi con virgola decimale, a capo CRLF, sezioni separate da una riga vuota, ognuna con la sua riga di
  intestazione. I testi che iniziano con `=`, `+`, `-` o `@` ricevono un apice davanti.
- Pagine: `/cashier/summary` (CASHIER) e `/admin/report` (ADMIN) con selettore di giornata, tabelle e
  link CSV; collegate da `/cashier` e dalla home.

**Esercizio** (Windows, PowerShell).
- `application-prod.yaml`: HTTPS (`FESTPRO_SSL_KEYSTORE`, `FESTPRO_SSL_KEYSTORE_PASSWORD`; senza il file l'app
  non parte), porta `FESTPRO_PORT` (443), cookie Secure, log su `logs/festpro.log` con rotazione (10 MB,
  14 giorni, tetto 1 GB). Database dall'ambiente come in dev.
- `scripts/start.ps1`: controlla `.env` e il certificato, `docker compose up -d --wait db`, trova il jar e lo
  avvia col profilo prod.
- `scripts/backup.ps1`: `mysqldump --single-transaction` dentro il container, compresso, copiato in
  `FESTPRO_BACKUP_DIR` con nome a data e ora; scrive prima un file temporaneo e lo rinomina; tiene gli
  ultimi 96 e uno al giorno per 30 giorni. `scripts/install-backup-task.ps1` registra l'esecuzione ogni 15
  minuti in Utilità di pianificazione (con `-DryRun`). `scripts/restore.ps1 -File` ripristina con conferma, a app ferma.
- Il ripristino si prova su un database di prova: righe contate prima e dopo.

**Accettazione.** Test di carico (20 camerieri in parallelo su 60 tavoli, senza errori), test che cerca
risorse esterne in pagine, script e manuale, e `docs/ACCEPTANCE.md` che collega ogni criterio al suo test o
al suo controllo manuale.

## Left to the builder
Le query esatte; i nomi dei record; la forma dello script di conservazione dei backup; come mostrare le
tabelle nelle pagine (stile già in `app.css`).
