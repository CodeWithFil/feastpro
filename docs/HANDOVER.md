# FestPro: consegna

Per chi riceve il progetto: cosa c'è, cosa serve per usarlo e cosa resta da decidere.

## Cosa si consegna
- Il **repository** Git, con la storia dei commit e delle PR. Si parte da `README.md`, `docs/SPEC.md` (cosa fa) e
  `docs/ARCHITECTURE.md` (come è fatto).
- Il **pacchetto di installazione** `festpro-1.0.0.zip` con il suo `.sha256`. Si costruisce con `scripts/package.ps1`
  (esegue prima tutti i test). Contiene il jar, l'immagine Docker, i due file compose, gli script, `.env.example`,
  il manuale e la guida all'installazione.
- La documentazione: `docs/manual/index.html` (uso, in italiano), `docs/DEPLOY.md` (installazione A e C),
  `docs/REHEARSAL.md` (prova generale prima di un festival), `docs/ACCEPTANCE.md` (criteri di accettazione e prove).

## Cosa non si consegna
`.env`, certificati (`*.p12`), backup, log, la cartella `rehearsal/` con le credenziali di prova, password o PIN di
qualunque utente. Chi installa crea i propri valori partendo da `.env.example`.

## Cosa serve a chi lo vende
| Per | Serve |
|---|---|
| PC in sagra (A) | Windows con Java 21 e Docker Desktop, certificato HTTPS per un nome locale, router dedicato, UPS |
| Istanza sul server (C) | un server con Docker, un nome di sito per ogni festival, un proxy inverso con HTTPS, cron per i backup |
| Entrambi | un responsabile che conosca il manuale, e la prova generale fatta almeno una volta |

La procedura per ogni nuova sagra sul server sta in `docs/DEPLOY.md`: cartella, `.env`, avvio, proxy, backup.

## Come si lavora sul codice
- Java 21, Maven (`./mvnw verify` esegue tutti i test; servono Docker per Testcontainers).
- Schema solo con migrazioni Flyway; importi in centesimi; prezzi e totali calcolati dal server; ogni endpoint ha un
  controllo di ruolo e un test che verifica il rifiuto. Le regole complete sono in `CLAUDE.md`.
- Testi dell'interfaccia in italiano; codice, tabelle e commit in inglese.

## Da decidere prima di vendere
1. **Licenza e proprietà del codice.** Nel repository non c'è un file `LICENSE`: va scelto con l'azienda e messo per
   iscritto chi possiede cosa. Il progetto è stato riscritto da zero e non copia il sistema precedente.
2. **Licenze di terze parti.** Vedi `THIRD_PARTY_NOTICES.md`. In particolare MySQL Connector/J è GPL 2 con eccezione
   per il software libero: per un prodotto a codice chiuso serve verificarne le condizioni o una licenza commerciale.
3. **Fiscalità.** FestPro non è un registratore di cassa: il conto in PDF riporta «Documento non fiscale». Gli obblighi
   fiscali restano all'organizzatore del festival.
4. **Assistenza.** Chi risponde quando una sagra ha un problema di sera, e con quali tempi.

## Limiti noti
- Il logout non chiude subito i flussi in tempo reale già aperti (si chiudono al controllo successivo, entro 15 secondi).
- Suono, schermo intero e rotazione automatica delle schermate di reparto non sono provati a mano su ogni browser.
- Il backup pianificato su Windows gira solo con l'utente collegato e non fa copie fuori dal PC.
- I report leggono in memoria tutti i conti pagati: va bene per un festival, non per anni di dati.
- Gli script non sono coperti dai test automatici; il pacchetto è stato provato a mano su una cartella pulita.
- L'istanza sul server dipende da internet per tutti i dispositivi. Non c'è modalità senza rete.
