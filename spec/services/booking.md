# Бронирование помещений

## Назначение

Бронирование аудиторий, коворкингов, переговорных и залов университета. Доступно студентам и сотрудникам;
часть помещений после брони требует согласования. Раздел сайта my.itmo.ru "Бронирование" и экран
Android-приложения.

## Хосты и авторизация

| Клиент | Базовый URL | Авторизация |
|---|---|---|
| Сайт my.itmo.ru | `https://my.itmo.ru/api/booking/...` | `Authorization: Bearer` токена my.itmo.ru (клиент `student-personal-cabinet`) |
| Приложение my.itmo 4.13.0 | `https://my.itmo.ru/api/booking/...` и `https://dev.my.itmo.su/api/booking/...` | `Authorization: Bearer` токена ITMO.ID клиента `is-app` |

Приложение ходит в тот же прокси сайта; две ручки (`users/status`, `users/event/mostPopular`) в release-сборке
по умолчанию направлены на `dev.my.itmo.su`. См. [../hosts.md](../hosts.md), [../auth.md](../auth.md).

Ответы обёрнуты в `{error_code, error_message, result}`; у бронирования `error_code` обычно `null` при успехе
(см. [../conventions.md](../conventions.md)). Отказ по дате начала приходит как ошибка сервера: HTTP 500 с
`error_code: "internal_server_error"` (строка, а не число) и причиной в `error_details`, см. ниже.

## Ручки

