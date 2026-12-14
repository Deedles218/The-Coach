# Реализованные улучшения и протокол проверки

12–14 декабря 2026 г. · [Аудит](AUTOMATION_AUDIT.md) · [Дальнейшая работа](AUTOMATION_ROADMAP.md)

**Первый этап от 12 декабря.** После изменений прошли 1124 Java-контракта и 533 Python-теста. Для 1115 общих Java-методов сумма времени уменьшилась на 64,718 с (46,6%). Из них 61,283 с дали 28 тестов с фиктивными драйверами. Запуск локального Appium по скрипту перестал тратить две минуты на безусловную паузу. Ускорение и снижение нестабильности полной мобильной регрессии не установлены.

## Регрессия за 12–14 декабря

**Пройдено 102 из 171 кейса в согласованном объёме.** Исходная выборка Jira по `project = COA AND issuetype = Test AND labels = "автоматизировано"` от 13 декабря включает 185 ключей, из них 27 также помечены automation-blocked. С учётом исключений остаются 13 частичных результатов, 4 ошибки прогона и 52 кейса без необходимых условий. Полная готовность к выпуску не подтверждена.

| Этап на iPhone 11, iOS 18.0.1, Him prod 3671 | Попытки | Passed | Failed | Broken | Skipped | Медиана, с | P95, с |
|---|---:|---:|---:|---:|---:|---:|---:|
| B, основной набор | 36 | 31 | 0 | 5 | 0 | 182,03 | 411,92 |
| E–J, расширение и повторы | 194 | 58 | 16 | 120 | 0 | 160,30 | 514,52 |
| K–L, итоговый повтор | 95 | 47 | 7 | 41 | 0 | 224,66 | 504,43 |
| Всего | 325 | 136 | 23 | 166 | 0 | 180,63 | 461,49 |

Первоначально подтверждены 64 ключа. Из остальных 121 по 55 выполнены попытки, 38 получили полный результат, по 52 остались препятствия и 14 исключены из повторов по договорённости. Дополнительно повторены две уже пройденные проверки Кегеля. Из прежних 66 кейсов без условий три проверки корзины прошли, одна проверка прокрутки прервана, десять исключены и 52 по-прежнему требуют подготовки. Состав исключений — девять платёжных проверок, три сетевых и две со вторым устройством.

Сумма длительностей 325 попыток в Allure составила 76 941,56 с. Повторы охватывают разные состояния приложения, изменения тестов и профилей. Поэтому вычислять общую нестабильность, первичную успешность по ключам и ускорение регрессии по разнице этапов некорректно. Для COA-9653 четыре варианта подтверждены суммарно в H22, L82, L84 и L88. Повтор навигации L86 прервался до проверки. Для COA-8235 пройден вариант L14, исходное расхождение E13 остаётся открытым.

### Восстановление профиля и повторные проверки

