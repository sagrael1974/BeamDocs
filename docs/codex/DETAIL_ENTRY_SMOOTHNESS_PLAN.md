# Płynne wejście PDF → Detail — plan wykonania i przekazania

## 1. Cel, stan wyjściowy i granice

**Cel:** zmniejszyć koszt budowania i pomiaru Detail podczas slide, zachowując obecny wygląd, funkcje i animację.

Uzgodniona kolejność: **najpierw Detail**. Stabilizacja listy źródłowej i dolnej nawigacji pozostaje osobnym follow-upem po pomiarach.

Stan repozytorium podczas przygotowania planu:

- Branch: `main`.
- HEAD: `38b57066e1ab4cf925a310c65583ec947d4ce3da`.
- Working tree czyste; `git diff --check` przeszedł.
- Nie wprowadzono zmian produkcyjnych. Plan nie został jeszcze zapisany do repozytorium.
- Lokalne dowody: [PRZYCZYNA.md](/C:/Users/lucky/Desktop/01_Projects/BeamDocs/qa-detail-motion/PRZYCZYNA.md) i [OCENA.md](/C:/Users/lucky/Desktop/01_Projects/BeamDocs/qa-detail-motion/OCENA.md).

**Potwierdzony problem:** podczas rozpoczętej animacji główny wątek wykonuje kosztowną kompozycję i layout. Route najpierw montuje `DocumentDetailOpeningShell`, a następnie zastępuje go `DocumentDetailScreen` z drugim Scaffoldem i pełnym workspace. Dodatkowo wiele komponentów niezależnie mierzy te same etykiety docka.

W trzech profilowanych wejściach pierwsze kosztowne layouty trwały około **23–25 ms**, a drugie **33–35 ms**. Renderer PDF i GPU nie dominowały w tych próbach.

**Ograniczenie dowodów:** był to build debug, jeden dokument i ciepły cache. Nie potwierdzono zgodności zainstalowanego APK z HEAD. Nie wykonano jeszcze A/B poprawki, więc usunięcie drugiego Scaffolda nie jest gwarancją usunięcia całego janku.

Zachować:

- Slide całej powierzchni z prawej do lewej, **220 ms**, obecny easing; Back odsuwa Detail w prawo.
- Obecne pary tras, zachowanie źródła i obsługę wyłączonych animacji.
- Natychmiastowy thumbnail handoff oraz równoległy warmup PDF.
- Warunek przyłączenia workspace: rozwiązany dokument, pierwszy draw shellu i foreground.
- Crossfade strony PDF **120 ms**.
- Kolejność Back: overlay → podpisywanie → OCR → nawigacja.
- Otwieranie ostatniej strony przy wejściu do podpisywania, jednorazowe żądania podpisu/remindera, restore i cleanup zasobów.
- Obecne reguły Smart, OCR, podpisów, udostępniania i prywatności.

Zakres kodu: `feature:document`, testy, istniejący moduł `:benchmark` i dokumentacja tej pracy. Nie zmieniać produkcyjnego App Shell, parametrów nawigacji, rendererów, cache PDF ani publicznych kontraktów między modułami.

## 2. Architektura docelowa

**Jeden właściciel metryk w obrębie ekranu.** Dodać wewnętrzny `DetailLayoutMetrics`, zawierający istniejące `DetailWorkspaceLayout` i `DetailBottomChrome`. Provider oblicza szerokości czterech etykiet raz i wykorzystuje je do obu decyzji układu.

**Jeden Scaffold dla wszystkich stanów Detail.** Publiczny `DocumentDetailScreen` pozostaje skomponowany od Loading do Success/Error/FileNotFound. Route dostarcza stan i efekty, bez osobnego ekranu otwierania.

**Wspólna rama workspace — tylko jeśli potrzebna po pomiarach.** Kolejny slice utrzymuje wspólne kontenery preview i docka podczas Loading → Success. Nie należy od razu przenosić całego pagera lub OCR do Loading: mogłoby to zwiększyć pierwszy pik CPU i zmienić zachowanie.

Interfejsy:

- Zachować publiczne sygnatury `DocumentDetailRoute`, `DocumentDetailScreen` i współdzielonego PDF viewer’a.
- Metryki i ewentualny wspólny host workspace są `internal`, należą do `feature:document`.
- Nie umieszczać geometrii w ViewModelu ani publicznym `DocumentDetailScreenState`.
- Nie tworzyć zastępczego `DocumentDetailUiModel` dla Loading.
- Nie dodawać nowych tras, kluczy lokalizacji ani zdarzeń analitycznych.

