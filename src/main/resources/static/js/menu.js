const ALLERGENS = {
    GLUTEN: 'Glutine', CRUSTACEANS: 'Crostacei', EGGS: 'Uova', FISH: 'Pesce', PEANUTS: 'Arachidi',
    SOYBEANS: 'Soia', MILK: 'Latte', TREE_NUTS: 'Frutta a guscio', CELERY: 'Sedano', MUSTARD: 'Senape',
    SESAME: 'Sesamo', SULPHITES: 'Solfiti', LUPIN: 'Lupini', MOLLUSCS: 'Molluschi'
};
const DEPARTMENT_NAMES = { KITCHEN: 'cucina', BAR: 'bar' };

const dialog = document.getElementById('product-dialog');
let festival = null;
let editing = null; // { product } or { categoryId }

for (const [code, name] of Object.entries(ALLERGENS)) {
    const label = el('label');
    const box = document.createElement('input');
    box.type = 'checkbox';
    box.value = code;
    label.append(box, ' ' + name);
    document.getElementById('allergens').appendChild(label);
}

function checkedAllergens() {
    return [...document.querySelectorAll('#allergens input:checked')].map(box => box.value);
}

function openProduct(categoryId, product) {
    editing = product ? { product } : { categoryId };
    document.getElementById('product-title').textContent = product ? 'Modifica ' + product.name : 'Nuovo prodotto';
    document.getElementById('product-name').value = product ? product.name : '';
    document.getElementById('product-price').value = product ? centsToEuros(product.priceCents) : '';
    document.getElementById('product-department').value = product ? product.department : 'KITCHEN';
    document.getElementById('product-available').checked = product ? product.available : true;
    for (const box of document.querySelectorAll('#allergens input')) {
        box.checked = product ? product.allergens.includes(box.value) : false;
    }
    dialog.showModal();
}

function move(path, direction) {
    return run(async () => {
        await apiFetch(path + '/move', { method: 'POST', body: { direction } });
        await load();
    });
}

function productItem(product) {
    const item = el('li');
    const title = el('span', product.name + ', ' + centsToEuros(product.priceCents) + ' €, '
        + DEPARTMENT_NAMES[product.department], product.available ? undefined : 'crossed');
    item.appendChild(title);
    if (!product.available) {
        item.appendChild(el('span', ' (esaurito)'));
    }
    if (product.allergens.length) {
        item.appendChild(el('div', 'Allergeni: ' + product.allergens.map(a => ALLERGENS[a]).join(', ')));
    }
    const actions = el('div', undefined, 'row-actions');
    actions.appendChild(button('Su', () => move('/api/admin/products/' + product.id, 'UP'), true));
    actions.appendChild(button('Giù', () => move('/api/admin/products/' + product.id, 'DOWN'), true));
    actions.appendChild(button('Modifica', () => openProduct(null, product), true));
    actions.appendChild(button('Elimina', () => run(async () => {
        if (!confirm('Eliminare ' + product.name + '?')) {
            return;
        }
        try {
            await apiFetch('/api/admin/products/' + product.id, { method: 'DELETE' });
        } catch (error) {
            throw new Error('Non si può eliminare ' + product.name
                + ': è già usato in un ordine. Puoi segnarlo come non disponibile. (' + error.message + ')');
        }
        await load();
    }), true));
    item.appendChild(actions);
    return item;
}

function categoryCard(category) {
    const box = el('section', undefined, 'card');
    box.appendChild(el('h3', category.name));
    const actions = el('div', undefined, 'row-actions');
    actions.appendChild(button('Su', () => move('/api/admin/categories/' + category.id, 'UP'), true));
    actions.appendChild(button('Giù', () => move('/api/admin/categories/' + category.id, 'DOWN'), true));
    actions.appendChild(button('Rinomina', () => run(async () => {
        const name = prompt('Nuovo nome della categoria', category.name);
        if (name === null) {
            return;
        }
        await apiFetch('/api/admin/categories/' + category.id, { method: 'PUT', body: { name } });
        await load();
    }), true));
    actions.appendChild(button('Elimina', () => run(async () => {
        if (!confirm('Eliminare la categoria ' + category.name + '?')) {
            return;
        }
        await apiFetch('/api/admin/categories/' + category.id, { method: 'DELETE' });
        await load();
    }), true));
    box.appendChild(actions);
    const list = el('ul');
    list.replaceChildren(...category.products.map(productItem));
    box.appendChild(list);
    box.appendChild(button('Aggiungi prodotto', () => openProduct(category.id, null)));
    return box;
}

async function load() {
    festival = await activeFestival();
    document.getElementById('no-festival').hidden = festival !== null;
    document.getElementById('content').hidden = festival === null;
    if (!festival) {
        return;
    }
    document.getElementById('festival-name').textContent = festival.name;
    const menu = await apiFetch('/api/admin/festivals/' + festival.id + '/menu');
    document.getElementById('menu').replaceChildren(...(menu.length ? menu.map(categoryCard)
        : [el('p', 'Il menù è vuoto. Aggiungi una categoria.')]));
}

document.getElementById('category-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        await apiFetch('/api/admin/festivals/' + festival.id + '/categories', {
            method: 'POST', body: { name: document.getElementById('category-name').value }
        });
        event.target.reset();
        await load();
    });
});

document.getElementById('product-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        const cents = eurosToCents(document.getElementById('product-price').value);
        if (cents === null) {
            throw new Error('Il prezzo va scritto in euro, per esempio 8 o 8,50.');
        }
        const body = {
            name: document.getElementById('product-name').value,
            priceCents: cents,
            department: document.getElementById('product-department').value,
            available: document.getElementById('product-available').checked,
            allergens: checkedAllergens()
        };
        if (editing.product) {
            await apiFetch('/api/admin/products/' + editing.product.id, { method: 'PUT', body });
        } else {
            await apiFetch('/api/admin/categories/' + editing.categoryId + '/products', { method: 'POST', body });
        }
        dialog.close();
        await load();
    });
});

document.getElementById('product-cancel').addEventListener('click', () => dialog.close());

run(load);
