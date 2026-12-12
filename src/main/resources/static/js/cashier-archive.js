const dayInput = document.getElementById('day');
const STATE_TEXT = { PAID: 'pagato', CANCELLED: 'annullato' };

function rowLink(row) {
    const link = el('a', undefined, 'cashier-bill');
    link.href = '/cashier/bills/' + row.id;
    const where = row.tableNumber != null ? 'Tavolo ' + row.tableNumber
        : (row.counterNumber != null ? 'Banco ' + row.counterNumber : 'Conto');
    link.append(el('strong', where, 'where'), el('span', STATE_TEXT[row.status]),
        el('span', centsToEuros(row.totalCents) + ' €', 'amount'),
        el('span', new Date(row.closedAt).toLocaleString('it-IT'), 'muted'));
    return link;
}

async function load() {
    const rows = await apiFetch('/api/archive/bills' + (dayInput.value ? '?day=' + dayInput.value : ''));
    document.getElementById('list').replaceChildren(...(rows.length ? rows.map(rowLink)
        : [el('p', 'Nessun conto chiuso in questa giornata.')]));
}

dayInput.addEventListener('change', () => run(load));
run(load);
