# Реестр тестовых аккаунтов The Coach

Обновлено: **1 декабря 2026 года**; основная инвентаризация — 30 ноября.
По запросу владельца здесь собраны
старые и новые QA-адреса, которые использовались или планировались при разработке
автотестов. Всего **62 уникальных email**: 61 адрес из локальных записей
Keychain и один адрес `+validation`, который формирует runner.
Одинаковые email из нескольких ролей объединены в одну строку.

Это каталог аккаунтов и их назначения. Рабочие данные для запуска по-прежнему
передаются через существующие переменные окружения и Keychain; тесты не читают
эту Markdown-таблицу. OTP, пароли, токены, UID и исходные JSON-записи Keychain
в реестр не включаются.

## Как читать готовность

- **М/Ж** — вариант приложения Him/Her, а не персональные данные пользователя.
  **?** означает, что вариант самого профиля не подтверждён. Для части старых
  записей вариант определён по проверенному сценарию/сборке из истории работ.
- **Да** относится только к явно указанной роли и платформе. Успех на Android
  не подтверждает тот же сценарий на iOS и наоборот.
- **Частично / условно / нужна подготовка** — вход или отдельный сценарий
  проверены, но перед выбранным методом нужно подготовить его исходное состояние.
- **Нет / не подтверждена** — запуск соответствующего сценария пока не готов
  либо доказательств готовности недостаточно.
- Готовность отражает последние сохранённые проверки; 1 декабря заново проверен
  только добавленный iOS Kegel-профиль. Подтверждённый email, подписка или наличие записи сами по себе
  не подтверждают предусловия всего suite.
- Уже завершённый урок, использованная привязка email, первый tooltip или
  завершённый onboarding требуют отдельного исходного состояния для повтора.
  Переустановка приложения не сбрасывает backend-прогресс.
- Реестр не разрешает новые покупки, сброс прогресса или изменения общего
  аккаунта. Перед изменяющим состояние запуском согласуйте scope и исключите
  одновременное использование того же профиля другой сессией.

## Общая таблица

