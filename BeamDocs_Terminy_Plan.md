# BeamDocs: stabilizacja terminów i przypomnień v1

## Status

Plan zaakceptowany do implementacji. Ten dokument zastępuje wcześniejszy plan
rozbudowy widoków terminów jako aktualne źródło prawdy dla stabilizacji
przypomnień. Wcześniejsze widoki Home i lista zapisanych terminów pozostają
poza zakresem, o ile nie są konieczne do wdrożenia poniższych reguł.

## Cel

Domknąć obietnicę „zeskanuj dokument i dopilnuj terminu” bez fałszywych
natychmiastowych notyfikacji, ukrytych duplikatów ani nieuczciwego komunikatu o
włączonym przypomnieniu.

- Termin pozostaje lokalną datą `yyyy-MM-dd`.
- Przypomnienie jest lokalne i dostarczane przez WorkManager najwcześniej o
  wyliczonym momencie; UI nie obiecuje punktualności.
- Jeden dokument ma dokładnie jeden lokalny termin.
- `NONE` jest prawidłowym stanem: termin istnieje, ale nie ma powiadomienia.

## Slice 1 — polityka planowania (P0)

### Zmiany

- Dodać czystą `ReminderSchedulePolicy` w `:domain:documents`. To jedyne
  miejsce wyliczające moment przypomnienia, dostępność opcji oraz domyślną
  opcję.
- Polityka przyjmuje datę, opcję, godzinę, `now` i `ZoneId`. Brak opcji,
  niepoprawna data/godzina albo moment `<= now` zwraca brak harmonogramu.
- `WorkManagerReminderScheduler` anuluje istniejący work dla braku
  harmonogramu. Usunąć fallback na bieżący moment i `coerceAtLeast(0L)`.
- Domyślna godzina to 09:00. `NONE` jest zawsze dostępne. Opcje, których
  moment już minął, pozostają widoczne, ale nieaktywne z krótkim wyjaśnieniem.
- Gdy preferowane `ONE_DAY` nie jest osiągalne, wybierać najdłuższy osiągalny
  offset; gdy żaden nie jest osiągalny, wybierać `NONE`.

### DST

- Dla nieistniejącej lokalnej godziny stosować pierwszy prawidłowy moment po
  luce DST.
- Dla powtarzającej się lokalnej godziny stosować wcześniejszy offset strefy.

## Slice 2 — rzeczywista dostępność powiadomień (P0)

### Kontrakt i stan

- Dodać do `:ui:document-contract` `ReminderNotificationHost` oraz stany:
  `Checking`, `Available`, `PermissionNotRequested`, `PermissionDenied`,
  `AppNotificationsOff`, `ChannelOff`.
- Rozszerzyć `SettingsRepository` i DataStore o trwałą flagę, że prompt
  `POST_NOTIFICATIONS` został uruchomiony. Flaga musi zostać zapisana przed
  `launcher.launch()`.
- W factory hosta w `:app` scalać stan runtime permission, flagę DataStore,
  `NotificationManagerCompat.areNotificationsEnabled()` i importance kanału
  `document_reminders`.
- `Checking` blokuje wyłącznie zapis terminu z opcją inną niż `NONE`; nie
  blokuje pierwszego renderu aplikacji ani zapisu terminu bez przypomnienia.

### Flow zapisu

- Prompt jest uruchamiany po kliknięciu `Zapisz`, nie po wybraniu opcji.
- Przy `PermissionNotRequested` najpierw trwale oznaczyć próbę, uruchomić
  prompt i po jego wyniku zawsze zapisać termin.
- Przy odmowie, wyłączonych powiadomieniach aplikacji lub kanale termin nadal
  zostaje zapisany. Snackbar podaje prawdziwy powód i udostępnia akcję
  `Ustawienia`; otwiera ustawienia kanału tylko dla `ChannelOff`, a w innych
  przypadkach ustawienia aplikacji.
- Kanał `document_reminders` tworzyć w `ScannerApp`; worker zachowuje
  defensywne utworzenie kanału.
