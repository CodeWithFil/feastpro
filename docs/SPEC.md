# FestPro: specifica funzionale

## Obiettivo
Gestire tavoli, ordini e conti in un festival locale (provincia di Perugia),
con telefoni per i camerieri e un computer alla cassa, anche senza internet.

## Ruoli
| Ruolo | Dispositivo | Può fare |
|---|---|---|
| WAITER (cameriere) | telefono | vedere tavoli, aprirli, ordinare |
| CASHIER (cassa) | computer | tutto il cameriere, chiudere i conti, generare il PDF, segnare esauriti |
| STATION (cucina o bar) | PC Windows o monitor | vedere la coda del proprio reparto, segnare "consegnato" |
| ADMIN (responsabile) | computer | tutto, più configurazione e utenti |

## Accesso
- Nessuna pagina e nessuna API utilizzabile senza login (tranne il login).
- Cameriere: nome utente + PIN di 6 cifre.
- Cassa, admin e postazioni: nome utente + password. La postazione è legata a un reparto.
- I tentativi errati non bloccano l'utente. Dopo 5 errori consecutivi si può fare un tentativo
  ogni 5 secondi; il conteggio si azzera con un accesso riuscito.
- L'admin crea, disattiva e reimposta gli utenti. La disattivazione chiude subito le sessioni.
- La sessione dura un turno: 12 ore dal login, non di inattività.
- Tutti usano il browser: non si installa nulla su telefoni e PC dei reparti.

## Telefono (cameriere)
1. **Mappa tavoli**: griglia con numero e stato (libero, occupato, in conto), raggruppata per zona.
2. **Apertura tavolo**: numero di coperti (posti occupati). I coperti si correggono finché il
   conto non è chiuso: il cameriere può solo aumentarli, ridurli spetta alla cassa.
   Un tavolo aperto per errore: se non ci sono ordini lo annulla il cameriere; altrimenti la
   cassa storna le righe e annulla il conto.
3. **Ordine**: menù per categorie, quantità, nota per riga, riepilogo, invio con conferma.
4. **Aggiunte**: più ordini sullo stesso tavolo, finché il conto non è chiuso.
5. **Spostamento** di un conto su un tavolo libero.
6. Prodotti esauriti visibili ma non ordinabili.
7. **Conto**: il cameriere lo vede (solo se non è chiuso) e può segnalare alla cassa che il
   tavolo lo richiede. Dopo la richiesta si può ancora ordinare: il conto torna "aperto".
8. Un ordine inviato non è modificabile dal cameriere: storni solo dalla cassa, con motivo.
9. Se la rete cade, la bozza resta sul telefono e l'invio si può ripetere senza creare doppioni.
   Fino alla conferma del server l'ordine è mostrato come NON inviato.
   La bozza è salvata nel browser; senza rete però la pagina non si può ricaricare.
10. **Da consegnare**: elenco delle schede non ancora consegnate, comprese quelle di conti già
    pagati, con il pulsante "consegnato".

Regole di v1 per il telefono:
- I coperti vanno da 1 al numero di posti del tavolo.
- Un ordine ha da 1 a 100 righe, con quantità da 1 a 99 e una nota fino a 200 caratteri. Se un
  prodotto è esaurito, l'ordine non parte: nessuna riga viene salvata.
- Un conto con ordini non si annulla dal telefono: serve lo storno della cassa.
- Dopo un invio senza risposta la bozza resta "non inviata" e non si può modificare: "Riprova"
  rimanda lo stesso invio, che il server riconosce. Per cambiarla bisogna scartarla.
- Nome e prezzo di ogni riga si fissano all'invio; il totale lo calcola il server.

Usabilità: una mano, schermo da 360 px in su, pulsanti grandi, leggibile all'aperto.

## Schermate cucina e bar
- Una pagina web per reparto, a schermo intero, aggiornata in tempo reale.
- All'invio, l'ordine viene diviso per reparto: la cucina vede solo i piatti, il bar solo le bevande.
- Ogni scheda mostra: numero del tavolo (o "Banco" con il suo numero, es. "Banco 12"),
  ora di invio, minuti di attesa, cameriere, righe con quantità e note.
- I reparti sono fissi: cucina e bar. Una postazione vede e consegna solo le schede del proprio.
- **Priorità**: strettamente in ordine di arrivo al server. Il più vecchio è il primo.
- **Più pagine**: il numero di schede per pagina si adatta allo schermo. La pagina 1 contiene
  sempre i più vecchi; indicatore "pagina x di y" e numero totale in attesa; frecce e, a scelta,
  rotazione automatica. Un ordine troppo lungo continua, non viene tagliato.