| Email | М/Ж | Что проверяют | Готовность к запуску |
| --- | :---: | --- | --- |
| `ds@vamapps.com` | М | Авторизация, профиль, smoke/Kegel; COA-8511/8512 — перенос карточки и сохранение прогресса. | Частично: вход и Kegel-fixture подтверждены; общий regression-fixture не готов. |
| `favika9669@fpxnet.com` | Ж | Основной женский regression-профиль: авторизация, профиль, Kegel. | Не подтверждено: актуальный baseline в записи не зафиксирован. |
| `hihin46391@airhemp.com` | М | Test Model, Android read-only, Today/Explore, селектор программ и вход. | Да для read-only/селектора; готовность всех auth-сценариев не подтверждена. |
| `hihin46391+validation@airhemp.com` | М | Валидация email, Continue, OTP/Cancel/Resend; адрес формирует runner. | Для проверки email-формы; зарегистрированный профиль не подтверждён. |
| `hihin46391+coa8231@airhemp.com` | М | COA-8231/8253 — активная программа первая после переключения. | Условно: ранее PASS; нужен preflight целевой сборки. |
| `hihin46391+coa8232@airhemp.com` | М | COA-8232 — смена программы обновляет Today. | Условно: ранее PASS; нужен preflight целевой сборки. |
| `hihin46391+coa8517@airhemp.com` | М | COA-8517 — восстановление удалённой практики в Overall Health. | Условно: подтверждён восстанавливаемый fixture; нужен preflight. |
| `qtx59295@laoia.com` | М | Modules: заголовки, стадии, навигация и блокировка следующего модуля. | Условно: Modules ранее PASS; UI на Android 357 не подтверждён. |
| `stn23857@laoia.com` | Ж | COA-7937 — автоматический вход по SIAS marketing-ссылке. | Условно: нужны актуальная ссылка и исходное состояние без входа. |
| `hefojim737@emailkeep.com` | М | Follow-up, уроки; COA-9664 — завершение повторяющейся практики на нужном дне. | Нужна подготовка: анкета при входе, день для повторного Finish уже завершён. |
| `coachqa32f20e5f75061e28@fldubai.com` | Ж | Follow-up For Her, вход, тестовая подписка, завершение Erogenous Zones. | Нужна подготовка: strict relogin не пройден, fixtureReady=false. |
| `kahora8478@goldlicai.com` | М | Android Bookmarks BASELINE; также Kegel, Last Longer. | Частично: Kegel/UI подтверждены; пустое состояние Bookmarks проверить. |
| `pileg98391@ensproxy.com` | М | Android Bookmarks CONTENT: уроки, практики, слайды и группировка; goals/content. | Условно: UI/подписка подтверждены; нужен baseline контента и закладок. |
| `cocesay216@ensproxy.com` | М | Android Bookmarks TOOLTIP — первое появление и закрытие подсказки. | Условно: UI подтверждён; перед повтором восстановить первый показ. |
| `hekenes566@ensproxy.com` | М | Android Bookmarks RECURRING; COA-7980 — завершение урока после перезапуска. | Частично: PERSISTENCE UI подтверждён; повторный урок/день подготовить. |
| `hoxafit984@ensproxy.com` | М | Android Bookmarks SWITCHA; неоплаченный Masterclass. | Да для неоплаченного Masterclass; для SWITCHA проверить единственную закладку. |
| `pacivi4739@goldlicai.com` | М | Android Bookmarks SWITCHB — изоляция закладок между аккаунтами. | Условно: UI подтверждён; проверить исходную закладку. |
| `yilefe9260@goldlicai.com` | М | Android Bookmarks UPDATE; локализация; использовался в reinstall-проверке. | Частично: локализация/UI подтверждены; update/tooltip baseline восстановить. |
| `nidika3227@ensproxy.com` | Ж | Android Bookmarks BASELINE; неоплаченный Masterclass; reinstall. | Да для неоплаченного Masterclass; Bookmarks/first-run baseline восстановить. |
| `pofir40312@goldlicai.com` | Ж | Android Bookmarks CONTENT: уроки, практики, слайды и группировка. | Условно: UI/подписка подтверждены; нужен baseline контента и закладок. |
| `jikape7659@ensproxy.com` | Ж | Android Bookmarks TOOLTIP — первое появление и закрытие подсказки. | Условно: UI подтверждён; перед повтором восстановить первый показ. |
| `dilebi5109@goldlicai.com` | Ж | Android Bookmarks RECURRING — повторяющийся контент по дням. | Условно: UI подтверждён; проверить незавершённые соседние дни. |
| `sitih58405@ensproxy.com` | Ж | Android Bookmarks SWITCHA; COA-7980 — сохранение завершённого урока. | Условно: UI подтверждён; подготовить закладку/незавершённый урок под метод. |
| `tecedet864@goldlicai.com` | Ж | Android Bookmarks SWITCHB; Kegel Journey. | Да для подготовленной Kegel-роли; SWITCHB baseline не подтверждён. |
| `febeya9322@goldlicai.com` | Ж | Android Bookmarks UPDATE; локализация. | Да для локализации; update/reinstall fixture проверить отдельно. |
| `hihin46391+coa9651-bookmarks-mixed-him@airhemp.com` | М | COA-9651 — категории и смешанный список Lesson/Practice. | Нет: подтверждён пустой список, mixed-content fixture ещё не готов. |
| `hihin46391+coa9652-bookmarks-empty-him@airhemp.com` | М | COA-9652 — первый bookmark и первое появление tooltip. | Условно: пустой список подтверждён; доступный урок и первый показ проверить. |
| `hihin46391+coa9790-clean-20261121-0@airhemp.com` | М | COA-9790/9791/9792 — Secondary, редактирование выбора, Complete/Today. | Повтор first-run требует нового или восстановленного исходного состояния. |
| `hihin46391+coa9790-clean-20261121-1@airhemp.com` | М | COA-9788/9790 — Recommendation, Main Journey, Secondary; тестовая покупка. | Нужна подготовка: подписка/онбординг уже использованы. |
| `hihin46391+coa9790-clean-20261121-2@airhemp.com` | М | Независимый Purchase/Paywall fixture, тестовая подписка. | Нужна подготовка: повтор исходной покупки/первого входа не подтверждён. |
| `hihin46391+coa9790-clean-20261121-3@airhemp.com` | М | COA-9787/9789, подготовка COA-9802 — Paywall, альтернативная Main, tutorial. | Нужна подготовка исходного Paywall/выбора/tutorial под метод. |
| `hihin46391+coa9802-clean-20261121-4@airhemp.com` | М | COA-9802 — tutorial, tooltip, Cancel/Confirm, сохранность плана. | Нет для повторного first-run: tutorial и первый урок уже использованы. |
| `hihin46391+coa9792-clean-20261121-5@airhemp.com` | М | COA-9792 — Complete с двумя Secondary, email-привязка, Today и cold launch. | Частично: профиль подтверждён; повтор первого входа требует подготовки. |
| `hihin46391+coa9790-zero@airhemp.com` | М | Ранний COA-9790 — выбор без Secondary. | Нет: programSelectionReady=false, feature/My Programs blocker. |
| `hihin46391+coa9790-one@airhemp.com` | М | Планировался COA-9790 с одной Secondary. | Нет: только planned, создание профиля не подтверждено. |
| `hihin46391+coa9790-two@airhemp.com` | М | Планировался COA-9790 с двумя Secondary. | Нет: только planned, создание профиля не подтверждено. |
| `coach-e614-0ebb305e6e099a@fldubai.com` | М | COA-7936 — привязка email новым пользователем. | Нет для повтора: email уже подтверждён, first-run состояние использовано. |
| `e614-coa7936-11a79ddb@fldubai.com` | М | Ранняя попытка COA-7936 — привязка email. | Не готов к повтору без проверки: последний UI-запуск с ошибкой. |
| `e614-coa7936-5101031b@fldubai.com` | М | Ранняя попытка COA-7936 — привязка email. | Не подтверждено: есть confirmed mailbox, готовность app-fixture не записана. |
| `hihin46391+coa7968-e614-20261107@airhemp.com` | М | COA-7968 — стрелка меняется на галочку после урока. | Нет: урок уже завершён, последний UI-запуск с ошибкой. |
| `hihin46391+coa7976-e614-20261107@airhemp.com` | М | COA-7976 — галочка после Finish упражнения. | Нет: упражнение заблокировано paywall. |
| `hihin46391+e614-coa7980-c3d57cd1@airhemp.com` | М | COA-7980 — завершение урока сохраняется после перезапуска. | Нужна подготовка: тест PASS, исходный незавершённый урок уже использован. |
| `hihin46391+e614-coa7980-c9c296df@airhemp.com` | М | Предыдущая попытка COA-7980. | Нет до разбора: последний тест упал, состояние требует проверки. |
| `coach-kegel-5c36dd8966af4a@maxxspace.com` | М | Выделенный Kegel-fixture, обычная/обязательная тренировка. | Нет: strict relogin возвращает анкету, fixtureReady=false. |
| `coach-kegel-4371c9c1ca624a@maxxspace.com` | М | Второй выделенный Kegel-fixture. | Нет: блокеры подписки Apple Account и анкеты. |
| `hihin46391+ioskegel202612018ce549fd@airhemp.com` | М | Новый отдельный iOS Kegel-профиль, сборка 1.16.0; Kegel Challenge, Stage 1 of 9. | Нет для Kegel regression: email подтверждён, выход и строгий повторный вход успешны, но тренировка открывает paywall; subscriptionActive=false. |
| `hihin46391+coa8511@airhemp.com` | М | Старый COA-8511 — повторный перенос карточки. | Нет: paywall; заменён общим Premium-профилем. |
| `hihin46391+coa8512@airhemp.com` | М | Старый COA-8512 — перенос без изменения прогресса. | Нет: нет тестового Premium; заменён общим профилем. |
| `hihin46391+coa8518@airhemp.com` | ? | COA-8518 — popup заблокированного следующего дня; кейс для Ж. | Нет: кейс отложен, нет Premium; вариант самого профиля не подтверждён. |
| `hihin46391+coa9044@airhemp.com` | М | Старый fixture Modules/COA-9044. | Нет: заменён текущим Modules-профилем. |
| `hihin46391+android-pr25-864c4fa2@airhemp.com` | М | Android Bookmarks NOSUBSCRIPTION. | Нет: регистрация не завершена, onboarding blocker. |
| `coachqakg-020037d43269ad26@fldubai.com` | ? | Kegel/Today, подготовка COA-9058. | Нет: последний запуск упал; вариант и baseline не подтверждены. |
| `coachqatmp-dcc20160b3ac2995@fldubai.com` | ? | Daily Plan unblock, подготовка COA-9058. | Нет: последний запуск упал; вариант и baseline не подтверждены. |
| `coachqa1a4af7a146f3598fe4@fldubai.com` | ? | Подготовка COA-9596-A. | Не подтверждено: app-bound адрес, готовый сценарий/вариант не установлен. |
| `coachqac637d3b4dec954e6@fldubai.com` | ? | Android SharingVideo. | Нет: только mailbox-created; app-fixture не подтверждён. |
| `qa357manff129d925f@euploading.com` | М | Диагностика Android release 357. | Не подтверждено: создан mailbox, готовность app-профиля не записана. |
| `qatest91128670@euploading.com` | Ж | Диагностика Android release 357 For Her. | Не подтверждено: создан mailbox, готовность app-профиля не записана. |
| `mesexov347@bcough.com` | М | Совместимость iOS PR41; наблюдаемый профиль, identity UI/SDK/API. | Не подтверждено для suite: identity проверена, baseline сценариев не записан. |
| `foninec906@lazago.com` | М | Продолжение iOS PR41, Sex Is a Skill; identity UI/SDK/API. | Не подтверждено для suite: baseline сценариев не записан. |
| `coachmassage301126@lnovic.com` | Ж | Совместимость iOS PR41 For Her; Sex Is a Skill, identity UI/SDK/API. | Не подтверждено для suite: baseline сценариев не записан. |
| `hihin46391+pr41_ios_male_20261130@airhemp.com` | М | Запланированный отдельный профиль iOS PR41. | Нет: planned, создание профиля не подтверждено. |
| `hihin46391+pr41_ios_female_20261130@airhemp.com` | Ж | Запланированный отдельный профиль iOS PR41 For Her. | Нет: planned, создание профиля не подтверждено. |