## 3. Kolejność slice’ów

### Slice 0 — utrwalenie planu i porównywalny baseline

**Cel:** następny agent ma zapisany kontrakt pracy i wiarygodny punkt porównania.

1. Przeczytać `AI_LESSONS.md`, Project Memory, Development Rules, App Flow, UI System, odpowiednie fragmenty Security/Privacy oraz harness analizy i QA.
2. Sprawdzić HEAD i `git status --short`. Jeśli stan się zmienił, ponownie sprawdzić wskazane komponenty. Nie nadpisywać zmian Rafaela.
3. Utworzyć branch `codex/detail-entry-smoothness`.
4. Zapisać ten plan jako `docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md`, dodać odnośnik w `docs/README.md`. Prowadzić tam status slice’ów, SHA i tabelę wyników.
5. Zbudować baseline ze znanego SHA. Zapisać wariant APK, konfigurację kompilacji, urządzenie i odświeżanie ekranu.
6. Rozszerzyć istniejący `:benchmark` o osobny test ciepłego wejścia z `FrameTimingMetric`. Zachować dotychczasowy benchmark otwierania PDF.
7. Uruchomienie aplikacji i przygotowanie ekranu źródłowego wykonywać przed oknem pomiaru. Back wykonywać po nim. Mierzyć stałe **350 ms od rozpoczęcia kliknięcia**; osobno analizować klatki pierwszych 220 ms.
8. Wykonać dwa bloki po 25 ciepłych wejść. Perfetto zbierać osobno, bez równoczesnego screenrecord i Simpleperf.

Obecny `waitForFirstPdfPage()` szuka również opisu miniatury, więc **nie dowodzi gotowości bitmapy PDF**. Nie używać go do raportowania czasu page-ready. Ten czas ustalać z istniejących znaczników workspace i stanów Ready.

**Prywatność:** artefakty przechowywać lokalnie w ignorowanym katalogu QA. Do commitu trafiają wyłącznie plan, narzędzia i anonimowe wyniki liczbowe. Nie publikować obecnych nagrań ani surowych profili CPU. Nie czyścić danych aplikacji i nie obchodzić ochrony zrzutów. Przy konflikcie podpisu APK użyć izolowanego urządzenia/emulatora zamiast odinstalowywać aplikację Rafaela.

**Done:** zapisany baseline i powtarzalna procedura; osobny commit infrastruktury.

### Slice 1 — współdzielenie metryk docka i workspace

**Cel:** usunąć wielokrotne pomiary tych samych etykiet bez zmiany adaptacji UI.

Obszar: komponenty `DetailChromeMetrics`, `DetailWorkspaceLayout`, `DetailRailShell` oraz wejścia Screen/OpeningShell.

1. Dodać `@Immutable DetailLayoutMetrics` i lokalny provider.
2. Provider umieścić na wejściu `DocumentDetailScreen`. Do czasu Slice 2 osobny provider otacza też legacy OpeningShell — **jeden provider na aktualnie renderowane drzewo**.
3. Obliczyć etykiety i ich szerokości w jednym miejscu. Z tych samych wyników wyliczyć workspace, układ raila, wysokość OCR, podpisywania i rezerwę snackbara.
4. Zmienić dotychczasowe helpery metryk na odczyt providera. Nie zostawiać fallbacku, który po cichu ponownie mierzy tekst.
5. Zapamiętywanie uwzględnia rzeczywiste etykiety, styl tekstu, density/font scale, konfigurację okna i zależności pomiaru fontu/kierunku tekstu. Aktualizacja języka lub konfiguracji ma przeliczać wynik.
6. Zachować obecne czyste funkcje i tokeny. W portrecie nie wykonywać przeszukiwania szerokości bocznej kolumny; pomiar etykiet pozostaje potrzebny do adaptacji docka.
7. Wyszukać wszystkich konsumentów, także instrumented tests używające komponentów samodzielnie, i zapewnić im provider.

**Testy:**

