# Свой курс v0.4.0 — React + Java + MySQL 8.4

Полный проект на основе v0.3: React 19 (SPA), Vite 7, Nginx, Java 21 / Spring Boot 3.5.16, Maven, Spring JDBC, MySQL 8.4, Docker Compose. Интерфейс RU/BE/EN/ZH; конвертер BYN/RUB/USD/EUR/CNY. REST API, Java backend, SQL-схема и функциональность интерфейса v0.3 сохранены; Next.js удалён. Инструкция рассчитана на Windows 10/11 и Git Bash.

## 1. Установите программы

- Docker Desktop: https://www.docker.com/products/docker-desktop/ — используйте WSL 2 и Linux containers. Если установщик попросит включить WSL, выполните `wsl --install` в PowerShell от администратора и перезагрузитесь.
- Git for Windows: https://git-scm.com/download/win (включает Git Bash).
- IntelliJ IDEA: https://www.jetbrains.com/idea/download/ — backend.
- WebStorm: https://www.jetbrains.com/webstorm/download/ — frontend.
- JDK 21, Maven 3.9 и Node.js 22.12+.12+ нужны только при разработке вне контейнеров. Для первого запуска Docker собирает всё самостоятельно. Отдельно устанавливать MySQL Server не требуется.
- MySQL Workbench или DBeaver — необязательный графический клиент базы данных.

Включите Docker Desktop, дождитесь запуска движка. В Git Bash проверьте:

```bash
git --version
docker --version
docker compose version
docker info
```

При ошибке связи с Docker проверьте, что Docker Desktop запущен, включён WSL 2 и выбран режим Linux containers.

## 2. Распакуйте архив

В проводнике Windows нажмите правой кнопкой на `svoy-kurs-react-v0.4.zip` → «Извлечь всё». Укажите `C:\Projects` (создайте каталог, если его нет). Получится `C:\Projects\svoy-kurs-react`. Если распаковщик создал дополнительную вложенную папку, откройте именно ту, где одновременно лежат `back`, `front`, `compose.yaml` и `README.md`.

В Git Bash:

```bash
cd /c/Projects/svoy-kurs-react
ls -la
```

## 3. Настройте .env

**Если вы уже запускали v0.3, сначала прочитайте раздел 10.** Не генерируйте новые пароли для существующего тома MySQL.

В корне проекта выполните:

```bash
bash setup-env.sh
```

Скрипт создаёт `.env` со случайными паролями и JWT-секретом. Существующий `.env` не перезаписывается. Если OpenSSL отсутствует, выполните `cp .env.example .env`, откройте файл в редакторе и замените все три значения на собственные длинные случайные строки (рекомендуются hex-строки). JWT_SECRET — не менее 32 байт. `.env` не отправляйте в GitHub; файл включён в `.gitignore`.

| Переменная | Назначение |
|---|---|
| MYSQL_ROOT_PASSWORD | Пароль администратора MySQL |
| MYSQL_PASSWORD | Пароль приложения svoy_app |
| JWT_SECRET | Подпись токенов |

Имя БД `svoy_kurs`, пользователь `svoy_app`. Контейнер MySQL создаёт их при первом запуске. Пароли в `.env` применяются при создании пустого тома; последующее редактирование файла не меняет уже существующие пароли в MySQL.

## 4. Первый запуск Docker Compose

Из корня проекта:

```bash
docker compose config --quiet
docker compose up --build -d
docker compose ps
docker compose logs -f back
```

Docker скачивает образы, собирает backend через Maven (включая JUnit) и frontend через npm (тесты Node.js, сборка Vite); готовые статические файлы раздаёт Nginx. При первом запуске нужен интернет. База должна перейти в healthy, затем запускается Java, которая создаёт 11 таблиц и добавляет 11 стартовых достопримечательностей, если каталог пуст. При успешном запуске Spring появится `Started Application`. Ctrl+C завершает просмотр логов, но не контейнеры.

| Адрес | Назначение |
|---|---|
| http://localhost:3000 | Сайт |
| http://localhost:3001/api/health | Проверка Java и БД напрямую |
| http://localhost:3000/api/health | Проверка прокси Nginx → Java |
| http://localhost:3001/api/places | Каталог |
| http://localhost:3001/api/currency/rates | Курсы валют |
| 127.0.0.1:3307 | MySQL для локального клиента |

Проверки:

```bash
curl http://localhost:3001/api/health
curl http://localhost:3000/api/health
curl http://localhost:3001/api/places
curl 'http://localhost:3001/api/currency/convert?amount=100&from=USD&to=BYN'
```