- Feature modules używają wyłącznie kontraktu; `Context`, launchery, Intenty i
  platformowe sprawdzenia pozostają w `:app`.

## Slice 3 — invariant jednego terminu (P0)

### Migracja i zapis

- Aktualna wersja bazy to 27. Dodać migrację **27→28** oraz zaktualizować
  eksport schematu Room.
- Room wykonuje pojedynczą migrację transakcyjnie. W jej obrębie:
  1. usunąć duplikaty, zachowując na dokument rekord o najwcześniejszym
     `dueDate`, następnie `createdAt`, a potem `reminderId`;
  2. usunąć nieunikalny indeks `documentId`;
  3. utworzyć unikalny indeks `documentId`.
- Nie przebudowywać tabeli pomocniczej: nie zwiększa to atomowości, a zwiększa
  ryzyko przeoczenia FK lub indeksów.
- Dodać atomowe `replaceForDocument(entity): List<String>` w DAO. Zwraca ono
  identyfikatory rekordów wypartych przez nowy zapis.
- `DocumentRemindersRepository.upsertReminder` zwraca wyparte ID. Po udanym
  zapisie `DocumentReminderCommands` anuluje odpowiadające worki; porażka
  anulowania pozostaje best-effort i nie cofa zapisu.
- Nie logować surowych `reminderId`; dopuszczalny jest tylko bezpieczny kod
  błędu albo licznik wypartych rekordów bez danych użytkownika.

### Restore i UI

- Restore deduplikuje wejściowe przypomnienia według tej samej kolejności
  przed zapisem.
- Post-scan przekazuje istniejące `reminderId`, a model Detail nie ukrywa
  terminu dokumentu pending. Drugie otwarcie sheetu ma edytować rekord, nie
  tworzyć następny.
- Osierocony work po starej instalacji jest bezpieczny: worker bez rekordu
  przypomnienia kończy się sukcesem bez notyfikacji.

## Slice 4 — notyfikacja otwiera dokument (P1)

- `DocumentReminderWorker` buduje jawny `Intent` do `MainActivity`, z
  `documentId` w extra i unikalną `action` oraz `data` pochodzącą z
  `reminderId`. Nie dodawać publicznego deep-linku ani `<intent-filter>`.
- `MainActivity` odczytuje intent w `onCreate` i `onNewIntent`, wywołuje
  `setIntent` i przekazuje żądanie do singletonu `ReminderDeepLinkRequests`.
- Efekt nawigacyjny zużywa żądanie wyłącznie w `StartupState.Documents`;
  zachowuje je w `Loading`, `Locked` i `Welcome`.
- Konsumpcja ma postać `consumeIfMatches(id)`, aby efekt starszego żądania nie
  usunął nowszego. Ostatni kliknięty notification request wygrywa.

## Slice 5 — godzina i aktualna strefa użytkownika (P1)

### Dane, UI i backup

- Dodać `reminderTime: String?` do `DocumentReminder`, encji i mapperów;
  `null` oznacza 09:00.
- Dodać migrację **28→29** z nullable `reminderTime` oraz eksport schematu.
- Dodać do sheetów wiersz `Godzina powiadomienia` z pickerem. Zmiana daty lub
  godziny odświeża dostępność opcji z polityki.
- Format `.bdbak` pozostaje w wersji 1. `reminderTime` jest polem opcjonalnym:
  jego brak lub niepoprawna wartość oznacza 09:00. Nowy backup zapisuje pole
  tylko dla godziny innej niż domyślna.

### Rescheduling po zmianie czasu

- Lokalna godzina oznacza godzinę w bieżącej strefie urządzenia.
- Dodać uprawnienie `RECEIVE_BOOT_COMPLETED` oraz nieeksportowany receiver dla
  `BOOT_COMPLETED`, `TIME_SET` i `TIMEZONE_CHANGED`.
- Receiver uruchamia domainowy rescheduler bez potrzeby otwierania UI.
  Rescheduler pobiera snapshot committed reminders i wywołuje scheduler dla
  każdego z nich; scheduler ponownie wylicza moment w aktualnej strefie i
  anuluje work, jeśli moment jest nieosiągalny.