- Istniejące `DetailChromeMetricsTest` i `DetailWorkspaceLayoutTest`.
- Wiele konsumentów otrzymuje tę samą instancję metryk przy niezmienionych wejściach.
- Zmiana font scale, etykiet lub rozmiaru okna aktualizuje wynik.
- PL/DE/EN, jedna/dwie linie raila, landscape, font 100/150/200%.

**Done:** pełny gate zielony, geometria zgodna z baseline, pomiar bez regresji; osobny commit.

### Slice 2 — jeden ekran i Scaffold od Loading

**Cel:** usunąć wymianę całego ekranu podczas animacji.

Obszar: [DocumentDetailRoute.kt](/C:/Users/lucky/Desktop/01_Projects/BeamDocs/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailRoute.kt), [DocumentDetailScreen.kt](/C:/Users/lucky/Desktop/01_Projects/BeamDocs/feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt) i pomocnicze części ekranu.

1. Usunąć Loading branch z wcześniejszym `return` w Route. Zawsze wywoływać `DocumentDetailScreen`.
2. Wykorzystać istniejącą obsługę Loading w `DocumentDetailBody`, która już przekazuje thumbnail handoff.
3. Utrzymać provider i Scaffold w tym samym miejscu kompozycji. Nie kluczować ich stanem Loading/Success.
4. Wydzielić przygotowanie stanu/hostowanie Scaffolda, żeby dotknięte funkcje mieściły się w limitach projektu; nie powiększać obecnego dużego composable.
5. Zachować bezpośredni Back podczas Loading. Topbar ma przejść przez ścieżkę oznaczającą tap i bezpośrednią nawigację, bez oczekiwania na załadowany model. Handlery podpisywania/OCR nie mogą przejmować Back podczas Loading.
6. Żądania podpisu i remindera konsumować dopiero po Success.
7. Zachować dotychczasowe warunki kolekcji efektów Route. Przeniesienie ekranu nie może przedwcześnie uruchomić akcji share, podpisywania ani restore.
8. Pierwszy draw wspólnego shellu ustawia `hasStableShellDrawn`. Nie resetować flagi przy Success i nie zastępować jej timerem.
9. Zachować rozdział telemetryczny: pierwszy shell, opening dock, Success composed, loaded preview/dock, page-ready i settled. Nie raportować placeholdera jako gotowej strony.
10. Po sprawdzeniu referencji usunąć nieużywany `DocumentDetailOpeningShell`.

**Testy:**

- Loading → Success zachowuje tożsamość wspólnego hosta; probe testowy wykrywa disposal/remount.
- Loading → Error/FileNotFound nadal daje prawidłową obsługę błędu i Back.
- Back przed zakończeniem ładowania; późniejszy wynik nie otwiera ponownie workspace.
- Success przed/po pierwszym draw: jedno otwarcie PDF, wyłącznie w foreground.
- Signing/reminder: brak konsumowania w Loading, jedno wykonanie po Success.
- Telemetria nie gubi zdarzeń i zachowuje deduplikację.
- Existing Back/signing/transition/coordinator tests.

**Done:** pełny gate i device QA zielone; ponowiony pomiar. Osobny commit.

### Slice 3 — wspólna rama workspace, warunkowo

**Warunek rozpoczęcia:** po Slice 2 cel wydajności nie jest osiągnięty, a nowy trace nadal wskazuje montowanie preview/docka po Success jako istotny koszt. Jeśli warunek nie występuje, oznaczyć slice jako pominięty.

**Cel:** ograniczyć wymianę kontenerów, zachowując rzeczywiste różnice Loading/Success.

1. Wyciągnąć wspólny `DetailWorkspaceFrame`, padding nawigacyjny, `PdfWorkspaceTrayBox` i kontenery docka ponad rozgałęzienie stanu.
2. Loading i Success dostarczają zawartość do tych samych slotów. Tożsamość hosta opiera się na ID wpisu dokumentu, nie na nullable `document?.id`.
3. Preview Loading zachowuje dotychczasową miniaturę/pustą stronę. W Success używa obecnego `DetailPreviewPanel`. Usunąć zdublowany tray z loaded preview.
4. Nie montować pagera przed Success i nie wysyłać z Loading żądań renderu, zmiany strony ani retry.
5. Współdzielić `DetailDockStack` i `DetailRailShell`: Loading ma spacer OCR oraz nieaktywne, ukryte semantycznie akcje; Success podstawia obecne specyfikacje i callbacki.
6. Reguły Smart pozostają w dotychczasowym właścicielu. Wiersz sugestii nadal pojawia się warunkowo — nie rezerwować na niego nowego pustego miejsca.
7. Żeby wrapper OCR nie zastępował całego workspace, wydzielić wewnętrzny host z obecnego `DocumentViewer`. Publiczny wrapper zachowuje sygnaturę i deleguje z gotową zawartością.
8. Host Detail podczas Loading utrzymuje ramę, ale nie montuje panelu OCR i nie żąda focusu. Po Success montuje istniejący panel z zachowanym `DocumentViewerState`; nie resetuje jego pozycji.
9. Zostawić zmianę docka na signing action bar jako obecne zachowanie podpisywania.

