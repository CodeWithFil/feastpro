# Milestone 2: configurazione del festival

## Obiettivo
Un admin prepara un festival da zero: nome e date, importo del coperto, formato del conto,
zone e tavoli, categorie e prodotti. Senza questa base i camerieri non hanno tavoli da aprire
né un menù da ordinare (milestone 3).

Fatto quando: i test sono verdi, `./mvnw verify` passa e un admin, dal browser, prepara un
festival completo e ne duplica tavoli e menù in uno nuovo.

## Cosa comprende
- Festival: nome, date, coperto in centesimi, intestazione del conto, formato carta.
  Uno solo è attivo; gli altri restano come storico e come sorgente per la duplicazione.
- Zone e tavoli: numero unico per festival, posti, creazione in blocco (da 1 a 60).
- Categorie e prodotti: nome, prezzo in centesimi, reparto (cucina o bar), ordine,
  disponibile sì o no, allergeni.
- Duplicazione di tavoli e menù da un festival precedente, alla creazione di quello nuovo.
- Tre pagine admin: festival, tavoli, menù. Manuale aggiornato.

## Cosa non comprende
- Anteprima del formato carta: arriva con il PDF (milestone 6). Ora si sceglie e si salva.
- Lettura di tavoli e menù da parte dei camerieri (`GET /api/tables`, `GET /api/menu`): milestone 3.
- Il pulsante «esaurito» della cassa (`PATCH /api/products/{id}/availability`): milestone 5.
- Più festival attivi insieme (fuori ambito v1).

## Vincoli
CLAUDE.md, SPEC e ARCHITECTURE. Importi sempre interi in centesimi. Schema solo con Flyway.
Ogni endpoint con controllo di ruolo e test di rifiuto: tutto sotto `/api/admin/**`, quindi ADMIN.
Errori in ProblemDetail. Nomi e testi inseriti dall'utente mostrati con `textContent`. Nessuna
risorsa esterna. Package `festival`, `tables`, `menu`, `stations` (per il reparto).

## Alternative considerate
| Strada | Vantaggi | Costi |
|---|---|---|
| A. Un'API admin per risorsa, tre pagine (scelta) | Semplice da provare e da proteggere; ogni pagina fa una cosa | Tre pagine da tenere coerenti |
| B. Una sola pagina «configurazione» a schede | Un solo punto d'ingresso | Pagina lunga, JavaScript più intricato |
| C. Importazione da file (CSV) del menù | Veloce con menù grandi | Formato da definire e da spiegare; non richiesto |

## Decisioni approvate
- Allergeni: elenco fisso dei 14 standard, si spuntano.
- Cancellazione: si può finché la voce non è stata usata da un ordine o da un conto; poi resta
  solo «non disponibile». Il blocco lo garantisce il database, non l'interfaccia.
- L'anteprima del formato carta slitta alla milestone 6.

## Decisioni mie, da controllare
- Il festival attivo è uno solo, garantito dal database. Il primo festival creato si attiva da
  solo; poi si attiva a mano con un pulsante, e il precedente si disattiva.
- Le pagine tavoli e menù lavorano sul festival attivo. Se non ce n'è uno, dicono di crearlo.
- Un festival si cancella solo se è vuoto (senza zone, tavoli, categorie). Non si cancella quello attivo.
- Una zona si cancella solo se non ha tavoli; una categoria solo se non ha prodotti.
- Creazione in blocco: tutto o niente. Se un numero esiste già, non si crea nulla e la risposta
  elenca i numeri in conflitto. Al massimo 200 tavoli per richiesta.
- Limiti: nome da 1 a 80 caratteri; posti da 1 a 99; prezzo da 0 a 1000 € (100000 centesimi);
  coperto da 0 a 100 € (10000 centesimi); intestazione fino a 200 caratteri; la data di fine
  non precede quella di inizio.
- Formati: ROLL_58, ROLL_80 (predefinito), A6, A5, A4, CUSTOM. Larghezza e altezza si
  salvano solo per CUSTOM: larghezza da 30 a 300 mm, altezza vuota (variabile) oppure da 50 a 1000 mm.
- Nomi unici dentro il loro contenitore: zone e categorie nel festival, prodotti nella categoria
  (senza distinguere maiuscole).
- Ordine: ogni voce ha un numero d'ordine; le nuove vanno in fondo, e due pulsanti su e giù
  scambiano la voce con la vicina.
- Duplicazione: copia zone, tavoli, categorie, prodotti e allergeni. I prezzi restano quelli
  vecchi, da rivedere a mano. Nome, date, coperto, intestazione e formato non si copiano.
  Tutti i prodotti copiati risultano disponibili.
- Il registro annota il cambio di un prezzo (vecchio e nuovo) e l'attivazione di un festival.
- L'admin scrive i prezzi in euro (`2,50`); il browser li converte in centesimi con calcoli sulle
  stringhe, senza numeri decimali.
- `Department` passa da `auth` a `stations`: ora serve anche ai prodotti.

## Limiti noti
- Attivare un altro festival con conti ancora aperti non è ancora controllato: lo si blocca
  quando esistono i conti (milestone 5).
- Si modifica solo il festival attivo dalle pagine; per correggerne uno vecchio non c'è una pagina.

## Lasciato a chi costruisce
Nomi delle classi, aspetto delle pagine (leggibili da 360 px), testo dei messaggi.
