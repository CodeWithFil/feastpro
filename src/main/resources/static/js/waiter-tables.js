const STATE_TEXT = { FREE: 'libero', OPEN: 'occupato', BILL_REQUESTED: 'in conto' };
const dialog = document.getElementById('open-dialog');
const stale = document.getElementById('stale');
let loading = false;

function tableButton(table) {
    const label = el('span', String(table.number), 'table-number');
    const state = el('span', STATE_TEXT[table.state] + (table.covers ? ', ' + table.covers + ' coperti' : ''), 'table-state');
    const box = el('button', undefined, 'table table-' + table.state.toLowerCase());
    box.type = 'button';
    box.setAttribute('aria-label', 'Tavolo ' + table.number + ', ' + state.textContent);
    box.append(label, state);
    box.addEventListener('click', () => {
        if (table.billId) {
            location.assign('/waiter/bills/' + table.billId);
        } else {
            askCovers(table);
        }
    });
    return box;
}

function askCovers(table) {
    document.getElementById('open-title').textContent = 'Tavolo ' + table.number + ' (' + table.seats + ' posti)';
    const grid = document.getElementById('covers');
    grid.replaceChildren(...Array.from({ length: table.seats }, (_, i) => {
        const count = i + 1;
        return button(String(count), () => run(async () => {
            const bill = await apiFetch('/api/tables/' + table.id + '/bill', { method: 'POST', body: { covers: count } });
            location.assign('/waiter/bills/' + bill.id);
        }));
    }));
    dialog.showModal();
}

async function load() {
    if (loading) {
        return;
    }
    loading = true;
    try {
        const tables = await apiFetch('/api/tables');
        stale.hidden = true;
        const groups = new Map();
        for (const table of tables) {
            if (!groups.has(table.areaName)) {
                groups.set(table.areaName, []);
            }
            groups.get(table.areaName).push(table);
        }
        document.getElementById('map').replaceChildren(...[...groups].map(([area, list]) => {
            const section = el('section');
            section.appendChild(el('h2', area));
            const grid = el('div', undefined, 'tables-grid');
            grid.replaceChildren(...list.map(tableButton));
            section.appendChild(grid);
            return section;
        }));
        if (tables.length === 0) {
            document.getElementById('map').replaceChildren(el('p', 'Non ci sono tavoli. Li prepara il responsabile.'));
        }
    } catch (error) {
        if (error.network) {
            stale.hidden = false;
        } else {
            show(error.message, true);
        }
    } finally {
        loading = false;
    }
}

document.getElementById('open-cancel').addEventListener('click', () => dialog.close());
// The server says when a bill changed; the map then reads again. A dropped connection shows the warning.
openStream({
    onState: connected => { if (connected) { stale.hidden = true; } else { stale.hidden = false; } },
    onChange: event => {
        if (!dialog.open && (event.reconnected || event.kind === 'TABLES')) {
            run(load);
        }
    }
});
run(load);