## Где брать данные для входа

Service names ниже — указатели на существующие записи macOS Keychain
владельца тестовых данных. Эти записи локальны и не появляются на другом
компьютере после клонирования Git. Для запуска на новом компьютере/CI получите
разрешённый доступ у владельца и настройте его через защищённое хранилище
или переменные окружения; не копируйте содержимое Keychain в репозиторий.

| Группа | Keychain service / запись |
| --- | --- |
| Основные iOS-профили Him/Her | `the-coach-ios-male-regression`, `the-coach-ios-female-regression` |
| Test Model и старые case-specific aliases | `the-coach-test-model-accounts`, ключи `COA-*`; базовый адрес — `the-coach-test-model-email` |
| Общий Premium для COA-8511/8512 | `the-coach-test-model-premium`; учитывать сохранённый scope |
| Modules | `the-coach-modules-premium` |
| Android Bookmarks | `the-coach-android-pr25-bookmarks`, ключи `male`/`female` → роль |
| Последние Android 357 проверки и повторно используемые роли | `the-coach-android-357-retest-fixtures`, ключи `male-*`/`female-*`, `modules-existing`, `shared-premium`, `COA-*` |
| Android PR25 read-only / goals / неподготовленный NOSUBSCRIPTION | `the-coach-android-pr25-readonly`, `the-coach-android-pr25-goals-content`, `the-coach-android-pr25-nosubscription` |
| Отдельные iOS Bookmarks | `the-coach-bookmarks-coa-9651-him`, `the-coach-bookmarks-coa-9652-ios-him` |
| Follow-up-профили | `the-coach-ios-male-followup-temp-20261105`, `the-coach-ios-female-followup-temp-20261105` |
| For Her SIAS marketing | `the-coach-ios-female-sias-marketing-regression-20261106`; ссылка хранится отдельно |
| Старые выделенные Kegel | `the-coach-ios-male-kegel-regression`, `the-coach-ios-male-kegel-regression-20261023-v2` |
| Новый мужской iOS Kegel, 1 декабря | `the-coach-ios-male-kegel-regression-20261201`; email/OTP и результаты проверок; fixtureReady=false до подтверждения доступа |
| Program Activation | `the-coach-program-selection-accounts`, ключи `COA-9790-*`, `COA-9792-clean-five`, `COA-9802-clean-four` |
| Mobile Next и предыдущие попытки | `the-coach-mobile-next-15-accounts-e614`, case-key; историю смотреть в `attempts`/`previousAttempt` |
| Почтовые ящики COA-7936 | `the-coach-mobile-next-15-mailtm-e614`, `the-coach-mobile-next-15-mailtm-e614-2`, `the-coach-mobile-next-15-mailtm-e614-3` |
| Заблокированная подготовка Kegel/Daily Plan | `the-coach-mobile-blocked-kegel-mail-e614`, `the-coach-mobile-blocked-mail-e614` |
| Подготовка COA-9596-A / Android SharingVideo | `the-coach-mobile-next-9596-a-mail-e614`, `the-coach-mobile-parity-android-share-mail-e614` |
| Диагностика Android 357 | `the-coach-android-357-followup-qa`, ключи `man`/`her` |
| iOS PR41 compatibility | `the-coach-pr41-ios-compatibility`; `male`/`female` — planned, `*-observed` — наблюдаемые профили |

