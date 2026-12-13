const dayInput = document.getElementById('day');

async function load() {
    const query = dayInput.value ? '?day=' + dayInput.value : '';
    const report = await apiFetch('/api/reports/day' + query);
    document.getElementById('csv').href = '/api/reports/day/csv' + query;
    document.getElementById('report').replaceChildren(
        productsTable('Quantità per prodotto (giornata ' + italianDay(report.day) + ')', report.products, false),
        takingsTable('Incassi dei conti chiusi', [report.takings], false),
        voidsTable(report.voids));
}

dayInput.addEventListener('change', () => run(load));
run(load);