Ожидаемый ответ health: `{"status":"ok"}`. Все три порта привязаны к localhost, а не публичному сетевому интерфейсу. Внутри Docker backend подключается к `db:3306`, а не `localhost:3307`.

## 5. IntelliJ IDEA — backend

1. File → Open → `C:\Projects\svoy-kurs-react\back\pom.xml` (или папка `back`). Выберите Open as Project, подтвердите доверие к исходникам.
2. File → Project Structure → Project SDK → Java 21 (при отсутствии скачайте JDK через интерфейс IDE).
3. Maven tool window → Reload All Maven Projects. Основной класс `org.svoykurs.Application`.
4. Если используете полный Docker-режим, отдельно запускать Java из IDE не нужно. Редактируйте код и пересобирайте `docker compose up -d --build back`.
5. Для отладки вне контейнера остановите backend и запустите только БД: `docker compose stop back` и `docker compose up -d db`. Run → Edit Configurations → Application → Main class `org.svoykurs.Application`; установите переменные окружения (реальные MYSQL_PASSWORD и JWT_SECRET возьмите из своего `.env`): `DB_HOST=localhost`, `DB_PORT=3307`, `DB_NAME=svoy_kurs`, `DB_USER=svoy_app`, `DB_PASSWORD=ваш_пароль`, `JWT_SECRET=ваш_секрет`, `FRONT_ORIGIN=http://localhost:3000`. Не коммитьте эти секреты. Запустите конфигурацию; порт 3001 должен быть свободным.
6. Для unit-тестов вне Docker: `cd back && mvn test` (если Maven установлен локально).

## 6. WebStorm — frontend

1. File → Open → `C:\Projects\svoy-kurs-react\front`.
2. Settings → Languages & Frameworks → JavaScript Runtime / Node.js (название зависит от версии IDE) → Node.js 22.12+.
3. При Docker-режиме пересборка из корня: `docker compose up -d --build front`.
4. При разработке вне контейнера из корня: `docker compose stop front`, `docker compose up -d db back`. Затем в терминале WebStorm (папка `front`):

```bash
node -v
npm install
npm test
npm run dev
```

Откройте http://localhost:3000 (не 5173). Vite настроен на порт 3000 и проксирует `/api` и `/ws` на локальный backend 127.0.0.1:3001. Изменения JSX и CSS видны без пересборки контейнера. Не запускайте одновременно два frontend на порту 3000. При первой установке npm создаёт `package-lock.json`; добавьте его в Git, чтобы следующие установки использовали `npm ci`.

5. Для проверки production-сборки из `front`: `npm run build`, затем `npm run preview` (предварительно остановите dev-сервер). Папка `dist/` — готовые HTML, JS, CSS и ресурсы. `preview` только для локального тестирования; в Docker используется Nginx.
6. Для возвращения в Docker-режим остановите Vite через Ctrl+C и из корня выполните `docker compose up -d --build front`.

## 7. MySQL Workbench / DBeaver / командная строка

Создайте подключение MySQL TCP/IP: Host `127.0.0.1`, Port `3307`, Username `svoy_app`, Password — значение `MYSQL_PASSWORD` из `.env`, Database/schema `svoy_kurs`. При локальном доступе через Docker допускается незашифрованное соединение с извлечением публичного ключа для caching_sha2_password (в DBeaver — `allowPublicKeyRetrieval=true`, `sslMode=DISABLED`). Это исключительно локальная настройка, не для production.

Альтернативно из Git Bash:

```bash
winpty docker compose exec db mysql -u svoy_app -p svoy_kurs
```

Если winpty недоступен, используйте `docker compose exec db mysql -u svoy_app -p svoy_kurs` в PowerShell. Введите пароль приложения при запросе. SQL-команды:

```sql
SELECT VERSION();
SHOW TABLES;
SELECT role_id, role_name FROM roles;
SELECT category, COUNT(*) FROM attractions GROUP BY category;
SHOW CREATE TABLE route_points;
```

Версия должна начинаться с `8.4.`. Команда `exit` завершает SQL-клиент. Можно также выполнить запрос из IDE Database tool window, если доступен.

## 8. Проверка функциональности

