# Milestone 3: telefono del cameriere

## Obiettivo
Un cameriere, dal telefono, apre un tavolo con i coperti, ordina dal menù, aggiunge altri
ordini, vede il conto e lo segnala alla cassa. Se la rete cade, la bozza resta sul telefono e
l'invio ripetuto non crea doppioni.

Fatto quando: i test sono verdi, `./mvnw verify` passa e un ordine inviato dal browser di un
telefono compare nel conto del tavolo, diviso in una scheda per reparto.

## Cosa comprende
- Dati: conto, ordine, scheda per reparto, riga d'ordine (migrazioni V6 e V7).
- API per il cameriere: mappa tavoli, menù, apertura del tavolo, coperti, ordine, richiesta del
  conto, spostamento, annullamento, lettura del conto.
- Pagine per il telefono: mappa tavoli e pagina del tavolo (ordine, bozza, conto).
- Manuale e documenti aggiornati.

## Cosa non comprende
- Schermate di cucina e bar, tempo reale (SSE), «Da consegnare» e pulsante «consegnato»: milestone 4.
  Le schede nascono già all'invio, ma nessuno le mostra ancora.
- Storni, sconti, chiusura e riapertura del conto, archivio, vendita al banco, segnare esaurito: milestone 5.
- PDF del conto: milestone 6.

## Vincoli
CLAUDE.md, SPEC e ARCHITECTURE. Importi in centesimi interi, calcolati solo dal server. Schema
solo con Flyway. Ogni endpoint con controllo di ruolo e test di rifiuto. Errori in ProblemDetail.
Testi dell'utente con `textContent`. Nessuna risorsa esterna. Package `orders` (conti compresi).

## Alternative considerate
Un solo modo sensato: prima server e test, poi le pagine. Fare l'interfaccia per prima
obbligherebbe a inventare i dati. Per l'aggiornamento della mappa, in attesa di SSE, si usa il
polling ogni 5 secondi (scelta mia, da sostituire nella milestone 4).

## Decisioni approvate
- Ambito: tutto il telefono tranne le consegne (conto, richiesta, spostamento, annullamento
  restano qui; «Da consegnare» va alla milestone 4).

## Decisioni mie, da controllare
- Stati del conto: OPEN, BILL_REQUESTED, PAID, CANCELLED. Qui si usano solo i primi due e CANCELLED.
- Un solo conto non chiuso per tavolo: colonna generata `open_slot` con indice unico, più
  blocco della riga del conto nelle scritture. Il conto al banco (senza tavolo) non è soggetto.
- Coperti: da 1 al numero di posti del tavolo. Il cameriere può solo aumentarli; ridurli spetta
  alla cassa (l'API lo consente già al ruolo CASHIER).
- Il coperto in centesimi del festival si copia sul conto all'apertura (`cover_cents_snapshot`).
  Totale = righe + coperti × coperto − sconto (lo sconto è 0 fino alla milestone 5).
- Ordine: da 1 a 100 righe, quantità da 1 a 99, nota fino a 200 caratteri. Tutto o niente:
  se un prodotto non esiste, è di un altro festival o è esaurito, non si crea nulla (409/400).
- Nome e prezzo del prodotto si copiano sulla riga all'invio.
- Invio ripetibile: `client_uuid` unico. Lo stesso uuid sullo stesso conto restituisce lo stesso
  ordine (200 invece di 201); su un altro conto è 409. Anche due invii insieme danno un solo ordine.
- Un nuovo ordine su un conto BILL_REQUESTED lo riporta a OPEN.
- Il cameriere legge solo conti non chiusi (404 altrimenti); CASHIER e ADMIN leggono tutti.
- Annullare un tavolo: solo senza ordini, per tutti i ruoli, fino alla milestone 5 (poi lo storno).
- Spostamento: solo su un tavolo libero dello stesso festival.
- Senza festival attivo le API del telefono rispondono 409 con un messaggio chiaro.
- Bozza: salvata in `localStorage` per conto, con l'uuid del tentativo. Finché il server non
  conferma, la pagina mostra «NON inviato».
- Pagine: `/waiter` (mappa) e `/waiter/bills/{id}` (tavolo). Accesso WAITER; CASHIER e ADMIN
  ereditano, STATION no.
- Gli errori di configurazione riusano le eccezioni del package `festival`.

## Limiti noti
- Senza SSE la mappa è aggiornata fino a 5 secondi dopo.
- Un conto con ordini non si annulla finché non c'è lo storno (milestone 5).