Наличие service с mailbox-данными не означает, что профиль уже зарегистрирован
в приложении. Не используйте planned, заменённые или consumed-записи как
автоматическую замену готовой fixture.

Новый Kegel-профиль 1 декабря создан на отдельном Simulator через штатный
onboarding и обязательную email-форму. Первоначальный подготовительный JUnit
остановился с timeout до Today: сборка потребовала email раньше ожидаемого
helper-ом перехода. После продолжения через существующий
`iOSEmailEnforcementPageObject.bindNewAddress` подтверждены привязка без смены
профиля, выход и обычный повторный вход без автоматического прохождения анкеты.
Выбор Kegel Challenge и Stage 1 of 9 успешен. Проверка открытия тренировки
остановилась на paywall; read-only `/user/` подтвердил отсутствие подписки.
Покупки и завершение тренировок не выполнялись. Для готовности нужен тестовый
Premium и повторная проверка доступа и незавершённой обязательной практики;
её точное название пока не подтверждено.

## Как подключить выбранный профиль

Используйте существующий механизм `lib.TestData` и runners:

| Назначение | Переменные |
| --- | --- |
| Existing-progress | `COACH_EXISTING_PROGRESS_EMAIL`, `COACH_EXISTING_PROGRESS_OTP` |
| Вариант профиля, если runner его проверяет | `COACH_ACCOUNT_VARIANT=male` или `female` |
| Выделенный Kegel | `COACH_KEGEL_PLAYER_EMAIL`, `COACH_KEGEL_PLAYER_OTP` |
| Bookmarks role | `COACH_BOOKMARKS_<ROLE>_EMAIL`, `COACH_BOOKMARKS_<ROLE>_OTP` |
| Case-specific Test Model, Modules, Video | `COACH_<CASE_WITHOUT_HYPHEN>_EMAIL`, `COACH_<CASE_WITHOUT_HYPHEN>_OTP` и предусмотренные кейсом identity guards |
| Email-валидация | `COACH_VALID_EMAIL_WITHOUT_PROGRESS`; локальный Test Model runner формирует `+validation` от выбранной базы |
| Program Activation | `COACH_PROGRAM_SELECTION_CASE`, `COACH_PROGRAM_SELECTION_EMAIL` и предусмотренный кейсом identity guard |
| Первая привязка в Program Activation | `COACH_PROGRAM_SELECTION_NEW_EMAIL`, `COACH_PROGRAM_SELECTION_NEW_OTP`; только свободный адрес для исходного анонимного профиля |

