const department = document.body.dataset.department;
const cards = document.getElementById('cards');
const counts = document.getElementById('counts');
const offline = document.getElementById('offline');
const undoBar = document.getElementById('undo-bar');
const soundButton = document.getElementById('sound');
const rotate = document.getElementById('rotate');

const CARD_WIDTH = 300;
const CARD_HEIGHT = 312;
const LINE_BUDGET = 4;
const store = window.localStorage;
let tickets = [];
let clockOffset = 0;
let page = 0;
let pages = 1;
let known = null;
let flashing = new Map();
let loading = false;
let again = false;
let undoTimer = null;
let audio = null;
let soundOn = store.getItem('festpro.station.sound') === 'on';
rotate.checked = store.getItem('festpro.station.rotate') === 'on';

function nowOnServer() {
    return Date.now() + clockOffset;
}

// A card has room for a few lines; a long order continues on the next card instead of being cut.
function chunksOf(ticket) {
    const chunks = [[]];
    let weight = 0;
    for (const line of ticket.lines) {
        const cost = 1 + (line.name.length > 28 ? 1 : 0) + (line.note ? Math.ceil(line.note.length / 36) : 0);
        if (weight + cost > LINE_BUDGET && chunks[chunks.length - 1].length > 0) {
            chunks.push([]);
            weight = 0;
        }
        chunks[chunks.length - 1].push(line);
        weight += cost;
    }
    return chunks;
}

function unitsOf(list) {
    return list.flatMap(ticket => {
        const chunks = chunksOf(ticket);
        return chunks.map((lines, index) => ({ ticket, lines, index, last: index === chunks.length - 1 }));
    });
}

function whereOf(ticket) {
    if (ticket.tableNumber != null) {
        return 'Tavolo ' + ticket.tableNumber;
    }
    return ticket.counterNumber != null ? 'Banco ' + ticket.counterNumber : 'Banco';
}

function timeOf(iso) {
    return new Date(iso).toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' });
}

function cardOf(unit) {
    const { ticket } = unit;
    const waiting = Math.max(0, Math.floor((nowOnServer() - Date.parse(ticket.createdAt)) / 60000));
    const card = el('article', undefined, 'station-card' + (flashing.get(ticket.id) > Date.now() ? ' flash' : ''));
    const head = el('header');
    head.append(el('strong', whereOf(ticket) + (unit.index > 0 ? ' (continua)' : ''), 'where'),
        el('span', 'inviato alle ' + timeOf(ticket.createdAt) + ', ' + waiting + ' min', 'wait'));
    const list = el('ul');
    for (const line of unit.lines) {
        const item = el('li');
        const left = line.qty - line.voidedQty;
        if (left > 0) {
            item.append(el('span', left + ' × ' + line.name, 'item'));
        }
        if (line.voidedQty > 0) {
            item.append(el('s', line.voidedQty + ' × ' + line.name + ' (stornato)', 'voided'));
        }
        if (line.note) {
            item.append(el('span', line.note, 'note'));
        }
        list.append(item);
    }
    card.append(head, el('p', 'Cameriere: ' + ticket.waiter, 'waiter'), list);
    if (!unit.last) {
        card.append(el('p', 'segue…', 'more'));
    } else {
        card.append(button('Consegnato', () => run(() => deliver(ticket)), false));
    }
    return card;
}

function render() {
    const columns = Math.max(1, Math.floor(cards.clientWidth / CARD_WIDTH));
    const rows = Math.max(1, Math.floor((window.innerHeight - cards.getBoundingClientRect().top - 16) / CARD_HEIGHT));
    const perPage = columns * rows;
    const units = unitsOf(tickets);
    pages = Math.max(1, Math.ceil(units.length / perPage));
    page = Math.min(page, pages - 1);
    cards.style.setProperty('--columns', String(columns));
    cards.replaceChildren(...units.slice(page * perPage, (page + 1) * perPage).map(cardOf));
    if (units.length === 0) {
        cards.replaceChildren(el('p', 'Nessun ordine in attesa.', 'station-empty'));
    }
    counts.textContent = 'In attesa: ' + tickets.length + ' · pagina ' + (page + 1) + ' di ' + pages;
}

function beep() {
    if (!soundOn) {
        return;
    }
    try {
        audio = audio || new AudioContext();
        audio.resume();
        const tone = audio.createOscillator();
        const volume = audio.createGain();
        tone.frequency.value = 880;
        volume.gain.value = 0.2;
        tone.connect(volume).connect(audio.destination);
        tone.start();
        tone.stop(audio.currentTime + 0.25);
    } catch (error) {
        // No sound: the flashing card still tells it.
    }
}

function setSound(on) {
    soundOn = on;
    store.setItem('festpro.station.sound', on ? 'on' : 'off');
    soundButton.textContent = on ? 'Disattiva il suono' : 'Attiva il suono';
    if (on) {
        beep();
    }
}

async function load() {
    if (loading) {
        again = true;
        return;
    }
    loading = true;
    try {
        const queue = await apiFetch('/api/stations/' + department + '/tickets');
        clockOffset = Date.parse(queue.serverTime) - Date.now();
        const ids = new Set(queue.tickets.map(t => t.id));
        if (known !== null) {
            const fresh = queue.tickets.filter(t => !known.has(t.id));
            fresh.forEach(t => flashing.set(t.id, Date.now() + 5000));
            if (fresh.length > 0) {
                beep();
            }
        }
        known = ids;
        tickets = queue.tickets;
        render();
    } finally {
        loading = false;
        if (again) {
            again = false;
            run(load);
        }
    }
}

async function deliver(ticket) {
    await apiFetch('/api/tickets/' + ticket.id + '/deliver', { method: 'POST' });
    undoBar.hidden = false;
    undoBar.dataset.ticket = String(ticket.id);
    clearTimeout(undoTimer);
    undoTimer = setTimeout(() => { undoBar.hidden = true; }, 10000);
    await load();
}

document.getElementById('undo-button').addEventListener('click', () => run(async () => {
    undoBar.hidden = true;
    await apiFetch('/api/tickets/' + undoBar.dataset.ticket + '/undo', { method: 'POST' });
    await load();
}));
document.getElementById('prev').addEventListener('click', () => { page = (page + pages - 1) % pages; render(); });
document.getElementById('next').addEventListener('click', () => { page = (page + 1) % pages; render(); });
rotate.addEventListener('change', () => store.setItem('festpro.station.rotate', rotate.checked ? 'on' : 'off'));
soundButton.addEventListener('click', () => setSound(!soundOn));
document.getElementById('fullscreen').addEventListener('click', () => document.documentElement.requestFullscreen());
document.addEventListener('pointerdown', () => { if (audio) { audio.resume(); } });
window.addEventListener('resize', render);
setInterval(() => { if (rotate.checked && pages > 1) { page = (page + 1) % pages; render(); } }, 10000);
setInterval(render, 20000);
soundButton.textContent = soundOn ? 'Disattiva il suono' : 'Attiva il suono';

openStream({
    onState: connected => { offline.hidden = connected; },
    onChange: event => {
        if (event.reconnected || event.kind === 'TICKETS') {
            run(load);
        }
    }
});
run(load);
