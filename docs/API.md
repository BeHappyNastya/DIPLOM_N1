# API и схема данных
Base: http://localhost:3000/api через Nginx или Vite; напрямую http://localhost:3001/api. JSON. Для защищённых методов: Authorization: Bearer ACCESS_TOKEN.

| Метод | URL | Доступ | Данные |
|---|---|---|---|
| GET | /health | Все | — |
| GET | /currency/rates | Все | — |
| GET | /currency/convert?amount=100&from=USD&to=BYN | Все | amount, from, to |
| POST | /auth/register | Все | first_name, email, password, confirmPassword, terms, allow_messages, allow_marketing |
| POST | /auth/login | Все | email, password |
| POST | /auth/refresh | Все | refreshToken |
| GET/PATCH | /auth/me | Пользователь | PATCH: first_name, allow_messages, allow_marketing |
| GET | /places?q=&category=&continent= | Все | query params |
| GET | /places/:id/reviews | Все | — |
| POST | /places/:id/reviews | Пользователь | rating, review_text |
| POST | /places/reviews/:id/comments | Пользователь | comment_text |
| DELETE | /places/reviews/:id | Автор | — |
| GET | /favorites | Пользователь | — |
| POST/DELETE | /favorites/:id | Пользователь | — |
| POST | /routes/calculate | Пользователь | transport, points |
| GET/POST | /routes | Пользователь | POST: title, transport, points |
| PUT/DELETE | /routes/:id | Владелец | PUT: title, transport, points |
| GET/POST | /messages | Пользователь | POST: recipient_id, message_text |
| GET/POST | /partners | Пользователь | POST: company_name, company_type, phone, details |
| POST | /partners/:id/approve | Администратор | — |
| GET | /news | Все | — |
| POST | /news | Менеджер, администратор | title, body |
| GET | /news/pending | Администратор | — |
| POST | /news/:id/publish | Администратор | — |

Пример маршрута: `{ "title": "Париж", "transport": "foot", "points": [{"attraction_id":1,"day_number":1},{"attraction_id":2,"day_number":1}] }`. ID нужно получить через GET /places, не предполагать их порядок.
Результат расчёта: distance (метры), duration (секунды), geometry (GeoJSON LineString), source.

WebSocket: `ws://localhost:3000/ws/chat` через прокси (напрямую `ws://localhost:3001/ws/chat`) (стандартный WebSocket Spring). Первое текстовое сообщение JSON `{"token":"ACCESS_TOKEN"}` в течение 10 секунд. Сервер уведомляет получателя событием `{"event":"message:new"}` после сохранения сообщения. Получение содержимого — GET /messages с JWT. Проверка токена и статуса пользователя перед уведомлением; клиент подключается заново при обновлении токена и периодически обновляет список сообщений.

Валюты: `GET /currency/rates` возвращает `base`, `rates` (BYN за 1 единицу каждой валюты), `date`, `source`, `stale`. `GET /currency/convert` добавляет `amount`, `from`, `to`, `result`. Данные из НБРБ, формула `amount × rates[from] / rates[to]`, округление HALF_UP, 2 знака. Кэш 1 час, без вымышленных котировок. Интерфейс переводится на frontend посредством словарей, содержимое БД остаётся оригинальным.

```mermaid
erDiagram
 ROLES ||--o{ USERS : role_id
 USERS ||--o{ REVIEWS : user_id
 ATTRACTIONS ||--o{ REVIEWS : attraction_id
 REVIEWS ||--o{ COMMENTS : review_id
 USERS ||--o{ COMMENTS : user_id
 USERS ||--o{ FAVORITES : user_id
 ATTRACTIONS ||--o{ FAVORITES : attraction_id
 USERS ||--o{ ROUTES : user_id
 ROUTES ||--o{ ROUTE_POINTS : route_id
 ATTRACTIONS ||--o{ ROUTE_POINTS : attraction_id
 USERS ||--o{ MESSAGES : sender_id
 USERS ||--o{ MESSAGES : recipient_id
 USERS ||--o{ PARTNER_REQUESTS : user_id
 USERS ||--o{ NEWS : user_id
```

