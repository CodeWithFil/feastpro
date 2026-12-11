const form = document.getElementById('password-form');
const message = document.getElementById('message');

form.addEventListener('submit', async event => {
    event.preventDefault();
    message.hidden = true;
    const { currentPassword, newPassword, repeatedPassword } = Object.fromEntries(new FormData(form));
    try {
        if (newPassword !== repeatedPassword) {
            throw new Error('Le due password nuove non coincidono.');
        }
        await apiFetch('/api/me/password', { method: 'POST', body: { currentPassword, newPassword } });
        location.assign('/login?changed');
    } catch (error) {
        message.textContent = error.message;
        message.hidden = false;
    }
});
