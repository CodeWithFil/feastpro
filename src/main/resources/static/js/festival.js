const FORMAT_NAMES = { ROLL_58: 'rotolo 58 mm', ROLL_80: 'rotolo 80 mm', A6: 'A6', A5: 'A5', A4: 'A4', CUSTOM: 'personalizzato' };

const form = document.getElementById('festival-form');
const formatSelect = document.getElementById('paperFormat');
const copySelect = document.getElementById('copyFrom');
let editing = null;

function italianDate(iso) {
    return iso.split('-').reverse().join('/');
}

function field(id) {
    return document.getElementById(id);
}

function wholeNumberOrNull(text) {
    const clean = text.trim();
    return /^\d{1,4}$/.test(clean) ? Number(clean) : null;
}

function readForm() {
    const cover = eurosToCents(field('cover').value);
    if (cover === null) {
        throw new Error('Il coperto va scritto in euro, per esempio 2 o 2,50.');
    }
    const custom = formatSelect.value === 'CUSTOM';
    return {
        name: field('name').value,
        startsOn: field('startsOn').value,
        endsOn: field('endsOn').value,
        coverCents: cover,
        billHeader: field('billHeader').value,
        paperFormat: formatSelect.value,
        paperWidthMm: custom ? wholeNumberOrNull(field('paperWidthMm').value) : null,
        paperHeightMm: custom ? wholeNumberOrNull(field('paperHeightMm').value) : null,
        copyFromFestivalId: !editing && copySelect.value ? Number(copySelect.value) : null
    };
}

function startEditing(festival) {
    editing = festival;
    field('form-title').textContent = 'Modifica: ' + festival.name;
    field('name').value = festival.name;
    field('startsOn').value = festival.startsOn;
    field('endsOn').value = festival.endsOn;
    field('cover').value = centsToEuros(festival.coverCents);
    field('billHeader').value = festival.billHeader;
    formatSelect.value = festival.paperFormat;
    field('paperWidthMm').value = festival.paperWidthMm ?? '';
    field('paperHeightMm').value = festival.paperHeightMm ?? '';
    field('copy-field').hidden = true;
    field('save').textContent = 'Salva le modifiche';
    field('cancel').hidden = false;
    formatSelect.dispatchEvent(new Event('change'));
    form.scrollIntoView();
}

function stopEditing() {
    editing = null;
    form.reset();
    field('form-title').textContent = 'Nuovo festival';
    field('copy-field').hidden = false;
    field('save').textContent = 'Crea festival';
    field('cancel').hidden = true;
    formatSelect.dispatchEvent(new Event('change'));
}

function card(festival) {
    const box = el('section', undefined, 'card');
    box.appendChild(el('h3', festival.name + (festival.active ? ' (attivo)' : '')));
    const paper = FORMAT_NAMES[festival.paperFormat]
        + (festival.paperFormat === 'CUSTOM' ? ' ' + festival.paperWidthMm + ' mm' : '');
    box.appendChild(el('p', italianDate(festival.startsOn) + ' – ' + italianDate(festival.endsOn) + '. Coperto '
        + centsToEuros(festival.coverCents) + ' €. Conto: ' + paper + '.'));
    const actions = el('div');
    actions.appendChild(button('Modifica', () => startEditing(festival), true));
    actions.appendChild(button('Anteprima del conto', () => openPdf('/api/admin/festivals/' + festival.id + '/paper-preview'), true));
    if (!festival.active) {
        actions.appendChild(button('Attiva', () => run(async () => {
            await apiFetch('/api/admin/festivals/' + festival.id + '/activate', { method: 'POST' });
            show('Festival attivato: ' + festival.name + '.', false);
            await load();
        })));
        actions.appendChild(button('Elimina', () => run(async () => {
            if (!confirm('Eliminare il festival ' + festival.name + '?')) {
                return;
            }
            await apiFetch('/api/admin/festivals/' + festival.id, { method: 'DELETE' });
            await load();
        }), true));
    }
    box.appendChild(actions);
    return box;
}

async function load() {
    const festivals = await apiFetch('/api/admin/festivals');
    const list = document.getElementById('list');
    list.replaceChildren(...(festivals.length ? festivals.map(card)
        : [el('p', 'Non c’è ancora nessun festival. Creane uno qui sotto.')]));
    copySelect.replaceChildren(el('option', 'Niente, parto da zero'),
        ...festivals.map(f => Object.assign(el('option', f.name), { value: f.id })));
    copySelect.firstChild.value = '';
}

formatSelect.addEventListener('change', () => {
    field('custom-fields').hidden = formatSelect.value !== 'CUSTOM';
});

form.addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        const body = readForm();
        if (editing) {
            await apiFetch('/api/admin/festivals/' + editing.id, { method: 'PUT', body });
            show('Modifiche salvate.', false);
        } else {
            await apiFetch('/api/admin/festivals', { method: 'POST', body });
            show('Festival creato.', false);
        }
        stopEditing();
        await load();
    });
});

field('cancel').addEventListener('click', stopEditing);

run(load);