- В `CoreTestCase`, `AccountUserDataSnapshot` и `qa_userdata_snapshot.py` добавлена поддержка prod и preprod. Для prod перед вызовами QA-сервиса на preprod сверяется серверный идентификатор пользователя. Учтены общая блокировка профиля, ожидаемый идентификатор и среда незавершённого снимка. На Android требуется проверенный APK. В Kegel также проверяется среда файла селекторов. Правила сохранены в [AGENTS.md](AGENTS.md) и [реестре профилей](docs/test-accounts.md#восстановление-данных-qa-профиля-на-prod-и-preprod).
- На iPhone в серии L успешно выполнены 32 сохранения и 32 восстановления. В четырёх случаях сохранение не подтверждено. В L43 публичный сервер вернул HTTP 404, в L47 выявлен конфликт блокировки, в L50 и L85 произошла ошибка запроса. Незавершённых восстановлений после прогона нет.
- COA-8170 и COA-8171 прошли с COA-9950. В COA-8171 после перезапуска проверены весь список, порядок и параметры упражнений. Процесс L25 занял 3967,13 с, L45 занял 2272,68 с. В этой паре длительность уменьшилась на 42,7%. Время шага Restore в L45 составило 3,135 с. Другие коллекции, локальные данные и история тренировок не входят в этот снимок.
- На Android 16, эмулятор API 36, Him 1.46.4 (363), выполнен `CoachAuthorizationTests#test05ExistingProgressUserLoginWithEmailAndOtp`. В preprod debug Save и Restore заняли 2,359 и 1,059 с, в prod release — 3,633 и 1,086 с. В обеих средах сценарий входа завершился со статусом broken на проверке цены PDF в E-workbook. Снимок восстановлен после ошибки. Цена и переход на Today остались обязательными. Реальный Android и iOS preprod в этом повторе не проверялись.
- На iOS добавлены проверки пустой корзины, удаления последнего товара и брошенной корзины после холодного запуска. COA-9347, COA-9351 и COA-9368 пройдены без оплаты. Уточнены локаторы плеера, работа с опросом, навигация по программам, проверка загрузки и смена локали. Сохранена проверка номера дня и общего числа дней в модуле при смене подписи Stage на Day. Обновлены названия и описания COA-7961, COA-7985 и COA-9016 в Jira. Для отдельных шагов Xray подготовлен CSV, импорт не проводился.

### Контроль после последних изменений

- `mvn -o -B -q -Punit-contracts test` прошёл, 1147 тестов в 131 классе, ошибок и пропусков нет. Сумма длительностей методов 74,567 с, медиана 0,002 с, P95 0,216 с. Узкая проверка обработки входа и предложений на Android прошла, 22 из 22.
- `python3 -B -m unittest discover -s scripts -p 'test_*.py'` прошёл, 539 тестов за 6,471 с. Метрики первичного этапа ниже оставлены для сравнения одинакового состава.
- Итоговый локальный отчёт, журнал всех попыток, обезличенный Allure и таблицы CSV сохранены в `target/audit/ios-prod/20261213-200746/itog/`. Сведения об Android находятся в `target/audit/android-coa9950/20261214-051051-potujkry/`. Итоговые контракты Java находятся в `target/audit/ios-prod/ios-contracts-uGUGjs/`. В отчёте объединены локальные изменения на f069061 и предыдущие проверки H и J на 149258f. После fetch ветка без upstream отстаёт от origin/main на два коммита, опережения нет. Интеграция не выполнялась.

## Что изменилось

На первом этапе изменены 18 и добавлены 7 файлов кода и тестов. Отдельно добавлены три документа в корне. Имена Java-файлов ниже относительны к `src/test/java/`. Идентификаторы соответствуют реестру аудита, там же приведены оценки трудозатрат.

### Достоверность результатов

- **P0-1, iOS.** В `scripts/run_ios_profiles.py` проверяются новые Allure-результаты каждой фазы. Пустой набор, отсутствие passed, отсутствующий fullName, неизвестный статус, повреждённый JSON, failed, broken и пропуск с BLOCKED прекращают успешный путь даже при коде Maven 0. Фазы configuration и preflight требуют passed у всех результатов. В tests допускаются обычные skipped вместе с passed. Запрещены параметры отключения тестов и игнорирования ошибок. В `run-summary.json` записываются исходный код процесса, время и счётчики каждой завершённой фазы. Проверки в `scripts/test_ios_profiles.py`. Остаточный риск — частично потерянный набор без списка ожидаемых методов.
- **P0-2, обе платформы.** В `lib/ui/MainPageObject.java` три перегрузки используют один `tapDisabledControl`. До единственного нажатия проверяется disabled. Допускается отказ нативного драйвера типа InvalidElementStateException, перехват нажатия другим элементом пробрасывается, как и потеря сессии. Сохраняются проверки исходного экрана и отсутствия перехода. В `tests/CoachAuthorizationTests.java` неверный email дополнительно проверяется нажатием и отсутствием OTP. В `tests/DisabledControlUnitTests.java` покрыты три перегрузки, включённая кнопка, отказ, перекрытие, ошибка драйвера и неожиданный OTP. На iPhone 11 сценарии пустого и неверного email прошли с этой проверкой.
- **P0-3, Explore.** В `tests/ExploreTests.java` заменены 12 ранних выходов на маркировку существующей области iOS. `lib/CoreTestCase.java` предоставляет аннотацию текущего метода для существующей проверки применимости в начале setUp. На Android эти методы больше не создают сессию и не дают ложный passed. Сохранены все 17 методов и проверки iOS, включая 5 общих. `tests/ExplorePlatformScopeUnitTests.java` сверяет состав на реальных JUnit Description. В отдельном запуске COA-8185 на Android получен ровно один skipped с категорией not-applicable. Этот результат не включён в показатели успешности. Состав `ConfiguredExploreTests` в IOSRegressionSuite не менялся.

### Подготовка, время и ресурсы

- **P1-2.** `scripts/prepare_smoke_fixture.sh` при P0 передаёт пустой пятый аргумент, если нет идентификатора PDF. Валидация P1 по-прежнему требует его. `scripts/test_smoke_fixture.py` проверяет контракт локального хука и отсутствие его вызовов в prebuilt и clean_install. Единственное изменение API-подготовки касается уже предусмотренного способа сброса. Без выделенных QA-данных подменять авторизацию или прогресс внешними запросами небезопасно.
- **P1-4.** `ci-scripts/appium.sh` запускает `scripts/start_appium.py`. Проверяются порт, состояние дочернего процесса и HTTP 200 с булевым `value.ready=true` на `/status`. Верхний предел ожидания 120 с. При ошибке старта останавливается собственный процесс, при успехе выводится PID. `scripts/test_start_appium.py` проверяет эти условия. Теперь сервер слушает только 127.0.0.1, уровень журнала warn. Для другого порта требуется согласовать APPIUM_PORT и URL клиента. Удалённым агентам нужна отдельная настройка сети. Остановка успешно запущенного сервера остаётся обязанностью владельца задания.
- **P1-5.** В `tests/FixtureClock.java` время двигается по интервалам Selenium в 250 мс только для синхронных фиктивных драйверов. Подключено в `tests/IOSMarketingProfileEmailUnitTests.java` и `tests/IOSMyProgramsScrollUnitTests.java`. В `lib/ui/ios/iOSTestAccountPageObject.java` и `lib/ui/ios/IOSMyProgramsPageObject.java` снят final с классов для тестовых наследников. Боевые интервалы опроса, таймауты, отрицательные проверки и настройки платформ не менялись. Такой подход нельзя переносить на реальные устройства и асинхронные события.
- **P2-1.** `scripts/run_android_parity.py` сверяет SHA-256 блоками по 1 МиБ, добавляет свежие appium-logs и allure-results в архив вместе с имеющимися материалами. Код Maven возвращается без подмены. Фильтр по времени изменения файла требует отдельного рабочего каталога на запуск. Проверки в `scripts/test_android_parity_runner.py`.

### Диагностика и конфиденциальность

**P1-3, обе платформы.** В `lib/DriverLogCollector.java`, `lib/AllureReportSupport.java` и `lib/CoreTestCase.java` расширено маскирование чувствительных полей, включая токены, пароль в кавычках, Basic, идентификаторы устройства и сессии. Обрабатываются трассировки, вложенные шаги, параметры, контекст сбоя, teardown и ошибки сбора артефактов. Сохранено техническое поле XML password="false". Регрессия проверена в `tests/DriverLogCollectorUnitTests.java` и `tests/AllureReportSupportUnitTests.java`.

Общий `scripts/mobile_log.py` готовит значения для маскирования один раз на процесс Maven. Его используют оба изменённых Python-раннера. Проверены известные переменные окружения, свойства JVM в iOS-профилях, email, заголовки авторизации и JWT. Обработка идёт до вывода строки на экран и в журнал раннера.

Это ограниченная защита. Пиксели снимков, включая `ExploreTests.restoreOriginalProgram`, сырые отчёты Surefire, сторонние команды, вложенные произвольные форматы и серверный лог не имеют гарантии полной очистки. До отдельной проверки публикации хранить исходные данные с ограниченным доступом. В каждом из трёх итоговых сбоев 363 проверено наличие PNG, XML, лога драйвера, Surefire и Allure с шагами и метаданными сборки. В проверенных полях udid и Session ID трассировки открытых значений не найдено.

## Измерения

База `f069061d40b37f948c4b8e67aeaba6753fd0207a`. Рабочая ветка `codex/mobile-audit-20261212`, незакоммиченные правки. SHA-256 кода изменений `1df71932cd1cd5afab834f068dd5331eff30548735fdf2827117d4e06fa76490`. В порядке сортировки путей взяты относительный путь UTF-8, нулевой байт и бинарный SHA-256 содержимого для каждого из 25 изменённых и новых файлов, без Markdown.

macOS 27.2.1 arm64, Azul Java 1.8.0_512, Maven 3.9.1 с локальным кэшем, Python 3.14, Appium 2.19.0, UiAutomator2 4.2.9, XCUITest 9.10.5. Запуски последовательные. Время процесса по монотонным часам включает запуск Maven и форки, исключает архивирование. Длительности методов взяты из Surefire XML по паре classname и name. P95 — элемент с номером ceil(0,95 × N) в отсортированном ряду. Все значения времени в секундах. В графе результатов указаны успешные / неуспешные, включая ошибки / пропущенные. First pass считается по исполненным тестам до повторов.

| Набор | Результаты до → после | First pass | Время процесса | Сумма методов | Медиана | P95 |
|---|---|---|---|---|---|---|
| Java, полный профиль, состав вырос | 1115/0/0 → 1124/0/0 | 100% → 100% | 235,701 → 170,976 | 138,996 → 74,771 | 0,002 → 0,002 | 0,264 → 0,220 |
| Java, только одинаковые 1115 | 1115/0/0 → 1115/0/0 | 100% → 100% | отдельно не запускались | 138,996 → 74,278 | 0,002 → 0,002 | 0,264 → 0,223 |
| Из них 28 с фиктивным драйвером | 28/0/0 → 28/0/0 | 100% → 100% | часть полного запуска | 61,952 → 0,669 | 0,014 → 0,006 | 10,187 → 0,115 |
| Python, полный discovery | 519/0/0 → 533/0/0 | 100% → 100% | 4,323 → 4,568 | н/д | н/д | н/д |
| Android 362, три метода | 3/0/0 → 3/0/0 | 100% → 100% | 50,032 → 45,237 | 36,655 → 32,192 | 11,263 → 11,142 | 15,833 → 11,171 |
| Android 363, два общих метода | 0/2/0 → 0/2/0 | 0% → 0% | 62,445 → 67,279 | 53,470 → 58,593 | 26,735 → 29,297 | 28,303 → 33,884 |

Полный профиль Java сократился на 64,725 с (27,5%) при 9 дополнительных тестах. Все исходные 1115 пар присутствуют, итоговые 1124 passed также подтверждены Allure. В Python добавлено 14 проверок. Стандартный запуск unittest не даёт распределения по методам. Добавлены контракты и усилен один UI-сценарий. Новых подтверждённых бизнес-путей на двух платформах не заявлено. Время Python немного выросло. На Android выборки слишком малы для вывода о тренде, а проверка неверного email теперь строже. На 363 измеряется время до ошибки.

| Подготовка и ресурсы | До | После | Ограничение |
|---|---:|---:|---|
| Запуск через source ci-scripts/appium.sh | 120,010 с | 0,817 с | По одному сопоставимому локальному запуску с loopback и warn. Отдельно прямой вызов после правки 1,325 с. |
| Run driver and session, 362, медиана / P95 | 4,512 / 5,002 | 4,510 / 4,644 | 3 свежие установки на набор |
| Тот же шаг, 363, медиана / P95 | 5,583 / 6,560 | 4,503 / 4,534 | 2 свежие установки на набор |
| Пиковая RSS процесса проверки APK, медиана | 74,89 МиБ | 25,00 МиБ | По 3 процесса Python под `/usr/bin/time -l`, один APK 56 221 956 байт. Медиана времени 0,06 с в обеих сериях. |

Подготовка драйвера измерена по границам шага Allure и уже включена во время метода. Сервер запускался отдельно. Холодный кэш Maven, загрузка WDA, провижининг аккаунта и время всей CI не измерены.

## Устройства, Smoke и регрессия

Android Emulator, Google APIs arm64, Android 16 (API 36), отдельный AVD Audit_07f8. Использованы только анонимные свежие установки male manPreprod-debug, без ввода настоящих адресов, OTP и платежей. Путь к сборке задавался явно. Контрольные суммы SHA-256 проверяемых артефактов приведены для воспроизводимости.

| Версия / build | SHA-256 |
|---|---|
| 1.46.2 / 362 | `9908a8e64b1974aacafbf68febacfcbc5da1bd5a57bef9395795596a069f72ba` |
| 1.46.4 / 363 | `dfc0cd9c3e0215e2d2ab9b6ee1baa1ac48a63f7153658cb2f86f49bbd85df5e7` |

| Метод | 362 до → после, с | 363 до → после, с | Результат 363 |
|---|---|---|---|
| COA-7948 `AndroidSmokeTests.test01EmptyEmailKeepsContinueDisabled` | 15,833 → 11,142 | 28,303 → 24,709 | TimeoutException при возврате после проверки пустого поля |
| COA-7950 `CoachAuthorizationTests.test02InvalidEmailKeepsContinueDisabled` | 11,263 → 11,171 | 25,167 → 33,884 | TimeoutException на том же возврате после неверного адреса |
| COA-7944 `CoachAuthorizationTests.testStartNowOpensQuestionnaireWithoutLogin` | 9,559 → 9,879 | без базового замера → 17,977 | TimeoutException при открытии анкеты. Не входит в парное сравнение 363 |

**Ожидание и факт.** В обоих тестах Login на 363 Allure подтверждает disabled и отсутствие перехода по нажатию. Затем `returnFromLoginFlowToStartScreen` после btnNavigateUp ждёт Welcome либо первый вопрос onboarding. В обоих итоговых XML виден btnGotIt на экране Introducing your main program. Для Start Now вместо выбора целей виден btnAction с SHOW MY JOURNEY. В предыдущих запусках на 363 встречались оба варианта при возврате. Первичная метка automation-sync указывает на таймаут. Предполагаемое различие маршрута или конфигурации нужно подтвердить ручным повтором на том же APK, сверкой флагов и согласованным ожидаемым результатом. Увеличения таймаута и принятия произвольного экрана нет.

**Повторы.** Автоматических retry добавлено и выполнено 0. После правок проверяемых путей произведены две серии по 6 запусков, по три метода на build. Между сериями скорректирована применимость Explore. В каждой 362 дал 3/3 passed, 363 дал 3/3 broken. При ручном повторе статус сменился в 0 из 6 пар (наблюдаемая доля 0%). Ранее отдельно проверялись два метода Login на 362, оба прошли. Разные ревизии и две серии на одном эмуляторе не позволяют оценить Flaky Rate неизменной версии или заявить его снижение. Для контрактов два отдельных запуска 28 тестов дали 28/28 и суммы 0,682 и 0,683 с. Две проверки диагностики дали по 40/40. Исходные ошибки и повторы сохранялись раздельно.

**Сбои среды до сопоставимых серий.** В исходном запуске 363 с уже установленным приложением первым был таймаут возврата. При завершении аварийно остановился QEMU, код 134, gRPC Stream removed. Затем два запуска оборвались на создании сессии с SessionNotCreatedException и Error type 3 для io.appium.settings. Отсутствие пакета подтверждено менеджером пакетов. Восстановлен локальный вспомогательный пакет UiAutomator2 на собственном AVD, эмулятор запускался с отключённым WiFiPacketStream, Appium перезапущен. Это ошибки среды, а не результаты проверки формы. Они сохранены в before-android, baseline-fresh и baseline-invalid и исключены из сравнения свежих установок. После проверок сессии закрыты, выделенный сервер остановлен, временный AVD удалён.

**Уточнение по данным.** Первый вызов `./scripts/validate_smoke_test_data.sh` вернул 2 в окружении без данных. В нём не были заданы COACH_EXISTING_PROGRESS_EMAIL, COACH_EXISTING_PROGRESS_OTP, COACH_DAILY_PLAN_DAY и COACH_FIXTURE_RESET_MODE. [Реестр](docs/test-accounts.md) есть в main с PR №46. Раннеры получают значения из Keychain и приватных записей, а не из самой Markdown-таблицы. После подключения данных проверка вернула 0 для Android Modules и двух сочетаний профилей iOS с отдельной ролью Kegel. Успех этой проверки подтверждает формат данных. Фактический прогресс проверяется в приложении. Полная AndroidRegressionSuite и физический Android в замер не входят.

### Дополнительная проверка на iPhone, 12 декабря

Вначале `./ci-scripts/run-ios-suite.sh regression --check` и `./ci-scripts/run-ios-suite.sh profiles smoke --check` завершились с кодом 2 без пути к приложению или bundle ID. Режимы --plan и --list подтвердили только состав. По согласованию для проверки на реальном устройстве выбрана уже установленная prod-сборка The Coach Him 1.17.0 (3671), iPhone 11, iOS 18.0.1. Использован существующий запуск JUnit через Maven и XCUITest по bundle ID, без переустановки. Это отдельная проверка от управляемого запуска профилей симулятора.

После повторного fetch `origin/main` указывает на `149258fefb58`, на два коммита впереди HEAD. Проверен прежний код ветки аудита с указанным выше отпечатком, без интеграции PR №51. Устройство, порты, рабочая папка и QA-профили заблокированы на время запуска. Для тестов применены `TEST_ISOLATION_MODE=logout`, `COACH_FIXTURE_RESET_MODE=prebuilt`, `ios.noReset=true`, `ios.fullReset=false`. Prod и preprod используют общие аккаунты. В первом прогоне на prod COA-9950 ещё не применялся. Для последующих запусков добавлена поддержка обеих сред на iOS и Android.

Первый `IOSRegressionPreflightTests.testExistingProgressFixtureAndExplore` завершился ошибкой после OTP за 189,03 с. XML зафиксировал опрос «Got a minute?» вместо доступного Today. Закрыт только этот опрос, без отправки ответа. Повтор с теми же данными прошёл за 217,18 с, включая вход, Last Longer, Day 1 of 7, уроки, практику, Explore и выход. Исходная ошибка сохранена. Оценить частоту повторения опроса по этой паре невозможно.

Все пять методов `IOSSmokeTests` выполнены по отдельности, каждый в новой сессии. С первой попытки прошли 5/5. Сумма времени процессов Maven — 787,82 с, медиана 168,60 с, P95 232,10 с. В отдельном сценарии `CoachAuthorizationTests` проверен неверный email. С учётом preflight всего 7 уникальных методов, из них 6/7 прошли с первой попытки и 7/7 после одного ручного повтора. Восемь вызовов Maven заняли суммарно 1257,14 с. Полный `IOSRegressionSuite` не запускался. Базового замера этих методов до правок на том же iPhone нет.

| Метод | Профиль или состояние | Время процесса, с | Итог |
|---|---|---:|---|
| COA-7948, пустой email | Без входа | 62,11 | passed |
| COA-7950, неверный email | Без входа | 63,11 | passed |
| COA-7935, вход через OTP и Today | Основной Him из Keychain | 168,60 | passed |
| COA-8087, стартовый экран практики | Отдельный QA-профиль Kegel, без выполнения тренировки | 232,10 | passed |
| COA-9757, Today, Explore и Shop | Today | 187,88 | passed |
| COA-9758, профиль и выход | Today | 137,13 | passed |

В локальном запуске настройки Today включают отдельные реквизиты роли Kegel. COA-8087 использует `TestData.kegelPlayerAccount()`. Данные For Her доступны в Keychain, UI этой версии не запускался. Локальные результаты находятся в `target/audit/ios-prod/20261212-202111/`. В `report/index.html` сохранён автономный Allure-отчёт без сырых вложений, в `summary.json` — все попытки. Проверены корректность XML и JSON и совпадение результатов с Surefire. Статистика Allure учитывает последнюю попытку, первый сбой находится в истории preflight.

## Воспроизведение

В рабочем дереве с локальным Maven-кэшем выполнены следующие команды.

```bash
mvn -o -q test-compile
mvn -o -q -Punit-contracts test
python3 -B -m unittest discover -s scripts -p 'test_*.py'
git diff --check
```

Компиляция, проверка синтаксиса shell через bash -n, разбор Python через ast и проверка diff прошли. Узкие наборы после исправлений дали 48/48 для нажатий и совместимости, 36/36 для Explore и платформ, 58/58 для Python-раннеров. До исправлений новые тесты выявили потерю сессии, неверную область Explore и три случая недостаточного маскирования. Тесты с заглушками не вызывают реальный backend.

Для одного сценария ниже приведён шаблон фактической команды. Требуются собственный эмулятор, свободный локальный Appium, проверенный preprod APK и новый каталог RUN. SELECTOR имеет вид `tests.AndroidSmokeTests#test01EmptyEmailKeepsContinueDisabled`. Вызов переустанавливает приложение на выделенном устройстве.

```bash
mvn -o -q test "-Dtest=$SELECTOR" -Dplatform=android "-Dandroid.app=$APK" \
  -Dandroid.fullReset=true -Dandroid.noReset=false "-Dandroid.udid=$SERIAL" \
  -Dandroid.deviceName=Audit_07f8 -Dandroid.platformVersion=16 \
  -Dappium.url=http://127.0.0.1:4723/ "-Dcoach.run.appVersion=$VERSION" \
  "-Dcoach.run.appBuild=$BUILD" -Dcoach.run.appVariant=male \
  "-Dcoach.run.testGitSha=$(git rev-parse --short=12 HEAD)" \
  "-Dcoach.run.testGitDirty=$DIRTY" "-Dallure.results.directory=$RUN/allure-results"
```

Локальные материалы аудита находятся в игнорируемом `target/audit/` с ограниченным доступом. Базовые каталоги — before-java, before-py, probe-362, before-invalid362, before-start362, before-fresh363 и before-invalid363. Повторы и финальные запуски расположены в after-* и final-*. Файл time хранит код завершения и секунды процесса. Перед повторным использованием target отдельно сохранялись отчёты, снимки, XML и логи. Сырые материалы не входят в Git и могут исчезнуть при очистке target.

<details>
<summary>Рабочая копия на 14 декабря относительно HEAD, включая новые файлы и документацию (71)</summary>

- `AGENTS.md`
- `AUTOMATION_AUDIT.md`
- `AUTOMATION_IMPROVEMENTS.md`
- `AUTOMATION_ROADMAP.md`
- `ci-scripts/appium.sh`
- `ci-scripts/run-ios-simulator.sh`
- `docs/kegel-october-cases-setup.md`
- `docs/modules-automation.md`
- `docs/test-accounts.md`
- `scripts/mobile_log.py`
- `scripts/prepare_smoke_fixture.sh`
- `scripts/qa_userdata_snapshot.py`
- `scripts/read_android_module_content.py`
- `scripts/run_android_parity.py`
- `scripts/run_ios_profiles.py`
- `scripts/start_appium.py`
- `scripts/test_android_parity_runner.py`
- `scripts/test_ios_profiles.py`
- `scripts/test_qa_userdata_snapshot.py`
- `scripts/test_smoke_fixture.py`
- `scripts/test_start_appium.py`
- `src/test/java/lib/AccountUserDataSnapshot.java`
- `src/test/java/lib/AllureReportSupport.java`
- `src/test/java/lib/CoreTestCase.java`
- `src/test/java/lib/DriverLogCollector.java`
- `src/test/java/lib/ModuleStage.java`
- `src/test/java/lib/SimulatorProgramLoadingEvidence.java`
- `src/test/java/lib/ui/DailyPlanPageObject.java`
- `src/test/java/lib/ui/KegelCasePageObject.java`
- `src/test/java/lib/ui/LocalizationPageObject.java`
- `src/test/java/lib/ui/MainPageObject.java`
- `src/test/java/lib/ui/ModulesPageObject.java`
- `src/test/java/lib/ui/android/AndroidCoachFlowPageObject.java`
- `src/test/java/lib/ui/ios/IOSCartPageObject.java`
- `src/test/java/lib/ui/ios/IOSMyProgramsPageObject.java`
- `src/test/java/lib/ui/ios/IOSStoreAndExploreLocatorUnitTests.java`
- `src/test/java/lib/ui/ios/IOSVideoSharingPageObject.java`
- `src/test/java/lib/ui/ios/iOSCoachFlowPageObject.java`
- `src/test/java/lib/ui/ios/iOSDailyPlanPageObject.java`
- `src/test/java/lib/ui/ios/iOSExplorePageObject.java`
- `src/test/java/lib/ui/ios/iOSModulesPageObject.java`
- `src/test/java/lib/ui/ios/iOSOnboardingPageObject.java`
- `src/test/java/lib/ui/ios/iOSPartnerAccessPageObject.java`
- `src/test/java/lib/ui/ios/iOSProgramSelectorPageObject.java`
- `src/test/java/lib/ui/ios/iOSTestAccountPageObject.java`
- `src/test/java/tests/AllureReportSupportUnitTests.java`
- `src/test/java/tests/AndroidAuthenticationWaitUnitTests.java`
- `src/test/java/tests/AndroidPostLoginAuthUnitTests.java`
- `src/test/java/tests/CoachAuthorizationTests.java`
- `src/test/java/tests/DailyPlanTests.java`
- `src/test/java/tests/DisabledControlUnitTests.java`
- `src/test/java/tests/DriverLogCollectorUnitTests.java`
- `src/test/java/tests/ExplorePlatformScopeUnitTests.java`
- `src/test/java/tests/ExploreTests.java`
- `src/test/java/tests/FixtureClock.java`
- `src/test/java/tests/IOSCartTests.java`
- `src/test/java/tests/IOSKegelPhaseTests.java`
- `src/test/java/tests/IOSMarketingProfileEmailUnitTests.java`
- `src/test/java/tests/IOSMyProgramsScrollUnitTests.java`
- `src/test/java/tests/IOSQuestionnaireLocatorUnitTests.java`
- `src/test/java/tests/KegelCardLocatorUnitTests.java`
- `src/test/java/tests/KegelOctoberCasesTests.java`
- `src/test/java/tests/KegelOctoberDataUnitTests.java`
- `src/test/java/tests/KegelPlayerLocatorUnitTests.java`
- `src/test/java/tests/LocalizationFixtureUnitTests.java`
- `src/test/java/tests/MobilePlatformCompatibilityUnitTests.java`
- `src/test/java/tests/ModuleStageUnitTests.java`
- `src/test/java/tests/ProgramLoadingEvidenceUnitTests.java`
- `src/test/java/tests/ReleaseSmokeTests.java`
- `src/test/java/tests/TodayProgramSelectorTests.java`
- `src/test/resources/localization/ios-male-prod-1.13.33.properties`

</details>
