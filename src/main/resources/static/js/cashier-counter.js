let menu = [];
let lines = {};
let uuid = newUuid();
let uncertain = false;
let sending = false;

function count() {
    return Object.values(lines).reduce((sum, qty) => sum + qty, 0);
}

function productRow(product) {
    const row = el('div', undefined, 'product');
    const info = el('div');
    info.append(el('strong', product.name), el('span', ' ' + centsToEuros(product.priceCents) + ' €', 'muted'));
    row.append(info);
    if (!product.available) {
        row.append(el('span', 'Esaurito', 'muted'));
        return row;
    }
    const qty = lines[product.id] || 0;
    const controls = el('div', undefined, 'qty');
    const minus = button('−', () => change(product.id, -1), true);
    const plus = button('+', () => change(product.id, 1), true);
    minus.disabled = uncertain || qty === 0;
    plus.disabled = uncertain || qty >= 99;
    minus.setAttribute('aria-label', 'Una porzione in meno di ' + product.name);
    plus.setAttribute('aria-label', 'Una porzione in più di ' + product.name);
    controls.append(minus, el('span', String(qty), 'count'), plus);
    row.append(controls);
    return row;
}

function change(productId, delta) {
    const next = (lines[productId] || 0) + delta;
    if (next <= 0) {
        delete lines[productId];
    } else {
        lines[productId] = next;
    }
    render();
}

function render() {
    document.getElementById('menu').replaceChildren(...menu.map(category => {
        const section = el('section', undefined, 'card');
        section.append(el('h3', category.name), ...category.products.map(productRow));
        return section;
    }));
    const total = count();
    const state = document.getElementById('draft-state');
    state.hidden = !uncertain;
    state.className = 'notice error';
    state.textContent = 'NON registrata: il server non ha confermato. Premi "Riprova": non si crea un doppione.';
    document.getElementById('sendbar').hidden = total === 0;
    document.getElementById('send').textContent = (uncertain ? 'Riprova' : 'Registra la vendita') + ' (' + total + ')';
}

async function send() {
    if (sending || count() === 0) {
        return;
    }
    sending = true;
    uncertain = true;
    render();
    try {
        const sale = await apiFetch('/api/counter-sales', { method: 'POST', body: {
            clientUuid: uuid,
            lines: Object.entries(lines).map(([productId, qty]) => ({ productId: Number(productId), qty }))
        } });
        lines = {};
        uuid = newUuid();
        uncertain = false;
        show('Vendita registrata: Banco ' + sale.counterNumber + ', totale ' + centsToEuros(sale.totalCents) + ' €.', false);
    } catch (error) {
        if (!error.network) {
            uncertain = false;
        }
        throw error;
    } finally {
        sending = false;
        render();
    }
}

document.getElementById('send').addEventListener('click', () => run(send));
document.getElementById('discard').addEventListener('click', () => {
    if (confirm('Scartare la vendita?')) {
        lines = {};
        uuid = newUuid();
        uncertain = false;
        render();
    }
});
run(async () => {
    menu = await apiFetch('/api/menu');
    render();
});
