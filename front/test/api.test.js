import test from 'node:test';
import assert from 'node:assert/strict';
import { request, chatUrl } from '../src/api.js';
import { translate } from '../src/i18n.js';

test('same-origin REST request forwards method, JSON and JWT', async (t) => {
  const fake = t.mock.method(globalThis, 'fetch', async () => ({ ok: true }));
  await request('/routes', 'POST', { title: 'Тэст 中文' }, 'test-token');
  assert.deepEqual(fake.mock.calls[0].arguments, ['/api/routes', {
    method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer test-token' },
    body: JSON.stringify({ title: 'Тэст 中文' }),
  }]);
  await request('/places?q=Paris');
  assert.deepEqual(fake.mock.calls[1].arguments, ['/api/places?q=Paris', { method: 'GET', headers: {} }]);
});
test('WebSocket URL follows HTTP/HTTPS and host', () => {
  assert.equal(chatUrl({ protocol: 'http:', host: 'localhost:3000' }), 'ws://localhost:3000/ws/chat');
  assert.equal(chatUrl({ protocol: 'https:', host: 'example.com' }), 'wss://example.com/ws/chat');
});
test('four languages and fallback', () => {
  for (const language of ['ru', 'be', 'en', 'zh']) {
    for (const key of ['Войти', 'Маршруты', 'Конвертер валют', 'Новости']) {
      assert.equal(typeof translate(language, key), 'string');
      if (language === 'en' || language === 'zh') assert.notEqual(translate(language, key), key);
    }
  }
  assert.equal(translate('ru', 'Новый ключ'), 'Новый ключ');
});
