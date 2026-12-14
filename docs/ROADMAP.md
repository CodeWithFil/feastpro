# FestPro: setup e roadmap

## Skill (da GitHub)
1. Superpowers (obra/superpowers), metodo di lavoro. In Claude Code:
   `/plugin install superpowers@claude-plugins-official`
2. Spring Boot: https://github.com/rrezartprebreza/spring-boot-skills
   Copiare in `.claude/skills/` solo le skill utili di `skills/spring-boot-4/`
   (dati/JPA, sicurezza, test).

Sono skill di terzi: leggere ogni SKILL.md e gli eventuali script prima di installare.
Se una skill contraddice CLAUDE.md o questi documenti, vincono i documenti.

## Milestone
Ognuna finisce con test verdi, una prova manuale e un commit.

| # | Contenuto | Fatto quando |
|---|---|---|
| 0 | Scheletro, Docker Compose, Flyway, CI | `./mvnw verify` passa |
| 1 | Utenti, ruoli, login | test di accesso negato verdi |
| 2 | Configurazione: festival, tavoli, menù | un admin prepara un festival da zero |
| 3 | Telefono: tavoli, coperti, ordine, idempotenza | ordine inviato da un telefono vero |
| 4 | Cucina e bar: ticket per reparto, SSE, coda, pagine, consegnato (anche dal telefono) | ordine seguito da telefono a monitor |
| 5 | Cassa: dashboard, conto, chiusura, storni, archivio | giro completo senza PDF |
| 6 | Conto in PDF, formati carta, anteprima | PDF corretto in tutti i formati |
| 7 | Riepilogo serata, report finale, CSV, backup, HTTPS | criteri di accettazione tutti spuntati |
| 8 | Prova generale con camerieri, monitor e rete reale | nessun problema bloccante |
| 9 | Errori in console: riprodurli, spiegarli, correggerli | avvio e uso senza ERROR nei log |
| 10 | Interfaccia migliorata (telefono, cassa, reparti), testi in italiano | prova a vista su 360 px e su monitor |
| 11 | Distribuzione: PC in sagra (A) e istanza sul server dell'azienda (C), versione 1.0.0, consegna | installazione da pacchetto su una macchina pulita |

## Primo prompt per Claude Code
> Leggi CLAUDE.md e la cartella docs. Non scrivere ancora codice. Usa la skill di brainstorming
> per segnalarmi ambiguità o contraddizioni. Poi aggiorna i documenti e scrivi il piano
> della sola milestone 0.
