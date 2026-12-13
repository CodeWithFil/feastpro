const select = document.getElementById('festival');

async function load() {
    const report = await apiFetch('/api/reports/festival/' + select.value);
    document.getElementById('csv').href = '/api/reports/festival/' + select.value + '/csv';
    document.getElementById('report').replaceChildren(
        takingsTable('Incassi per giornata', report.takingsByDay, true),
        takingsTable('Totale del festival', [report.takings], false),
        productsTable('Totali per prodotto', report.productTotals, false),
        reportTable('Totali per reparto', ['Reparto', 'Quantità', 'Importo'],
            report.departmentTotals.map(r => [DEPARTMENT_NAMES[r.department], r.qty, euroText(r.cents)]), 1),
        productsTable('Prodotti per giornata', report.products, true),
        voidsTable(report.voids));
}

select.addEventListener('change', () => run(load));
run(async () => {
    const festivals = await apiFetch('/api/admin/festivals');
    select.replaceChildren(...festivals.map(f => {
        const option = el('option', f.name + (f.active ? ' (attivo)' : ''));
        option.value = f.id;
        return option;
    }));
    const active = festivals.find(f => f.active);
    if (active) {
        select.value = active.id;
    }
    if (festivals.length > 0) {
        await load();
    }
});
