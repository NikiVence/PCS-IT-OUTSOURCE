# КР №4: требования, реализация и проверка

Требования прочитаны со [страницы задания](https://online-edu.mirea.ru/mod/assign/view.php?id=942913). Предметная область — IT Outsource, существующий backend КР3 и его PostgreSQL. Реализация находится в `android-client/`; проект из учебного архива не выдаётся за собственное приложение.

## Матрица требований

| Требование | Реализация |
|---|---|
| Нативный Android, Java, HTTP REST вместо JDBC | Java 17, minSdk 26, targetSdk 35, compileSdk 37.0; Retrofit `ItOutsourceApi` |
| Логин и `type: NATIVE` | `LoginActivity`, `ApiModels.LoginRequest` |
| Access в памяти, refresh зашифрован | `SessionManager`, `EncryptedTokenStore`: AES-256/GCM, Android Keystore, SharedPreferences только с ciphertext |
| Восстановление после закрытия | `LoginActivity` → `auth/refresh`; проверено с завершением процесса |
| Временный пароль до основной части | `MainActivity`: блокировка основных действий + обязательный диалог; `auth/change-password` возвращает и заменяет токены |
| Пользователь, навигация, смена пароля, выход | `MainActivity`, `res/menu/main.xml`; logout отзывает серверную сессию и очищает локальную |
| Все 8 аналитических показателей / групп | `AnalyticsActivity`, `analytics/summary` |
| RecyclerView, поиск и умный фильтр | `RequestsActivity`, `RequestAdapter`: поиск; категория, статус, архив, флаг, тег, сравнение чисел и вычисляемый показатель |
| Серверная пагинация и обновление свайпом | `page`, `size`, totalPages; `SwipeRefreshLayout`; сортировка на сервере |
| Карточка со всеми полями | `RequestDetailActivity`: статус, категория, показатели, теги, даты, оценка и version |
| Создание и изменение с проверкой | `RequestEditActivity`, `activity_request_edit.xml`, `RequestValidator`; категории загружаются API, версия передаётся при update |
| Архив, восстановление, окончательное удаление | Карточка + подтверждения; окончательное удаление только admin и только в архиве; сервер дополнительно запрещает удаление записи с заметками |
| Заметки CRUD, автор/время, закрепление | Карточка, notes API; изменение/удаление автора или администратора |
| Справочник | `CategoriesActivity`: просмотр всем, CRUD и включение/отключение admin |
| Массовые операции | Долгое нажатие / выделить страницу; ARCHIVE, RESTORE, CHANGE_STATUS, ADD_TAG, REMOVE_TAG; счётчики успеха/ошибок и пояснения |
| CSV системным picker | `OpenDocument` / `CreateDocument`, без разрешения на всё хранилище; потоковая работа через ContentResolver |
| Multipart → preview → подтверждение | `previewId`, количество корректных/ошибочных строк; применение доступно только при 0 ошибках и непустом наборе; NEW_ONLY / UPSERT |
| Админские пользователи и аудит | `UsersActivity`, `AuditActivity`: создание, роли, active, временный пароль, reset; аудит с поиском и страницами |
| Скрытие недоступных админских пунктов | Меню по роли; дополнительные проверки при открытии; окончательные права — на backend |
| Interceptor + correlation ID | `AuthInterceptor`, в том числе correlation ID у публичного login/refresh |
| Refresh после 401, один повтор, синхронизация | `RefreshAuthenticator`, общий lock в SessionManager; подтверждено конкурентным MockWebServer-тестом |
| Без сети в UI и без секретов Logcat | Retrofit enqueue; refresh в OkHttp; файлы в executor; HTTP body logger отсутствует |
| HTTPS release / локальный HTTP debug | Раздельные manifests и debug network security config; URL в BuildConfig; release URL задаётся отдельно |
| Разделение кода и XML | model / net / security / ui / adapter / util, layout / menu / values |
| Не менее 3 unit-тестов | 18 JUnit-тестов, без реальных паролей/JWT в исходниках |
| Сборка APK | Gradle Wrapper 8.13, AGP 8.13.2; debug APK и unsigned release APK собраны |

## Фактически выполненные проверки

На Mac Apple Silicon, JDK 17, Android SDK 37.0; эмулятор ARM64 Android 15 (API 35), PostgreSQL и backend в Docker.

- `testDebugUnitTest`: **18 тестов, 0 ошибок**. Валидация, даты/статусы, роли, JSON, однократный refresh и параллельные 401.
- `lintDebug`: **0 ошибок**; предупреждения касаются переводов программно сформированных подписей, обновления адаптеров и оформления. Ошибки не скрыты baseline-файлом.
- `assembleDebug`: APK `android-client/app/build/outputs/apk/debug/app-debug.apk`, установлен на эмулятор.
- `assembleRelease`: R8 и lintVital прошли; получен **неподписанный** release APK. Это проверка сборки, не публикация и не развёртывание HTTPS-сервера.
- Live Android-тесты против существующего backend: создание и изменение заявки, optimistic locking 409, поиск/комбинированные фильтры, заметки и закрепление, массовый тег/архив, восстановление, multipart CSV preview/apply, экспорт, статистика, аудит, управление временной учёткой, смена пароля, запрет клиенту админских разделов, отзыв сессии.
- Espresso: вход, навигация администратора, список, XML-форма и неверное название, категории, статистика, пользователи и аудит.
- На устройстве: Keystore encrypt/decrypt, ciphertext вместо plaintext, повреждённое значение очищается; Content URI чтение/запись без broad storage permission и ограничение CSV 2 МБ.
- Отдельный сценарий: вход → принудительная остановка процесса → новое открытие → главный экран **без повторного ввода пароля**. Access между процессами отсутствует; refresh восстанавливается из зашифрованного хранилища. Во время проверки обнаружена и исправлена потеря асинхронной записи: теперь ротация refresh сохраняется синхронно до публикации новой сессии.

Live-тесты получают локальные реквизиты только при запуске; они не включены в тестовые исходники. Два фазовых теста восстановления по умолчанию пропускаются и запускаются отдельно с `phase=prepare` / `phase=restore` с завершением процесса между фазами. Данные API-тестов имеют собственный префикс; свои заявки удаляются, временные категории/учётки отключаются. Данные обычных пользователей не удаляются.

## Границы проверки

- Реальный Android-телефон не подключался; USB-сценарий подготовлен через `adb reverse`. Основная проверка — на ARM64-эмуляторе.
- System picker реализован стандартными Activity Result Contracts; отдельно проверены Content URI и multipart/API. Полный ручной проход выбора произвольного облачного провайдера документов не автоматизирован.
- Для внешнего release нужны реальный HTTPS backend и подпись владельца. Адрес `example.invalid` — явная заглушка из учебной конфигурации, не рабочее окружение.
- JavaFX КР2 по-прежнему подключён к своей прежней БД. Общие данные Android ↔ веб обеспечены backend КР3; обновление экранов — ручное/при возврате, без WebSocket/push.
- Код подготовлен в ветке `codex/kr4-android`; в Moodle ничего не отправлялось.

Снимок главного экрана после восстановления сессии: [kr4-main.png](kr4-main.png). Повторяемая live-проверка: `python3 android-client/check-live.py`.

## Перед защитой

Запустить `./android-client/run.sh`, открыть `backend/demo-credentials.txt`, проверить сценарий из `android-client/README.md`. Для пагинации и CSV есть 25 демонстрационных строк и отдельный ошибочный файл в `sample-data/`.

Показать преподавателю: приложение → Retrofit → Interceptor → HTTP → Spring Security → Controller → Service → БД → JSON → Gson → интерфейс. Отдельно объяснить: почему у эмулятора `10.0.2.2`, где хранится каждый токен, как работает lock при двух 401, зачем version, почему UI-ограничение не заменяет серверные права и чем SAF отличается от абсолютного пути к файлу.
