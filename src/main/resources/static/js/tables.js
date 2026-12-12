let festival = null;
let areas = [];
let editingTable = null;

const dialog = document.getElementById('table-dialog');

function whole(id) {
    const text = document.getElementById(id).value.trim();
    if (!/^\d{1,4}$/.test(text)) {
        throw new Error('Scrivi numeri interi, senza segni né decimali.');
    }
    return Number(text);
}

function fillAreaSelect(select) {
    select.replaceChildren(...areas.map(a => Object.assign(el('option', a.name), { value: a.id })));
}

function areaRow(area) {
    const box = el('section', undefined, 'card');
    box.appendChild(el('strong', area.name));
    const actions = el('div', undefined, 'row-actions');
    actions.appendChild(button('Rinomina', () => run(async () => {
        const name = prompt('Nuovo nome della zona', area.name);
        if (name === null) {
            return;
        }
        await apiFetch('/api/admin/areas/' + area.id, { method: 'PUT', body: { name } });
        await load();
    }), true));
    actions.appendChild(button('Elimina', () => run(async () => {
        if (!confirm('Eliminare la zona ' + area.name + '?')) {
            return;
        }
        await apiFetch('/api/admin/areas/' + area.id, { method: 'DELETE' });
        await load();
    }), true));
    box.appendChild(actions);
    return box;
}

function tableRow(table) {
    const item = el('li');
    item.appendChild(el('span', 'Tavolo ' + table.number + ', ' + table.seats + ' posti '));
    const actions = el('span', undefined, 'row-actions');
    actions.appendChild(button('Modifica', () => {
        editingTable = table;
        document.getElementById('table-title').textContent = 'Tavolo ' + table.number;
        document.getElementById('table-number').value = table.number;
        fillAreaSelect(document.getElementById('table-area'));
        document.getElementById('table-area').value = table.areaId;
        document.getElementById('table-seats').value = table.seats;
        dialog.showModal();
    }, true));
    actions.appendChild(button('Elimina', () => run(async () => {
        if (!confirm('Eliminare il tavolo ' + table.number + '?')) {
            return;
        }
        await apiFetch('/api/admin/tables/' + table.id, { method: 'DELETE' });
        await load();
    }), true));
    item.appendChild(actions);
    return item;
}

async function load() {
    festival = await activeFestival();
    document.getElementById('no-festival').hidden = festival !== null;
    document.getElementById('content').hidden = festival === null;
    if (!festival) {
        return;
    }
    document.getElementById('festival-name').textContent = festival.name;
    const base = '/api/admin/festivals/' + festival.id;
    areas = await apiFetch(base + '/areas');
    const tables = await apiFetch(base + '/tables');
    document.getElementById('areas').replaceChildren(...areas.map(areaRow));
    fillAreaSelect(document.getElementById('range-area'));
    const groups = areas.map(area => {
        const group = el('section', undefined, 'card');
        const mine = tables.filter(t => t.areaId === area.id);
        group.appendChild(el('h3', area.name + ' (' + mine.length + ')'));
        const list = el('ul');
        list.replaceChildren(...mine.map(tableRow));
        group.appendChild(list);
        return group;
    });
    document.getElementById('tables').replaceChildren(...(groups.length ? groups
        : [el('p', 'Crea prima una zona.')]));
}

document.getElementById('area-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        await apiFetch('/api/admin/festivals/' + festival.id + '/areas', {
            method: 'POST', body: { name: document.getElementById('area-name').value }
        });
        event.target.reset();
        await load();
    });
});

document.getElementById('range-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        const from = whole('from');
        const to = whole('to');
        const created = await apiFetch('/api/admin/festivals/' + festival.id + '/tables/bulk', {
            method: 'POST',
            body: { from, to, areaId: Number(document.getElementById('range-area').value), seats: whole('range-seats') }
        });
        show('Creati ' + created.length + ' tavoli.', false);
        await load();
    });
});

document.getElementById('table-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        await apiFetch('/api/admin/tables/' + editingTable.id, {
            method: 'PUT',
            body: {
                number: whole('table-number'),
                areaId: Number(document.getElementById('table-area').value),
                seats: whole('table-seats')
            }
        });
        dialog.close();
        await load();
    });
});

document.getElementById('table-cancel').addEventListener('click', () => dialog.close());

run(load);