**Testy:**

- Rama, tray i rail shell nie są ponownie montowane przy Loading → Success.
- Bez dynamicznej sugestii Smart: granice kontenerów Loading/Success różnią się najwyżej o 1 dp.
- Loading nie wywołuje render/paging/retry i nie wystawia aktywnych akcji.
- Rotacja z zachowanym OCR/signing state nie powoduje błędu focusu ani resetu.
- Ostatnia strona podpisywania pozostaje poprawna.
- Ponowny pomiar wykazuje korzyść; pierwszy pik nie rośnie przez wcześniejsze montowanie hosta.

**Done:** pełny gate, testy wspólnego viewer’a i device QA zielone. Jeśli zmiana nie pomaga albo zwiększa koszt wejścia, wycofać ją i zapisać wynik. Nie zostawiać jej wyłącznie dla porządku architektonicznego.

### Slice 4 — końcowa weryfikacja i zamknięcie

1. Powtórzyć baseline na tych samych fixture’ach, buildach, urządzeniu i ustawieniach.
2. Sprawdzić mały PDF z miniaturą, brak miniatury oraz duży wielostronicowy PDF. Zimne próby opisywać jako zimny proces/sesja; nie deklarować zimnego cache systemowego bez dowodu.
3. Przeprowadzić niezależny read-only review końcowego zakresu zgodnie ze skillem `requesting-code-review`.
4. Zapisać wyniki, SHA i status każdego slice’a w planie. Trwałą decyzję o właścicielu metryk i wspólnym shellu odnotować w Project Memory.
5. Przygotować PR z anonimowymi wynikami przed/po. Nie dołączać prywatnych artefaktów QA.

## 4. Kryteria akceptacji i weryfikacja

Uzgodniony cel dla powtarzalnych ciepłych wejść:

- **≥25% spadku mediany najcięższego `measureAndLayout` na jedno wejście.**
- **≥30% mniej klatek przekraczających deadline**, liczonych w jednakowych oknach i blokach prób.
- Brak powtarzalnej regresji czasu miniatury i page-ready. Tolerancja szumu dla p50/p95: `max(10 ms, 5% baseline)`.
- Obecna animacja, dostępność, funkcje i cykl życia zasobów zachowane.

Przy baseline release bez spóźnionych klatek nie wymagać niemożliwego spadku od zera: zachować zero w obu blokach prób, potwierdzić redukcję kosztu UI w porównywalnym pomiarze debug oraz brak regresji release.

Nie sumować nakładających się czasów profilu CPU. Nie mieszać wejścia z Back ani page-ready z settled, które obejmuje crossfade.

