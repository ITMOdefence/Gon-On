# Работа с DeathBoobs из Go-n-on

Базовые вызовы DeathBoobs используют `.albc` 3.2, [группы](#группы-deathboobs-в-профиле-33) — 3.3. GVM открывает локальную базу
`<data-root>/<app-id>/db/main.db` при первом обращении. Для доступа к тем же
данным после перезапуска укажите тот же `--data-root` и `--app-id`.

## Вызовы и результаты

Все аргументы имеют тип `String`. ID — положительные 64-битные беззнаковые
числа, время — миллисекунды с начала эпохи Unix от `0` до
`18446744073709551615`. Передавайте и храните эти значения как строки
из цифр `0–9`. Тип `Int` в Go-n-on имеет ширину 32 бита.

| Опкод | Вызов | Результат при `ok=true` |
| --- | --- | --- |
| `0x68` | `dbStartSession(startedAt)` | `TextResult` с ID созданной сессии |
| `0x69` | `dbGetSession(sessionId)` | `TextResult` с полями сессии через `\t` |
| `0x6A` | `dbFinishSession(sessionId, finishedAt)` | `Status` |
| `0x6B` | `dbSaveDetection(record)` | `TextResult` с ID записанного обнаружения |
| `0x6C` | `dbGetDetection(detectionId)` | `TextResult` со строкой обнаружения |
| `0x6D` | `dbSessionHistory(sessionId, cursor)` | `TextResult` с порцией истории сессии |
| `0x6E` | `dbDetectionsBetween(from, to, cursor)` | `TextResult` с порцией обнаружений за `[from, to]`, включая обе границы |

Проверяйте `ok` перед чтением `TextResult.value`. При ошибке смотрите
`errorCode` и `errorMessage`. Запись возвращает успех после коммита.
Обнаружения можно добавлять, пока сессия активна. Время завершения должно
быть равно или больше времени начала и каждого записанного обнаружения.

## Поля сессии и обнаружения

`dbGetSession(sessionId).value` содержит `id`, `startedAt`, `finishedAt` и `status`
через табуляцию. У `ACTIVE`-сессии поле `finishedAt` пустое. Завершённая
сессия имеет статус `FINISHED`.

`dbSaveDetection` принимает девять полей через табуляцию в заданном порядке.

```text
sessionId<TAB>timestamp<TAB>targetId<TAB>x<TAB>y<TAB>azimuth<TAB>distance<TAB>confidence<TAB>frameReference
```

- `targetId` и `frameReference` могут быть пустыми. Сохраняйте разделители
  вокруг пустого поля, в том числе конечную табуляцию при пустом `frameReference`.
- `x` и `y` — координаты в миллиметрах от −1 000 000 до 1 000 000.
  `azimuth` — сотые доли градуса от 0 до 35 999. `distance` — миллиметры
  от 0 до 1 000 000. `confidence` — вероятность, умноженная на 10 000,
  от 0 до 10 000.
- `frameReference` кодирует до 256 байт, по две hex-цифры на байт.
  Строка `00ff` представляет два байта `0x00` и `0xff`.

`dbGetDetection` и выборки добавляют `detectionId` перед этими девятью
полями. Чтобы извлечь поле, используйте `getField(row, "\t", index)`.
Индексы начинаются с нуля.

## Чтение истории порциями

В первом запросе передайте пустой курсор `""`. В первой строке результата
будет курсор `timestamp:detectionId`, если есть продолжение. Прочитайте его
через `getField(page.value, "\n", 0)` и передайте в следующий вызов с тем же
ID сессии или диапазоном. Пустая первая строка означает последнюю порцию.

Строки с индекса 1 содержат до 32 обнаружений, отсортированных по времени
и ID. Пустая порция содержит один `\n`. При каждом вызове GVM читает
актуальные данные.

[Пример записи](../examples/deathboobs_write.al) создаёт сессию и 33
обнаружения с одинаковым временем. [Пример чтения](../examples/deathboobs_read.al)
читает сохранённые записи после перезапуска и выводит две порции.
[Команды запуска](../examples/README.md#deathboobs-на-gvm).

## Группы DeathBoobs в профиле 3.3

Требуется DeathBoobs `8340dfc59f484d1fe02b893cb98cda368451718f` и GVM с профилем 3.3.
Компилятор выбирает 3.3 при использовании хотя бы одного из вызовов ниже.
У всех аргументов тип `String`, у результата — `TextResult`. Сначала проверяйте `ok`.

В таблице поля внутри `record` и поля результата перечислены через пробел.
В программе разделяйте их табуляцией `\t`. Пробелы внутри имён допустимы.
Табуляция, CR и LF внутри текстовых полей запрещены. Пустое поле сохраняет
свой разделитель. ID и версии — положительные десятичные u64. Время — как в 3.2.
Флаги кодируются как `0` или `1`. Прикладной код отвечает за проверку личности
перед передачей stableId и за соответствие автора текущему пользователю.

| Опкод | Функция | Поля record | Поля результата |
| --- | --- | --- | --- |
| `0x6F` | `dbRegisterParticipant(stableId, displayName)` | — | `participant` |
| `0x70` | `dbGetParticipant(participantId)` | — | `participant` |
| `0x71` | `dbFindParticipant(stableId)` | — | `participant` |
| `0x72` | `dbListParticipants(cursor)` | — | `page(participant)` |
| `0x73` | `dbCreateGroup(record)` | `operationId ownerStableId ownerDisplayName name createdAt map` | `group` |
| `0x74` | `dbUpdateGroup(record)` | `operationId groupId authorId expectedStateVersion name [map]` | `group` |
| `0x75` | `dbCloseGroup(record)` | `operationId groupId authorId closedAt` | `group` |
| `0x76` | `dbGetGroup(groupId)` | — | `group` |
| `0x77` | `dbGetMapSettings(groupId)` | — | `stateVersion mapStateVersion map` |
| `0x78` | `dbListGroups(cursor)` | — | `page(group)` |
| `0x79` | `dbAddGroupMember(record)` | `operationId groupId authorId participantId joinedAt` | `member` |
| `0x7A` | `dbLeaveGroup(record)` | `operationId groupId participantId leftAt` | `member` |
| `0x7B` | `dbGetGroupMembership(groupId, participantId)` | — | `member` |
| `0x7C` | `dbListGroupMembers(groupId, cursor)` | — | `page(member)` |
| `0x7D` | `dbCreateInvitation(record)` | `operationId groupId authorId verifier createdAt` | `invitation` |
| `0x7E` | `dbRevokeInvitation(record)` | `operationId groupId authorId invitationId revokedAt` | `invitation` |
| `0x7F` | `dbGetInvitation(invitationId)` | — | `invitation` |
| `0x80` | `dbFindInvitation(verifier)` | — | `invitation` |
| `0x81` | `dbJoinGroupByInvitation(record)` | `operationId groupId participantId verifier joinedAt` | `member` |
| `0x82` | `dbSaveGroupDetection(record)` | `operationId groupId authorId coordinateSystemId measurement` | `detectionId pointId stateVersion mapStateVersion` |
| `0x83` | `dbGetGroupDetection(detectionId)` | — | `groupId authorId coordinateSystemId pointId hasConfidence detection` |
| `0x84` | `dbGetMapPoint(pointId)` | — | `point` |
| `0x85` | `dbListGroupPoints(groupId, cursor)` | — | `page(point)` |
| `0x86` | `dbReadMapSnapshot(groupId, cursor)` | — | `snapshot` |
| `0x87` | `dbGetOperationResult(authorId, groupId, operationId)` | — | `operation` |
| `0x88` | `dbReplayOperation(record)` | `authorId groupId operationId kind fingerprint` | `operation` |

- `participant` содержит `id stableId displayName`. Длины stableId и displayName
  составляют 1–256 и 1–128 байт соответственно. Повторная регистрация сохраняет исходное имя.
- `group` содержит `id ownerId sessionId stateVersion mapStateVersion createdAt closedAt name map`.
  До закрытия closedAt пусто. Имя занимает 1–128 байт. При обновлении пустое имя
  оставляет прежнее значение, а блок map можно полностью опустить.
- `map` состоит из 13 полей
  `mapId mapVersion coordinateSystemId originEast originNorth anchorX anchorY minX minY maxX maxY scalePpm orientation`.
  Координаты — i32 в миллиметрах, единичный масштаб равен 1000000, поворот задан в сотых градуса.
- `member` содержит `groupId participantId role joinedAt leftAt`. Роль владельца — 1,
  участника — 2. У действующего участника leftAt пусто.
- `invitation` содержит `id groupId createdAt revokedAt`. До отзыва revokedAt пусто.
  verifier — вычисленное сервером проверочное значение из 32 байт в виде 64 hex-цифр.
  Исходный код приглашения передавать нельзя.
- `measurement` — девять полей dbSaveDetection из профиля 3.2. Пустое поле confidence
  означает отсутствие оценки. При чтении `detection` совпадает с результатом dbGetDetection,
  а флаг hasConfidence отличает отсутствие оценки от нуля.
- `point` содержит `id detectionId groupId sessionId coordinateSystemId type x y frameReference`.
  Тип 1 означает точку обнаружения.

### Повтор записи

Выбирайте новый operationId для каждой команды одного автора в одной группе.
Для создания группы область ключа — владелец и groupId 0. Повтор с тем же ключом
и аргументами возвращает исходный ответ даже после перезапуска. Другие аргументы
для того же ключа или устаревшая expectedStateVersion дают код ошибки 6.
После обрыва связи повторяйте запрос с прежним ключом.

`operation` содержит `kind fingerprint stateVersion mapVersion responseHex`.
fingerprint — 64 hex-цифры. responseHex — байты сохранённого ответа БД.
dbReplayOperation проверяет тип и отпечаток без новой записи. Номера kind от 1 до 9
соответствуют созданию, изменению и закрытию группы, добавлению участника,
выходу, созданию и отзыву приглашения, вступлению по приглашению и записи обнаружения.

### Страницы и снимки

Начинайте с курсора `""`. В ответе dbList* первая строка содержит ID для
продолжения или пустую строку в конце списка. Далее идут до 32 записей через
`\n`, по возрастанию ID. Для списка членов используется participantId.
Каждый запрос списка читает актуальное состояние.

У dbReadMapSnapshot первая строка содержит
`cursor status groupId stateVersion mapStateVersion map`. Остальные строки
содержат `pointId detectionId type x y`. Статус 1 означает продолжение
с курсором `groupId:stateVersion:mapStateVersion:lastPointId`, 2 — конец,
3 — пустую карту. При статусе 4 карта изменилась во время чтения.
Отбросьте предыдущие страницы и начните с пустым курсором.

## ALBC 3.5. Групповые записи WGS 84

Все три функции возвращают TextResult. Значения ID и версий передаются
десятичным текстом без сужения к Int. В строках используется TAB.

| Код | Сигнатура | Результат |
| --- | --- | --- |
| 0x93 | `dbSaveGroupDetectionGeo(record: String)` | `detectionId pointId stateVersion mapStateVersion` |
| 0x94 | `dbReadMapSnapshotGeo(groupId: String, cursor: String)` | Заголовок `cursor status groupId stateVersion mapStateVersion map[13]`, затем строки `pointId detectionId type latitudeE6 longitudeE6` через LF |
| 0x95 | `dbReplayLegacyGroupDetection(record: String)` | Исходные `detectionId pointId stateVersion mapStateVersion` без записи |

Вход 0x93 — `operationId groupId authorId coordinateSystemId sessionId capturedAtMs targetId latitudeE6 longitudeE6 azimuthCdeg distanceMm confidence frameReferenceHex`.
Широта и долгота в миллионных долях градуса, включая ±90° и ±180°.
Старая команда 0x95 принимает неизменённый вход 0x82 с локальными xMm и yMm.
Проверяются ключ и отпечаток всех аргументов. Отсутствие результата даёт
CORE_NOT_FOUND, несовпадение аргументов или формата даёт CORE_ALREADY_EXISTS.

Курсор `groupId:stateVersion:mapStateVersion:lastPointId` и статусы совпадают
с 0x86. Курсор продвигается через локальные записи, которые не попадают в
географические строки. Границы и система координат ресурса остаются метаданными.
Вызовы 0x83…0x86 при выдаче географической точки возвращают CORE_UNSUPPORTED.