- Un'aggiunta allo stesso tavolo è una nuova scheda, in fondo alla coda.
- **Consegnato**: la scheda sparisce dalla coda del reparto. Si segna dalla postazione o dal
  telefono del cameriere. Annullabile se premuto per sbaglio (torna al suo posto).
- Le quantità stornate in cassa restano sulla scheda, barrate. Se è tutto stornato, la scheda
  sparisce dalla coda.
- Se la connessione cade, avviso ben visibile: la coda a schermo potrebbe non essere aggiornata.
- Segnale visivo (e sonoro, disattivabile) per un nuovo ordine.

Regole di v1 per le schermate di reparto:
- L'indirizzo è `/station/kitchen` o `/station/bar`; la postazione apre solo il proprio reparto.
- Una scheda mostra al massimo qualche riga: un ordine lungo continua sulla scheda seguente
  («segue», poi «continua»). Se una scheda non basta, scorre: nessun testo viene tagliato.
- La rotazione automatica parte spenta e cambia pagina ogni 10 secondi; la scelta resta nel browser,
  come quella del suono.
- Dopo «Consegnato» compare per 10 secondi il pulsante «Annulla»; l'annullo resta possibile anche dopo
  dalle API, ma la schermata non lo mostra più.
- La prima lettura della coda non suona: suonano solo le schede nuove arrivate dopo.

## Ciclo di vita
1. Ordine inviato: compare nei reparti e nel conto del tavolo.
2. Consegnato: sparisce dai reparti, **resta nel conto**.
3. Conto pagato: archiviato, sparisce dalle viste operative, il tavolo torna libero.
4. Gli ordini archiviati non si cancellano: servono per il report finale.

Pagare non segna nulla come consegnato: le schede restano in coda finché non vengono
consegnate. Chiudendo un conto con consegne in sospeso, la cassa riceve un avviso.

## Computer di cassa
- **Dashboard**: tavoli aperti, ordini in arrivo e conti richiesti, senza ricaricare.
- **Conto**: numero del tavolo, righe, coperto, totale. Si consulta a schermo per il pagamento.
  Storno con motivo, anche di una parte della quantità (es. 1 di 3); sconto solo ADMIN,
  come importo in euro.
- **Chiusura conto**: "Segna come pagato" libera il tavolo. Il pagamento avviene fuori dal
  software: nessun metodo di pagamento, POS, resto o cassetto.
- **Riapertura**: un conto segnato pagato per errore lo riapre solo l'ADMIN, se il tavolo è
  libero; l'operazione è registrata.
- **Vendita al banco**: ordine senza tavolo e senza coperto, chiuso subito, con un numero
  progressivo per giornata.
- **Archivio**: conti pagati consultabili in sola lettura.
- **Riepilogo serata**: quantità per prodotto, totale dei conti chiusi, storni; export CSV.
  È un riepilogo organizzativo, non contabile.
- **Report finale del festival** (ADMIN): quantità vendute per prodotto, per reparto e per
  giornata, totale dei conti pagati, storni; export CSV. Esclude le righe stornate dalle vendite.
  La giornata finisce alle 04:00, così gli ordini dopo mezzanotte restano nella serata.
- **Nei riepiloghi e nei report** righe, coperti e sconti sono voci separate:
  totale = righe + coperti − sconti. Le quantità si assegnano alla giornata dell'ordine, gli
  incassi alla giornata di chiusura del conto: i due totali giornalieri possono differire.

Regole di v1 per la cassa:
- Chiudere un conto con schede non consegnate non è bloccato: la cassa riceve un avviso e le schede
  restano in coda.
- Lo storno chiede un motivo (fino a 200 caratteri) e non si fa se lo sconto supererebbe il totale.
- Lo sconto va da 0 al totale di righe e coperti. Un conto si annulla dalla cassa solo se ogni riga
  è stornata.
- La riapertura vale solo per i conti con tavolo, e solo se il tavolo è libero.
- L'archivio mostra pagati e annullati di una giornata (04:00-04:00), oggi per impostazione.

Regole di v1 per riepiloghi e report:
- Contano solo i conti pagati. Le quantità sono quelle delle righe al netto degli storni, al prezzo
  fissato all'invio, e vanno alla giornata dell'ordine; gli incassi vanno alla giornata di chiusura del conto.
- Gli storni sono elencati per la giornata in cui sono stati fatti, anche se il conto non è pagato.
- Il riepilogo serata è per il festival attivo e per una giornata a scelta (oggi per impostazione); il report
  finale per un festival a scelta.
- Il CSV usa `;` come separatore, la virgola decimale, UTF-8 con BOM e, davanti a testi che iniziano con
  `=`, `+`, `-` o `@`, un apice, perché il foglio di calcolo non li legga come formule.

