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

async function activeFestival() {
    const festivals = await apiFetch('/api/admin/festivals');
    return festivals.find(f => f.active) || null;
}
