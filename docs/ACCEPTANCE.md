# FestPro: criteri di accettazione

Ogni criterio di `docs/SPEC.md` con il controllo che lo verifica. I test girano con `./mvnw verify`
(serve Docker acceso). Le prove manuali vanno rifatte nella prova generale di prima del festival.

| # | Criterio | Come si verifica |
|---|---|---|
| 1 | Un utente non autenticato non legge né scrive nulla. | `AnonymousAccessTest.anonymousApi_returns401` e `anonymousPage_redirectsToLogin`; ogni endpoint ha inoltre il suo test di rifiuto (`*_anonymous_returns401`). |
| 2 | Un cameriere non raggiunge funzioni di cassa o admin, nemmeno chiamando l'URL. | `CloseBillTest.close_waiterStationAnonymous_areRefused`, `VoidTest.void_waiterStationAnonymous_areRefused`, `PdfEndpointTest.pdf_waiterStationAnonymous_areRefused`, `ReportFestivalTest.festival_adminOnly_cashierWaiterStationAnonymous_refused`, `ReportPageTest` (pagine di cassa e admin) e i test di rifiuto dei singoli endpoint admin. |
| 3 | Un ordine inviato compare in cassa entro 2 secondi in rete locale. | `OrderReachesCashierTest.submittedOrder_reachesTheCashierStreamWithinTwoSeconds` misura il tempo fra l'invio e l'evento sul flusso della cassa (database vero, commit compreso). Prova manuale: telefono sul Wi-Fi, cassa aperta, ordine di prova (da rifare con la rete vera). |
| 4 | Lo stesso invio ripetuto crea un solo ordine. | `OrderTest.submit_sameUuidTwice_returnsSameOrderWith200`, `OrderConcurrencyTest.submit_concurrentSameUuid_createsOneOrder`, `LoadTest` (invio ripetuto nel carico). |
| 5 | Due camerieri che aprono lo stesso tavolo non creano due conti. | `BillConcurrencyTest.open_concurrentlySameTable_createsOneBill`; `LoadTest` controlla che nessun tavolo abbia due conti aperti. |
| 6 | Un ordine misto compare in cucina e al bar, ciascuno con le sole righe proprie. | `OrderTest.submit_mixedOrder_createsOneTicketPerDepartment`, `StationQueueTest.queue_showsOnlyOwnDepartmentLines`. |
| 7 | La coda rispetta l'ordine di arrivo, anche su più pagine e dopo un ricaricamento. | `StationQueueTest.queue_ordersByArrival_addendumGoesLast` e `queue_afterDeliverUndo_ticketReturnsToItsPlace` (la coda viene sempre riletta dal server). Le pagine e la rotazione sono sul client: prova manuale su un monitor con più schede di una pagina (da rifare nella prova generale). |
| 8 | «Consegnato» toglie la scheda dal reparto ma non dal conto. | `DeliveryTest.deliver_removesFromQueueButNotFromBill`. |
| 9 | Il report finale coincide con i conti pagati: righe + coperti − sconti. | `ReportFestivalTest.festival_totalsEqualSumOfPaidBillViews` confronta il report con i conti letti dall'API. |
| 10 | Il PDF è corretto in tutti i formati, anche con 40 righe, nomi lunghi, note, accenti ed euro. | `PdfBillRendererTest.allFormats_produceValidPdf`, `a6_fortyLines_splitsAcrossPages_withTableOnEveryPage`, `roll_isOnePageWithContentHeight`, `PdfEndpointTest.preview_admin_ok_fortyLinesInConfiguredFormat`. |
| 11 | Un errore nella generazione del PDF non modifica il conto. | `PdfFailureTest.rendererFailure_returns500AndLeavesTheBillAsItWas`. |
| 12 | Cambiare un prezzo non altera i conti già registrati. | `OrderTest.submit_snapshotsNameAndPrice_priceChangeDoesNotAlterBill`. |
| 13 | Tutto funziona con il router scollegato da internet. | `NoExternalResourcesTest` (nessun URL esterno in pagine, script, fogli di stile e manuale; font nel jar). Prova manuale: staccare il cavo internet del router e fare un ordine da un telefono (da rifare nella prova generale). |
| 14 | Prova di carico: 20 camerieri e 60 tavoli senza errori. | `LoadTest.twentyWaiters_sixtyTables_noErrors`: 20 thread, 60 tavoli, 120 ordini misti, un invio ripetuto per tavolo; nessun errore, nessun doppione, schede coerenti. Verifica a livello di servizi: la prova con telefoni veri resta alla prova generale. |

## Prova generale

Le prove manuali elencate sotto si fanno con `docs/REHEARSAL.md`. Gli script `rehearsal-load.ps1` (carico via
HTTPS con 20 camerieri e tempo dall'ordine alla cassa) e `check-network.ps1` (indirizzo, porta, certificato,
firewall) sono provati a mano su un database temporaneo; non girano nella CI.

## Cosa non è coperto da un test automatico

- Telefoni, monitor, suono e schermo intero reali: prova generale (milestone 8).
- Rete Wi-Fi del festival e router scollegato: prova manuale.
- Backup e ripristino: provati a mano su un database temporaneo (stesso numero di righe prima e dopo,
  errore pulito a database spento, conservazione dei file). Da ripetere sul PC di cassa prima del festival.
- HTTPS: provato a mano con un certificato autofirmato (risposta `401` su HTTPS, `400` su HTTP semplice, cookie
  `Secure`, log su file, rifiuto di partire senza certificato). Il certificato vero si prova sul PC di cassa.