Перед запуском подтвердите платформу, вариант, backend, программу, день,
подписку, исходное состояние контента и разрешённые изменения именно выбранного
метода. Общая база prod/preprod не обеспечивает изоляцию QA-профилей сама по себе.

Инструкции и требования к данным:
[локальная настройка](local-setup.md),
[Smoke environment](smoke-environment.md),
[Bookmarks](bookmarks-automation.md),
[Program Activation](program-activation-automation.md),
[локальный Test Model runner](../scripts/run_test_model_local.py).

<a id="восстановление-данных-qa-профиля-на-препроде"></a>

### Восстановление данных QA-профиля на prod и preprod

На iOS и Android для обеих сред используйте COA-9950. Подходят одни и те же
выделенные QA-аккаунты. На один профиль допускается один прогон одновременно,
включая разные платформы и среды. Снимок хранится один на пользователя.
При сбое восстановления сначала восстановите его в исходной среде.

Сборка prod обращается к своему серверу за данными профиля. Сами методы
`qa/userdata/save` и `qa/userdata/restore` размещены на QA-сервере preprod.
Перед сохранением и аварийным восстановлением помощник проверяет, что
сессия приложения и QA-сервис указывают на один документ пользователя.
При несовпадении идентификаторов операция останавливается до записи.
Совпадения email для этого недостаточно.

