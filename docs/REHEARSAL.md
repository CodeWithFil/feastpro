# FestPro: prova generale

La prova serve a trovare i problemi prima del festival, con persone, telefoni e rete veri. Si ferma a
«nessun problema bloccante»: un problema è bloccante se un cameriere, la cassa o un reparto non riesce a lavorare.
Segna ogni cosa che trovi nella tabella in fondo.

## Prima di iniziare
1. Fai un backup: `./scripts/backup.ps1`. A fine prova lo ripristini, così i dati di prova spariscono.
2. Avvia l'app come al festival: `./scripts/start.ps1`.
3. Controlla la rete dal PC di cassa: `./scripts/check-network.ps1`. Tutti i controlli devono essere `[ok]`.
   Il certificato non deve essere autofirmato e deve scadere dopo il festival.
4. Prepara i dati di prova: `./scripts/rehearsal-seed.ps1 -BaseUrl https://<indirizzo> -AdminUser <admin> -BackupDone`.
   Crea il festival «Prova generale» con 60 tavoli, un menù, 20 camerieri, una cassa e le due postazioni. Le
   credenziali finiscono in `rehearsal/credentials.txt` (non va mai committato): stampale o passale ai camerieri
   a voce, poi cancella il file.
5. Prova di carico dal PC di cassa: `./scripts/rehearsal-load.ps1`. Deve finire con «ESITO: superato». Poi
   ripristina il backup (vedi sotto) e rifai il passo 4 prima della prova con le persone.

## Telefono (un cameriere alla volta, poi tutti insieme)
- [ ] Il telefono apre l'indirizzo senza avvisi del browser e arriva alla pagina di accesso.
- [ ] Accesso con nome utente e PIN; con un PIN sbagliato compare il messaggio, e dopo 5 errori si aspetta 5 secondi.
- [ ] La mappa mostra i tavoli per zona, con stato libero, occupato, in conto.
- [ ] Si apre un tavolo con i coperti; si ordina con quantità e nota; il prodotto esaurito non si ordina.
- [ ] Si fa un'aggiunta allo stesso tavolo; si sposta un conto su un tavolo libero.
- [ ] Si legge il conto e si segnala la richiesta alla cassa.
- [ ] Si legge a una mano, all'aperto e con lo schermo sotto il sole, a 360 px: i pulsanti sono abbastanza grandi.
- [ ] «Da consegnare» elenca le schede non consegnate e il pulsante «consegnato» funziona.
- [ ] **Rete che cade:** si spegne il Wi-Fi del telefono, si invia: l'ordine resta «non inviato». Si riaccende, «Riprova»:
      l'ordine arriva una sola volta.

## Cassa
- [ ] La dashboard mostra tavoli e ordini in arrivo entro 2 secondi, senza ricaricare.
- [ ] Si apre un conto, si storna una riga (anche solo 1 di 3) con il motivo, si segna come pagato; il tavolo si libera.
- [ ] Un conto pagato con consegne in sospeso mostra l'avviso.
- [ ] Il PDF si apre in tutti i formati usati (rotolo 80, A4) e si legge bene; il numero del tavolo è grande.
- [ ] Vendita al banco: numero progressivo del giorno, conto chiuso subito.
- [ ] Un prodotto segnato esaurito sparisce dai telefoni entro pochi secondi.
- [ ] Riepilogo serata e CSV: il CSV si apre in Excel con gli accenti giusti.
- [ ] Come admin: sconto, riapertura di un conto pagato per errore, report finale.

## Cucina e bar (sul PC o monitor vero)
- [ ] Una postazione apre solo il proprio reparto (`/station/kitchen`, `/station/bar`).
- [ ] Un ordine misto compare in cucina e al bar, ciascuno con le sole righe proprie, in ordine di arrivo.
- [ ] Con più schede di una pagina: indicatore «pagina x di y», frecce, rotazione automatica (10 secondi).
- [ ] Schermo intero, leggibile dalla distanza di lavoro; suono per un ordine nuovo, disattivabile.
- [ ] «Consegnato» toglie la scheda; «Annulla» la riporta al suo posto.
- [ ] **Rete che cade:** si scollega il cavo del monitor: compare l'avviso ben visibile; al ritorno la coda si aggiorna.

## Rete e impianto
- [ ] Router scollegato da internet: tutto funziona lo stesso (accesso, ordine, cucina, PDF).
- [ ] 20 telefoni insieme sul Wi-Fi: nessun ordine perso, nessun doppione, la cassa vede tutto.
- [ ] Il PC di cassa riavviato a metà prova: `./scripts/start.ps1` rimette tutto in piedi e i dati ci sono.
- [ ] Il backup parte da solo ogni 15 minuti (`./scripts/install-backup-task.ps1`), e un ripristino riesce.

## Alla fine
1. Ferma l'app. 2. Ripristina il backup fatto all'inizio: `./scripts/restore.ps1 -File backups/<file>.sql.gz`.
3. Cancella `rehearsal/credentials.txt`. 4. Riporta i problemi nella tabella.

## Problemi trovati
| Dove | Cosa è successo | Bloccante? | Chi lo risolve |
|---|---|---|---|
|  |  |  |  |