Po każdym slice z kodem Android uruchomić:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
git diff --check
```

Dla infrastruktury benchmark:

```powershell
.\gradlew.bat :benchmark:compileBenchmarkReleaseKotlin --console=plain
.\gradlew.bat :benchmark:connectedCheck --console=plain
```

Uruchomić rzeczywiste instrumented tests `feature:document`, w tym istniejące testy landscape, dock labels, OCR, signing recreation i wspólnego viewer’a. Full gate kompiluje androidTest, ale **nie zastępuje ich wykonania na urządzeniu**.

Device QA obejmuje:

- Start/listę dokumentów, foldery, Favorites i Reminders.
- Normalny, predictive i anulowany Back; szybkie tap → Back → ponowne wejście.
- OCR collapsed/half/expanded, podpisywanie, zapis podpisanej kopii, reminder i share.
- Background/resume, App Lock i powrót na poprzednią stronę PDF.
- Portrait/landscape, PL/DE/EN, font 100/150/200%, reduced motion.
- Brak bitmapy z poprzedniego dokumentu i brak przedwczesnego cleanup podczas wyjścia.

## 5. Zasady wykonania i przekazania

Każdy slice kończy się sprawdzonym, osobnym commitem. Stage wyłącznie jawne ścieżki; przed commitem sprawdzić staged stat i scoped diff. Limity: plik Compose 400 linii, composable 120 linii, maksymalnie 8 parametrów. Nie dodawać baseline’ów wyjątków, nowego cache ani zależności modułowych.

Kontekst właścicielski: `AGENTS.md`, `AI_LESSONS.md`, Project Memory, Development Rules, App Flow, UI System, Security/Privacy oraz `docs/codex/ANALYSIS_AND_PLANNING.md`, `COMMANDS.md` i `ACCEPTANCE_CRITERIA.md`. Historyczny plan document-open służy jako kontekst; jego próg 40 ms nie jest kryterium tego zadania.

**Punkt rozpoczęcia dla następnego agenta:** Slice 0. Nie traktować dotychczasowych profili jako porównywalnego baseline własnego APK. Jeżeli po zaplanowanych zmianach cel nie zostanie osiągnięty, zapisać wynik i wskazać pozostały dominujący koszt. Zmiany listy/App Shell wymagają osobnego, zmierzonego planu.

W tym etapie wykonano analizę i planowanie. Nie uruchamiano gate Kotlin ani nowych testów urządzeniowych, ponieważ nie zmieniano kodu.

## 6. Wykonanie — 2026-10-05

Sekcje 1–5 zachowują przekazany plan. Zdanie o samym planowaniu powyżej opisuje
stan przed rozpoczęciem slice 0; aktualny status znajduje się tutaj.

### Status i pochodzenie buildów

| Slice | Status | SHA / dowód |
|---|---|---|
| 0 | Done — infrastruktura, 2 × 25 F2, pomiar pomocniczy debug, pełny gate | kod aplikacji: `38b57066e1ab4cf925a310c65583ec947d4ce3da`; commit infrastruktury: `git log -1 -- docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md` |
| 1 | nie rozpoczęto | — |
| 2 | nie rozpoczęto | — |
| 3 | warunkowy, nie rozpoczęto | decyzja dopiero po pomiarze slice 2 |
| 4 | nie rozpoczęto | — |

Branch: `codex/detail-entry-smoothness`. HEAD oraz czysty working tree przed
pierwszą zmianą potwierdzono. Slice 0 zmienia benchmark, jego lokalny raport,
dokumentację i zabezpieczenie instalacji QA w konfiguracji/testach Gradle.
Dotychczasowe `DocumentOpenBenchmark` oraz
`DocumentOpenBaselineProfile` pozostają bez zmian. App Shell, Route/Screen,
geometria, zachowanie PDF, OCR, podpisów i publiczne kontrakty są nietknięte.

Baseline APK zbudowano przed zmianami benchmarka, na powyższym SHA:

| Wariant | Konfiguracja | SHA-256 APK |
|---|---|---|
| `benchmarkRelease` | wariant pluginu Baseline Profile oparty na release, R8 i resource shrinker; `CompilationMode.Partial()`, `startupMode = null`, AndroidX Benchmark 1.3.4 | `7cb94af6e755a91390266e9465450a8dcf3ab9b9e679626c2012ab9a5db5d21f` |
| `debug` | dodatkowe znaczniki workspace; domyślna konfiguracja debug | `16d3c0a8ef4fde89b03749d1cf03b8c73bcb73dc9eb2c3615256e65e114e302a` |

Debug zbudowany z tego samego SHA jest bajtowo identyczny z APK początkowo
zainstalowanym na telefonie. Podpis obu wariantów potwierdzono jako zgodny przed
aktualizacją przez `adb install -r`. Oryginalny APK zachowano lokalnie do
przywrócenia. Pierwszy `connectedCheck`, uruchomiony bez opcji pozostawienia
APK, odinstalował target w cleanupie. Odtworzenie APK nie przywróciło danych;
zmieniła się data pierwszej instalacji i zniknął pierwotny fixture F1. Rafael
potwierdził, że były to wyłącznie testowe skany i wgrał nowy PDF, dopuszczając
powtórzenie pomiaru. Wyników F1 nie używać do porównania kolejnych slice'ów.

Zabezpieczenie dodane w tym slice:
`android.injected.androidTest.leaveApksInstalledAfterRun=true` w root
`gradle.properties`, z kontraktem `DeviceQaInstallSafetyContractTest`.
`app` test tasks deklarują plik properties jako input, więc zmiana ustawienia
unieważnia wynik testu. W komendzie urządzeniowej opcja jest dodatkowo jawna.
Dokumentacja harnessu: `docs/codex/COMMANDS.md`, Device QA.

Urządzenie: fizyczny A065, Android 16 / API 36, ekran 1080 × 2412, density 420,
portrait, aktywny tryb 120 Hz, font scale 1.0, animator scale 1.0,
interfejs PL dla historycznego F1 / DE dla finałowego F2,
systemowy night mode włączony. Nie wymuszano zegarów CPU ani ustawień urządzenia.
Fixture F2 to jeden jednostronicowy PDF wgrany przez Rafaela, pierwszy zapisany PDF na
Start w obu finałowych blokach. Jego nazwa,
ID, zawartość oraz lokalizacje nie trafiają do commitu. Nie importowano,
przenoszono ani usuwano dokumentów w trakcie finałowych pomiarów F2.

### Procedura porównania

`DetailEntryWarmBenchmark` ma osobne testy A/B, po 25 iteracji. Przed każdym
oknem przygotowuje Start, wykonuje niemierzone wejście do F2 z pobytem 1500 ms,
wraca i czeka 1500 ms na ustabilizowanie źródła. To ciepły proces/sesja po
powtórnym wejściu; nie jest to deklaracja zimnego ani wyczyszczonego cache.
Pobyt nie stanowi dowodu page-ready.

Współrzędne pochodzą z aktualnego `visibleCenter` karty odnalezionej przez
`home_recent_document_card`; wyszukiwanie odbywa się przed pomiarem. Timeout
oczekiwania UiAutomator na idle jest ustawiony na zero tylko w teście i
przywracany w `@After`. Okno `DetailEntry.ClickWindow` obejmuje wstrzyknięcie
kliknięcia oraz pozostały czas do 350 ms, liczone zegarem monotonicznym.
Kliknięcie zajmujące całe okno powoduje błąd testu zamiast skróconego wyniku.
Launch, selektory, warm-up i Back nie są w `measureBlock`. Back po mierzonej
iteracji jest wykonywany w następnym setup; po ostatniej framework kończy
proces i harness uruchamia Start poza pomiarem.

Harness używa istniejącego `am start -W`: na A065 AndroidX
`startActivityAndWait()` nie potrafił potwierdzić pierwszej klatki przez
`gfxinfo`. Start jest potwierdzany warunkiem UiAutomator z timeoutem, bez
przedwczesnego Back. Nieudane próby przygotowania harnessu odrzucono.

Budowanie i powtórzenie obu bloków (przed instalacją zawsze sprawdzić podpis
target APK; przy konflikcie użyć izolowanego urządzenia):

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:assembleBenchmarkRelease :benchmark:compileBenchmarkReleaseKotlin --console=plain
.\gradlew.bat :benchmark:connectedCheck -x :benchmark:connectedNonMinifiedReleaseAndroidTest '-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true' '-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.benchmark.DetailEntryWarmBenchmark' --console=plain
```