Среду задаёт `COACH_FIXTURE_ENVIRONMENT` или `-Dcoach.fixture.environment`
со значением `prod` или `preprod`. В Kegel используется также `environment`
из файла селекторов. На iOS среда определяется по bundle ID. Явно указанная
среда должна совпадать с приложением. На Android для prod обязательно укажите
среду, так как имена пакетов совпадают. Для прежних запусков с проверенным
debug APK без явной среды сохраняется preprod.

После входа по OTP или проверки открытого профиля сохраняется один снапшот
на аккаунт в пределах теста. Повторная проверка того же аккаунта сохраняет
исходный снапшот. На подготовленных профилях Program Selection и Program
Completion сохранение выполняется перед первым изменением программы.
Program Selection включает COA-9950 после проверки профиля на препроде,
включая API-проверки отклонённых переходов. Для Android используются
существующие `COACH_PROGRAM_SELECTION_ANDROID_UID` и
`COACH_PROGRAM_SELECTION_ANDROID_APK_SHA256`. Для анонимного iOS-профиля
используется `COACH_PROGRAM_SELECTION_UID`.

- Android требует явный `ANDROID_UDID` и SHA-256 проверенного APK в
  `COACH_ANDROID_EVIDENCE_APK_SHA256`. Для prod release используйте
  тестовый эмулятор с доступом к текущей сессии. На preprod сохраняется
  проверка debug APK. Для обновления привяжите и вторую сборку через
  `COACH_ANDROID_EVIDENCE_UPDATED_APK_SHA256`.
- iOS требует явный `IOS_UDID` и bundle ID установленной сборки Him или Her. Токен берётся из сессии
  текущего профиля в URL-кэше приложения. Если кэш физического iPhone
  недоступен, передайте `COACH_IOS_QA_ID_TOKEN` этого профиля.
- Для Bookmarks с `-Dcoach.bookmarks.useCurrentAccount=true` укажите
  проверенный email открытого профиля в `COACH_SNAPSHOT_EMAIL`. Можно также
  привязать прогон к его UID через `COACH_EXPECTED_ACCOUNT_UID`.
