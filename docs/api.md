# Справочник методов

Все вызовы библиотеки по разделам. `itmo` - объект `MyItmo`; те же разделы, кроме
`bars`, есть у `MyItmoClient`, и все разделы без корутин - у `BlockingMyItmo` ([Java](java.md)).

Общие правила:

- каждый метод - `suspend`, возвращает данные и бросает `MyItmoException` ([ошибки](errors.md));
- даты - `kotlinx.datetime.LocalDate`, диапазоны включают обе границы;
- время в ответах московское, см. [время](advanced.md#время-москва);
- поля моделей описаны в KDoc: откройте класс в IDE.

В колонке "Запрос" - то, что уходит на `https://my.itmo.ru`. Те же ручки подробно, с полями и причудами, описаны
в [spec/services/](../spec/services/).

## Клиент: `MyItmo`

| Вызов | Что делает |
|---|---|
| `MyItmo.login(username, password)` | Вход по паролю |
| `MyItmo.loginOrResume(username, password, storage)` | Берёт сессию из хранилища, а без неё входит по паролю |
| `MyItmo.fromRefreshToken(token)` | Клиент из refresh token, сразу проверяет его |
| `MyItmo.fromStorage(storage)` | Клиент из сохранённой сессии, без запросов |
| `itmo.hasSession()` | Есть ли сохранённая сессия с непросроченным refresh token |
| `itmo.logout()` | Завершает сессию в ITMO.ID и очищает хранилище |
| `itmo.close()` | Освобождает HTTP-клиент |

Подробности - в [auth.md](auth.md).

## Расписание: `itmo.schedule`

| Метод | Возвращает | Запрос |
|---|---|---|
| `schedule.getPersonalSchedule(dateStart, dateEnd)` | `List<Schedule>`: по элементу на каждый день, пустые дни тоже | `GET /api/schedule/schedule/personal` |
| `schedule.getTeacherSchedule(isu, dateStart, dateEnd)` | `List<Schedule>`: пары, которые ведёт преподаватель | `GET /api/schedule/teacher/{isu}` |
| `schedule.getTimeSlots()` | `List<ExtendedTimeSlot>`: стандартные интервалы пар | `GET /api/schedule/meta/time_slots` |

## Зачётка: `itmo.recordBook`

| Метод | Возвращает | Запрос |
|---|---|---|
| `recordBook.getSpecializations()` | `List<Specialization>`: программы и их семестры | `GET /api/record_book/specializations` |
| `recordBook.getRecordBook(specializationId, semester)` | `List<RecordBookEntry>`: дисциплины и оценки семестра. `specializationId` - это `Specialization.mainPlan`, семестры нумеруются с 1 | `GET /api/record_book/{specialization_id}/{semester}` |
| `recordBook.getControlEntries(recordBookEntryId)` | `List<ControlEntry>`: дерево контрольных мероприятий дисциплины (связь через `parentId`). Идентификатор - `RecordBookEntry.estId` | `GET /api/record_book/{record_book_entry_id}` |

## Учебный план: `itmo.studyPlan`

| Метод | Возвращает | Запрос |
|---|---|---|
| `studyPlan.getStudyPlanPrograms()` | `StudyPlanPrograms`: доступные планы и текущая программа | `GET /api/eduPlanNew/programs` |
| `studyPlan.getStudyPlan(planId, specializationId = null)` | `StudyPlan`: полное дерево плана | `GET /api/eduPlanNew/study_plan/{plan_id}` |

## Люди: `itmo.personalities`

| Метод | Возвращает | Запрос |
|---|---|---|
| `personalities.getPersonality(isu)` | `Personality`. Неизвестный номер ИСУ - `MyItmoException.Api` с кодом 100 | `GET /api/personalities/persons/{isu}` |
| `personalities.searchPersonalities(limit, offset, query)` | `CountWrapper<List<PersonalityMin>>`: страница и общее число результатов в `count` | `GET /api/personalities/persons` |

## Спорт: `itmo.sport`

Как записаться на занятие по шагам - в [sport.md](sport.md).

| Метод | Возвращает | Запрос |
|---|---|---|
| `sport.getSportSchedule(dateStart, dateEnd, buildingId = null, sportTypeIds = null, teacherIsu = null)` | `List<SportSchedule>`: занятия, на которые можно записаться | `GET /api/sport/sign/schedule` |
| `sport.getSportFilters()` | `SportFilters`: значения фильтров расписания | `GET /api/sport/sign/schedule/filters` |
| `sport.getSportTimeSlots()` | `List<TimeSlot>`: интервалы спортивных занятий | `GET /api/sport/time_slots` |
| `sport.getSportTypes()` | `List<IdValuePair>`: виды спорта | `GET /api/sport/sport_types` |
| `sport.getSportSignLimits()` | `Map<Long, Map<Long, SportSignLimit>>`: лимиты записи; пустая карта - особых ограничений нет | `GET /api/sport/sign/schedule/limits` |
| `sport.signInLesson(lessonId)` | `SportSignResult`: записан, мест нет, отказ или решения нет. Не бросает `MyItmoException`. `lessonId` - это `SportLesson.id` из расписания ([как записаться](sport.md)) | `POST /api/sport/sign/schedule/lessons` |
| `sport.signInLessons(lessonIds)` | `List<Long>`: занятия, на которые записали. Отказ - `MyItmoException.Api` с кодом 137 на весь запрос | `POST /api/sport/sign/schedule/lessons` |
| `sport.signOutLessons(lessonIds)` | `List<Long>`: пустой список, сервер не перечисляет снятые записи. Не записан - `MyItmoException.Api` с кодом 138 | `DELETE /api/sport/sign/schedule/lessons` |
| `sport.getChosenSportSections()` | `List<ChosenSportSection>`: выбранные секции и регулярные слоты | `GET /api/sport/sign/chosen` |
| `sport.getPersonalSportCalendar(dateStart, dateEnd)` | `List<SportSchedule>`: личный календарь, включая прошедшие занятия | `GET /api/sport/personal/calendar` |
| `sport.getSportScore(semesterId = null)` | `SportScore`: баллы и история начислений | `GET /api/sport/personal/score` |
| `sport.getSportAttempts()` | `SportAttempts`: использованные и оставшиеся попытки записи | `GET /api/sport/personal/have_attempts` |
| `sport.getSportSignAttempts()` | `Int`: отдельный серверный счётчик попыток; смысл не документирован, для интерфейса берите `getSportAttempts` | `GET /api/sport/personal/sign_attempts` |
| `sport.getSportDebt()` | `SportDebt`: задолженность по физкультуре | `GET /api/sport/personal/debt` |
| `sport.getSportHealthLevel()` | `SportHealthLevelResponse`: медицинская группа | `GET /api/sport/personal/health_level` |
| `sport.getSportExternat()` | `SportExternat`: статус заявки на экстернат | `GET /api/sport/personal/externat` |
| `sport.getSportSelections()` | `List<SportSelection>`: отборы в секции и их нормативы | `GET /api/sport/personal/selections` |
| `sport.getSportProjects()` | `List<SportProject>`: специальные форматы зачёта | `GET /api/sport/projects/list` |
| `sport.getSportSemesters()` | `List<SportSemesterOption>`: семестры для выбора истории | `GET /api/sport/semesters/list` |
| `sport.getCurrentSportSemester()` | `SportSemester`: текущий семестр и даты записи | `GET /api/sport/semesters/current` |

## Выбор дисциплин: `itmo.election`

При закрытой кампании все методы, кроме `getElectionAvailability`, бросают `MyItmoException.Api` с кодом 112.

| Метод | Возвращает | Запрос |
|---|---|---|
| `election.getElectionAvailability()` | `ElectionAvailability`: состояние кампании и даты | `GET /api/election/students/availability` |
| `election.getAvailableDisciplines()` | `List<AvailableDiscipline>` | `GET /api/election/students/available_disciplines` |
| `election.validateSelectedDisciplines(groupFlowIds)` | `DisciplineSelectionValidation`: проверка набора, ничего не сохраняет | `POST /api/election/students/group_flow_available_disciplines` |
| `election.changeSelectedDisciplines(groupFlowIds)` | `ChangeResult`: `flows` - потоки, назначенные сервером для нового набора; `null`, если списка в ответе нет. Заменяет весь выбранный набор дисциплин | `POST /api/election/students/order/` |
| `election.getOrderedFlowChains()` | `List<ElectionFlowChain>`: выбранные дисциплины и дерево их потоков | `GET /api/election/students/ordered_flow_chains` |
| `election.getFlowLimits()` | `Map<String, FlowLimit>`: заполненность потоков | `GET /api/election/students/limits/flows` |
| `election.getFlowGroupLimits()` | `Map<String, FlowLimit>`: заполненность карточек дисциплин, ключ - `groupFlow` | `GET /api/election/students/limits/flow_groups` |
| `election.getChosenFlows()` | `List<Long>`: выбранные потоки | `GET /api/election/students/chosen_flows` |
| `election.changeSelectedFlows(flowIds)` | `ChangeResult`: `status`, `name` и `flows` - выбранные потоки после записи; `null`, если списка в ответе нет. Заменяет весь выбранный набор потоков | `POST /api/election/students/order/change` |
| `election.clearAllSelectedFlows()` | Ничего. Сбрасывает выбор потоков | `POST /api/election/students/order/clear` |
| `election.getFlowTimeline(flowId)` | `List<LocalDate>`: недели, в которые у потока есть занятия; каждая дата - понедельник недели, порядок серверный | `GET /api/election/students/schedule/flows/{flowId}/timeline` |
| `election.getFlowIntersections(flowIds)` | `List<FlowIntersection>`: пересечения занятий переданных потоков за весь семестр, по одному на каждую пару совпавших занятий; пустой список - пересечений нет | `POST /api/election/students/schedule/flows/intersections` |
| `election.getCombinedSchedule(flowIds, dateStart, dateEnd)` | `List<ElectionScheduleLesson>`: занятия переданных потоков за период - время, аудитория, корпус, преподаватель | `POST /api/election/students/schedule/combined?date_start&date_end` |

## Финансы: `itmo.finances`

| Метод | Возвращает | Запрос |
|---|---|---|
| `finances.getScholarshipTotals(dateFrom = null, dateTo = null)` | `List<ScholarshipTotal>`: суммы выплат по категориям, в рублях | `GET /api/finances/scholarship/total` |
| `finances.getScholarshipPayouts()` | `List<ScholarshipPayout>`: выплаты по датам, вся история; что зачислено на счёт (`income`, счёт замаскирован) и разбивка по видам (`incomeDetails`), в рублях. Фильтр по дате - на клиенте | `GET /api/finances/scholarship/income` |
| `finances.getScholarshipAssignments()` | `List<ScholarshipAssignment>`: назначенные стипендии, сумма и периоды выплаты. Форма известна только по коду сайта, читается терпимо; пустой или `null` ответ - пустой список | `GET /api/finances/scholarship/account` |
| `finances.getTuitionAvailability()` | `Boolean`: есть ли договоры на платное обучение | `GET /api/finances/edupayments/availability` |
| `finances.getTuitionContracts()` | `List<TuitionContract>`; у бюджетников пусто | `GET /api/finances/edupayments/contracts` |
| `finances.getTuitionPayments()` | `List<TuitionPaymentContract>`: договоры с балансом и графиком платежей; у бюджетников пусто | `GET /api/finances/edupayments/payments` |

## Общежитие: `itmo.dormitory`

Только чтение: заселение, отмена и оплата намеренно не реализованы.

| Метод | Возвращает | Запрос |
|---|---|---|
| `dormitory.getDormitoryStatus()` | `DormitoryStatus?`: этап, место в очереди, назначенное общежитие. `null` - заявки на общежитие нет | `GET /api/dormitory/status/full` |
| `dormitory.getDormitoryDocuments()` | `List<DormitoryDocument>`: документы для заселения и их статус | `GET /api/dormitory/documents` |
| `dormitory.getDormitoryContractPeriods()` | `List<DormitoryContractPeriod>`: учебные годы, за которые есть договоры найма | `GET /api/dormitory/payments/contracts/periods` |
| `dormitory.getDormitoryContracts(dateFrom, dateTo)` | `List<DormitoryContract>`: договоры периода с балансом и графиком платежей | `GET /api/dormitory/payments/contracts` |

## Заявки: `itmo.requests`

Загрузка файлов, поля `file` и `multiple_field`, ошибки отдельных блоков, вложения шаблона и файлы поданной заявки
известны только из кода сайта: живьём их не вызывали. Формы v2 только перечисляются: их схема SurveyJS и подача не
реализованы.

| Метод | Возвращает | Запрос |
|---|---|---|
| `requests.getMyRequests()` | `List<RequestSummary>`: заявки пользователя с `templateId` шаблона | `GET /api/requests/my` |
| `requests.getMyRequest(requestId)` | `RequestDetails`: введённые поля, `requestStatus` и `requestStatusTag`, файлы для печати | `GET /api/requests/my/{requestId}` |
| `requests.downloadMyRequest(requestId)` | `ByteArray`: PDF поданного заявления | `GET /api/requests/my/{requestId}/download` |
| `requests.getRequestCatalog()` | `List<RequestCategory>`: шаблоны заявок по категориям | `GET /api/requests/all` |
| `requests.getRequestTemplate(templateId)` | `RequestTemplate`: поля формы и можно ли подать сейчас (`userCanApplyNow`, причина отказа) | `GET /api/requests/{templateId}` |
| `requests.getRequestDictionary(dictionaryId, fieldId = null, query = null, dependsOn = null)` | `List<RequestOption>`: варианты поля-справочника; `dependsOn` - значение поля, от которого он зависит | `GET /api/requests/dict/{dictionaryId}` |
| `requests.updateRequestForm(changedFieldId, currentValues)` | `RequestFormUpdate`: id полей, которые стали видимыми или скрытыми. Ничего не сохраняет. В `currentValues` нужны все поля формы, иначе HTTP 400 | `POST /api/requests/form_update` |
| `requests.submitRequest(templateId, values)` | `RequestSubmitResult`: `Submitted(requestId)` или `Invalid(errors)` - ошибки проверки полей. Создаёт настоящую заявку | `POST /api/requests/send` |
| `requests.uploadRequestFile(bytes, fileName, contentType = "application/octet-stream")` | `RequestUploadedFile`: имя сохранённого файла (`name`) для поля `file` или файла в блоке `multiple_field`. Заявку не подаёт | `POST /api/requests/upload` (multipart, часть `file`) |
| `requests.downloadRequestTemplateFile(fileId)` | `ByteArray`: файл-приложение шаблона (`RequestTemplate.templateFiles`) | `GET /api/requests/file/{fileId}` |
| `requests.downloadMyRequestFile(data)` | `ByteArray`: файл, приложенный к полю `file` поданной заявки (`RequestEnteredField.data`) | `GET /api/requests/files/my/{data}` |
| `requests.getRequestFormsV2()` | `List<RequestV2Category>`: формы v2 по категориям; форма открывается на сайте по `alias` | `GET /api/requests/v2/forms` |
| `requests.cancelMyRequest(requestId)` | Ничего. Отзывает заявку, пока она не `processed` и не `rejected`; необратимо | `DELETE /api/requests/my/{requestId}` |

Тип поля - `RequestField.kind`; неизвестный сервер тип даёт `RequestFieldKind.UNKNOWN`, а исходная строка остаётся
в `fieldType`. Числовой `status` из списка не сопоставлен с `requestStatusTag` деталей: справочника статусов нет,
вживую видели только `status` 1 ("Обработана") с тегом `processed`.

Значения полей для `updateRequestForm` и `submitRequest` собирают функции `RequestFormValue`: `text`, `date`
(`DD.MM.YYYY`), `dateTime` (`DD.MM.YYYY HH:mm`), `option` и `options` (id вариантов через запятую), `initial`
(начальное значение формы) и `empty`. В `submitRequest` передают только видимые сейчас поля. Ошибки проверки
(HTTP 400 с кодом 112) приходят в `Invalid`: id поля и текст причины; остальные ошибки - `MyItmoException`.
После сетевой ошибки или 5xx заявка могла создаться: проверьте `getMyRequests()` перед повторной подачей.

Файл для печати (`RequestDetails.printFiles`) скачивается тем же `downloadMyRequest`: его путь
`print_file_path` - id самой заявки, `RequestPrintFile.downloadId` отдаёт его числом.

Поле `file`: сначала `uploadRequestFile`, затем `RequestFormValue.file(field, uploaded.name)`. Поле `multiple_field`
(повторяемые блоки): подполя - `RequestField.multipleFieldData` (`RequestSubField`, тип - `kind`), предел блоков -
`multipleFieldMaxBlock` (`null` - без предела). Значение собирает `RequestFormValue.blocks(field, blocks)`: список
блоков, в каждом значения подполей по порядку строками - текст и число как есть, дата `DD.MM.YYYY`
(`RequestFormValue.dateText`), справочник - id варианта, файл - имя из `uploadRequestFile`. Нетронутое поле сайт
отправляет одним блоком пустых строк: это `RequestFormValue.empty` и `initial`. Справочник подполя запрашивается
`getRequestDictionary(sub.dictionary, fieldId = field.fieldId, query, dependsOn = значение поля sub.dependsId)`.
Ошибки блоков приходят в `RequestFieldError.blockErrors`: номер блока `partNumber` и подполя `fieldNumber` с 1,
`fieldNumber == null` - ошибка всего блока. Большие справочники (люди, события) ищутся на сервере: передавайте
введённый текст в `query`.

## Бронирование помещений: `itmo.booking`

Порядок чтения: группы -> категории (горизонт брони) -> помещения категории -> занятость на дату. Сервер почти
ничего не проверяет: живая проверка 2026-12-14 создала брони с концом раньше начала, с участниками сверх
`maxCapacity`, вне 08:00-23:00, с телефоном `123` и с пересечением с другой бронью того же владельца на то же
место (пересечение с чужой бронью не проверялось). Правила брони проверяет приложение до вызова:

- конец позже начала, время с 08:00 до 23:00 по Москве, не меньше 30 минут, не в прошлом;
- дата в горизонте: от сегодня до сегодня + `maxDays` - 1 (граница исключающая: при `maxDays` 7 сервер принял
  сегодня + 6 и отказал на сегодня + 7). Горизонт есть в `getRoomCategories` и в `minBookingDays`,
  `maxBookingDays` помещения; у категории внутри помещения он `null`;
- без пересечения с бронями в статусах 1, 2, 5, 6, 8 (их считает занятыми сайт; приложение my.itmo - 1, 2, 6, 8):
  проверяйте по `getRoomBookings` перед созданием, сервер пересечения не отклоняет;
- число участников от `minCapacity` до `maxCapacity` помещения;
- телефон строго в формате `+7 (XXX) XXX-XX-XX`. `getUserStatus` отдаёт его как `+7XXXXXXXXXX`, привести к виду
  формы: `NewRoomBooking.formatPhone(phone)`;
- себя нельзя добавить в соорганизаторы (так делает сайт; сервер это принимает);
- отменить может только владелец (`ownerIsu`), в статусах 1, 2, 4, 5, 6 и до начала; изменить (`updateBooking`) -
  только владелец брони в статусе 5.

Единственная серверная проверка - дата начала. Отказ приходит как ошибка сервера (HTTP 500,
`error_code: "internal_server_error"`), библиотека узнаёт его по `error_details` и возвращает
`CreateBookingResult.TooLate` (начало в прошлом) или `TooEarly` (дальше горизонта). Любой другой HTTP 500 остаётся
`MyItmoException.Http`.

Соорганизаторы (`coBookers`) уходят номерами ИСУ, как у сайта; сервер их принимает, а `getMyBookings` возвращает
их в `RoomBooking.coBookers` с ФИО (`BookingCoBooker`, проверено вживую). Оборудование (`equipment`) и техподдержка
(`techSupport`) уходят так, как их отправляет код сайта; живьём с ними бронь не создавалась. Людей для соорганизаторов сайт ищет через
`personalities.searchPersonalities` (`GET /api/personalities/persons`).

`getRoomsInCategory` иногда отвечает HTTP 500 (`MyItmoException.Http`), повтор обычно проходит. Повторять можно
только чтение: создание, изменение и отмена могли выполниться.

| Метод | Возвращает | Запрос |
|---|---|---|
| `booking.getRoomGroups()` | `List<BookingRoomGroup>`: группы помещений (коворкинги, аудитории, залы) | `GET /api/booking/dictionary/rooms/groups` |
| `booking.getRoomCategories(groupId)` | `List<BookingRoomCategory>`: категории группы (обычно корпуса) с горизонтом брони `minDays`, `maxDays` | `GET /api/booking/dictionary/rooms/categories` |
| `booking.getRoomsInCategory(categoryId)` | `List<BookingRoom>`: помещения с вместимостью, этажом, горизонтом, оборудованием и фото | `GET /api/booking/rooms/roomsInCategory` |
| `booking.getRoomBookings(categoryId, date, statuses)` | `List<RoomOccupancy>`: каждое помещение категории с бронями на дату в статусах `statuses`. Содержит ФИО и номера ИСУ чужих людей: оставляйте только занятое время | `GET /api/booking/rooms/roomBookings` |
| `booking.searchRooms(search)` | `List<BookingRoom>`: помещения по названию или номеру, с группой и категорией | `GET /api/booking/rooms/byName` |
| `booking.getUserStatus()` | `BookingUserStatus?`: телефон для предзаполнения формы в виде `+7XXXXXXXXXX`; `null`, если сервер ответил без данных | `GET /api/booking/users/status` |
| `booking.getPopularEventNames(count)` | `List<String>`: частые названия мероприятий для подсказки в форме (сайт просит 5) | `GET /api/booking/users/event/mostPopular` |
| `booking.getMyBookings()` | `MyRoomBookings`: брони пользователя и те, где он соорганизатор; отменённые остаются в статусе 7 | `GET /api/booking/bookings/my` |
| `booking.getBookingStatuses()` | `List<BookingStatus>`: справочник статусов брони | `GET /api/booking/bookings/statuses` |
| `booking.createBooking(booking)` | `CreateBookingResult`: `Created` с id и статусом новой брони (2, отправлена), `TooLate` или `TooEarly` | `POST /api/booking/bookings/` |
| `booking.updateBooking(bookingId, booking)` | Ничего. Заменяет бронь новым состоянием. Только по коду сайта, живьём не вызывалась: ответ не известен | `PATCH /api/booking/bookings/` |
| `booking.cancelBooking(bookingId)` | `CancelBookingResult`: `Cancelled` - бронь получила статус 7 (отменена); `AlreadyCancelled` - уже была отменена (HTTP 400 `already_cancelled_booking`) | `DELETE /api/booking/bookings/{id}` |

## Портал: `itmo.system`

| Метод | Возвращает | Запрос |
|---|---|---|
| `system.getDashboard()` | `List<DashboardItem>`: сетка главного экрана | `GET /api/system/dashboard` |
| `system.getMenuItems()` | `MenuResponse`: меню с вложенными разделами | `GET /api/system/v1/menu/items` |
| `system.getServices()` | `MenuResponse`: каталог сервисов пользователя | `GET /api/system/v1/menu/services` |

## QR-пропуск: `itmo.qr`

| Метод | Возвращает | Запрос |
|---|---|---|
| `qr.getQrCode()` | `QrData?`: пропуск в HEX-формате (`qrHex`); `null`, если сервис ответил без пропуска. Часто помогает обновить токен: `itmo.client.tokens.forceRefresh()` | `GET https://qr.itmo.su/v1/user/pass` |

## БАРС: `itmo.bars`

Отдельный сервис `https://bars.itmo.ru` со своей сессией, подробности - в [bars.md](bars.md). Запросы идут на
`https://bars.itmo.ru/backend/rest/`.

| Метод | Возвращает | Запрос |
|---|---|---|
| `bars.getCurrentUser()` | `User`: пользователь и выбранный на сервере период | `GET users/current_user/` |
| `bars.getConfig()` | `List<Setting>`: глобальные настройки, включая текущие год и семестр | `GET config/` |
| `bars.getDisciplines(withCheckpointPlansOnly = null)` | `List<Discipline>`: дисциплины выбранного периода | `GET journal/disciplines` |
| `bars.getGroupsAndFlows(disciplineId = null)` | `List<GroupOrFlow>`: группы и потоки периода | `GET journal/groups-and-flows` |
| `bars.getStudentJournal(checkpointPlanId, type, identifier)` | `StudentJournal`: свой журнал с баллами и оценками. Аргументы берутся из дисциплин и групп ([пример](bars.md#свои-баллы)) | `GET marks/{checkpointPlanId}/{type}/{identifier}/student` |
| `bars.selectPeriod(year, term)` | `User`. Выбирает учебный период на сервере | `POST config/personal` |
| `bars.withPeriod(year, term) { ... }` | Результат блока. Выбирает период и выполняет в нём запросы | `POST config/personal` |
| `bars.setPersonalSetting(setting)` | `Setting`: сохранённая личная настройка | `POST config/personal` |
| `bars.login(code)` | Ничего. Создаёт сессию по коду ITMO.ID ([вход без пароля](bars.md#вход-без-пароля)) | `GET login` |
| `bars.hasSession()` | `Boolean`: есть ли сохранённая сессия, без запроса в сеть | - |
| `bars.logout()` | Ничего. Очищает локальную сессию | - |