Filtr wybiera wyłącznie nowy test wejścia. Wykluczenie nonMinifiedRelease
pomija generowanie Baseline Profile, które nie należy do tego slice; nie
wyłącza `connectedBenchmarkReleaseAndroidTest`. Zachować ślady z jednego
udanego uruchomienia w oddzielnym ignorowanym katalogu QA, dokładnie 25 A + 25 B.
Nie mieszać prób kontrolnych i innych wariantów.

Raport lokalny z tych śladów:

```powershell
# Jednorazowo, jeśli Perfetto Python API nie jest jeszcze dostępne lokalnie:
python -m pip install --target qa-detail-entry-baseline/tools perfetto==0.58.2
$env:PYTHONPATH=(Resolve-Path qa-detail-entry-baseline/tools).Path
python benchmark/tools/detail_entry_report.py qa-detail-entry-baseline/traces --output qa-detail-entry-baseline/summary.json
```

Raport odrzuca brakujące ślady, wielokrotny/brakujący znacznik okna, błędną
długość, utratę danych, brak layoutu, brak zakończonego znacznika
`PdfRenderer.Open.Renderer` w procesie aplikacji oraz niekompletny
FrameTimeline/deadline. Znacznik otwarcia potwierdza ścieżkę tap; nie jest
czasem page-ready.
Eksportuje wyłącznie liczby i zamknięte nazwy metryk. Dla 220 i 350 ms wybiera
fazy/klatki zaczynające się w półotwartym oknie od znacznika kliknięcia. Bierze
maksimum całego `AndroidOwner:measureAndLayout` na głównym wątku na wejście;
nie sumuje potomków. Deadline jest przekroczony, gdy koniec actual frame jest
późniejszy niż koniec pasującego expected frame. Raport liczy klatki aplikacji,
nie klatki SurfaceFlinger ani ruch Back. p95 używa interpolacji liniowej.
`FrameTimingMetric` stanowi dodatkowy wynik AndroidX dla pełnego measureBlock;
porównania kryteriów planu opierają się na jednakowo przyciętych oknach raportu.