## Conto in PDF (stampa simulata)
- Solo su richiesta, dalla cassa. Mai automatico.
- Contiene: nome del festival, **numero del tavolo** in grande (oppure "Banco"), data e ora,
  righe con quantità e prezzo, coperto, sconti, totale, dicitura "Documento non fiscale".
- Il PDF si apre nel browser; si può rigenerare quante volte serve.
- Un conto modificato dopo la generazione va rigenerato.
- Formato scelto in configurazione, con anteprima:

| Formato | Larghezza x altezza | Comportamento |
|---|---|---|
| Rotolo 58 mm | 58 mm x variabile | una pagina, altezza in base al contenuto |
| Rotolo 80 mm (predefinito) | 80 mm x variabile | come sopra |
| A6, A5, A4 | misure standard | più pagine se serve |
| Personalizzato | in millimetri | altezza fissa o variabile |

- Margini e dimensione del testo si adattano al formato. Nessun testo tagliato o sovrapposto.
- Su più pagine: numero del tavolo su ogni pagina, "pagina x di y", totale alla fine.

Regole di v1 per il PDF:
- Il PDF mostra solo le quantità non stornate, con data e ora della generazione.
- Si genera anche per conti pagati, annullati e per le vendite al banco.
- L'anteprima (ADMIN) usa il formato salvato e un conto di prova di 40 righe.
- Un errore nella generazione risponde con un avviso e non cambia il conto.

## Configurazione (ADMIN)
- Festival (nome, date, intestazione del conto, importo del coperto). Il festival attivo è uno
  solo: tavoli e menù si preparano su quello. Il primo festival creato è già attivo.
- Zone e tavoli: numero unico per festival (da 1 a 9999), posti da 1 a 99; creazione in blocco
  (es. da 1 a 60, al massimo 200 per volta, tutto o niente).
- Categorie e prodotti: nome, prezzo (da 0 a 1000 euro), reparto (cucina, bar), ordine,
  disponibile sì/no, allergeni. Gli allergeni sono l'elenco fisso dei 14 da dichiarare per
  legge; non si aggiungono voci libere.
- Cancellazione: una zona, una categoria o un prodotto si elimina solo finché non è usato. Lo
  garantisce il database. Un prodotto già ordinato resta nei conti: si segna "non disponibile".
  Un festival con tavoli o menù non si elimina, e nemmeno quello attivo.
- Duplicazione di menù e tavoli da un festival precedente, alla creazione del nuovo festival:
  zone, tavoli, categorie, prodotti e allergeni; i prodotti ripartono "disponibili". Nome, date,
  coperto, intestazione e formato del conto non si copiano.
- Formato carta del conto.
- Utenti.

## Fuori ambito v1
Qualsiasi aspetto fiscale (a carico dell'organizzatore), pagamenti integrati, stampanti
fisiche, comande stampate, software desktop, ordini dal cliente via QR, magazzino a quantità, più festival
in contemporanea, app native.

## Criteri di accettazione
- [ ] Un utente non autenticato non legge né scrive nulla.
- [ ] Un cameriere non raggiunge funzioni di cassa o admin, nemmeno chiamando l'URL.
- [ ] Un ordine inviato compare in cassa entro 2 secondi in rete locale.
- [ ] Lo stesso invio ripetuto crea un solo ordine.
- [ ] Due camerieri che aprono lo stesso tavolo non creano due conti.
- [ ] Un ordine misto compare in cucina e al bar, ciascuno con le sole righe proprie.
- [ ] La coda rispetta l'ordine di arrivo, anche su più pagine e dopo un ricaricamento.
- [ ] "Consegnato" toglie la scheda dal reparto ma non dal conto.
- [ ] Il report finale coincide con i conti pagati: righe + coperti − sconti.
- [ ] Il PDF è corretto in tutti i formati, anche con 40 righe, nomi lunghi, note, accenti ed euro.
- [ ] Un errore nella generazione del PDF non modifica il conto.
- [ ] Cambiare un prezzo non altera i conti già registrati.
- [ ] Tutto funziona con il router scollegato da internet.
- [ ] Prova di carico: 20 camerieri e 60 tavoli senza errori.

## Decisioni confermate
- Due modi di installarlo: un PC in sagra che funziona senza internet (A) e una istanza per festival sul server
  dell'azienda (C). Un'unica istanza per tutti i festival (più clienti insieme) resta fuori.
- "Consegnato" lo segnano la postazione o il cameriere, ed è annullabile.
- Un conto pagato prima della consegna lascia l'ordine in coda nel reparto.
- Nel report la giornata finisce alle 04:00.

## Ipotesi v1 (non bloccanti)
- Al tavolo si paga alla fine; al banco subito.
- Le schermate di reparto si adattano a qualsiasi risoluzione; più monitor dello stesso
  reparto mostrano la stessa coda.
- La stampante fisica si sceglierà più avanti.
