# Заявки и справки

## Назначение

Электронные заявления и справки студента: справка об обучении, заявления в деканат и другие подразделения
(около 80-90 шаблонов в 15 категориях). Студент выбирает шаблон, заполняет форму, отправляет, следит за статусом,
скачивает PDF заявления и готовые документы, может отозвать необработанную заявку. Раздел сайта my.itmo.ru
"Заявки" и одноимённый экран Android-приложения.

Есть два поколения:

| Поколение | Что это | Состояние |
|---|---|---|
| Legacy `/api/requests/*` | Шаблоны с полями `fields_data`, видимость полей считает сервер | Основной каталог, работает |
| v2 `/api/requests/v2/*` | Формы SurveyJS (`schemaJson`) и процессы на стороне сервера | Для студента живая только форма `p100` (электронная справка с места учёбы) |

## Хосты и авторизация

| Клиент | Базовый URL | Авторизация |
|---|---|---|
| Сайт my.itmo.ru | `https://my.itmo.ru/api/requests/...` | `Authorization: Bearer` токена my.itmo.ru (клиент `student-personal-cabinet`) |
| Приложение my.itmo 4.13.0 | `https://applications.itmo.pro/api/v1/requests/...` | `Authorization: Bearer` токена ITMO.ID клиента `is-app` |

Приложение знает только legacy-ручки; пути после префикса совпадают с сайтом. См. [../hosts.md](../hosts.md),
[../auth.md](../auth.md). Ответы обёрнуты в `{error_code, error_message, result}`; в v2 при успехе
`error_code` - `null`, ошибки строковые (`access_denied`) ([../conventions.md](../conventions.md)).

## Ручки