### Historyczne wyniki F1 — wyłączone z porównania

| Build / blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Frame overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| benchmarkRelease A | 220 ms | 25 | 11.391 / 14.424 | 93 / 269 | 34.572 | -6.104 / 12.738 |
| benchmarkRelease A | 350 ms | 25 | 11.391 / 14.424 | 122 / 587 | 20.784 | -7.180 / 11.888 |
| benchmarkRelease B | 220 ms | 25 | 12.271 / 14.934 | 94 / 262 | 35.878 | -6.763 / 12.612 |
| benchmarkRelease B | 350 ms | 25 | 12.271 / 14.934 | 114 / 575 | 19.826 | -7.240 / 11.270 |

Blok A: znacznik okna 349.693–351.298 ms. AndroidX `FrameTimingMetric`:
frame CPU p95 16.624 ms, frame overrun p50 -7.170 ms, p95 11.509 ms.
Rozbieżność z przyciętym raportem wynika z granic okna i zakresu AndroidX.

Ślady A mają łącznie 48 błędów parsera na torach power rail / track-event UUID;
sprawdzono kompletność znaczników, layoutu i pasujących actual/expected frames,
bez zgłoszonej utraty danych. Nie wyciągać z tych śladów wniosków o power rail
lub pełnym runtime tracingu Compose.

### Finałowy baseline F2

| Build / blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Frame overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| benchmarkRelease A | 220 ms | 25 | 11.522 / 13.545 | 86 / 254 | 33.858 | -8.202 / 12.265 |
| benchmarkRelease A | 350 ms | 25 | 11.522 / 13.545 | 112 / 569 | 19.684 | -8.523 / 11.559 |
| benchmarkRelease B | 220 ms | 25 | 11.076 / 14.640 | 97 / 282 | 34.397 | -8.105 / 12.032 |
| benchmarkRelease B | 350 ms | 25 | 11.076 / 14.640 | 118 / 594 | 19.865 | -8.475 / 10.938 |

AndroidX `FrameTimingMetric` (pełny measureBlock): A frame CPU p50/p95
5.419/16.652 ms, frame overrun p50/p95 -8.548/11.561 ms; B odpowiednio
5.433/16.439 ms i -8.476/10.554 ms. Te wyniki pozostają dodatkowe wobec
raportu przyciętego według znacznika.

Znaczniki 350 ms: A 349.544–351.870 ms; B 349.721–351.330 ms. Odchylenie
wynika z rozdzielczości zegara uptime i wznowienia uśpionego wątku; raport
zawsze przycina do nominalnych 220/350 ms od znacznika kliknięcia.
Wszystkie 50 śladów przeszło kontrolę kompletności i obecności otwarcia PDF.
Nie zgłoszono utraty danych; sumy błędów parsera wynoszą A 44 / B 54.
W reprezentatywnych śladach są to `power_rail_empty_packet`,
`track_event_state_invalid_track_uuid` i `track_descriptor_conflicting_reservation`.
Nie używać tych torów do wniosków o zasilaniu lub kompletnym Compose runtime.

