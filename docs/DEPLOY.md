# FestPro: installazione

Due modi di usare FestPro. Il codice è lo stesso; cambia dove gira il server.

| | A: PC in sagra | C: server dell'azienda |
|---|---|---|
| Dove gira | il PC di cassa, nella rete della sagra | un server, una istanza per festival |
| Internet durante il festival | non serve | serve a tutti i dispositivi (meglio una connessione di scorta) |
| HTTPS | certificato sul PC (profilo `prod`) | il proxy inverso tiene il certificato (profilo `hosted`) |
| Database | MySQL in Docker sul PC | MySQL in Docker accanto all'app, non raggiungibile da fuori |
| Avvio | `scripts/start.ps1` | `docker compose -f compose.hosted.yaml up -d --build` |
| Backup | `scripts/backup.ps1` ogni 15 minuti | `scripts/backup.sh` ogni 15 minuti (cron) |

Il pacchetto `festpro-1.0.0.zip` contiene tutto quello che serve, compreso il manuale d'uso in `docs/manual/index.html`.
Prima di usarlo controlla l'impronta: `festpro-1.0.0.zip.sha256`.

## A. PC in sagra (Windows)
Vedi il manuale, sezioni «Preparazione», «Avvio in produzione e HTTPS» e «Backup e ripristino». In breve:
Java 21 e Docker Desktop installati, `.env` copiato da `.env.example` e compilato, certificato PKCS12 indicato in `.env`,
poi `scripts/start.ps1`. La prova generale è in `docs/REHEARSAL.md`.

## C. Istanza sul server (Linux o Windows con Docker)
Serve Docker con il plugin Compose. Java non serve: sta nell'immagine.

1. **Cartella e configurazione.** Una cartella per festival, per esempio `/srv/festpro/sagra-rossi`. Decomprimi il pacchetto,
   copia `.env.example` in `.env` e compila:
   - `FESTPRO_DB_PASSWORD`: una password lunga e casuale, diversa per ogni istanza.
   - `FESTPRO_ADMIN_USERNAME` e `FESTPRO_ADMIN_PASSWORD`: il primo responsabile, usati solo finché non ne esiste uno.
     Al primo accesso il programma chiede di cambiare la password.
   - `COMPOSE_PROJECT_NAME`: un nome diverso per ogni istanza (per esempio `festpro-rossi`).
   - `FESTPRO_HTTP_PORT`: una porta locale libera, diversa per ogni istanza (8081, 8082...).
2. **Avvio.** `docker compose -f compose.hosted.yaml up -d --build`. Si vede lo stato con `docker compose -f compose.hosted.yaml ps`
   e i messaggi con `docker compose -f compose.hosted.yaml logs -f app`.
3. **Proxy inverso con HTTPS.** Il proxy sta sul server, ha il certificato e inoltra a `127.0.0.1:<FESTPRO_HTTP_PORT>`. Deve:
   - passare `X-Forwarded-For` e `X-Forwarded-Proto` (senza, tutti i telefoni sembrano lo stesso dispositivo e cinque PIN
     sbagliati di uno rallentano tutti);
   - non tenere in memoria le risposte di `/api/stream`: l'app manda già `X-Accel-Buffering: no`, ma con altri proxy
     va spento il buffer a mano;
   - non chiudere le connessioni lunghe (eventi in tempo reale): timeout di lettura di almeno un'ora.

   Esempio con Caddy (il certificato lo prende e lo rinnova da solo):
   ```
   sagra-rossi.example.org {
       reverse_proxy 127.0.0.1:8081 {
           flush_interval -1
       }
   }
   ```
   Esempio con nginx:
   ```
   location / {
       proxy_pass http://127.0.0.1:8081;
       proxy_set_header Host $host;
       proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
       proxy_set_header X-Forwarded-Proto $scheme;
       proxy_http_version 1.1;
       proxy_buffering off;
       proxy_read_timeout 3700s;
   }
   ```
4. **Firewall.** Aperte solo le porte 80 e 443 del proxy. La porta dell'app e quella di MySQL non escono dal server.
5. **Backup.** `scripts/backup.sh` ogni 15 minuti con cron, per esempio
   `*/15 * * * * cd /srv/festpro/sagra-rossi && ./scripts/backup.sh`. I file stanno in `backups/`:
   copiali ogni giorno fuori dal server. Il ripristino è `scripts/restore.sh backups/<file>` e chiede conferma.
   Prova un ripristino prima del festival.

### Aggiornare a una nuova versione
Fai un backup, ferma, sostituisci `festpro.jar` con quello nuovo, poi `docker compose -f compose.hosted.yaml up -d --build`.
Le migrazioni del database partono da sole. Se qualcosa va storto, rimetti il jar vecchio e ripristina il backup.

### Più sagre sullo stesso server
Una cartella, un `.env`, un `COMPOSE_PROJECT_NAME`, una `FESTPRO_HTTP_PORT` e un nome di sito nel proxy per ciascuna.
Le istanze non condividono database né dati.

### Sicurezza dell'istanza online
- Solo il proxy è raggiungibile da fuori. Il database non ha porte pubblicate.
- Cookie di sessione `Secure`, `HttpOnly`, `SameSite=Strict`; sessione di 12 ore dal login.
- Dopo 5 PIN sbagliati si può provare una volta ogni 5 secondi, per utente e dispositivo.
- Aggiorna spesso il sistema operativo e le immagini Docker, e tieni i backup fuori dal server.
- Nessun dato di pagamento passa dal programma e il conto non ha valore fiscale.

### Se la rete della sagra cade
Con l'istanza online i telefoni e i monitor ne hanno bisogno: senza internet le bozze restano sul telefono ma non si
inviano. Tieni una connessione di scorta (per esempio un router 4G) e provala prima del festival.