- Регистрация: пароль от 10 символов, буква и цифра; подтвердить условия. Войти, изменить настройки приватности.
- Каталог: поиск и фильтрация, карта и глобус. Создать и сохранить маршрут из двух мест; проверить изменения и удаление. OSRM требует интернет.
- Избранное: повторное добавление не создаёт дубликат; отзыв одного пользователя об объекте обновляется. Добавьте комментарий.
- Зарегистрируйте второго пользователя с разрешёнными личными сообщениями, проверьте отправку, получение и обновление списка.
- Языки: переключите RU/BE/EN/中文, перезагрузите страницу. Подписи интерфейса сохраняются; оригинальный контент БД не переводится автоматически.
- Валюты: откройте конвертер, проверьте пять валют, дату курса и результат. Курсы НБРБ приводятся к BYN за единицу, кэшируются на час; при недоступности используются последние успешные данные с отметкой, а если кэша нет — ошибка 503. Вымышленные курсы не используются.
- После `docker compose restart back` проверьте, что пользователь и маршрут сохранились.

Подробные API и связи таблиц: `docs/API.md`. Дополнительный скрипт `scripts/smoke-test.mjs` выполняет интеграционные проверки на запущенном приложении (создаёт два тестовых аккаунта и данные; запускать только в учебной базе). Требует Node.js 22.12+:

```bash
node scripts/smoke-test.mjs
# Дополнительно — через Nginx:
API_URL=http://localhost:3000/api node scripts/smoke-test.mjs
```

### Администратор и каталог

Зарегистрируйте аккаунт, затем из корня:

```bash
docker compose exec back java -jar /app/app.jar make-admin admin@example.com
docker compose exec back java -jar /app/app.jar import-catalog
```

Замените email на настоящий зарегистрированный. Импорт пытается довести количество до 300 достопримечательностей и 100 отелей из Wikidata, зависит от доступности и полноты источника; проверяйте результат. Реальные отзывы не генерируются. Войдите заново после назначения роли.

## 9. Остановка, сохранение и резервная копия

```bash
docker compose stop
docker compose up -d
docker compose down
```

`down` удаляет контейнеры, но не том `mysql_data`. `down -v` **удаляет всю базу**, включая аккаунты, отзывы и маршруты; используйте только для намеренного полного сброса учебной базы. Перед обновлением сделайте резервную копию.

Из Git Bash (пароль читается внутри контейнера; файл резервной копии не публиковать):

```bash
docker compose exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump --single-transaction --no-tablespaces -u "$MYSQL_USER" "$MYSQL_DATABASE"' > backup.sql
```

Проверьте, что команда завершилась успешно и файл не пуст. Для восстановления в **пустую** БД той же версии (остановите back и не используйте поверх важных данных):

```bash
docker compose exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < backup.sql
```

## 10. Обновление с v0.3 и миграция старой MS SQL

### Если v0.3 (MySQL 8.4) уже установлена

Схема базы не менялась. В `compose.yaml` намеренно сохранено имя проекта `svoy-kurs-mysql`, поэтому при стандартном запуске используется тот же том MySQL. Это позволяет сохранить аккаунты, отзывы и маршруты. Не запускайте старую и новую версии параллельно.

1. В старой папке v0.3 создайте резервную копию (раздел 9), затем выполните `docker compose down` (без `-v`).
2. Скопируйте старый `.env` в корень новой папки, не меняя пароли и JWT_SECRET. Если ранее запускали с особым `-p` или `COMPOSE_PROJECT_NAME`, используйте то же имя проекта и в новой версии.
3. Из новой папки выполните `docker compose up --build -d`. Проверьте прежний аккаунт и данные. Для проверки тома используйте `docker volume ls` (по умолчанию `svoy-kurs-mysql_mysql_data`).
4. Если нужна независимая пустая учебная база, задайте другое имя проекта `docker compose -p svoy-kurs-react-test ...` для всех команд; предварительно остановите старые контейнеры, чтобы освободить порты. Не удаляйте старый том.

### Если переходите с MS SQL (v0.2)

Новая версия запускается с чистой MySQL 8.4. Данные и том Microsoft SQL Server не совместимы с MySQL и автоматически не переносятся. Если старые данные нужны, сначала сделайте резервную копию SQL Server, сохраните старый проект и том. Для переноса потребуется отдельный экспорт/импорт с сохранением идентификаторов и внешних связей и проверка типов, дат, количества строк и автоинкрементов. Такой ETL в архив не включён. Не подключайте старый том SQL Server к MySQL. Остановите старые контейнеры перед запуском новой версии, чтобы не конфликтовали порты 3000/3001.

## 11. GitHub

Если репозиторий новый, из корня:

```bash
git init
git add .
git status
git commit -m "Migrate frontend to React and Vite"
git branch -M main
git remote add origin https://github.com/YOUR_NAME/YOUR_REPO.git
git push -u origin main
```

