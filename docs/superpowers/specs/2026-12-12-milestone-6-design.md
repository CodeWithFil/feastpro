# Milestone 6: conto in PDF, formati carta, anteprima

## Intent
La cassa deve poter generare il conto di un tavolo (o di un banco) come PDF, nel formato carta scelto
dall'admin, e aprirlo nel browser. È la stampa simulata: nessuna stampante fisica. Chi configura il
festival deve poter vedere in anteprima come viene il conto nel formato scelto.

## Goals
- Un PDF corretto in tutti i formati (rotolo 58 e 80, A6, A5, A4, personalizzato), anche con 40 righe,
  nomi lunghi, note, accenti ed euro.
- Il PDF non cambia mai il conto, e un errore nella generazione lascia il conto com'è.
- Anteprima nella pagina del festival, con un conto di prova.

## Non-goals
Stampanti fisiche, PDF salvato o archiviato, invio automatico, funzioni fiscali (il PDF dice
«Documento non fiscale»), anteprima di valori non ancora salvati.

## Constraints
CLAUDE.md e docs/SPEC.md. In particolare: nessuna risorsa da CDN (il font va nel repository), importi in
centesimi, totali calcolati solo dal server, ruolo e test di rifiuto su ogni endpoint, libreria
`io.github.openhtmltopdf` (non `com.openhtmltopdf`), template XHTML con CSS 2.1 (niente flexbox o grid).

## Approaches
1. **Thymeleaf XHTML + openhtmltopdf** (scelta). È quanto prevede ARCHITECTURE.md: il layout è CSS,
   i testi lunghi vanno a capo da soli e le pagine si spezzano senza codice nostro.
2. PDFBox puro, con le righe posizionate a mano: controllo totale, ma a capo, più pagine e testi
   lunghi diventano codice nostro da provare. Scartato.
3. Pagina HTML da stampare dal browser: non è un PDF e non rispetta i formati. Scartato.

## Design
- Package `printing`. `BillRenderer` (interfaccia, `byte[] render(BillDocument)`), `PdfBillRenderer`
  (v1). Una stampante fisica sarà un'altra implementazione, senza toccare ordini e conti.
- `BillDocument` è un modello neutro: festival, intestazione, tavolo o banco, ora, righe, coperti, sconto,
  totale. Si costruisce da `BillView` e dal festival del conto, mai dal client. Le righe stornate non
  compaiono: il conto è ciò che il cliente paga, con la quantità rimasta.
- `PaperSpec` e `PaperLayout`: larghezza e altezza in mm per formato (58 e 80 con altezza variabile;
  A6 105x148, A5 148x210, A4 210x297; personalizzato in millimetri, altezza vuota = variabile), margini e
  dimensione del testo in base alla larghezza. La misura della pagina esce da `@page`.
- Altezza variabile: un primo passaggio misura il contenuto, il secondo genera una sola pagina di
  quell'altezza. Altezza fissa: più pagine se serve; su ogni pagina il numero del tavolo e «pagina x di y»;
  il totale solo alla fine.
- Font DejaVu Sans (regolare e grassetto) incorporato, scaricato una volta da un sito pubblico e messo in
  `src/main/resources/fonts/` con la sua licenza. Nomi, note e intestazione con escape nel template.
- `GET /api/bills/{id}/pdf` (CASHIER e ADMIN), anche per conti già pagati e annullati, `inline`,
  `application/pdf`, `Cache-Control: no-store`. 404 se il conto non c'è.
- `GET /api/admin/festivals/{id}/paper-preview` (ADMIN): conto di prova di 40 righe, con nomi lunghi,
  note, accenti ed euro, nel formato salvato del festival.
- Errore di generazione: risposta ProblemDetail 500 «Non riesco a generare il PDF», il conto non
  cambia (la generazione è di sola lettura, fuori da ogni scrittura).
- Pagine: «Conto PDF» nella pagina del conto della cassa; «Anteprima» su ogni festival.
- Data e ora del PDF: quelle della generazione, nel fuso `festpro.zone`.

## Left to the builder
Come misurare l'altezza del contenuto nel primo passaggio; i margini e i corpi esatti per formato (devono
restare leggibili e senza testo tagliato o sovrapposto, 58 mm compreso).
