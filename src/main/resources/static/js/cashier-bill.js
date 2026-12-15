const page = document.querySelector('main');
const billId = page.dataset.billId;
const isAdmin = page.dataset.admin === 'true';
const STATE_TEXT = { OPEN: 'Aperto', BILL_REQUESTED: 'Conto richiesto', PAID: 'Pagato', CANCELLED: 'Annullato' };
const voidDialog = document.getElementById('void-dialog');
let bill = null;
let voidLine = null;

const isWorking = () => bill.status === 'OPEN' || bill.status === 'BILL_REQUESTED';
const allVoided = () => bill.orders.every(o => o.tickets.every(t => t.lines.every(l => l.voidedQty >= l.qty)));

function lineRow(line) {
    const row = el('li', undefined, 'bill-line');
    const left = line.qty - line.voidedQty;
    const text = el('span');
    if (left > 0) {
        text.append(el('span', left + ' × ' + line.name + (line.note ? ' (' + line.note + ')' : '')));
    }
    if (line.voidedQty > 0) {
        text.append(el('s', line.voidedQty + ' × ' + line.name + ' (stornato)', 'voided'));
    }
    row.append(text, el('span', centsToEuros(line.priceCents * left) + ' €', 'amount'));
    if (isWorking() && left > 0) {
        row.append(button('Storna', () => askVoid(line, left), true));
    }
    return row;
}

function renderOrders() {
    document.getElementById('orders').replaceChildren(...(bill.orders.length ? bill.orders.map(order => {
        const box = el('section', undefined, 'card');
        box.append(el('h3', 'Ordine delle ' + new Date(order.createdAt).toLocaleTimeString('it-IT',
            { hour: '2-digit', minute: '2-digit' })));
        for (const ticket of order.tickets) {
            const list = el('ul', undefined, 'plain');
            list.replaceChildren(...ticket.lines.map(lineRow));
            box.append(el('strong', ticket.department === 'KITCHEN' ? 'Cucina' : 'Bar'),
                el('span', ticket.status === 'DELIVERED' ? ' · consegnato' : ' · da consegnare', 'muted'), list);
        }
        return box;
    }) : [el('p', 'Ancora nessun ordine.')]));
}

function renderActions() {
    const main = [];
    const rare = [];
    if (isWorking()) {
        const pay = button('Segna come pagato', () => run(closeBill));
        pay.classList.add('pay');
        main.push(pay);
        rare.push(button('Un coperto in meno', () => run(() => changeCovers(bill.covers - 1)), true));
        rare.push(button('Un coperto in più', () => run(() => changeCovers(bill.covers + 1)), true));
        if (allVoided()) {
            rare.push(button('Annulla il conto', () => run(cancelBill), true));
        }
    } else if (bill.status === 'PAID' && bill.tableId != null && isAdmin) {
        main.push(button('Riapri il conto', () => run(reopenBill), true));
    }
    main.push(button('Conto PDF', () => openPdf('/api/bills/' + billId + '/pdf'), true));
    document.getElementById('actions').replaceChildren(...main);
    document.getElementById('rare-actions').replaceChildren(...rare);
    document.getElementById('more').hidden = rare.length === 0;
}

function render() {
    const where = bill.tableNumber != null ? 'Tavolo ' + bill.tableNumber
        : (bill.counterNumber != null ? 'Banco ' + bill.counterNumber : 'Conto');
    document.getElementById('title').textContent = where;
    document.getElementById('state').textContent = STATE_TEXT[bill.status] || bill.status;
    document.getElementById('covers').textContent = bill.covers;
    document.getElementById('cover-price').textContent = bill.covers > 0 ? '(' + centsToEuros(bill.coverCents) + ' € l’uno)' : '';
    document.getElementById('discount').textContent = centsToEuros(bill.discountCents) + ' €';
    document.getElementById('total').textContent = centsToEuros(bill.totalCents) + ' €';
    const pending = document.getElementById('pending');
    pending.hidden = !(isWorking() && bill.pendingTickets > 0);
    pending.textContent = bill.pendingTickets + (bill.pendingTickets === 1 ? ' scheda non ancora consegnata.' : ' schede non ancora consegnate.');
    document.getElementById('admin-box').hidden = !(isAdmin && isWorking());
    document.getElementById('discount-input').value = centsToEuros(bill.discountCents);
    renderActions();
    renderOrders();
}

async function load() {
    try {
        bill = await apiFetch('/api/bills/' + billId);
    } catch (error) {
        document.getElementById('content').hidden = true;
        if (error.status === 404) {
            document.getElementById('gone').hidden = false;
            return;
        }
        throw error;
    }
    document.getElementById('gone').hidden = true;
    document.getElementById('content').hidden = false;
    render();
}

async function closeBill() {
    if (bill.pendingTickets > 0 && !confirm(bill.pendingTickets + (bill.pendingTickets === 1
        ? ' scheda non è ancora stata consegnata. Segnare comunque come pagato?'
        : ' schede non sono ancora state consegnate. Segnare comunque come pagato?'))) {
        return;
    }
    const result = await apiFetch('/api/bills/' + billId + '/close', { method: 'POST' });
    await load();
    show(result.pendingTickets > 0 ? 'Conto pagato. Restano da consegnare ' + result.pendingTickets + ' schede.'
        : 'Conto pagato.', false);
}

async function changeCovers(covers) {
    await apiFetch('/api/bills/' + billId + '/covers', { method: 'PUT', body: { covers } });
    await load();
}

async function cancelBill() {
    if (!confirm('Annullare il conto? Il tavolo torna libero.')) {
        return;
    }
    await apiFetch('/api/bills/' + billId + '/cancel', { method: 'POST' });
    location.assign('/cashier');
}

async function reopenBill() {
    if (!confirm('Riaprire il conto? Resta registrato chi lo ha fatto.')) {
        return;
    }
    await apiFetch('/api/bills/' + billId + '/reopen', { method: 'POST' });
    await load();
    show('Conto riaperto.', false);
}

function askVoid(line, left) {
    voidLine = line;
    document.getElementById('void-title').textContent = line.name + ' (' + left + ' da stornare al massimo)';
    const qty = document.getElementById('void-qty');
    qty.max = String(left);
    qty.value = '1';
    document.getElementById('void-reason').value = '';
    voidDialog.showModal();
}

document.getElementById('void-confirm').addEventListener('click', () => run(async () => {
    const qty = Number(document.getElementById('void-qty').value);
    const reason = document.getElementById('void-reason').value.trim();
    if (!Number.isInteger(qty) || qty < 1) {
        throw new Error('Scrivi quante porzioni stornare.');
    }
    if (reason === '') {
        throw new Error('Scrivi il motivo dello storno.');
    }
    await apiFetch('/api/order-lines/' + voidLine.id + '/void', { method: 'POST', body: { qty, reason } });
    voidDialog.close();
    await load();
}));
document.getElementById('void-cancel').addEventListener('click', () => voidDialog.close());
document.getElementById('discount-apply').addEventListener('click', () => run(async () => {
    const cents = eurosToCents(document.getElementById('discount-input').value);
    if (cents === null) {
        throw new Error('Scrivi un importo in euro, per esempio 2,50.');
    }
    await apiFetch('/api/bills/' + billId + '/discount', { method: 'PUT', body: { discountCents: cents } });
    await load();
}));

openStream({
    onState: connected => { document.getElementById('stale').hidden = connected; },
    onChange: () => { if (!voidDialog.open) { run(load); } }
});
run(load);
