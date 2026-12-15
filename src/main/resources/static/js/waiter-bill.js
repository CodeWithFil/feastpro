const billId = Number(document.querySelector('main').dataset.billId);
const DEPARTMENT_NAMES = { KITCHEN: 'cucina', BAR: 'bar' };
const ALLERGENS = {
    GLUTEN: 'glutine', CRUSTACEANS: 'crostacei', EGGS: 'uova', FISH: 'pesce', PEANUTS: 'arachidi',
    SOYBEANS: 'soia', MILK: 'latte', TREE_NUTS: 'frutta a guscio', CELERY: 'sedano', MUSTARD: 'senape',
    SESAME: 'sesamo', SULPHITES: 'solfiti', LUPIN: 'lupini', MOLLUSCS: 'molluschi'
};
const draftKey = 'festpro.draft.' + billId;
const STATE_TEXT = { OPEN: 'Tavolo aperto', BILL_REQUESTED: 'Conto richiesto alla cassa' };

let bill = null;
let menu = [];
let draft = loadDraft();

function loadDraft() {
    try {
        const saved = JSON.parse(localStorage.getItem(draftKey));
        if (saved && saved.uuid && saved.lines) {
            return saved;
        }
    } catch (error) {
        // a damaged draft is the same as none
    }
    return { uuid: newUuid(), lines: {}, uncertain: false };
}

function saveDraft() {
    if (Object.keys(draft.lines).length === 0 && !draft.uncertain) {
        localStorage.removeItem(draftKey);
    } else {
        localStorage.setItem(draftKey, JSON.stringify(draft));
    }
}

function draftCount() {
    return Object.values(draft.lines).reduce((sum, line) => sum + line.qty, 0);
}

function changeQty(product, delta) {
    if (draft.uncertain) {
        return;
    }
    const current = draft.lines[product.id] || { qty: 0, note: '' };
    const qty = Math.max(0, Math.min(99, current.qty + delta));
    if (qty === 0) {
        delete draft.lines[product.id];
    } else {
        draft.lines[product.id] = { qty, note: current.note };
    }
    saveDraft();
    renderMenu();
}

function productRow(product) {
    const line = draft.lines[product.id];
    const row = el('div', undefined, 'product' + (product.available ? '' : ' crossed'));
    const info = el('div');
    info.appendChild(el('strong', product.name));
    info.appendChild(el('span', ' ' + centsToEuros(product.priceCents) + ' €'));
    if (product.allergens.length) {
        info.appendChild(el('div', 'Allergeni: ' + product.allergens.map(a => ALLERGENS[a]).join(', '), 'small'));
    }
    row.appendChild(info);
    if (!product.available) {
        row.appendChild(el('span', 'Esaurito'));
        return row;
    }
    const controls = el('div', undefined, 'qty');
    controls.appendChild(button('−', () => changeQty(product, -1), true));
    controls.appendChild(el('span', String(line ? line.qty : 0), 'qty-value'));
    controls.appendChild(button('+', () => changeQty(product, 1)));
    row.appendChild(controls);
    if (line) {
        const note = document.createElement('input');
        note.placeholder = 'Nota (facoltativa)';
        note.maxLength = 200;
        note.value = line.note;
        note.disabled = draft.uncertain;
        note.setAttribute('aria-label', 'Nota per ' + product.name);
        note.addEventListener('input', () => {
            line.note = note.value;
            saveDraft();
        });
        row.appendChild(note);
    }
    return row;
}

function renderMenu() {
    document.getElementById('categories').replaceChildren(...menu.map(category => {
        const chip = el('a', category.name);
        chip.href = '#category-' + category.id;
        return chip;
    }));
    document.getElementById('menu').replaceChildren(...menu.map(category => {
        const section = el('section', undefined, 'card');
        section.id = 'category-' + category.id;
        section.appendChild(el('h3', category.name));
        section.replaceChildren(section.firstChild, ...category.products.map(productRow));
        return section;
    }));
    const count = draftCount();
    const state = document.getElementById('draft-state');
    if (draft.uncertain) {
        state.textContent = 'NON inviato: il server non ha confermato. Premi "Riprova": non si crea un doppione. '
            + 'Oppure scarta la bozza dopo aver controllato qui sopra.';
        state.className = 'notice error';
        state.hidden = false;
    } else if (count > 0) {
        state.textContent = 'Bozza salvata su questo telefono: ' + count + (count === 1 ? ' porzione' : ' porzioni')
            + '. NON inviata.';
        state.className = 'notice';
        state.hidden = false;
    } else {
        state.hidden = true;
    }
    document.getElementById('sendbar').hidden = count === 0;
    document.getElementById('send').textContent = draft.uncertain ? 'Riprova (' + count + ')' : 'Invia l\u2019ordine (' + count + ')';
}