Что значат статусы и чем "проверено" в основных спецификациях сильнее, чем в исследовательских:
[легенда](../README.md#статусы).

| Метод | Путь | Что делает | Статус |
|---|---|---|---|
| GET | `/api/booking/dictionary/rooms/groups` | Группы помещений: `group_id`, `group_name`, `can_book_unconfirmed` | проверено |
| GET | `/api/booking/dictionary/rooms/categories?groupId` | Категории группы (обычно корпуса) с горизонтом брони `min_days`, `max_days` | проверено |
| GET | `/api/booking/rooms/roomsInCategory?categoryId` | Помещения категории: вместимость, этаж, адрес, оборудование, фото | проверено |
| GET | `/api/booking/rooms/roomBookings?categoryId&date&status=...` | Каждое помещение категории со своими бронями на дату; `status` повторяется | проверено |
| GET | `/api/booking/rooms/byName?search` | Поиск помещения по названию или номеру | проверено |
| GET | `/api/booking/users/status` | Телефон для предзаполнения формы: `{phone_number}` в виде `+7XXXXXXXXXX` | проверено |
| GET | `/api/booking/bookings/my` | Брони, созданные студентом или где он соорганизатор (`dateStart` в приложении) | проверено |
| GET | `/api/booking/bookings/statuses` | Справочник статусов `[{status_id, status_name}]` | проверено |
| GET | `/api/booking/users/event/mostPopular?counts` | Частые названия мероприятий для подсказки в форме: массив строк | проверено (2026-12-14) |
| POST | `/api/booking/bookings/` | Создать бронь: массив ровно из одного объекта; ответ - `[{status, booking_id}]` | проверено (2026-12-14) |
| PATCH | `/api/booking/bookings/` | Изменить бронь владельца в статусе 5: то же тело плюс `booking_id`, `event_name` | сайт |
| DELETE | `/api/booking/bookings/{id}` | Отменить свою бронь до начала; ответ `result: null`, повторная отмена - HTTP 400 `already_cancelled_booking` | проверено (2026-12-14) |

Приложение использует те же пути; `roomBookings` у него захардкожен со статусами `1,2,6,8`, список броней - с
`dateStart`. Отдельно в каталоге приложения: GET `https://dev.my.itmo.su/api/booking/users/status` и
GET `https://dev.my.itmo.su/api/booking/users/event/mostPopular?counts=2` (статус: приложение).

## Модели и правила

Порядок чтения: `groups` -> `categories?groupId` (горизонт `min_days..max_days` дней от сегодня) ->
`roomsInCategory?categoryId` (вместимость `min_cap..max_cap`, оборудование) -> `roomBookings?categoryId&date`
(занятость).

Статусы брони:

| id | Название | Занимает помещение | Можно отменить |
|---|---|---|---|
| 1 | Согласована | да | да |
| 2 | Отправлена | да | да |
| 3 | Отклонена | нет | нет |
| 4 | Проект | нет | да |
| 5 | На редактировании | да | да |
| 6 | На рассмотрении | да | да |
| 7 | Отменена | нет | нет |
| 8 | Выполнена | да | нет |

Сайт считает занятыми статусы 1, 2, 5, 6, 8; приложение - 1, 2, 6, 8. В группе с `can_book_unconfirmed: true`
(на 2026-12-15 это только группа 6 "Общий аудиторный фонд"; сайт сравнивает с её id, а не читает флаг) чужая
бронь не в статусе 1 время не занимает: на него можно подать свою, выбирает сотрудник. Своя бронь занимает время
в любом статусе из перечисленных. Согласование от флага не зависит: бронь переговорной группы 4 "Коворкинги и
переговорные" (флаг `false`) тоже создаётся в статусе 2 (проверено 2026-12-15). Новая бронь получает статус
"Отправлена", после DELETE - "Отменена" и остаётся в `bookings/my` (проверено).

Ответ POST (проверено 2026-12-14), HTTP 200:

```json
{"error_code": null, "error_message": null, "result": [{"status": 2, "booking_id": 123}]}
```

`booking_id` - id новой брони, `status` - её статус. Ответ DELETE: HTTP 200, `result: null`. Повторная отмена уже
отменённой брони (проверено 2026-12-14) - HTTP 400:

```json
{"error_code": "already_cancelled_booking", "error_message": "бронирование уже отменено", "error_details": {"end_datetime": "...", "name": "...", "room": {"room_id": 1, "room_name": "...", "room_number": "..."}}, "result": null}
```

`error_details` здесь - объект брони, а в отказе по дате - строка; `error_code` в обоих случаях строка.

Горизонт брони. Настоящий горизонт - в `dictionary/rooms/categories` (`min_days`, `max_days`; `max_days` у
большинства категорий `null`) и в `min_booking_days`, `max_booking_days` самого помещения из `roomsInCategory`. У
категории, вложенной в помещение, `min_days` и `max_days` всегда `null`. Граница исключающая: у категории с
`max_days: 7` сервер принял бронь на сегодня + 6 дней и отказал на сегодня + 7 (и в 08:00, и в 12:00), то есть
допустимы даты от сегодня до сегодня + `max_days` - 1 (проверено 2026-12-14). Какая из двух границ (категории или
помещения) действует, если они расходятся, не проверено.

Тело POST (сайт; проверено с пустыми и непустыми `co_bookers` и с пустым `equipment`, остальное - по коду сайта):

| Поле | Значение |
|---|---|
| `name` | Название мероприятия |
| `additional_info` | Комментарий, может быть пустой строкой |
| `participants` | Число участников; сайт держит его в пределах вместимости, сервер не проверяет |
| `contact_phone` | Сайт шлёт `+7 (XXX) XXX-XX-XX`, переформатируя `+7XXXXXXXXXX` из `users/status`; сервер формат не проверяет |
| `event_id` | `null` |
| `co_bookers` | Сайт: массив ISU (числа), проверено: сервер принимает, в `bookings/my` они приходят как `[{isu, fio}]`. Приложение: объекты `{isu, fio}`, не проверено |
| `start_datetime`, `end_datetime` | Московское время без зоны, `YYYY-MM-DD HH:mm` (в ответах `bookings/my` - ISO со смещением, `2026-12-17T08:00:00+03:00`) |
| `room_id` | Помещение |
| `equipment` | `[{equipment_id, equipment_name, count}]`, может быть пустым |
| `tech_support` | Сайт: `tech_support` (boolean); приложение: `need_tech_support` (всегда `false`). В ответе `bookings/my` такого ключа нет |

Тело PATCH (только по коду сайта, не вызывалось): массив из одного объекта `booking_id`, `room_id`,
`start_datetime`, `end_datetime`, `event_name`, `name` (оба - название мероприятия), `participants`,
`contact_phone`, `additional_info`, `co_bookers` (ISU), `equipment`, `tech_support`. Сайт предлагает изменение только
владельцу брони в статусе 5 "На редактировании". Ответ не известен.

Соорганизаторов сайт ищет через `GET /api/personalities/persons?q=...&offset=0&limit=50` (см.
[personalities.md](personalities.md)) и не даёт добавить самого себя. Сервер себя в соорганизаторах принимает
(проверено 2026-12-14: владелец был указан своим же соорганизатором).

Правила клиента сайта: 08:00-23:00, не меньше 30 минут, не в прошлом, в горизонте категории, без пересечения
с занятыми статусами, участники в пределах вместимости, телефон `+7 (XXX) XXX-XX-XX`. Отмена: только владелец,
статусы 1, 2, 4, 5, 6, до начала.

Сервер этих правил не проверяет (проверено 2026-12-14). Приняты (HTTP 200, бронь в статусе 2 создана, затем
отменена): конец раньше начала (09:00 -> 08:30), `participants: 5` при `max_cap: 1`, слот вне 08:00-23:00
(06:00-06:30), `contact_phone: "123"`. Пересечения тоже не проверяются, по крайней мере у одного владельца: пока
существовала бронь места на 08:00-08:30 (статус 2), тот же аккаунт создал ещё две на то же место - на тот же слот
08:00-08:30 и на пересекающийся 08:15-08:45 (обе HTTP 200, статус 2). Отклоняет ли сервер пересечение с чужой
бронью, не проверено. Клиент обязан проверять всё это сам, пересечения - по `roomBookings` перед созданием.

Единственная замеченная серверная проверка - дата начала. Отказ выглядит как ошибка сервера, HTTP 500:

```json
{"error_code": "internal_server_error", "error_message": "ошибка сервера", "error_details": "start_datetime is too late", "result": null}
```

`start_datetime is too late` - начало в прошлом, `start_datetime is too early` - дата за горизонтом. Других
значений `error_details` не наблюдалось.

Персональные данные в ответах:

- `roomBookings` содержит `owner_fio` и `owner_isu` чужих броней.
- `bookings/my` содержит ФИО владельца, телефон, соорганизаторов и поля `password_for_room`,
  `password_for_virtual_room`, ссылки на виртуальную комнату.

Форма элемента `bookings/my` (`result: {count, list}`, проверено 2026-12-14): `booking_id`, `start_datetime`,
`end_datetime` (ISO со смещением), `name`, `participants`, `owner_isu`, `owner_fio`, `contact_phone`,
`room {room_id, room_name, room_number, address, min_booking_days, max_booking_days}` (горизонт `null`),
`equipment`, `status {status_id, status_name}`, `invite`, `additional_info` (`null`, даже если POST отправил пустую
строку), `event`, `co_bookers` (`[{isu, fio}]`, пусто без соорганизаторов), `created_at`, `category {category_id, category_name}`, `building_id`,
`link_to_virtual_room`, `link_for_invite_to_virtual_room`, `password_for_virtual_room`, `password_for_room`.

Форма элемента `roomsInCategory`: `room_id`, `room_name`, `category {category_id, category_name, min_days: null,
max_days: null}`, `group {group_id, group_name, can_book_unconfirmed}`, `room_number`, `building_id`, `address`,
`area`, `floor` (наблюдались `null`), `min_cap`, `max_cap`, `min_booking_days`, `max_booking_days` (числа),
`equipment`, `photo_link`, `photo_link_extension`, `photo_link_small`, `photo_link_small_extension`.

Форма `roomBookings` (проверено 2026-12-14): список `{room_id, room_name, room_number, address, bookings}` для
каждого помещения категории; элемент `bookings` - `{booking_id, booking_name, start_datetime, end_datetime,
owner_isu, owner_fio, status {status_id, status_name}}`.

## Спецификация

Основные ручки - в [../openapi/my-itmo.yaml](../openapi/my-itmo.yaml) (тег `booking`), дополнительные - в
[../openapi/my-itmo-extra.yaml](../openapi/my-itmo-extra.yaml), примеры ответов дополнительных ручек - в
[../openapi/examples/](../openapi/examples/).

## Реализации

**my-itmo-api** (Kotlin Multiplatform, [библиотека этого репозитория](../../README.md)):

| Метод | Ручка |
|---|---|
| `itmo.booking.getRoomGroups` | `GET /api/booking/dictionary/rooms/groups` |
| `itmo.booking.getRoomCategories` | `GET /api/booking/dictionary/rooms/categories` |
| `itmo.booking.getRoomsInCategory` | `GET /api/booking/rooms/roomsInCategory` |
| `itmo.booking.getRoomBookings` | `GET /api/booking/rooms/roomBookings` (статусы передаёт вызывающий) |
| `itmo.booking.searchRooms` | `GET /api/booking/rooms/byName` |
| `itmo.booking.getUserStatus` | `GET /api/booking/users/status`; `NewRoomBooking.formatPhone` приводит телефон к виду формы |
| `itmo.booking.getPopularEventNames` | `GET /api/booking/users/event/mostPopular` |
| `itmo.booking.getMyBookings` | `GET /api/booking/bookings/my` (без `dateStart`) |
| `itmo.booking.getBookingStatuses` | `GET /api/booking/bookings/statuses` |
| `itmo.booking.createBooking` | `POST /api/booking/bookings/`: `Created` с `booking_id` и статусом; отказ по дате на HTTP 500 - `TooLate`, `TooEarly`; любой другой HTTP 500 - `MyItmoException.Http` |
| `itmo.booking.updateBooking` | `PATCH /api/booking/bookings/` (по коду сайта; читается только успех конверта) |
| `itmo.booking.cancelBooking` | `DELETE /api/booking/bookings/{id}`: `Cancelled`; HTTP 400 `already_cancelled_booking` - `AlreadyCancelled`; остальное - исключение |

Правила клиента (время, порядок начала и конца, длительность, горизонт, пересечения, вместимость, формат телефона,
кто может отменить или изменить) библиотека не проверяет: это задача приложения, сервер их тоже не проверяет.
Соорганизаторы, оборудование и техподдержка отправляются в формате сайта. Чужие ФИО и ISU из `roomBookings`
библиотека возвращает как есть, предупреждение - в KDoc.


**itmo-mcp** (TypeScript, [MCP-сервер](https://github.com/alllexey-dev/itmo-mcp)):

| Инструмент | Ручки |
|---|---|
| `itmo_booking_places` | `dictionary/rooms/groups`, `dictionary/rooms/categories` |
| `itmo_booking_search_rooms` | `rooms/byName` |
| `itmo_booking_availability` | `roomsInCategory`, `roomBookings` (статусы 1, 2, 5, 6, 8); чужие брони только как занятое время, имена и ISU отбрасываются |
| `itmo_get_room_bookings` | `bookings/my` |
| `itmo_booking_create_preview` | Проверяет время, горизонт, вместимость, пересечения, телефон (`users/status`), затем POST `bookings/` |
| `itmo_booking_cancel_preview` | `bookings/my`, проверки владельца, статуса и времени, затем DELETE `bookings/{id}` |

Изменения выполняются только после `itmo_confirm_action`. Соорганизаторы, оборудование, техподдержка и PATCH
не поддерживаются.

## Риски и открытые вопросы

- `roomsInCategory` иногда отвечает 500; чтения стоит повторять.
- Смысл `can_book_unconfirmed` взят из проверки пересечений в коде сайта; принимает ли сервер такую бронь поверх
  чужой несогласованной, живьём не проверялось.
- Формат `co_bookers` сайта (ISU) сервер принимает (проверено 2026-12-14, соорганизатором был сам владелец).
  Формат приложения (`{isu, fio}` в POST) и `need_tech_support` не проверялись. Получает ли уведомление
  соорганизатор, отличный от владельца, неизвестно.
- PATCH, его ответ и правила статуса 5 восстановлены по коду сайта, живьём не вызывались. Отказывает ли PATCH по
  дате начала так же, как POST, неизвестно.
- Сервер не проверяет время, длительность, вместимость, телефон и пересечения с бронями того же владельца
  (проверено 2026-12-14): некорректная или двойная бронь создаётся и, вероятно, уходит на согласование как есть.
  Проверки обязан делать клиент. Пересечение с чужой бронью не проверялось.
- Отказ по дате неотличим от сбоя по `error_code` (оба `internal_server_error` на HTTP 500); различать можно только
  по `error_details`, текст которого может измениться.
- Серверные лимиты (число активных броней, длительность) не известны.
- Ручки приложения на `dev.my.itmo.su` могут вести на тестовый стенд; переносить их на production без
  проверки нельзя.