- Nie stosować exact alarms ani alarmów cyklicznych.

## Testy i kryteria akceptacji

### Testy automatyczne

- `ReminderSchedulePolicyTest`: przyszłość, przeszłość, dokładnie teraz,
  `NONE`, błędna data/godzina, 09:00, niestandardowa godzina oraz 02:30 w
  `Europe/Warsaw` w ostatnią niedzielę marca i października.
- Testy schedulera: przeszły moment nie enqueue’uje worka i anuluje istniejący
  unique work.
- Testy hosta powiadomień, w części dającej się odciąć od platformy:
  `ReminderNotificationPolicyTest` (fresh install Android 13+, odmowa utrzymana
  po restarcie, wyłączone powiadomienia aplikacji, wyłączony kanał i zapis
  terminu mimo blokady), `DocumentReminderChannelTest` (brak kanałów poniżej
  API 26, kanał nieutworzony, kanał wyłączony) oraz
  `ReminderNotificationSettingsTest` (kolejność ekranów ustawień i fallback,
  gdy deep link nie rozwiązuje się na danym ROM-ie).
- Bez pokrycia automatycznego pozostaje sam glue Androida: composable
  `rememberReminderNotificationHost` (launcher uprawnienia i flaga `prompted`)
  oraz `ReminderRescheduleReceiver.onReceive` (`goAsync` i wstrzyknięcie).
  W repo nie ma Robolectrica, a `:app` ma wyłącznie testy JVM — te dwa miejsca
  weryfikuje QA na urządzeniu, nie test.
- Testy DAO/repo/komend: replace zwraca wyparte rekordy, worki są anulowane po
  zapisie, bez logowania surowych identyfikatorów.
- Android migration tests: 27→28 z duplikatami i unikalnym indeksem oraz
  28→29 z nullable godziną.
- Testy backupu: archiwum bez godziny, z godziną i z niepoprawną godziną.
- Testy reschedulera: boot, ręczna zmiana czasu i zmiana strefy, w tym
  anulowanie nieosiągalnego worka.
- Testy deep-linka: `Loading`, `Locked`, `Welcome`, `Documents`, wielokrotny
  intent i jednorazowa konsumpcja.

### QA na urządzeniu

- Termin „dziś” ustawiony po 09:00: nie ma natychmiastowej notyfikacji, a
  nieosiągalne opcje są nieaktywne.
- Fresh install Android 13+: prompt przy zapisie, odmowa, wyłączona aplikacja i
  wyłączony kanał pokazują prawdziwy komunikat.
- Dwa wejścia `Dodaj termin` w Post-scan tworzą jeden rekord.
- Kliknięcie notyfikacji przy App Lock otwiera właściwy dokument po odblokowaniu.
- Zmiana strefy zachowuje wybraną lokalną godzinę dla przyszłego przypomnienia.
- Nowe wiersze i nieaktywne opcje działają po polsku i niemiecku przy 150% oraz
  200% font scale.

## Weryfikacja i dokumentacja

- Po każdym slice uruchomić `:app:compileDebugKotlin`, celowane testy modułów
  oraz `git diff --check`.
- Po zmianach ABI w data modules wymusić `:app:kspDebugKotlin --rerun`.
- Przed zamknięciem uruchomić pełne `scripts/codex_check.ps1`; odnotować znane,
  wcześniejsze awarie androidTest oddzielnie od wyniku nowych testów.
- Zaktualizować `BeamDocs_App_Flow.md`, `BeamDocs_Project_Memory.md` i
  `BeamDocs_Security_Privacy_Architecture.md` o semantykę przypomnień,
  permission flow, wejście z notyfikacji i privacy-safe copy.

## Poza zakresem

- Snooze, powtórki, ponawianie zaległych terminów i wiele terminów na dokument.
- Publiczne deep-linki URL, exact alarms, cloud processing i analytics z
  danymi terminów.
