# Проверки v0.4.0 — React SPA

## Выполнено в среде подготовки

- `npm test` (Node.js 22.16.0): 3/3 теста прошли — формирование REST-запроса, JSON и JWT, URL WebSocket для HTTP/HTTPS, перевод четырёх языков и fallback словаря. Fetch в тесте подменяется; это не запрос к Java.
- Синтаксический разбор 8 JS/JSX-файлов парсером TypeScript, проверка локальных импортов.
- Синтаксическая проверка Nginx (`nginx -t`) и фактический запуск Nginx с временным тестовым HTML и mock backend на локальном порту. Проверены выдача HTML, SPA fallback, 404 отсутствующих assets, кэширование assets, POST с query string и JSON/Unicode, передача Authorization, WebSocket upgrade и Origin. В тестовой конфигурации заменены порт, root и адрес back на временные локальные значения; Docker DNS и реальный Java backend не проверялись.
- Разбор YAML Docker Compose: MySQL 8.4, порт Nginx 80, внешний порт 3000, сохранено имя compose-проекта и тома. Это статическая проверка, не `docker compose config`.
- Все 17 файлов backend побайтно совпадают с v0.3, включая schema.sql, pom.xml и unit-тесты. Из frontend удалены Next.js, `next/dynamic`, App Router и директивы `use client`.

## Не проверено

Установка npm-зависимостей и `npm run build` не выполнены: DNS registry.npmjs.org в среде недоступен (EAI_AGAIN). Maven и Docker отсутствуют. Не выполнены Maven compile/package/JUnit, полный запуск MySQL, проверка Vite dev/preview, браузерный рендеринг React/MapLibre, живой smoke-test или Docker DNS. Пакетный lock-файл не создан, потому что npm install не выполнен. При первой успешной установке сохраните package-lock.json в репозитории. Версии зависимостей ограничены выбранными major-версиями; это не аудит уязвимостей.

Проверка на вашем компьютере: разделы 4, 6 и 8 README.md. Дополнительно можно выполнить `API_URL=http://localhost:3000/api node scripts/smoke-test.mjs` из корня (в учебной базе), чтобы проверить API через Nginx. Для WebSocket и интерфейса вручную проверьте два аккаунта, маршруты, переключение языков и конвертер.

Справочные материалы: https://v7.vite.dev/guide/migration.html, https://vite.dev/config/server-options, https://nginx.org/en/docs/http/websocket.html.
