// One live connection to the server. The server only says "something changed"; the page reads again.
// When the connection drops it retries by itself, and every (re)connection asks for a full reread.
function openStream({ onChange, onState }) {
    function connect() {
        const source = new EventSource('/api/stream');
        source.onopen = () => {
            onState(true);
            onChange({ reconnected: true });
        };
        source.addEventListener('changed', event => onChange(JSON.parse(event.data)));
        source.onerror = () => {
            onState(false);
            source.close();
            setTimeout(retry, 5000);
        };
    }

    async function retry() {
        try {
            const response = await fetch('/api/me');
            if (response.status === 401) {
                location.assign('/login');
                return;
            }
        } catch (error) {
            // The server is still away: try the connection anyway, it reports the failure itself.
        }
        connect();
    }

    connect();
}
