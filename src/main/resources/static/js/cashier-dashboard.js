const STATE_TEXT = { OPEN: 'occupato', BILL_REQUESTED: 'conto richiesto' };
const stale = document.getElementById('stale');
let loading = false;
let again = false;

function timeOf(iso) {
    return new Date(iso).toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
}

function rowCard(row) {
    const link = el('a', undefined, 'cashier-bill cashier-' + row.status.toLowerCase());
    link.href = '/cashier/bills/' + row.id;
    link.append(el('strong', 'Tavolo ' + row.tableNumber, 'where'), el('span', STATE_TEXT[row.status]),
        el('span', row.covers + ' coperti'), el('span', centsToEuros(row.totalCents) + ' €', 'amount'));
    if (row.pendingTickets > 0) {
        link.append(el('span', row.pendingTickets + (row.pendingTickets === 1 ? ' scheda da consegnare' : ' schede da consegnare')));
    }
    if (row.lastOrderAt) {
        link.append(el('span', 'ultimo ordine alle ' + timeOf(row.lastOrderAt), 'muted'));
    }
    return link;
}

async function load() {
    if (loading) {
        again = true;
        return;
    }
    loading = true;
    try {
        const rows = await apiFetch('/api/cashier/bills');
        document.getElementById('bills').replaceChildren(...(rows.length ? rows.map(rowCard)
            : [el('p', 'Nessun tavolo aperto.')]));
    } finally {
        loading = false;
        if (again) {
            again = false;
            run(load);
        }
    }
}

openStream({
    onState: connected => { stale.hidden = connected; },
    onChange: event => {
        if (event.reconnected || event.kind === 'TABLES' || event.kind === 'TICKETS') {
            run(load);
        }
    }
});
run(load);
