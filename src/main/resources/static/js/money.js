// Euro text <-> integer cents, done on strings so no float ever touches a price.
function eurosToCents(text) {
    if (typeof text !== 'string') {
        return null;
    }
    const match = /^(\d{1,4})(?:[.,](\d{1,2}))?$/.exec(text.trim());
    if (!match) {
        return null;
    }
    return Number(match[1]) * 100 + Number((match[2] || '').padEnd(2, '0'));
}

function centsToEuros(cents) {
    const whole = Math.floor(cents / 100);
    return whole + ',' + String(cents % 100).padStart(2, '0');
}

if (typeof module !== 'undefined') {
    module.exports = { eurosToCents, centsToEuros };
}