Если уже есть репозиторий, сделайте бэкап, `git switch -c migration/react-vite`, замените исходные файлы этой версией, сохранив `.git` и существующий `.env` от MySQL 8.4. Удалите прежнюю папку `front/app/` и старые файлы Next.js, включая несовместимый package-lock.json (если он был). Не удаляйте `.git` и не заменяйте рабочие секреты. Проверьте `git status` и откройте pull request после тестирования. `.env`, backup.sql, `.idea`, `target`, `node_modules`, `dist` не публикуются.

## 12. Устранение ошибок

- `port is already allocated`: остановите старые контейнеры или локальный процесс; `docker ps` покажет занятые порты Docker. Для MySQL можно изменить только внешний порт 3307 в compose.yaml, скорректировав настройки IDE/Workbench.
- `Access denied`: проверьте пароль приложения и старый том. Изменение `.env` после первого запуска само по себе пароль не обновляет.
- `db unhealthy`: `docker compose logs db`; проверьте пароль, свободное место и наличие Linux containers.
- `MySQL startup failed`: `docker compose logs back` — проверьте JDBC, инициализацию и доступность БД.
- Ошибка скачивания зависимостей: проверьте интернет, прокси и доступ Docker к Docker Hub, Maven Central, npm.
- 502 Bad Gateway на сайте: Nginx запущен, но Java ещё не готова. Проверьте `docker compose logs back` и `curl http://localhost:3001/api/health`. После исправления обновите страницу.
- Карта/маршруты/курсы не работают: нужны внешние сервисы MapLibre/OSRM/НБРБ. Смотрите логи и Network в браузере.

## 13. Архитектура и ограничения

`front/` — React 19 SPA, Vite 7 и Nginx; `back/` — Java 21, Spring Boot, JDBC, JWT, WebSocket; `compose.yaml` — три контейнера. `back/src/main/resources/schema.sql` содержит схему MySQL, а `Application.java` выполняет её по отдельным SQL-операторам. `Api.java` получает сгенерированные ключи через JDBC; обновление отзывов/избранного — атомарное MySQL upsert; одобрение партнёров — транзакция с SELECT FOR UPDATE. Unicode `utf8mb4` подходит всем четырём языкам. Локальный JDBC использует отдельного пользователя, UTC и незашифрованное соединение; для публичного сервера необходимы TLS, безопасное управление секретами, резервное копирование и аудит безопасности.

### Структура frontend

```text
front/
├── index.html               # HTML оболочка, #root
├── vite.config.js           # dev/preview + прокси API и WebSocket
├── nginx.conf               # production proxy и выдача dist
├── Dockerfile               # npm build → nginx runtime
├── package.json
├── public/hero.svg
├── src/
│   ├── main.jsx             # createRoot, подключение CSS
│   ├── App.jsx              # экраны, состояние, авторизация
│   ├── api.js               # REST-запросы и адрес WebSocket
│   ├── i18n.js              # словари интерфейса
│   ├── styles.css
│   └── components/
│       ├── TravelMap.jsx
│       └── CurrencyConverter.jsx
└── test/api.test.js
```

В production браузер обращается к Nginx на localhost:3000 (в контейнере 80); `/api/*` и `/ws/*` проксируются к `back:3001` через внутреннюю сеть Docker. В dev-режиме это делает Vite. Java обращается к `db:3306`. REST API и WebSocket сохранены, но клиент больше не содержит жёстко заданного localhost:3001. Приложение SPA: экраны переключаются состоянием React (без React Router и SSR). Сессия JWT в памяти, при перезагрузке нужен повторный вход; язык и валюта в localStorage.

```mermaid
flowchart LR
  Browser[Browser] --> Front[React / Nginx :80]
  Front -->|REST JSON / WebSocket| Java[Spring Boot :3001]
  Java -->|JDBC| DB[(MySQL :3306)]
  Java --> External[OSRM / NBRB]
  Browser --> Tiles[MapLibre / OSM tiles]
```

Миграция frontend не означает завершение всех пунктов первоначального ТЗ. По-прежнему не реализованы реальные платежи и бронирования, Google OAuth, сброс пароля, полноценная модерация/админ-панель, переводы пользовательских данных, загрузка реальных отзывов и новостей, совместное редактирование маршрутов и полная модель БД из ТЗ. Каталог: 11 стартовых объектов плюс импорт. Конвертация — отдельный инструмент, не динамическая переоценка отелей. В пояснительной записке замените Microsoft SQL Server на MySQL 8.4, NestJS на Spring Boot, Socket.IO на Spring WebSocket и обновите SQL-диаграмму; вместо Next.js опишите React SPA, Vite и Nginx.

Версия backend в pom.xml остаётся 0.3.0, поскольку серверный исходный код не менялся.

Результаты проверки и границы тестирования: `docs/VALIDATION.md`.
