// Tables shared by the evening summary and the final report. Everything is built with textContent, never markup.
const DEPARTMENT_NAMES = { KITCHEN: 'Cucina', BAR: 'Bar' };

function italianDay(iso) {
    return iso ? iso.slice(8, 10) + '/' + iso.slice(5, 7) + '/' + iso.slice(0, 4) : '';
}

function reportTable(title, headers, rows, numericFrom) {
    const section = el('section', undefined, 'card');
    section.append(el('h3', title));
    if (rows.length === 0) {
        section.append(el('p', 'Niente da mostrare.', 'muted'));
        return section;
    }
    const table = el('table', undefined, 'report');
    const head = el('tr');
    headers.forEach((text, index) => head.append(el('th', text, index >= numericFrom ? 'num' : undefined)));
    table.append(head);
    for (const cells of rows) {
        const row = el('tr');
        cells.forEach((text, index) => row.append(el('td', String(text), index >= numericFrom ? 'num' : undefined)));
        table.append(row);
    }
    section.append(table);
    return section;
}

const euroText = cents => centsToEuros(cents) + ' €';

function productsTable(title, rows, withDay) {
    return reportTable(title, (withDay ? ['Giornata'] : []).concat(['Reparto', 'Prodotto', 'Quantità', 'Importo']),
        rows.map(r => (withDay ? [italianDay(r.day)] : []).concat([DEPARTMENT_NAMES[r.department], r.name, r.qty,
            euroText(r.cents)])), withDay ? 3 : 2);
}

function takingsCells(t) {
    return [t.bills, euroText(t.linesCents), euroText(t.coversCents), euroText(t.discountCents), euroText(t.totalCents)];
}

function takingsTable(title, rows, withDay) {
    return reportTable(title, (withDay ? ['Giornata'] : []).concat(['Conti', 'Righe', 'Coperti', 'Sconti', 'Totale']),
        rows.map(t => (withDay ? [italianDay(t.day)] : []).concat(takingsCells(t))), withDay ? 1 : 0);
}

function voidsTable(voids) {
    return reportTable('Storni', ['Ora', 'Reparto', 'Prodotto', 'Quantità', 'Importo', 'Motivo'],
        voids.map(v => [new Date(v.at).toLocaleString('it-IT', { dateStyle: 'short', timeStyle: 'short' }),
            DEPARTMENT_NAMES[v.department], v.product, v.qty, euroText(v.cents), v.reason]), 3);
}
