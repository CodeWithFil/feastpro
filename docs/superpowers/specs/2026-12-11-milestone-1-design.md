# Milestone 1: utenti, ruoli, login

## Obiettivo
Oggi l'app risponde `401` a tutto. A fine milestone un admin entra, crea gli utenti, e ognuno
accede con il proprio ruolo. È la base su cui poggiano tavoli, ordini e cassa.

Fatto quando: i test di accesso negato sono verdi, `./mvnw verify` passa e il giro admin,
cameriere, disattivazione è stato provato a mano.

## Cosa comprende
- Login, uscita, durata della sessione di 12 ore.
- Quattro ruoli: WAITER, CASHIER, STATION (con reparto KITCHEN o BAR), ADMIN.
  ADMIN include CASHIER, che include WAITER. STATION sta a parte.
- Attesa dopo 5 errori consecutivi.
- Primo admin da variabile d'ambiente, con cambio password obbligato.
- Pagina e API admin per creare, disattivare, riattivare e reimpostare gli utenti.
- Registro di login, modifiche agli utenti e cambi password.
- Manuale aggiornato.

## Cosa non comprende
Festival, tavoli, menù, ordini, le pagine vere di cameriere, cassa e reparti (dopo il login c'è
una pagina provvisoria), consultazione del registro, HTTPS (milestone 7).

## Vincoli
Valgono CLAUDE.md, SPEC e ARCHITECTURE: sessione con cookie HttpOnly, Secure e SameSite=Strict
(Secure spento solo in `dev`), CSRF attivo, BCrypt, errori delle API in ProblemDetail, ogni
endpoint con controllo di ruolo e test di rifiuto, nessuna risorsa esterna.

## Alternative considerate
| Strada | Vantaggi | Costi |
|---|---|---|
| A. Login a modulo di Spring Security e sessione sul server (scelta) | Poco codice nostro, CSRF e cambio di sessione già gestiti | Il login non passa da `/api` |
| B. `POST /api/login` in JSON | Tutto sotto `/api` | Autenticazione e sessione da collegare a mano |
| C. JWT | Nessuna sessione sul server | Escluso da ARCHITECTURE |

## Decisioni approvate
- PIN e password li sceglie l'admin. Il cameriere ha un PIN di 6 cifre, gli altri una password.
- Password di almeno 8 caratteri.
- Il cambio obbligato vale solo per il primo admin.
- L'attesa si azzera anche al riavvio del server.

## Decisioni mie, da controllare
- Nome utente: da 3 a 32 caratteri tra lettere, cifre, punto, trattino e trattino basso;
  salvato in minuscolo, unico.
- Password di al massimo 72 byte, il limite di BCrypt.
- L'attesa si conta per nome utente e indirizzo, anche per nomi inesistenti. Un tentativo in
  anticipo è respinto senza controllare il codice e non allunga l'attesa.
- Messaggio unico per nome errato, codice errato e utente disattivato.
- La reimpostazione chiude le sessioni, come la disattivazione.
- Ruolo e reparto non si modificano: si crea un altro utente. Nessuna cancellazione.
- Un admin non può disattivare se stesso, così ne resta sempre uno attivo.
- A ogni richiesta il server rilegge l'utente: così disattivazione e reimpostazione valgono
  subito. Con 20 camerieri il costo è trascurabile.
- Le sessioni stanno in memoria: dopo un riavvio del server tutti rifanno il login.
- Dopo il cambio password si rientra con quella nuova.
- Se non esiste alcun admin e le variabili mancano, l'app parte e scrive un avviso nel log.
  Se la password nelle variabili è troppo corta, l'app non parte.

## Limite noto
Se l'unico admin dimentica la password, non c'è una procedura di recupero. Il manuale consiglia
di creare un secondo admin.

## Lasciato a chi costruisce
Nomi delle classi, aspetto delle pagine (leggibili da 360 px), testo dei messaggi.
