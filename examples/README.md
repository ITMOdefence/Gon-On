# Примеры программ на Gon&On

- `hello_world.al` — минимальная программа, встроенный `println`.
- `factorial_while.al` — локальные переменные, `while`, вызов функции с
  аргументом и возвращаемым значением. Печатает `120`.
- `gcd_demo.al` — алгоритм Евклида; `absolute()` — `if/else`, обе ветки
  которого возвращают значение (после then-ветки переход не генерируется).
  Печатает `12` и `1`.
- `counter.al` — эталон контракта `.albc` 2.0
  (`docs/backlog/bytecode-contract.md` §11): класс с `val`-полем,
  конструктор и метод. Компилируется ровно в 185 байт эталона; `main`
  возвращает `7`, вывода нет.
- `objects.al` — несколько классов, поле-объект, две ссылки на один объект,
  метод с несколькими параметрами, конструктор с ветвлением и инициализаторы
  полей. Печатает `25`, `6`, `100`, `35`, `3`, `Ann`.
- `platform_app.al` — профиль 3.0, окно, состояние, кнопка, поле ввода,
  слушатель и четыре события. Для исполнения нужна GVM/PUNos 3.0;
  в corpus проверяется загрузка (`execution: load-only`), ОС не подменяется.
- `platform_calls.al` — профиль 3.0, все 21 вызов в функции operations;
  main их не выполняет и возвращает 0. Эталон для проверки набора инструкций.
- `netbro_protocol.al` — профиль 3.1, подписка, команда входа и обработчики
  обновления и повторной синхронизации. В corpus проверяется загрузка
  (`execution: load-only`). Для исполнения нужен адаптер NetBro в GVM.
- `deathboobs_write.al` — профиль 3.2, создание и завершение сессии,
  запись 33 обнаружений. Сохраняет ID сессии и первого обнаружения для чтения.
- `deathboobs_read.al` — профиль 3.2, чтение этих записей и вывод истории
  двумя порциями через `getField` и курсор. [Формат данных DeathBoobs](../docs/DEATHBOOBS_ABI.md)

Каждому `.al`-файлу соответствуют два golden-файла:

- `<name>.albc.asm` — зафиксированный дизассемблированный вывод компилятора.
  Используется в `e2e/EndToEndExamplesTest` и как пример в
  `docs/BYTECODE_SPEC.md` §8 для команды, разрабатывающей ВМ;
- `<name>.albc.hex` — зафиксированные байты файла, по 16 в строке.
  Используется в `compat/ContractGoldenBytesTest`: так проверяется реальная
  сериализация, а не только модель.

Ожидаемый вывод и результат `main` обычных примеров записаны в
`src/test/kotlin/ru/itmo/applang/compat/Examples.kt`; их проверяет
`compat/ExampleExecutionTest`, и они же попадают в набор совместимости.
Платформенные примеры добавляются отдельно в `ConformanceCorpus.platformEntries`:
для приложения с устройствами нет обещанного stdout или результата main.

## Как прогнать вручную

Из корня репозитория:

```bash
./gradlew run --args="examples/hello_world.al -o /tmp/hello.albc --disasm"
./gradlew run --args="examples/factorial_while.al -o /tmp/factorial.albc --disasm"
./gradlew run --args="examples/gcd_demo.al -o /tmp/gcd.albc --disasm"
./gradlew run --args="examples/counter.al -o /tmp/counter.albc --disasm"
./gradlew run --args="examples/objects.al -o /tmp/objects.albc --disasm"
./gradlew run --args="examples/platform_app.al -o /tmp/platform_app.albc --disasm"
./gradlew run --args="examples/platform_calls.al -o /tmp/platform_calls.albc --disasm"
./gradlew run --args="examples/netbro_protocol.al -o /tmp/netbro_protocol.albc --disasm"
```

## DeathBoobs на GVM

Из корня Go-n-on скомпилируйте обе программы. Для запуска понадобится
собранная GVM с поддержкой 3.2 и рабочий каталог на ext4. Обе программы
запускаются с одним `--app-id` и одним каталогом данных.

```bash
(
  set -e
  ./gradlew run --args="examples/deathboobs_write.al -o build/deathboobs_write.albc"
  ./gradlew run --args="examples/deathboobs_read.al -o build/deathboobs_read.albc"

  gvm=../GVM/build/gon-on-vm
  data_root=$(mktemp -d "$PWD/build/deathboobs-demo.XXXXXX")
  output="$data_root/stdout"
  mkfifo "$output"
  exec 3<>"$output"
  cat "$output" 3>&- &
  reader=$!
  "$gvm" --app-id deathboobs-demo --data-root "$data_root" --stdout-path "$output" build/deathboobs_write.albc 3>&-
  "$gvm" --app-id deathboobs-demo --data-root "$data_root" --stdout-path "$output" build/deathboobs_read.albc 3>&-
  exec 3>&-
  wait "$reader"
)
```

При запуске на свежей базе программа записи выведет `sessionId=1` и
`firstDetectionId=1`. Программа чтения выведет завершённую сессию, первое
обнаружение и две порции истории. Строка `page 1 next=1700000000001:32`
показывает курсор второй порции, а `page 2 next=` завершает обход.

Чтобы автоматически проверить оба примера, укажите путь к GVM в `GVM_BINARY`.
Тест компилирует `.al`, проверяет чтение после перезапуска, все 33 записи на
границе двух порций и пустую базу у другого `app-id`. Временные данные находятся
в `build/`, поэтому этот каталог должен быть на ext4.

```bash
GVM_BINARY=../GVM/build/gon-on-vm ./gradlew test \
  --tests 'ru.itmo.applang.e2e.DeathboobsGvmTest' --rerun-tasks
```

## Обновление golden-файлов

Если сознательно меняется codegen или формат дизассемблера, golden-файлы
нужно перегенерировать и проверить diff глазами (чтобы убедиться, что
изменение байткода — то, что и ожидалось):

```bash
for name in hello_world factorial_while gcd_demo counter objects platform_app platform_calls netbro_protocol \
  deathboobs_write deathboobs_read; do
  ./gradlew run -q --args="examples/$name.al -o /tmp/$name.albc --disasm" | tail -n +3 > examples/$name.albc.asm
done
```

`tail -n +3` отрезает строку «Скомпилировано: ...» и пустую строку после
неё — они приходят из CLI, а не из дизассемблера. После перегенерации
прогони `./gradlew test`, чтобы `EndToEndExamplesTest` подтвердил
совпадение. Новый пример нужно добавить в `@ValueSource` этого теста.

Если меняются байты, `ContractGoldenBytesTest` упадёт и запишет фактический
дамп в `build/compat/<name>.albc.hex`: проверь diff и скопируй файл в
`examples/`. Новый пример добавляется в `Examples.all`, в `@ValueSource`
тестов `EndToEndExamplesTest`, `ContractGoldenBytesTest`, `ReaderMutationTest`
и получает оба golden-файла. Пример с платформенными эффектами вместо Examples.all
регистрируется в platformEntries с честным режимом исполнения.