function renderBill() {
    document.getElementById('title').textContent = bill.tableNumber ? 'Tavolo ' + bill.tableNumber : 'Conto';
    document.getElementById('state').textContent = STATE_TEXT[bill.status] || bill.status;
    document.getElementById('covers').textContent = bill.covers;
    document.getElementById('total').textContent = centsToEuros(bill.totalCents) + ' €';
    document.getElementById('request').hidden = bill.status === 'BILL_REQUESTED';
    document.getElementById('cancel').hidden = bill.orders.length > 0;
    document.getElementById('orders').replaceChildren(...(bill.orders.length ? bill.orders.map(order => {
        const box = el('section', undefined, 'card');
        box.appendChild(el('h3', 'Ordine delle ' + new Date(order.createdAt).toLocaleTimeString('it-IT',
            { hour: '2-digit', minute: '2-digit' })));
        for (const ticket of order.tickets) {
            box.appendChild(el('strong', ticket.department === 'KITCHEN' ? 'Cucina' : 'Bar'));
            const list = el('ul');
            list.replaceChildren(...ticket.lines.map(line => {
                const item = el('li');
                const left = line.qty - line.voidedQty;
                if (left > 0) {
                    item.append(el('span', left + ' × ' + line.name + (line.note ? ' (' + line.note + ')' : '')));
                }
                if (line.voidedQty > 0) {
                    item.append(el('s', line.voidedQty + ' × ' + line.name + ' (stornato)', 'voided'));
                }
                return item;
            }));
            box.appendChild(list);
        }
        return box;
    }) : [el('p', 'Ancora nessun ordine.')]));
}

async function loadBill() {
    try {
        bill = await apiFetch('/api/bills/' + billId);
    } catch (error) {
        document.getElementById('content').hidden = true;
        document.getElementById('sendbar').hidden = true;
        if (error.status === 404) {
            document.getElementById('gone').hidden = false;
        } else {
            show(error.message, true);
        }
        return false;
    }
    document.getElementById('gone').hidden = true;
    document.getElementById('content').hidden = false;
    renderBill();
    return true;
}

let sending = false;

async function send() {
    if (sending || draftCount() === 0) {
        return;
    }
    const lines = Object.entries(draft.lines).map(([productId, line]) => ({
        productId: Number(productId), qty: line.qty, note: line.note.trim() || null
    }));
    if (!draft.uncertain && !confirm('Inviare l\u2019ordine?')) {
        return;
    }
    draft.uncertain = true;
    saveDraft();
    sending = true;
    try {
        await apiFetch('/api/bills/' + billId + '/orders', { method: 'POST', body: { clientUuid: draft.uuid, lines } });
    } catch (error) {
        // No answer or a server error: the order may or may not be stored. Same uuid on retry.
        if (!(error.network || error.status >= 500)) {
            draft.uncertain = false;
            saveDraft();
        }
        renderMenu();
        throw error;
    } finally {
        sending = false;
    }
    draft = { uuid: newUuid(), lines: {}, uncertain: false };
    saveDraft();
    show('Ordine inviato.', false);
    await refresh();
}

async function refresh() {
    if (await loadBill()) {
        menu = await apiFetch('/api/menu');
        renderMenu();
    }
}

document.getElementById('send').addEventListener('click', () => run(send));
document.getElementById('discard').addEventListener('click', () => {
    if (confirm('Scartare la bozza?')) {
        draft = { uuid: newUuid(), lines: {}, uncertain: false };
        saveDraft();
        renderMenu();
    }
});
document.getElementById('more-covers').addEventListener('click', () => run(async () => {
    await apiFetch('/api/bills/' + billId + '/covers', { method: 'PUT', body: { covers: bill.covers + 1 } });
    await loadBill();
}));
document.getElementById('request').addEventListener('click', () => run(async () => {
    await apiFetch('/api/bills/' + billId + '/request', { method: 'POST' });
    await loadBill();
    show('Conto richiesto: la cassa lo vede.', false);
}));
document.getElementById('cancel').addEventListener('click', () => run(async () => {
    if (!confirm('Annullare il tavolo? Non ha ordini.')) {
        return;
    }
    await apiFetch('/api/bills/' + billId + '/cancel', { method: 'POST' });
    localStorage.removeItem(draftKey);
    location.assign('/waiter');
}));
const moveDialog = document.getElementById('move-dialog');
document.getElementById('move').addEventListener('click', () => run(async () => {
    const free = (await apiFetch('/api/tables')).filter(t => t.state === 'FREE');
    if (free.length === 0) {
        throw new Error('Non ci sono tavoli liberi.');
    }
    document.getElementById('free-tables').replaceChildren(...free.map(table => button(String(table.number),
        () => run(async () => {
            await apiFetch('/api/bills/' + billId + '/move', { method: 'POST', body: { tableId: table.id } });
            moveDialog.close();
            await loadBill();
        }))));
    moveDialog.showModal();
}));
document.getElementById('move-cancel').addEventListener('click', () => moveDialog.close());

openStream({
    onState: connected => { document.getElementById('stale').hidden = connected; },
    onChange: event => {
        if (event.reconnected || event.kind === 'TABLES') {
            loadBill();
        }
    }
});
run(refresh);