Что значат статусы и чем "проверено" в основных спецификациях сильнее, чем в исследовательских:
[легенда](../README.md#статусы).

Пометка "(GET снят)" означает, что ответ получен вживую при исследовании, но со схемой не сверялся.

### Legacy: `/api/requests/*`

| Метод | Путь | Что делает | Статус |
|---|---|---|---|
| GET | `/api/requests/all` | Каталог шаблонов по категориям: `{id, name, color, icon, order, requests[{id, name, category_id, type}]}` | проверено |
| GET | `/api/requests/{templateId}` | Схема формы шаблона, ответственные подразделения, можно ли подать сейчас | проверено |
| GET | `/api/requests/dict/{dictionaryId}?field&q&dep` | Варианты поля-справочника; `dep` - значение поля, от которого он зависит | проверено |
| POST | `/api/requests/form_update` | Пересчёт видимых полей после изменения одного поля, без побочных эффектов | проверено |
| POST | `/api/requests/upload` | Загрузка вложения, multipart-поле `file`; `result.name` идёт значением поля типа `file` | сайт |
| POST | `/api/requests/send` | Подать заявку; проверено 2026-10-05 на шаблоне справки 2706 и откатано отменой | проверено |
| GET | `/api/requests/my` | Свои заявки: `id`, `name`, `notice`, `status`, `status_name`, `template_id`, `created_at`, `updated_at` | проверено |
| GET | `/api/requests/my/{requestId}` | Детали заявки: введённые поля, статус, файлы для печати | проверено |
| GET | `/api/requests/my/{requestId}/download` | PDF поданного заявления; им же скачиваются файлы для печати (`print_file_path` - id заявки) | проверено |
| DELETE | `/api/requests/my/{requestId}` | Отозвать заявку, если она не обработана и не отклонена; необратимо; проверено 2026-10-05 | проверено |
| GET | `/api/requests/file/{fileId}` | Файл-приложение шаблона (`template_files[].file_id`), ссылка в форме; на чужой id - HTTP 200 с пустым телом | сайт |
| GET | `/api/requests/files/my/{data}` | Файл, загруженный в поле поданной заявки (`entered_fields[].data`); на чужой id - HTTP 200 с пустым телом | сайт |

Приложение: те же пути на `https://applications.itmo.pro/api/v1/requests/...` (`all`, `{id}`, `dict/{id}`,
`form_update`, `upload`, `send`, `my`, `my/{id}` GET и DELETE, `my/{id}/download`, `file/{templateId}`,
`files/my/{data}`). Статус: приложение.

### v2 (SurveyJS): `/api/requests/v2/*`, ручки студента

| Метод | Путь | Что делает | Статус |
|---|---|---|---|
| GET | `/api/requests/v2/forms` | Доступные формы по категориям: `[{id, code, name, icon, color, sortOrder, forms[{id, name, description, version, alias}]}]` | проверено |
| GET | `/api/requests/v2/forms/{alias}` | Форма: `name`, `description`, `htmlNote`, `category`, `version`, `schemaJson` (строка), `alias`, `accessCodes` | проверено |
| GET | `/api/requests/v2/categories` | Категории форм | проверено |
| GET | `/api/requests/v2/dictionaries` | Список справочников `[{code, name}]` | проверено |
| POST | `/api/requests/v2/dictionaries/resolve?code&...` | Варианты справочника для вопроса формы; POST только для чтения, тело - контекст формы, в параметрах код, фильтр, `skip`, `take` | сайт |
| GET | `/api/requests/v2/prefills` | Описания предзаполнений (GET снят: пустой массив) | сайт |
| POST | `/api/requests/v2/prefills/resolve` | Значение предзаполнения для вопроса формы; только чтение | сайт |
| POST | `/api/requests/v2/requests` | Подать заявку: `{alias, payloadJson}`, `payloadJson` - JSON-строка данных SurveyJS; в ответе `id` | сайт |
| GET | `/api/requests/v2/requests/mine` | Свои заявки v2 | проверено |
| GET | `/api/requests/v2/requests/{id}` | Детали заявки v2: `status`, `statusCode`, `createdAt`, `files` | сайт |
| GET | `/api/requests/v2/requests/{id}/files/{variable}` | Готовый файл (подписанная справка): `{base64Content, contentType, filename}` | сайт |
| GET | `/api/requests/v2/platform-roles/me` | Роль в платформе: `{userId, role, explicit}` (GET снят) | сайт |
| GET | `/api/requests/v2/requests/task-counts` | Счётчики задач: `{ownRequestTasks, assignedRequestTasks}` | проверено |
| GET | `/api/requests/v2/tasks/mine/request-ids` | Заявки, где у пользователя есть задача | проверено |
| GET | `/api/requests/v2/tasks/mine/by-request/{id}` | Задача пользователя по заявке | сайт |
| POST | `/api/requests/v2/tasks/{id}/complete` | Выполнить задачу процесса (исполнитель или согласующий) | сайт |

Отзыва заявки студентом в v2 нет. Вне рамок документа - администрирование v2 (роль `EDITOR` и выше):
`processes*` (GET вернул `access_denied`, "Role EDITOR is required"), `access-definitions*`, `dictionaries/admin*`,
`dictionaries/test`, `platform-roles*`, `context-enrichments`, `users`, `tasks`, `requests/my-tasks`,
`requests/observed*`, PUT `categories`, POST и PUT `forms`. Статус: сайт.

## Модели и правила

### Форма legacy

| Тема | Правило |
|---|---|
| Шаблон | `template_name`, `template_description` (HTML), `template_files`, `responsible_units[] {dep_name, dep_link}`, `unique_flag`, `user_can_apply_now`, `user_cannot_apply_now_reason`, `fields_data[]` |
| Поле | `field_id`, `field_name`, `field_type`, `required_field_flag`, `disabled_field_flag`, `show_condition_flag` (видно изначально), `dictionary_id`, `dependent_field_id`, `multiple_choice`, `default_value`, `init_dictionary {id, text}`, `field_note`; у `multiple_field` ещё `multiple_field_data` и `multiple_field_max_block` (см. ниже) |
| Типы | `text`, `number`, `date`, `date_time`, `dictionary`, `file`, `multiple_field` |
| Начальное состояние | Значение справочника - `init_dictionary.id`, остальных - `default_value` |
| Справочник | Варианты `{id, text}`, `id` строкой; зависимый справочник запрашивается с `dep` = значение поля `dependent_field_id`. Сайт повторяет запрос с `q` = введённый текст на каждое нажатие: большие справочники (люди, студенты, события) ищутся на сервере, ответ без `q` - только первая страница (сайт) |
| Вложения шаблона | `template_files[{file_id, file_name}]`; файл - `GET /api/requests/file/{file_id}` (сайт) |

### Поля `file` и `multiple_field` (сайт)

Всё в этом разделе взято из кода сайта (клиент Nuxt, компоненты формы `FileUpload` и `MultipleField`), живьём не
вызывалось.

- **Загрузка.** `POST /api/requests/upload`, `multipart/form-data` с одной частью `file` (имя и тип файла ставит
  браузер), без id шаблона или поля. Успех - `error_code` 0, значение поля - `result.name`. Один файл на поле, на
  клиенте нет ограничений размера и типа; их пишут только текстом в `field_note`. Удаление файла на сайте сервер не
  вызывает.
- **Значение `file`** в `send` и `form_update` - `result.name` как строка, пустое - `""`.
- **`multiple_field_data`** - подполя блока: `{name, type, required, notice, size, dictionary, dependsId}`. `type`:
  `text`, `number`, `date`, `dictionary`, `file`; остальное сайт показывает названием типа без ввода. `dictionary` -
  id справочника, `dependsId` - id поля ВЕРХНЕГО уровня, от значения которого зависит справочник; `size` `S` -
  узкое поле, `text` с `size` - однострочный.
- **`multiple_field_max_block`** - предел числа блоков; `null` - без предела (без ключа сайт не даёт
  добавить второй блок: его проверка сравнивает с `undefined`).
- **Справочник подполя:** `GET /api/requests/dict/{dictionary}?field=<id поля multiple_field>&q=<текст>&dep=<значение
  поля dependsId>`. Смена поля `dependsId` очищает этот столбец во всех блоках.
- **Значение `multiple_field`** в `send` и `form_update` - JSON-строка массива блоков, в каждом значения подполей по
  порядку `multiple_field_data`: текст и число как введены, дата `DD.MM.YYYY`, справочник - id варианта, файл -
  `result.name` загрузки, пустое - `""`. Пример (синтетический):
  `{"field_id":"23","field_type":"multiple_field","value":"[[\"A\",\"05.03.2026\",\"31\",\"\"]]"}`. Нетронутое поле
  сайт отправляет одним блоком пустых строк.
- **Ошибки блоков:** `error_info.obj_list[{part_number, field_number, error_text}]`, номера с 1; `field_number`
  `null` - ошибка всего блока. Если `obj_list` есть, сайт показывает его вместо `text`.
- **Детали поданной заявки:** у поля `file` - `data` (имя сохранённого файла) и `file_name`, файл -
  `GET /api/requests/files/my/{data}` (ответ сайт читает как blob); у `multiple_field` - `multiple_data {headers[{name}],
  values[[...]]}`, `null` в `values` сайт пропускает.

### form_update

- Тело `{changed_field, current_values[]}`; `changed_field` - числовой id изменённого поля.
- `current_values` должен содержать каждое поле формы: `{field_id: "строка", field_type, value}`, где `field_type`
  указывается только для полей не-справочников, пустое значение - `""`.
- Если чего-то не хватает, сервер отвечает HTTP 400, `error_code` 101 "Can not parse JSON". Формат снят с живого
  трафика браузера.
- Ответ `{show[], hide[]}` - id полей, которые стали видимыми или скрытыми.

### send

- Тело `{request_id: templateId, values[{field_id, field_type, value}]}`.
- Кодирование `value`: справочник - id варианта (через запятую при множественном выборе), `date` - `DD.MM.YYYY`,
  `date_time` - `DD.MM.YYYY HH:mm`, остальное - строка.
- Значения скрытых полей не отправлять.
- Ошибки валидации: HTTP 400, `error_code` 112, `error_message` "Ошибка валидации заявки", в `result` -
  `error_list[{id, error_info: {text, obj_list}}]` и `error: null`. `id` - числовой id поля, `text` - причина
  ("Заполните поле"), `obj_list` и `error` видели только null. Проверено 2026-12-14 на шаблоне 2706 с пустыми
  обязательными справочниками: заявка не создалась, тело запроса (только видимые поля, `field_id` строкой)
  сервер разобрал. Прежнее описание `error_list[{field_id, error_text}]` было неверным.
- Успех - `result.reqId`.
- Значения полей `file` и `multiple_field` - см. раздел выше (сайт).
- `reqId` используется в записи в электронную очередь для очередей с шаблоном ([queues.md](queues.md)) и в смене
  категории общежития ([dormitory.md](dormitory.md), шаблон 5587).

### Статусы

| Где | Поля |
|---|---|
| Список `my` | `status` (число) и `status_name` (текст), `notice` - комментарий подразделения |
| Детали `my/{id}` | `request_status`, `request_state`, `request_status_tag`: `processed`, `rejected` или другое; `entered_fields[] {field_id, name, type, data}`, `print_files[] {print_file_name, print_file_path}` |
| Известное соответствие | `status` 1, `status_name` "Обработана" в списке - `request_status_tag` `processed` в деталях (живая проверка 2026-12-14, 11 заявок 6 шаблонов, у всех так); другие значения не известны |
| Поле `file` в деталях | Ключа `data` нет совсем, только `field_id`, `name`, `type` (живая проверка 2026-12-14) |
| Файлы для печати | `print_file_path` равен id самой заявки (во всех 11 заявках живой проверки 2026-12-14); файл - `GET my/{print_file_path}/download`, ответ `application/pdf` |
| Отмена | Разрешена, пока `request_status_tag` не `processed` и не `rejected` |
| v2 | Финальные `status`: `PROCESSED`, `REJECTED` |

Полные схемы legacy: `RequestTemplate`, `RequestField`, `RequestOption`, `RequestSummary`, `RequestDetails` в
[../openapi/my-itmo.yaml](../openapi/my-itmo.yaml). v2 в спецификацию не входит.

## Спецификация

Основные ручки - в [../openapi/my-itmo.yaml](../openapi/my-itmo.yaml) (тег `requests`), дополнительные - в
[../openapi/my-itmo-extra.yaml](../openapi/my-itmo-extra.yaml), примеры ответов дополнительных ручек - в
[../openapi/examples/](../openapi/examples/).

## Реализации

**my-itmo-api** (Kotlin Multiplatform, [библиотека этого репозитория](../../README.md)):

| Метод | Ручка |
|---|---|
| `itmo.requests.getMyRequests` | `GET /api/requests/my` |
| `itmo.requests.getMyRequest` | `GET /api/requests/my/{requestId}` |
| `itmo.requests.downloadMyRequest` | `GET /api/requests/my/{requestId}/download` (байты PDF) |
| `itmo.requests.getRequestCatalog` | `GET /api/requests/all` |
| `itmo.requests.getRequestTemplate` | `GET /api/requests/{templateId}` |
| `itmo.requests.getRequestDictionary` | `GET /api/requests/dict/{dictionaryId}?field&q&dep` |
| `itmo.requests.updateRequestForm` | `POST /api/requests/form_update` |
| `itmo.requests.submitRequest` | `POST /api/requests/send`; ошибки валидации (HTTP 400, код 112) - `RequestSubmitResult.Invalid` |
| `itmo.requests.cancelMyRequest` | `DELETE /api/requests/my/{requestId}` |
| `itmo.requests.uploadRequestFile` | `POST /api/requests/upload` (сайт) |
| `itmo.requests.downloadRequestTemplateFile` | `GET /api/requests/file/{fileId}` (сайт) |
| `itmo.requests.downloadMyRequestFile` | `GET /api/requests/files/my/{data}` (сайт) |
| `itmo.requests.getRequestFormsV2` | `GET /api/requests/v2/forms` |

Библиотека читает, подаёт и отзывает заявки legacy, в том числе с полями `file` и `multiple_field`
(`RequestFormValue.file`, `RequestFormValue.blocks`), скачивает вложения шаблона и файлы поданной заявки. Из v2
есть только список форм; схема SurveyJS, подача и заявки v2 не реализованы. Файлы для печати скачиваются через
`downloadMyRequest` по `RequestPrintFile.downloadId` (`print_file_path` - id заявки).

**itmo-mcp** (TypeScript, [MCP-сервер](https://github.com/alllexey-dev/itmo-mcp)):

| Инструмент | Ручки |
|---|---|
| `itmo_requests_catalog` | `all`, фильтр по подстроке |
| `itmo_request_form` | `{templateId}`, `dict/{id}` для справочников (до 40 вариантов на поле) |
| `itmo_get_requests` | `my` |
| `itmo_get_request_details` | `my/{id}` |
| `itmo_request_submit_preview` | `{templateId}`, `all`, `dict/{id}`, `form_update` на каждое заданное поле, затем после `itmo_confirm_action` - POST `send` |
| `itmo_request_cancel_preview` | `my/{id}` и проверка статуса, затем после `itmo_confirm_action` - DELETE `my/{id}` |

Правила itmo-mcp:

- Шаблоны и категории, совпадающие с отчислением, академическим отпуском, переводом или восстановлением,
  отклоняются: такие заявления студент подаёт сам.
- Заполняются только поля `text`, `number`, `date`, `date_time`, `dictionary`; обязательные `file` и
  `multiple_field` - отказ с предложением подать на сайте.
- Шаблон с `user_can_apply_now: false` не подаётся.

Не покрыты: загрузка файлов, скачивание PDF и готовых документов, вся v2.

## Риски и открытые вопросы

- `send` создаёт реальную работу подразделению; отзыв возможен только до обработки. Любой новый живой тест -
  только на безобидном шаблоне с немедленной отменой и согласием владельца.
- Поля `file` и `multiple_field` известны только из кода сайта. Живьём не проверены: ответ `upload` (формат
  `result.name`, лимиты сервера и их ошибка, срок жизни имени), `multiple_field_data` реальных шаблонов, принимает ли
  сервер пустой блок у необязательного поля, тексты `obj_list`, `data` и `file_name` у поданной заявки с файлом.
- Значения `status` в списке `my` не сопоставлены с `request_status_tag`; справочник статусов не найден. Известна
  только пара `status` 1 - `processed`.
- `print_files[].print_file_path` во всех проверенных заявках равен id заявки, файл скачивается через
  `my/{id}/download`. Отличается ли путь у заявок с отдельным готовым документом, не проверено.
- `obj_list` живьём видели только null; по коду сайта - список `{part_number, field_number, error_text}`. Тип
  `error` не известен: видели только null.
- `file/{id}` и `files/my/{id}` на чужой id отвечают HTTP 200 с пустым телом, а не ошибкой.
- v2: формат `payloadJson` зависит от `schemaJson` конкретной формы; для `p100` подача живьём не проверялась.
  Форма `files/{variable}`: имя переменной берётся из деталей заявки, точный ключ поля (`variableName`) не
  проверен. Набор форм v2 будет расти; отзыва студентом нет.
- Связь legacy и v2 (переедут ли шаблоны) не известна.