- Используйте отдельные QA-профили, по одному прогону на профиль. Снапшот
  восстанавливается и при ошибке теста. Для сценариев с несколькими аккаунтами
  каждый вход фиксирует собственный снапшот, а восстановление начинается
  с последнего аккаунта.
- В мобильных Maven-тестах после успешного `restore` и штатной очистки
  Appium закрывает и заново открывает The Coach перед завершением сессии.
  При переустановке отдельный запуск не требуется. После ручного вызова
  `restore` переоткройте приложение перед следующей проверкой интерфейса.
- Если `restore` завершился с ошибкой, следующий прогон на этой машине
  получит `PendingSnapshotError`. Чтобы повторить восстановление, откройте на
  выделенном устройстве тот же профиль и запустите
  `python3 scripts/qa_userdata_snapshot.py --recover --environment prod --platform android --device "$ANDROID_UDID" --app com.vamapps.thecoach`
  с `COACH_SNAPSHOT_EMAIL` для зарегистрированного профиля или
  `COACH_SNAPSHOT_UID` для анонимного. На iOS укажите `--platform ios`,
  UDID и bundle ID приложения. На preprod укажите `--environment preprod`.
  Новый прогон станет доступен после подтверждения
  восстановления исходного снапшота.
- COA-9950 сохраняет и восстанавливает только документ пользователя.
  Дейли, историю тренировок и чаты AI проверяйте по их собственному контракту.
  Локальная отметка завершения урока может сохраниться после серверного
  `restore` и холодного запуска, даже если повторный запрос уже вернул
  `completed=false`. Для проверки повторного прохождения выберите Maven
  `-Dtest=tests.MobileNextCasesTests#testCoa7980LessonCheckboxWithUserdataRestore`
  и подготовьте один и тот же урок и QA-профиль. Для Android используйте
  чистую установку того же preprod APK перед следующим прогоном.
  `TEST_ISOLATION_MODE=reinstall` подходит для профиля со штатным OTP-входом.
  При `-Dcoach.coa7980.preparedProfile=true` подготовьте профиль на чистой
  установке до запуска Maven и завершите стартовый тур, если он появился.
- В подготовленных сценариях Email Enforcement снапшот привязан к
  `COACH_EMAIL_ENFORCEMENT_UID`. При `entry=new-user` используется
  проверенный отпечаток нового Firebase UID из baseline. Для сценариев
  привязки сохраняйте требования к свежему адресу, локальной стадии формы
  и состоянию Firebase Auth.
- В Email Release на препроде исходный анонимный профиль сохраняется
  после подготовки формы или проверки стадии на обновлённой сборке.
  В COA-9761 восстановление выполняется после повторного входа и последней
  проверки. Для привязки используйте новый тестовый адрес на каждый прогон.
- В Android Program Onboarding чистая установка создаёт анонимный профиль.
  Его серверный документ сохраняется на первом экране выбора программы.
- `scripts/run_daily_plan_tour.py` сохраняет аккаунт по уже взятой блокировке
  `COACH_TOUR_UID` и восстанавливает серверный документ после Maven. Для зарегистрированного профиля задайте
  `COACH_TOUR_EMAIL`. Результат Maven и ошибка снапшота записываются в
  `run.json`.
- `scripts/run_android_email_enforcement.py` включает COA-9950 для каждого
  сценария после подготовки анонимного профиля. Передайте SHA-256 проверенных
  APK через `COACH_ANDROID_EVIDENCE_HIM_APK_SHA256` и
  `COACH_ANDROID_EVIDENCE_HER_APK_SHA256`. Для одного варианта подходит
  `COACH_ANDROID_EVIDENCE_APK_SHA256`.

При обновлении реестра объединяйте роли по email, фиксируйте дату и сохраняйте
блокеры и ограничения повторного запуска. Анонимные UID-only профили и
динамические одноразовые адреса email-enforcement в перечень постоянных email
не входят. Неизвестные адреса из внешнего private registry/CI сюда не добавлены.
