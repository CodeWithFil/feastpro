// Every call to the REST API goes through here: it adds the CSRF token and handles expired sessions.
async function apiFetch(path, options = {}) {
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;
    const headers = { [header]: token };
    if (options.body !== undefined) {
        headers['Content-Type'] = 'application/json';
    }

    let response;
    try {
        response = await fetch(path, {
            method: options.method || 'GET',
            headers,
            body: options.body === undefined ? undefined : JSON.stringify(options.body)
        });
    } catch (error) {
        throw new Error('Il server non risponde. Controlla la rete e riprova.');
    }

    if (response.status === 401) {
        location.assign('/login');
        throw new Error('Devi accedere.');
    }
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        throw new Error(problem.detail || 'Operazione non riuscita.');
    }
    return response.status === 204 ? null : response.json();
}