Схема первой версии упрощена по сравнению с рисунком 15 ТЗ: country, city, category, continent пока хранятся строками в attractions; отдельные таблицы переводов, изображений, организаций, жалоб, бронирований и платежей запланированы следующим этапом. Точные SQL определения: back/src/main/resources/schema.sql.

## Хранение данных (схема v0.3, сохранена в v0.4)

MySQL 8.4, InnoDB, `utf8mb4`. Таблицы создаёт Spring при запуске. Все идентификаторы и названия полей REST сохранены. Генерируемые ключи — `AUTO_INCREMENT` и JDBC generated keys. Отзывы и избранное используют `ON DUPLICATE KEY UPDATE`. Внешние ключи объявлены явно; комментарии и точки маршрута удаляются каскадно. Часовой пояс соединения и БД — UTC.

## Дополнения v0.5 (приоритет над старыми описаниями)

- `PATCH /api/auth/me`: `first_name`, `email`, `current_password`, `new_password`, `confirm_password`, `allow_messages`, `allow_marketing`. Текущий пароль нужен для смены почты или пароля. Пароль никогда не возвращается. Старый JWT остаётся действующим до истечения срока; полноценный отзыв всех сессий не реализован.
- `PUT /api/profile/avatar`: `{ "photo": "data:image/jpeg;base64,..." }` либо null для удаления. JPEG/PNG ≤ 1 MiB, размеры ≤ 2000×2000; сервер декодирует и повторно кодирует JPEG, один аватар на пользователя. Требуется JWT.
- `GET /api/profile/extras`: avatars, companions, reviews, notifications (входящие сообщения). `POST /api/profile/companions` `{name,notes}` и `DELETE /api/profile/companions/{id}`. Все данные доступны только владельцу.
- `POST /api/places/{id}/reviews` принимает rating, review_text, visited (YYYY-MM-DD), photo (data URL, optional). Старые клиенты без даты поддерживаются. Повторный отзыв пользователя на тот же объект: 409, не обновляет оценку. GET reviews дополнен visited и photo. DELETE удаляет отзыв владельца с деталями и комментариями; после удаления возможна новая публикация.
- `POST /api/routes` и `PUT /api/routes/{id}` сохраняют обычные title, transport, points и новый необязательный объект plan. Для совместимости поле transport — car/foot/bike; для смешанных переездов авторитетным является `plan.legs`.

```json
{
  "title":"Минск – Мир", "transport":"car",
  "points":[{"attraction_id":1,"day_number":1},{"attraction_id":2,"day_number":1}],
  "plan":{"start":"2026-12-10","currency":"BYN","notes":"Пример",
  "stays":[{"days":0,"hours":2},{"days":0,"hours":3}],
  "legs":[{"mode":"car","minutes":60,"km":100,"consumption":8,"fuelPrice":2,"ticket":"TEST","ticketPrice":5,"confirmed":false,"stationFrom":"","stationTo":""}]}
}
```

ID и метрики в примере условные. Java проверяет план и пересчитывает fuel, fuelCost, ticketCost, cost, minutes, km, finalArrival. `GET /api/routes` возвращает plan (JSON строка, которую React разбирает, или JSON объект в зависимости от драйвера). `POST /api/routes/calculate` по-прежнему выполняет запрос OSRM только для car, foot, bike. Для plane, rail, water UI использует вручную подтверждённые пользователем параметры, не утверждает наличие расписания. 

### Новые таблицы

| Таблица | Связь | Данные |
|---|---|---|
| user_avatars | users 1:0..1 | фото |
| review_details | reviews 1:0..1 | дата посещения, фото |
| route_details | routes 1:0..1 | план JSON |
| companions | users 1:N | имя и заметка |
| catalog_seed | attractions 1:N | ключ импортированной стартовой записи |

Таблицы добавляются без удаления старых. Сохранение маршрута и отзыва выполняется в транзакции. 
