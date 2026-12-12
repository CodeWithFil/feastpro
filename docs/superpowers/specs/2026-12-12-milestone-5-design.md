# Milestone 5: cassa

## Obiettivo
La cassa segue i tavoli in tempo reale, storna righe con un motivo, chiude i conti ("Segna come pagato"),
vende al banco e consulta l'archivio. L'admin applica sconti e riapre un conto chiuso per errore.

Fatto quando: i test sono verdi, `./mvnw verify` passa e, a mano, un giro completo funziona: ordine dal
telefono, schede in reparto, storno parziale (riga barrata sulla scheda), chiusura con avviso di consegne
in sospeso, riapertura dell'admin, vendita al banco "Banco 1", archivio.

## Cosa comprende
- Storni: `POST /api/order-lines/{id}/void` (CASHIER), anche parziali, con motivo; migrazione V8 (`line_void`).
- Il totale del conto esclude le quantità stornate. La scheda di reparto le mostra barrate e sparisce dalla
  coda se tutto è stornato.
- Sconto (ADMIN), chiusura, riapertura (ADMIN), annullo del conto con ordini tutti stornati (CASHIER).
- Vendita al banco con numero progressivo per giornata (la giornata finisce alle 04:00).
- Dashboard della cassa in tempo reale, pagina del conto, pagina di vendita al banco, archivio in sola lettura.
- Prodotti esauriti: `PATCH /api/products/{id}/availability` (CASHIER) e una pagina per segnarli.
- Registro (audit): storni, sconti, chiusure, riaperture, annulli.
- Manuale e documenti.

## Cosa non comprende
PDF del conto (milestone 6), riepilogo serata, report finale e CSV (milestone 7). Nessun metodo di pagamento,
resto o cassetto: il pagamento avviene fuori dal software.

## Vincoli
CLAUDE.md, SPEC, ARCHITECTURE. Importi in centesimi, totali calcolati solo dal server. Ogni endpoint con
controllo di ruolo e test di rifiuto. Testi dell'utente con `textContent`.

## Alternative considerate
| Strada | Vantaggi | Costi |
|---|---|---|
| A. Stornare sulle righe, il totale si calcola sempre da righe meno storni (scelta) | Una sola fonte di verità; storico intatto | Il totale si ricalcola a ogni lettura |
| B. Salvare un totale sul conto | Lettura veloce | Due fonti da tenere allineate |
| C. Cancellare o ridurre le righe | Semplice | Perde lo storico: contro la SPEC |

## Decisioni approvate
Ambito e API come da proposta: sconto dell'admin, chiusura con avviso non bloccante, riapertura solo con tavolo
libero, annullo con tutto stornato, banco con numero per giornata, archivio, pagine `/cashier/...`.

## Decisioni mie, da controllare
- Importi nelle API in centesimi; la pagina converte da euro e viceversa.
- Un conto si chiude solo da OPEN o BILL_REQUESTED. La chiusura non è bloccata dalle consegne: l'API risponde
  con il numero di schede ancora da consegnare e la pagina chiede conferma prima, usando lo stesso numero letto
  nel conto (`pendingTickets`).
- Storno: quantità da 1 alla quantità residua; motivo obbligatorio, fino a 200 caratteri; possibile solo su conti
  non chiusi. Se dopo lo storno lo sconto superasse righe più coperti, lo storno è rifiutato (409): l'admin
  riduce prima lo sconto. Lo stesso controllo vale per la riduzione dei coperti.
- Sconto: da 0 al totale di righe più coperti; solo su conti non chiusi; scritto nel registro.
- Riapertura: solo conti PAID con tavolo; il tavolo deve essere libero; azzera chiusura e riporta a OPEN.
  Una vendita al banco non si riapre.
- Vendita al banco: stesso formato di un ordine (`clientUuid`, righe); si blocca la riga del festival così le
  vendite si mettono in fila; ripetere lo stesso `clientUuid` restituisce la stessa vendita (200). Il numero è
  progressivo per festival e giornata (colonna `business_day`, indice unico).
- Fuso orario: `festpro.zone`, di partenza Europe/Rome; la giornata è l'ora locale meno 4 ore.
- Archivio: conti PAID e CANCELLED del festival attivo, per giornata di chiusura (di partenza quella di oggi),
  con totale calcolato al momento.
- Dashboard: `GET /api/cashier/bills` con i conti non chiusi del festival attivo (tavolo, stato, coperti, totale,
  schede da consegnare, ora dell'ultimo ordine), in tempo reale dal flusso `TABLES` e `TICKETS`.
- Esauriti: `PATCH /api/products/{id}/availability` è già nella tabella delle API di ARCHITECTURE; lo realizzo qui
  perché la SPEC lo assegna alla cassa.
- Il cameriere continua a vedere il conto solo se non è chiuso.

## Limiti noti
- L'archivio calcola il totale di ogni conto con più letture: va bene per le centinaia di conti di una giornata.
