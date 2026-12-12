const list = document.getElementById('list');
const stale = document.getElementById('stale');
const undoBar = document.getElementById('undo-bar');
let loading = false;
let again = false;
let undoTimer = null;

function whereOf(ticket) {
    if (ticket.tableNumber != null) {
        return 'Tavolo ' + ticket.tableNumber;
    }
    return ticket.counterNumber != null ? 'Banco ' + ticket.counterNumber : 'Banco';
}

function cardOf(ticket) {
    const card = el('article', undefined, 'station-card');
    const time = new Date(ticket.createdAt).toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
    const head = el('header');
    head.append(el('strong', whereOf(ticket) + ' · ' + (ticket.department === 'KITCHEN' ? 'Cucina' : 'Bar'), 'where'),
        el('span', 'inviato alle ' + time, 'wait'));
    const lines = el('ul');
    for (const line of ticket.lines) {
        const item = el('li');
        const left = line.qty - line.voidedQty;
        if (left > 0) {
            item.append(el('span', left + ' × ' + line.name, 'item'));
        }
        if (line.voidedQty > 0) {
            item.append(el('s', line.voidedQty + ' × ' + line.name + ' (stornato)', 'voided'));
        }
        if (line.note) {
            item.append(el('span', line.note, 'note'));
        }
        lines.append(item);
    }
    card.append(head, lines, button('Consegnato', () => run(() => deliver(ticket))));
    return card;
}

async function load() {
    if (loading) {
        again = true;
        return;
    }
    loading = true;
    try {
        const queue = await apiFetch('/api/tickets/pending');
        list.replaceChildren(...(queue.tickets.length ? queue.tickets.map(cardOf)
            : [el('p', 'Non c’è niente da consegnare.')]));
    } finally {
        loading = false;
        if (again) {
            again = false;
            run(load);
        }
    }
}

async function deliver(ticket) {
    await apiFetch('/api/tickets/' + ticket.id + '/deliver', { method: 'POST' });
    undoBar.hidden = false;
    undoBar.dataset.ticket = String(ticket.id);
    clearTimeout(undoTimer);
    undoTimer = setTimeout(() => { undoBar.hidden = true; }, 10000);
    await load();
}

document.getElementById('undo-button').addEventListener('click', () => run(async () => {
    undoBar.hidden = true;
    await apiFetch('/api/tickets/' + undoBar.dataset.ticket + '/undo', { method: 'POST' });
    await load();
}));

openStream({
    onState: connected => { stale.hidden = connected; },
    onChange: event => {
        if (event.reconnected || event.kind === 'TICKETS') {
            run(load);
        }
    }
});
run(load);
