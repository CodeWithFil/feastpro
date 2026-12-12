async function load() {
    const menu = await apiFetch('/api/menu');
    document.getElementById('menu').replaceChildren(...menu.map(category => {
        const section = el('section', undefined, 'card');
        section.append(el('h3', category.name), ...category.products.map(product => {
            const row = el('div', undefined, 'product');
            row.append(el('strong', product.name + (product.available ? '' : ' (esaurito)')),
                button(product.available ? 'Segna esaurito' : 'Di nuovo disponibile', () => run(async () => {
                    await apiFetch('/api/products/' + product.id + '/availability',
                        { method: 'PATCH', body: { available: !product.available } });
                    await load();
                }), product.available));
            return row;
        }));
        return section;
    }));
}

run(load);
