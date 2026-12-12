# Milestone 4: cucina e bar

## Obiettivo
Un ordine inviato dal telefono compare subito sulla schermata del reparto giusto, in ordine di
arrivo. La postazione o il cameriere segnano "consegnato", e si può annullare. La mappa dei
tavoli e le schermate si aggiornano da sole, senza ricaricare.

Fatto quando: i test sono verdi, `./mvnw verify` passa e un ordine misto inviato da un telefono
compare nelle due schermate, ciascuna con le sole righe proprie, e sparisce con "consegnato".

## Cosa comprende
- Tempo reale: `GET /api/stream` (SSE), che dice "è cambiato qualcosa" e lascia al client la rilettura.
- Coda del reparto: `GET /api/stations/{reparto}/tickets`.
- Consegna: `POST /api/tickets/{id}/deliver` e `/undo`.
- Da consegnare del cameriere: `GET /api/tickets/pending` e la pagina `/waiter/pending`.
- Pagina di postazione `/station/{reparto}`: schermo intero, più pagine, rotazione, avviso di rete,
  segnale visivo e sonoro.
- La mappa dei tavoli e la pagina del tavolo passano dal polling al flusso.
- Manuale e documenti aggiornati.

## Cosa non comprende
- Storni sulle schede (righe barrate, scheda che sparisce se tutto stornato): milestone 5.
- Vendita al banco e dicitura «Banco N»: milestone 5 (la scheda mostra «Banco» se manca il tavolo).
- Dashboard della cassa: milestone 5.

## Vincoli
CLAUDE.md, SPEC e ARCHITECTURE. Ogni endpoint con controllo di ruolo e test di rifiuto. Errori in
ProblemDetail. Testi dell'utente con `textContent`. Nessuna risorsa esterna (il suono si genera
con la Web Audio API, senza file). Il flusso rispetta la sessione: chi è disattivato o scaduto esce.

## Alternative considerate
| Strada | Vantaggi | Costi |
|---|---|---|
| A. SSE «è cambiato X», il client rilegge (scelta, come da ARCHITECTURE) | Semplice, robusto, riconnessione che rilegge tutto | Una lettura in più per evento |
| B. SSE con i dati dentro gli eventi | Meno letture | Stato da tenere allineato in due posti; più errori |
| C. Polling | Nessun flusso aperto | Ritardo e carico; contro la SPEC |

## Decisioni approvate
- Ambito come da proposta: schermate di reparto, consegna annullabile, «Da consegnare», flusso SSE,
  mappa dei tavoli sul flusso; storni, banco e dashboard di cassa restano alla milestone 5.

## Decisioni mie, da controllare
- Nuovo package `realtime` (evento, hub, flusso): serve sia a `orders` sia a `stations`. Lo aggiungo
  all'elenco dei package in CLAUDE.md.
- I servizi pubblicano un `ChangeEvent`; l'hub lo spedisce solo dopo il commit, così il client
  rilegge dati già salvati. Nomi degli eventi: `tables` (conti) e `tickets` (schede, con il reparto).
- Controllo della sessione sul flusso: ogni 15 secondi, insieme al segnale di vita, l'hub rivede
  l'utente (attivo, stessa password, entro 12 ore) e chiude il flusso se non va più. Massimo 5
  flussi per utente: il più vecchio si chiude.
- Ruoli: flusso per qualsiasi utente autenticato; coda del reparto per STATION (solo il proprio) e
  ADMIN (entrambi); consegna e annullo per STATION (solo il proprio) e per il cameriere e sopra;
  «Da consegnare» per il cameriere e sopra.
- Consegna e annullo bloccano la riga della scheda. Ripetere «consegnato» su una scheda già consegnata
  non fa nulla (due monitor, doppio tocco). L'annullo la riporta in coda al suo posto (stesso `created_at`).
- La coda è PENDING, per `created_at` poi `id`. Le schede di conti già pagati restano finché non
  sono consegnate. Nessun filtro per stato del conto (un conto annullato non ha ordini).
- La risposta porta l'ora del server (`serverTime`): i minuti di attesa si calcolano da lì, così un
  orologio sbagliato sul monitor non falsa l'attesa.
- Pagina di postazione: `/station/KITCHEN` e `/station/BAR`; STATION solo la propria, ADMIN entrambe.
  Per ora la home mostra un link alla propria schermata (all'admin, a entrambe).
- Più pagine: schede a altezza fissa; una scheda con più di 7 righe continua sulla pagina seguente
  («segue»). Il numero di schede per pagina viene dalla finestra. Rotazione automatica spenta di
  partenza, ogni 10 secondi se accesa; la scelta si ricorda nel browser.
- Suono: il browser lo consente solo dopo un tocco, quindi c'è un pulsante «Attiva il suono».
  Segnale visivo: la scheda nuova lampeggia 5 secondi. La prima lettura non suona.
- Flusso caduto: striscione rosso «Connessione persa: la coda potrebbe non essere aggiornata». Il
  client riprova da solo e, appena torna, rilegge tutto. Se la sessione è scaduta, torna al login.
- Annullo dopo un tocco sbagliato: la postazione e il telefono mostrano per 10 secondi «Consegnato.
  Annulla». L'API invece consente l'annullo in ogni momento.

## Limiti noti
- Le sessioni durano 12 ore dal login: i monitor vanno riaperti a ogni turno.
- Con più server il flusso non si distribuisce (un solo server, come da architettura).
