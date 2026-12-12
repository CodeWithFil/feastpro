// Small helpers shared by the admin pages. User text always goes in through textContent.
const message = document.getElementById('message');

function show(text, isError) {
    message.textContent = text;
    message.className = isError ? 'notice error' : 'notice';
    message.hidden = false;
    message.scrollIntoView({ block: 'nearest' });
}

async function run(action) {
    message.hidden = true;
    try {
        await action();
    } catch (error) {
        show(error.message, true);
    }
}

function el(tag, text, className) {
    const element = document.createElement(tag);
    if (text !== undefined) {
        element.textContent = text;
    }
    if (className) {
        element.className = className;
    }
    return element;
}

function button(label, onClick, secondary) {
    const element = el('button', label, secondary ? 'secondary' : undefined);
    element.type = 'button';
    element.addEventListener('click', onClick);
    return element;
}

// Opens a PDF in a new tab. Called from a click, so the browser does not block it.
function openPdf(url) {
    window.open(url, '_blank', 'noopener');
}

async function activeFestival() {
    const festivals = await apiFetch('/api/admin/festivals');
    return festivals.find(f => f.active) || null;
}

// A random uuid that also works over plain HTTP, where crypto.randomUUID is missing.
function newUuid() {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    bytes[6] = (bytes[6] & 0x0f) | 0x40;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    const hex = [...bytes].map(b => b.toString(16).padStart(2, '0')).join('');
    return hex.slice(0, 8) + '-' + hex.slice(8, 12) + '-' + hex.slice(12, 16) + '-' + hex.slice(16, 20) + '-' + hex.slice(20);
}
