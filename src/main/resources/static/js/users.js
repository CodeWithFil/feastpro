const ROLE_NAMES = { WAITER: 'Cameriere', CASHIER: 'Cassa', STATION: 'Postazione', ADMIN: 'Responsabile' };
const DEPARTMENT_NAMES = { KITCHEN: 'cucina', BAR: 'bar' };

const message = document.getElementById('message');
const tbody = document.getElementById('users');
const createForm = document.getElementById('create-form');
const roleSelect = document.getElementById('role');
const dialog = document.getElementById('reset-dialog');
const resetForm = document.getElementById('reset-form');
let resetTarget = null;

function show(text, isError) {
    message.textContent = text;
    message.className = isError ? 'notice error' : 'notice';
    message.hidden = false;
}

async function run(action) {
    message.hidden = true;
    try {
        await action();
    } catch (error) {
        show(error.message, true);
    }
}

function secretHint(role) {
    return role === 'WAITER' ? 'PIN di 6 cifre' : 'Password di almeno 8 caratteri';
}

function button(label, onClick, secondary) {
    const element = document.createElement('button');
    element.type = 'button';
    element.textContent = label;
    if (secondary) {
        element.className = 'secondary';
    }
    element.addEventListener('click', onClick);
    return element;
}

function row(user) {
    const tr = document.createElement('tr');
    const roleText = ROLE_NAMES[user.role] + (user.department ? ' ' + DEPARTMENT_NAMES[user.department] : '');
    for (const text of [user.username, roleText, user.active ? 'Attivo' : 'Disattivato']) {
        const td = document.createElement('td');
        td.textContent = text;
        tr.appendChild(td);
    }
    const actions = document.createElement('td');
    actions.appendChild(button(user.active ? 'Disattiva' : 'Riattiva', () => run(async () => {
        await apiFetch('/api/admin/users/' + user.id + '/active', { method: 'PUT', body: { active: !user.active } });
        await load();
    }), true));
    actions.appendChild(button('Reimposta', () => {
        resetTarget = user;
        document.getElementById('reset-title').textContent = 'Nuovo codice per ' + user.username;
        document.getElementById('reset-label').textContent = secretHint(user.role);
        resetForm.reset();
        dialog.showModal();
    }, true));
    tr.appendChild(actions);
    return tr;
}

async function load() {
    const users = await apiFetch('/api/admin/users');
    tbody.replaceChildren(...users.map(row));
}

roleSelect.addEventListener('change', () => {
    document.getElementById('department-field').hidden = roleSelect.value !== 'STATION';
    document.getElementById('secret-label').textContent = secretHint(roleSelect.value);
});

createForm.addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        const data = Object.fromEntries(new FormData(createForm));
        if (data.role !== 'STATION') {
            delete data.department;
        }
        await apiFetch('/api/admin/users', { method: 'POST', body: data });
        createForm.reset();
        roleSelect.dispatchEvent(new Event('change'));
        show('Utente creato.', false);
        await load();
    });
});

resetForm.addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
        await apiFetch('/api/admin/users/' + resetTarget.id + '/secret', {
            method: 'PUT',
            body: { secret: new FormData(resetForm).get('secret') }
        });
        dialog.close();
        show('Codice reimpostato. ' + resetTarget.username + ' deve rifare il login.', false);
    });
});

document.getElementById('reset-cancel').addEventListener('click', () => dialog.close());

run(load);
