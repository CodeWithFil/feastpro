# Milestone 10: interface, design

## Intent
Staff use FestPro outdoors, in the evening, mostly one-handed on a phone (waiters) or at a PC (cash).
Today the pages are bare: a "Ciao" page after login, loose links, four equal buttons above the menu.
Goal: fewer taps, one place to find things, readable outdoors. No change to API, roles or data.

## Non-goals
Department screens (they work; the user asked to leave them), new features, new endpoints, any CDN,
framework or external font. Vanilla JS and own CSS stay.

## Approaches
1. Restyle only (CSS). Cheap, but does not fix the flow the user finds clumsy.
2. **Chosen:** shared layout pieces (Thymeleaf fragment for navigation + one theme in `app.css`) and
   targeted flow changes on waiter and cashier pages.
3. Single-page app. Rejected: rewrite, against the current architecture.

## Design (from the `frontend-design` plan; the user approved the list of changes)
- Identity: tickets. Table numbers are large numerals on notched "ticket" tiles; the accent is pine green,
  with amber reserved for "conto richiesto". System font stack, heavy weights, tabular numerals.
- Palette: paper `#f3f5f3`, ink `#14201b`, pine `#1f5e3b`, amber `#e0a100`, danger `#b3261e`; dark theme
  `#101412` / `#e8ece9` / `#4fb27d`. Contrast checked for outdoor use.
- Login lands on the user's own page: waiter -> `/waiter`, cashier -> `/cashier`, station -> its screen;
  only ADMIN sees the home page, now a plain menu of what to configure.
- Waiter: fixed bottom bar (Tavoli, Da consegnare, Esci). No "Indietro", no "Aggiorna".
  Bill page: menu categories as scrolling tabs, "Chiedi il conto" stays visible, rare actions
  (more covers, move, cancel) inside "Altro".
- Cashier: top bar (Conti, Banco, Archivio, Riepilogo, Esauriti, Esci).
- Admin: same top bar style with Festival, Tavoli, Menù, Utenti, Report, plus links to cash and phone views.
- 360 px first; touch targets at least 3 rem; focus rings kept; dark theme follows the system.

## Tests
Role redirect from `/`; each page type carries its navigation (`data-nav`); the bill page has the
"Altro" menu and category tabs; existing page tests stay green. Visual check at 360 px and desktop in the
browser pane.