Punkt porównania kolejnych slice'ów to **F2, DE, 120 Hz, te same konfiguracje
APK i compilation mode**, z raportem w takich samych oknach. Dla okna 350 ms
spadek o 25% oznacza p50 max layout najwyżej 8.642 ms (A) / 8.307 ms (B),
a spadek liczby spóźnionych klatek o 30% — najwyżej 78 (A) / 82 (B), przy
takiej samej liczbie prób. To cele, nie wynik optymalizacji slice 0.

Pomocniczy debug na tym samym F2: jedno wejście warm-up, następnie pięć wejść
z oczekiwaniem 1500 ms w Detail i 1500 ms po Back. Istniejące znaczniki
workspace filtrowano wyłącznie z tagu `PrivacyLogger` i bieżącego PID,
zapisując tylko nazwę zdarzenia, artifact i durationMs. Nazwy/ID dokumentów,
ścieżki, URI i surowe wartości nie zostały zachowane w tym eksporcie.

| Zdarzenie debug F2 | n | p50 (ms) | p95 (ms) |
|---|---:|---:|---:|
| pierwszy draw shellu / miniatura | 5 | 49 | 53.2 |
| Success composed | 5 | 75 | 81.6 |
| pierwszy draw preview (thumbnail) | 5 | 124 | 135.2 |
| pierwszy draw loaded dock | 5 | 128 | 139.0 |
| `pdf_page_0_state_ready` | 5 | 162 | 187.6 |
| `pdf_page_0_shown` (z crossfade) | 5 | 291 | 309.6 |

Te czasy są od wejścia route, nie od wstrzyknięcia tap. To pomocniczy pomiar
debug z małą próbą, oddzielny od 50 prób benchmarkRelease. Nie utożsamiać
miniatury, bitmapy Ready ani settled draw; nie przenosić tych wartości do release.
Osobny Perfetto debug nie został zebrany: urządzenie odmówiło dostępu do configu
w `/data/local/tmp`. Finałowy pomiar layoutu/deadline opiera się na śladach
Perfetto generowanych przez Macrobenchmark.

Surowe trace, UI XML i APK pozostają lokalne w ignorowanym `qa-detail-motion/`;
do repozytorium trafiają tylko anonimowe liczby. Nie wykonywano screenrecord,
Simpleperf, obejścia ochrony zrzutów ani zmiany App Lock.

### Weryfikacja i przekazanie

- `:app:assembleBenchmarkRelease` i `:benchmark:compileBenchmarkReleaseKotlin` /
  `:benchmark:assembleBenchmarkRelease`: PASS.
- `codex_check.ps1 -Mode kotlin`: PASS po dodaniu zabezpieczenia, wszystkie
  źródła testów i testy modułów; nowy kontrakt ma 1 test, 0 failures/errors.
- `:benchmark:connectedCheck` z filtrem nowej klasy, wykluczonym generowaniem
  nonMinifiedRelease i jawnym `leaveApksInstalledAfterRun=true`: PASS, 2 testy,
  50 prób F2. Testy cold-open i Baseline Profile są zachowane, nie uruchamiane
  w tym filtrowanym pomiarze. Generowanie profilu nie należy do slice 0.
- `detail_entry_report.py`: PASS, dokładnie 25 unikalnych indeksów A i 25 B,
  pełne marker/layout/PDF-open/FrameTimeline/deadline; wynik liczbowy lokalny
  `qa-detail-motion/slice0-F2-release-report.json`.
- Po testach data pierwszej instalacji pozostała identyczna. Przywrócono
  oryginalny debug APK przez aktualizację; Start zachował jeden zapisany F2,
  a otwarcie ponownie osiągnęło `pdf_page_0_state_ready`, po czym wykonano Back.
- `git diff --check`: PASS. Bez nowych zależności, wyjątków rozmiaru i zmian
  produkcyjnych warstw. Dodatkowy zakres po incydencie to tylko ochrona
  instalacji QA, jej test/input Gradle i dokumentacja harnessu.
- Pełna macierz UI, landscape/font scale, OCR/signing/reminder nie została
  uruchomiona: slice 0 nie modyfikuje produkcyjnego UI ani tych zachowań.

Następny krok: slice 1 według sekcji 3. Zachować F2 i jego ustawienia do
porównania. Nie publikować prywatnych trace ani kopii APK; opis PR może
zawierać powyższe anonimowe liczby. Właścicielski kontrakt zachowania Detail
pozostaje bez zmian do wdrożenia właściwych slice'ów.
