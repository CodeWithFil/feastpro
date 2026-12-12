const test = require('node:test');
const assert = require('node:assert');
const { eurosToCents, centsToEuros } = require('../../main/resources/static/js/money.js');

test('converts euro text to cents', () => {
    assert.strictEqual(eurosToCents('2'), 200);
    assert.strictEqual(eurosToCents('2,5'), 250);
    assert.strictEqual(eurosToCents('2.50'), 250);
    assert.strictEqual(eurosToCents(' 0,05 '), 5);
    assert.strictEqual(eurosToCents('1000'), 100000);
    assert.strictEqual(eurosToCents('0'), 0);
    assert.strictEqual(eurosToCents('19,99'), 1999);
    assert.strictEqual(eurosToCents('0,29'), 29);
});

test('refuses what is not a price', () => {
    for (const text of ['', ' ', 'abc', '2,505', '-1', '1,2,3', '2 euro', '€2', '.5', '2,', null, undefined]) {
        assert.strictEqual(eurosToCents(text), null, String(text));
    }
});

test('shows cents as euros', () => {
    assert.strictEqual(centsToEuros(0), '0,00');
    assert.strictEqual(centsToEuros(5), '0,05');
    assert.strictEqual(centsToEuros(250), '2,50');
    assert.strictEqual(centsToEuros(100000), '1000,00');
});
