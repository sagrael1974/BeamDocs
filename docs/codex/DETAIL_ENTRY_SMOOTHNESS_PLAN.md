# Płynne wejście PDF → Detail — plan wykonania i przekazania

**Closed — not part of the default read path.** Closed 2026-10-08; slice 3 deferred by Rafael. Current rules live in the owner documents (`docs/README.md`).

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

**Decyzja Rafaela 2026-10-06 — supersedes kryterium deadline powyżej.**
Powód: analiza „Próg szumu i skład spóźnionych klatek” w sekcji 6. Surowy
licznik nie miał tolerancji szumu, a ~66% jego wartości stanowią `AlreadyDrawn`,
na które koszt layoutu nie wpływa. Obowiązuje:

- **Klatki przypisane aplikacji:** spóźniona klatka (overrun > 0, okno 350 ms)
  z systemowym `jank_type` zawierającym `App Deadline Missed` **lub**
  z głównym `Choreographer#doFrame` zakończonym po expected deadline.
  Cel **≥30% spadku** dotyczy tej klasy, a nie surowego licznika.
- **Surowy licznik overrun > 0** raportujemy dalej informacyjnie, zawsze
  z podziałem: `AlreadyDrawn`, z buforem + główny wątek po deadline,
  z buforem + główny wątek przed deadline.
- **„Bez regresji”** dla surowego licznika i klasy aplikacji: co najmniej
  **4 przeplatane rundy** wariantów w jednej sesji, z rotowaną kolejnością,
  po 25 wejść na blok. Estymata to różnica średniej liczby spóźnionych klatek
  na wejście (wariant − baseline), 95% przedział bootstrap z losowaniem wejść
  w obrębie bloków. Górna granica musi wynosić **≤ +5%** średniej baseline.
  Jeżeli przekracza próg, brak regresji nie jest wykazany.
- Kryterium layoutu (−25% mediany max `measureAndLayout`) i tolerancja
  miniatury/page-ready pozostają bez zmian. Wyniki z różnych sesji lub
  fixture'ów nie są łączone w jedną estymatę.

**Decyzja Rafaela 2026-10-07 — supersedes „bez regresji” dla surowego
licznika z decyzji 2026-10-06.** Powód: sekcja „Zawartość dodatkowych klatek
checkpointu”. Surowy licznik rośnie, gdy lżejsze klatki trafiają do już
zapełnionej kolejki buforów (`Buffer Stuffing`), choć na ekranie nic się nie
pogarsza. Obowiązuje:

- **„Bez regresji”** sprawdzamy na **klasie aplikacji** (definicja i próg
  ≤ +5% górnej granicy jak wyżej) oraz na **kadencji wyświetlanych klatek**.
  Liczba wyświetlonych klatek aplikacji i najdłuższa przerwa między nimi
  w oknie 130–230 ms, a także liczba przerw > 1.5 vsync w 350 ms, nie mogą
  się pogorszyć ponad 5% wartości baseline. Ocenia się górną granicę 95% CI;
  dla zawsze zerowych liczników wymagane jest zero.
- **Surowy licznik overrun > 0 i `Buffer Stuffing`** raportujemy wyłącznie
  informacyjnie.
- Miniaturę i page-ready mierzymy od `ACTION_UP` tapu. Miniatura to koniec
  `uploadHardwareBitmap` po `FirstPagePreviewCache.Decode.IO`. Page-ready to
  pierwszy `Texture upload` strony (≥ 500k px) po `PdfRenderer.Page0.Renderer`,
  czyli pierwsze rysowanie prawdziwej strony, nie placeholdera. Tolerancja
  `max(10 ms, 5%)` dla p50/p95 bez zmian.

Jednorazowy wyjątek Rafaela z 2026-10-08 dla slice 2 (sekcja 8) **nie zmienia**
powyższych kryteriów: próg +5% i kryteria końcowe obowiązują dalej, także dla
wskaźnika „przerwy > 1.5 vsync”. Wyjątek nie jest precedensem dla kolejnych
slice'ów. Tak samo osobna decyzja Rafaela z 2026-10-08 dla slice'a stabilnego
grafu nawigacji (sekcja 10): kryteria bez zmian.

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
| 0 | Done — infrastruktura, 2 × 25 F2, pomiar pomocniczy debug, pełny gate | kod aplikacji: `38b57066e1ab4cf925a310c65583ec947d4ce3da`; infrastruktura: `9e594cba65e74652d3413105f4f04ebe973b7261` |
| 1 | **Done** 2026-10-07 — kryteria z decyzji 2026-10-07 spełnione na przeplatanej serii F4; pełny gate Kotlin PASS na `58b42d8e` | kod: `7958673a` + hosty testowe `940b88c8`; dowód: sekcja 7, „Zamknięcie slice 1” |
| 2 | **Done** 2026-10-08 — z jednorazowym wyjątkiem dla „przerw > 1.5 vsync” (brak regresji niewykazany); pełne androidTest `:feature:document` 303/303, device QA PASS | kod: `07028839`; sekcja 8, „Decyzja i zamknięcie” |
| 3 | **odłożony** 2026-10-08 (decyzja Rafaela: wariant b) — zamiast niego diagnoza dwóch pierwszych klatek i kandydat „lista źródłowa stoi” | sekcja 9 |
| Stabilny graf / lista źródłowa | **Done** 2026-10-08 — klasa aplikacji −5.3% względem slice 2; „przerwy > 1.5 vsync” niewykazane (decyzja Rafaela) | kod: `40a4c2da` + `bbbc625d`; sekcja 10 |
| 4 | **Done** 2026-10-08 — łącznie względem baseline: layout −36.3% (cel spełniony), klasa aplikacji −15.4% (cel −30% nieosiągnięty); serie na różnych PDF pominięte decyzją Rafaela | sekcja 11 |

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

## 7. Slice 1 — 2026-10-06

Punkt wyjścia: czysty branch `codex/detail-entry-smoothness`, HEAD
`9e594cba65e74652d3413105f4f04ebe973b7261`. PR #169 sprawdzono przed zmianami:
otwarty, baza `main`, zgodny HEAD. Kontekst właścicielski i harness z sekcji 5
przeczytano przed implementacją.

### Implementacja i granice

- Wewnętrzny `@Immutable DetailLayoutMetrics` z jednym providerem na aktualne
  drzewo Screen albo legacy OpeningShell. Wspólne etykiety i ich cztery pomiary
  zasilają istniejące, niezmienione polityki workspace i docka.
- Helpery `rememberDetailWorkspaceLayout`, `rememberDetailBottomChrome` oraz
  etykiety raila czytają provider. Brak fallbacku ponownie mierzącego tekst;
  brak providera jest błędem kontraktu.
- Memoizacja uwzględnia etykiety, styl, density/font scale, okno, kierunek,
  resolver fontu i rozstrzygnięty typeface. Portret nie przeszukuje szerokości
  bocznego workspace, co sprawdza dodatkowy test czystej polityki.
- Istniejący Scaffold wydzielono do wewnętrznego `DocumentDetailScaffold`, aby
  zachować limit 120 linii composable. To przeniesienie tej samej zawartości,
  nie wspólny host Loading/Success: wymiana OpeningShell pozostaje do slice 2.
- Zmiany produkcyjne wyłącznie w `feature:document`, w powyższych komponentach
  i wejściach ekranu. Bez zmian Route, animacji 220/120 ms, Back, reguł OCR,
  podpisów, App Lock, zasobów, publicznych API i zależności. Bez nowych
  wyjątków rozmiaru ani ratchet baseline.

### Weryfikacja implementacji

- Scoped build `:feature:document:compileDebugAndroidTestKotlin` i
  `:feature:document:testDebugUnitTest`: PASS. Dotychczasowe testy geometrii
  pozostają zielone; workspace obejmuje dodatkowy guard portretu.
- A065: 6 testów providera, 144 testy landscape i 72 istniejące testy
  dock labels/OCR/signing recreation/viewer: **222 PASS** w osobnych finałowych
  uruchomieniach, zawsze z `leaveApksInstalledAfterRun=true`.
- Macierz geometrii: PL/DE/EN, font 100/150/200%, portrait/landscape; landscape
  zawiera wysokości 280/220 dp i stany OCR/podpisywania. To konfiguracje
  syntetyczne w testach Compose na fizycznym telefonie, nie zmiany ustawień
  systemowych ani pełna macierz rzeczywistych workflow.
- Testy providera sprawdzają wspólną instancję, nieistotną rekompozycję,
  zmiany font scale/etykiet/okna/typografii oraz zgodność z dotychczasowymi
  politykami. Density i RTL przy równoważnych wynikach zachowują geometrię.
  Nie ma osobnego testu asynchronicznego załadowania fontu ani licznika
  wywołań measurera; invalidacja typeface jest jawna w implementacji.
- Pierwszą błędną asercję tożsamości przy równoważnej geometrii poprawiono
  na asercję wartości. Pierwszy łączny run zatrzymał się po 57 testach;
  przerwano go i zatrzymano wyłącznie proces testowy. Osobne powtórzenia
  wszystkich klas zakończyły się PASS, bez czyszczenia danych aplikacji.
- Pełny `codex_check.ps1 -Mode kotlin`: **PASS** z
  `GRADLE_OPTS=-Dorg.gradle.parallel=false -Dorg.gradle.workers.max=1`.
  Nie pominięto żadnego zadania, testu ani progu. Dwa wcześniejsze pełne
  uruchomienia i próba izolowana przekroczyły niezmieniony próg corpus p95
  25 ms (29.559/29.041/27.581 ms). Kod tego pipeline nie był zmieniany;
  pomyślny gate nie dowodzi dokładnej przyczyny rozrzutu. Logi zachowano
  lokalnie, także wynik serial gate i XML corpus z 0 failures/errors.
- `:app:assembleBenchmarkRelease`, `:app:assembleDebug` i
  `:benchmark:compileBenchmarkReleaseKotlin`: PASS.
- Niezależny read-only review (`requesting-code-review`): brak wykazanych
  defektów/regresji; powyższe braki testów fontu pozostają ograniczeniem.

| Wariant slice 1 | SHA-256 APK |
|---|---|
| `benchmarkRelease` | `d01595b3437dc1fe7d04fb94a7c84eb7fa741aa6d3d6bc98751ff7a3a87f1343` |
| `debug` | `3c6ba49934b0c6d75f731a35300137acb6a759babc0a532aed8fbba4fedb03e0` |

Podpis obu APK sprawdzono jako zgodny z zachowanym APK i instalacją F2.
Pierwsza próba benchmarka została odrzucona przed iteracjami przez
`LOW-BATTERY` (23%; wymagane co najmniej 25%). Nie wyłączano zabezpieczenia.
Po naładowaniu i ponownym podłączeniu A065 (36%, 33°C przed / 30°C po)
uruchomiono te same 25 A + 25 B na F2, DE, font 100%, 120 Hz, animator 1.0.
Oba testy benchmarka i reporter zakończyły się PASS. Zachowano dokładnie 50
śladów z jednego runu; wszystkie spełniają marker/layout/PDF-open/FrameTimeline/
deadline, bez zgłoszonej utraty danych. Surowe artefakty pozostają lokalne.

### Pierwszy pomiar release F2

| Blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Frame overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| A | 220 ms | 25 | 7.342 / 9.191 | 102 / 283 | 36.042 | -7.797 / 11.769 |
| A | 350 ms | 25 | 7.342 / 9.191 | 128 / 603 | 21.227 | -8.336 / 9.191 |
| B | 220 ms | 25 | 7.320 / 8.347 | 94 / 283 | 33.216 | -8.052 / 11.858 |
| B | 350 ms | 25 | 7.320 / 8.347 | 117 / 597 | 19.598 | -8.310 / 8.335 |

Względem baseline F2 mediana max layout spadła o **36.28% A / 33.91% B**.
Liczba spóźnionych klatek w 350 ms ma wynik mieszany: **112 → 128 A** oraz
**118 → 117 B**. Redukcja layoutu nie jest dowodem redukcji janku; cel ≥30%
mniej spóźnionych klatek nie został osiągnięty. Zlecono drugie pełne 25 A + 25 B
w celu sprawdzenia powtarzalności, bez zmiany APK, fixture'a i parametrów.
Ocena powtórzenia poniżej; pierwszy run pozostaje częścią wyniku.

Znaczniki: A 349.592–356.249 ms / B 349.619–351.389 ms, zawsze przycięte do
nominalnych okien. Błędy parsera A 71 / B 44; w reprezentatywnych śladach
`power_rail_empty_packet` i `track_event_state_invalid_track_uuid`. Tak jak
w baseline, nie wnioskować o power rails ani pełnym runtime Compose.
Lokalny raport: `qa-detail-motion/slice1-F2-release-report.json`.

AndroidX FrameTimingMetric (pełny measureBlock): A frame CPU p50/p95
5.368/15.258 ms, overrun -8.353/7.818 ms; B 5.431/14.803 ms i -8.430/7.519 ms.
Nie mieszać tych wartości z przyciętym raportem powyżej.

### Powtórzenie release F2 i decyzja o checkpoint

| Blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Frame overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| A | 220 ms | 25 | 7.405 / 9.004 | 102 / 301 | 33.887 | -6.011 / 10.543 |
| A | 350 ms | 25 | 7.405 / 9.004 | 129 / 611 | 21.113 | -8.380 / 6.408 |
| B | 220 ms | 25 | 7.613 / 9.265 | 101 / 282 | 35.816 | -7.163 / 11.782 |
| B | 350 ms | 25 | 7.613 / 9.265 | 118 / 591 | 19.966 | -8.323 / 5.735 |

Powtórzenie: benchmark i reporter **PASS**, kolejne osobne 25 A + 25 B,
łącznie **100 prób slice 1**, bez mieszania śladów. Znaczniki A
349.970–351.041 ms / B 349.559–351.467 ms; brak zgłoszonej utraty danych,
błędy parsera A 67 / B 45. Reprezentatywne błędy dotyczą tych samych torów
power rail / track-event UUID. Raport lokalny:
`qa-detail-motion/slice1-F2-repeat-release-report.json`.

Mediana max layout spadła o **35.73% A / 31.27% B**. Pogorszenie liczby
spóźnionych klatek w A powtórzyło się: **112 → 129 (+15.18%)**;
B **118 → 118**. Cel redukcji layoutu został osiągnięty w obu runach,
lecz cel redukcji spóźnionych klatek i warunek slice 1 „pomiar bez regresji”
nie zostały spełnione. Nie zastępować count ani progu deadline inną metryką.

Pomocniczy rozkład klatek z okna 350 ms:

| Blok / run | Spóźnione ≤1 ms | Spóźnione >1 ms | Spóźnione >8.333 ms |
|---|---:|---:|---:|
| A baseline | 19 | 93 | 54 |
| A slice 1 pierwszy | 45 | 83 | 32 |
| A slice 1 powtórzenie | 44 | 85 | 23 |
| B baseline | 23 | 95 | 45 |
| B slice 1 pierwszy | 40 | 77 | 30 |
| B slice 1 powtórzenie | 41 | 77 | 23 |

Więcej drobnych przekroczeń towarzyszy mniejszej liczbie dużych opóźnień;
to opis rozkładu, nie ustalenie przyczyny ani alternatywne kryterium Done.
AndroidX FrameTimingMetric dla powtórzenia: A CPU p50/p95 5.356/14.867 ms,
overrun -8.562/6.650 ms; B 5.488/15.078 ms i -8.402/5.847 ms.

**Decyzja Rafaela po obu pomiarach:** zachować zmiany jako osobny checkpoint,
**bez statusu Done**. To nie akceptacja regresji ani zmiana progów planu.
Commit kodu, testów i wyników można wskazać bez samoodwołującego SHA:
`git log -1 --format=%H --fixed-strings --grep='perf(document): checkpoint shared Detail layout metrics'`.
Następny krok: wyjaśnić drobne przekroczenia deadline przed akceptacją slice 1;
nie rozpoczynać automatycznie slice 2 na podstawie zielonego gate Kotlin.

### Pomocniczy debug F2

Po aktualizacji do nowego debug przez `adb install -r`: warm-up + 5 wejść,
1500 ms w Detail i 1500 ms po Back, te same znaczniki i bezpieczny eksport
co w baseline. Następnie osobne powtórzenie warm-up + 5 w tej samej sesji.
W obu runach zachowano sześć kompletnych zestawów zdarzeń, a statystyki
pomijają pierwszy warm-up. Miniaturę i bitmapę Ready rozdzielono.

| Zdarzenie | Baseline p50 / p95 (ms) | Pierwszy run p50 / p95 (ms) | Powtórzenie p50 / p95 (ms) |
|---|---:|---:|---:|
| pierwszy draw shellu | 49 / 53.2 | 49 / 61.4 | 38 / 40.6 |
| miniatura | 49 / 53.2 | 50 / 61.4 | 39 / 40.6 |
| Success composed | 75 / 81.6 | 82 / 99.4 | 68 / 73.8 |
| pierwszy draw preview (thumbnail) | 124 / 135.2 | 142 / 158.0 | 103 / 112.8 |
| pierwszy draw loaded dock | 128 / 139.0 | 145 / 162.8 | 106 / 115.8 |
| `pdf_page_0_state_ready` | 162 / 187.6 | 199 / 232.0 | 145 / 160.6 |
| `pdf_page_0_shown` (z crossfade) | 291 / 309.6 | 321 / 355.0 | 266 / 281.6 |

Miniatura w obu runach mieści się w tolerancji. Pierwszy run przekracza
tolerancję page-ready, ale pogorszenie nie powtórzyło się. Mała próba i
rozgrzewanie sesji ograniczają wnioski; nie dowodzi to konkretnej przyczyny
rozrzutu ani czasów release. Oba runy zachowano, bez odrzucania wolniejszego.

Data pierwszej instalacji po benchmarku i aktualizacji debug pozostała
`2026-10-05 22:46:10`; Start nadal zawiera jeden zapisany PDF F2, wszystkie
wejścia debug osiągnęły `pdf_page_0_state_ready`, a każde zakończono Back.
Nie odinstalowywano ani nie czyszczono danych. Nie zmieniano App Lock,
ustawień języka/fontu ani ochrony zrzutów; bez screenrecord/Simpleperf.
Po drugim benchmarku ponownie zaktualizowano do debug slice 1, potwierdzono
gotową stronę PDF i Back do Start z jednym F2. Pierwsza instalacja jest nadal
identyczna; końcowy odczyt aktywnego trybu display potwierdza 120 Hz, locale
systemowy `de-DE`, bez override języka aplikacji. A065 pozostawiono na Start.

Pełne rzeczywiste workflow (predictive/cancelled Back, podpisana kopia,
share/reminder, App Lock/background), reduced motion, inne fixture'y,
cold-open i Baseline Profile nie były wykonane. Pozostają do kolejnych
slice'ów; ten slice współdzieli pomiary, bez zmiany tych ścieżek.

### Diagnostyka deadline — 2026-10-06, po checkpoint

Punkt wyjścia: lokalny `7958673a`, czyste drzewo. PR #169 ponownie sprawdzono:
**OPEN**, baza `main`, CI slice 0 **SUCCESS**. Checkpoint nie został wypchnięty.
Ta diagnoza nie zmienia kodu aplikacji, reportera, parametrów benchmarka ani
kryteriów akceptacji. Nie rozpoczęto slice 2.

Przeanalizowano lokalnie wszystkie **150 istniejących śladów F2**: 50 baseline,
50 pierwszego pomiaru slice 1 i 50 powtórzenia. Każdy blok ma własne 25 prób;
nie połączono runów w jeden wynik. Nowy eksport zachowuje tylko liczby i
techniczne etykiety; nazwy warstw, dokumentów, ścieżki i treść nie są eksportowane.
Znaczniki chwilowe `Frame skipped: AlreadyDrawn` uwzględniono z `dur = 0`.

Kontrola wobec oryginalnych trzech raportów **PASS**: dla każdego wejścia
liczba klatek, liczba przekroczeń i pełny rozkład overrun w obu oknach 220/350 ms
oraz max layout w 350 ms są zgodne. Nie wykluczono żadnej klatki ani próby.
Actual/expected mają jednoznaczne dopasowanie w badanych śladach. Wszystkie
klatki z dodatnim overrun mają powiązany po tokenie główny `Choreographer#doFrame`
i `DrawFrames`; uwzględniono systemowy wariant nazwy `resynced to`.

#### Co zwiększa count

| Blok / run, 350 ms | Deadline >0, razem | Bez nowego bufora, `AlreadyDrawn`, deadline >0 | Z buforem, deadline >0 | Małe >0 i ≤1 ms: `AlreadyDrawn` / z buforem | Główne `doFrame` kończące się po expected deadline |
|---|---:|---:|---:|---:|---:|
| A baseline | 112 | 72 | 40 | 12 / 7 | 60 |
| A slice 1 pierwszy | 128 | 78 | 50 | 26 / 19 | 35 |
| A slice 1 powtórzenie | 129 | 92 | 37 | 31 / 13 | 29 |
| B baseline | 118 | 76 | 42 | 13 / 10 | 54 |
| B slice 1 pierwszy | 117 | 76 | 41 | 27 / 13 | 36 |
| B slice 1 powtórzenie | 118 | 74 | 44 | 22 / 19 | 32 |

W całych śladach wszystkie **559** zdarzeń `Dropped Frame` z `Is Buffer? = No`
odpowiadają `Frame skipped: AlreadyDrawn` we właściwym `DrawFrames`: A
84/97/103, B 86/98/91. Nie znaleziono dla tej grupy innej przyczyny pominięcia.
RenderThread wykonuje także niezależne `prepareAndDraw` pomiędzy klatkami UI.

Mechanizm odpowiada [AOSP CanvasContext::prepareTree](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/libs/hwui/renderthread/CanvasContext.cpp):
HWUI pomija żądanie UI, gdy dla bieżącego vsync RenderThread już narysował
klatkę animacji. To kolizja terminów UI i animacji RT; samo zakończenie
`doFrame` przed późniejszym expected deadline aplikacji nie zapobiega temu
pominięciu. Spadek czasu layoutu nie gwarantuje usunięcia tej kolizji.
Źródło AOSP objaśnia mechanizm, nie potwierdza identycznego kodu firmware A065.

Dla dropped frames [AOSP FrameTimeline::SurfaceFrame::traceActuals](https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/surfaceflinger/FrameTimeline/FrameTimeline.cpp)
zapisuje jako koniec czas odrzucenia, a nie koniec pracy CPU lub GPU.
Dlatego dodatnie `actual_end - expected_end` takiej klatki nie jest czasem
przekroczenia przez główny layout. Nadal jest liczone przez niezmieniony
reporter i nadal obowiązuje w kryterium tego planu.

Wszystkie **212** małych przekroczeń z sześciu bloków mają koniec głównego
`doFrame` przed expected deadline. W A pierwszym wzrost małych przekroczeń
o 26 rozkłada się na **+14 AlreadyDrawn / +12 z buforem**, a w powtórzeniu
wzrost o 25 na **+19 / +6**. Większych przekroczeń jest mniej o 10/8, więc
count netto rośnie o 16/17. To bezpośredni rozkład obserwowanej regresji.

Małe przekroczenia z buforem również obejmują końcówkę po `DrawFrames`:
w A kończy on przed deadline w 4/7 baseline, 13/19 pierwszego runu i 9/13
powtórzenia. [Perfetto FrameTimeline](https://github.com/google/perfetto/blob/main/docs/data-sources/frametimeline.md)
obejmuje także gotowość GPU i przekazanie bufora. Samo zakończenie RenderThread
nie dowodzi końca tej pracy. Pozostałych małych przekroczeń nie przypisano
konkretnej operacji GPU bez takiego dowodu. Systemowe `on_time_finish` i
`jank_type` mają własną klasyfikację; nie zastępują progu reportera `>0`.

#### Korekta opisu odświeżania

Odczyt 120 Hz poza benchmarkiem nie potwierdzał stałych 120 Hz podczas wejścia.
W **każdym ze 150 śladów** `ActiveModeFps` i `RenderRateFps` pokazują 120 → 90
w oknie od tap; zmiana na 90 następuje w zakresie **23.351–50.913 ms**.
`VsyncPeriod` potwierdza 8.333333 → 11.111111 ms. Wszystkie wybrane app frames
mają expected duration **16.222223 ms**, czyli budżet pracy aplikacji, nie okres
odświeżania. Nie należy ich utożsamiać.

To doprecyzowanie supersedes opis „F2, 120 Hz” w sekcjach 6–7 jako warunku
utrzymanego przez całe okno: rzeczywisty profil był adaptacyjny 120 → 90 Hz,
w baseline i obu runach slice 1. Nie dowodzi to, że zmiana odświeżania
spowodowała różnicę count; występuje we wszystkich runach. Zachowano wyniki
i pomocniczy próg >8.333 ms bez przeliczania. Kolejne porównania muszą sprawdzać
profil odświeżania w trace, nie tylko `dumpsys display` przed/po pomiarze.

#### Wniosek i dalsza granica

Ustalono mechanizm istotnej części dodatkowych małych przekroczeń:
pominięte żądania UI `AlreadyDrawn` oraz końcówka klatek z buforem, przy mniejszej
liczbie zakończeń głównego `doFrame` po deadline. Nie ma dowodu, że nowy provider
zwiększył sam koszt layoutu. **Nie ustalono przyczynowo, która zmiana slice 1
lub różnica między sesjami zwiększa częstość tych kolizji.** Zebrane runy
pochodzą z kolejnych sesji, a nie przeplatanej kontroli baseline/slice 1.
Nie przypisano niezależnej animacji RT konkretnej animacji aplikacji;
`combinedClickable` w wierszu źródłowym jest kandydatem do osobnej kontroli,
nie podstawą do wyłączenia ripple w produkcji.

Kontrolę zachowanych baseline i slice 1 wykonano w bieżącej sesji poniżej,
z identycznym F2/CompilationMode i kontrolą odświeżania z trace, bez zmiany
kodu APK, animacji ani progu. Następny najmniejszy krok: powiązać różnicę
kolizji z pracą UI przed `DrawFrames` i izolować koszt w obrębie slice 1.
Nie usuwać pominiętych klatek z metryki, nie wygaszać animacji źródła jako
obejścia i nie traktować tej diagnozy jako zgody na jeden Scaffold z slice 2.

**Status pozostaje checkpoint, nie Done; akceptacja slice 1 nierozstrzygnięta.**
Zielone testy i wyjaśnienie sposobu naliczania count nie spełniają warunku
„pomiar bez regresji”. Zgoda na zachowanie checkpointu nie jest zgodą na regresję.

#### Kontrola bieżącej sesji — odświeżanie 120 Hz w śladach

Uruchomiono po **25 prób A + 25 B dla baseline i dla slice 1** (100 nowych
prób). Użyto zachowanych APK benchmarkRelease z poprzedniej weryfikacji;
ich podpisy są zgodne z debug. Aktualizacje przez `adb install -r` zachowują
dane. Istniejący runner uruchomiono bezpośrednio przez `am instrument`,
z tym samym `DetailEntryWarmBenchmark`, `CompilationMode.Partial()` i F2.
Nie zmieniano klasy benchmarka, odcinka 350 ms, reportera ani
`leaveApksInstalledAfterRun=true`. Oba przebiegi zakończyły się `OK (2 tests)`.

Rafael potwierdził ręczne ustawienie stałych 120 Hz przed blokiem A, który
właśnie się zakończył. Nie przyjęto na tej podstawie, że ustawienie obowiązywało
przed całym baseline. Niezależna kontrola **wszystkich 100 śladów** wykazała
jednak w obu APK tylko `VsyncPeriod = 8.333333 ms` w zarejestrowanych próbkach,
bez przejścia na 90 Hz. Wszystkie wybrane app frames mają expected duration
**11.666667 ms**, a dominujące kolejne expected SF frames są oddalone o około
8.35 ms. `ActiveModeFps`/`RenderRateFps` nie emitowały zmiany; ich brak sam
w sobie nie jest dowodem wartości początkowej. Warunki odświeżania w badanych
oknach są zgodne, lecz ręczna zmiana ustawienia oraz kolejność baseline →
slice 1 ograniczają izolację pozostałych różnic sesji.

Nowe wyniki nie zastępują starego baseline: wcześniejsze okna miały profil
120 → 90 Hz i większy expected budget 16.222223 ms. Stałe 120 Hz oznacza
krótszy okres oraz inny budżet i liczbę klatek, więc bezpośrednie zestawianie
nowego count ze starym 112/118 nie mierzy samego wpływu kodu.

| APK / blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| Baseline A | 220 ms | 25 | 8.661 / 13.559 | 146 / 334 | 43.713 | -4.481 / 17.382 |
| Slice 1 A | 220 ms | 25 | 7.532 / 9.097 | 157 / 346 | 45.376 | -3.572 / 16.744 |
| Baseline B | 220 ms | 25 | 11.550 / 13.397 | 161 / 348 | 46.264 | -3.455 / 15.697 |
| Slice 1 B | 220 ms | 25 | 7.094 / 8.250 | 157 / 348 | 45.115 | -3.824 / 15.109 |
| Baseline A | 350 ms | 25 | 8.661 / 13.559 | 245 / 801 | 30.587 | -4.545 / 10.139 |
| Slice 1 A | 350 ms | 25 | 7.532 / 9.097 | 269 / 814 | 33.047 | -4.377 / 10.263 |
| Baseline B | 350 ms | 25 | 11.550 / 13.397 | 256 / 808 | 31.683 | -4.538 / 10.012 |
| Slice 1 B | 350 ms | 25 | 7.094 / 8.250 | 251 / 802 | 31.297 | -4.573 / 9.997 |

Przy zgodnym profilu 120 Hz A nadal pogarsza count: **245 → 269 (+24)**,
B zmienia się **256 → 251 (-5)**. W A wzrost rozkłada się na **+8 AlreadyDrawn
/ +16 z buforem**; w B na **-5 / 0**. Małych przekroczeń ≤1 ms jest A 21 → 28,
B 15 → 28. Główne `doFrame` kończące się po deadline spadają A 103 → 93,
B 103 → 79. To nadal nie jest dowód, która konkretna zmiana powoduje kolizję.
Wyjaśnienie starego profilu odświeżania nie usuwa warunku „bez regresji” ani
nie daje podstaw do akceptacji slice 1.

Kontrola 100 prób względem niezmienionego reportera **PASS**: 25 unikalnych
indeksów na blok, count i pełne rozkłady overrun zgodne w obu oknach,
kompletne marker/PDF-open/FrameTimeline, bez data loss. Informacyjne
`trace_error_count` wynoszą baseline A/B 45/54, slice 1 A/B 42/45. Pierwszy
ślad każdego bloku zawiera `power_rail_empty_packet` oraz
`track_event_state_invalid_track_uuid`; nie twierdzimy, że wszystkie ślady
są wolne od ostrzeżeń parsowania. Nie usuwano prób z raportu.

Po kontroli ponownie zaktualizowano do debug slice 1. Potwierdzono otwarcie
F2, `detail.pdf_first_page_rendered` i Back na Start z jednym zapisanym PDF.
Pierwsza instalacja nadal `2026-10-05 22:46:10`. Nie odinstalowano aplikacji,
nie czyszczono danych, nie zmieniono App Lock, języka, fontu ani animacji.
Pozostawiono ustawienie odświeżania Rafaela. Bateria przed kontrolą 40% / 28°C,
po baseline 41% / 29°C, na końcu 42% / 29°C, ładowanie USB.

Artefakty tylko lokalnie w ignorowanym `qa-detail-motion/`: stare
`deadline-diagnosis-v2.json`, `deadline-skip-diagnosis.json`, nowe katalogi
`deadline-control-baseline`/`deadline-control-slice1`, ich `*-analysis.json`,
logi instrumentacji i `deadline-control-validation.txt`, skrypty diagnostyki
i prywatne drzewa UI. Nie dodano ich do Git ani PR.

Zmieniono wyłącznie ten plan. Docs gate i scoped diff PASS. Pełny gate Kotlin
i buildy nie były powtarzane, bo nie zmieniono Android code ani testów.
Pełne workflow UI, cold-open i Baseline Profile nadal nieuruchomione.
Granice rozmiaru, zależności i warstw pozostają bez zmian. **Checkpoint,
nie Done; slice 2 pozostaje nierozpoczęty.**

#### Korekta slice 1 i izolacja składników — rozpoczęte 2026-10-06

Rafael wskazał analizę i poprawienie slice 1 jako dalszy kierunek. Niezależny
read-only review diffu `9e594cba → 7958673a` wykazał pominięte providery w
testowych hostach `DetailImportFolderOnlyInstrumentedTest.PanelScene` i
`SignedCopyMarkerInstrumentedTest.DockScene`. Odtworzenie obu klas na A065:
**5 failures**, wszystkie dotknięte przypadki przerywa brak
`ProvideDetailLayoutMetrics`. Poprzednie 222 PASS nie obejmowały tych klas;
nie oznaczały uruchomienia wszystkich androidTest. Naprawa obejmuje tylko
otoczenie obu samodzielnych paneli istniejącym providerem, bez fallbacku.
Weryfikacja: pełny gate Kotlin **PASS** przy serial Gradle; build izolowanego
APK `:feature:document:assembleDebugAndroidTest` **PASS**; obie klasy na A065
**9/9 PASS**, bez komunikatu o brakującym providerze. To naprawa hostów
testowych, nie dowód naprawienia regresji janku. Zmiany: wyłącznie dwa pliki
androidTest i ten plan; brak zmian produkcyjnych lub wyjątków rozmiaru.

Review nie ustalił produkcyjnej przyczyny regresji deadline. Hipoteza do
izolacji: zmieniona granica kompozycji przy wydzieleniu Scaffolda oraz
przeniesienie pomiaru etykiet na wejście drzewa są dwoma osobnymi składnikami
slice 1. Przygotowano izolowany worktree z baseline `9e594cba` i wyłącznie
wydzieleniem obecnego `DocumentDetailScaffold`; stare metryki i oba hosty
pozostają. Nie jest to poprawka produkcyjna ani slice 2. Przed interpretacją
zbudować APK, sprawdzić podpis, zachować F2 przez `install -r`, wykonać
niezmienione 25 A / 25 B i skontrolować profil odświeżania z trace.
Wynik rozdzieli wpływ tej granicy od współdzielenia metryk; zgodny wynik
pojedynczej sesji nie wystarczy do przypisania przyczyny konkretnej linii.
Kryteria i animacje pozostają bez zmian; nie wprowadzać poprawki janku
opartej tylko na hipotezie.

Kontrolny wariant **Scaffold-only**: build i instrumentacja 25 A / 25 B PASS.
Zgodność count/overrun/layout z reporterem oraz profil 120 Hz / expected budget
11.666667 ms PASS dla wszystkich 50 śladów. Wyniki 350 ms:

| Blok | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|
| A | 8.401 / 12.642 | 248 / 792 | 31.313 | -4.554 / 10.129 |
| B | 11.089 / 12.943 | 241 / 790 | 30.506 | -4.565 / 10.880 |

A jest blisko kontrolnego baseline 245, a poniżej checkpointu 269; B nie
powtarza pogorszenia. To zawęża hipotezę do eager pomiaru metryk, ale kolejny
run zamiast przeplatanej kontroli nadal nie dowodzi przyczynowości. APK
zachowano lokalnie (`scaffold-isolation-benchmarkRelease.apk`, SHA256
`15a78ca68fc22cdfc49d57a9da794602792656c98796f6803773c0b25b225009`).
Worktree z dwoma plikami eksperymentalnymi zarchiwizowano z odzyskiwalnym
snapshotem. Przywrócono debug; F2 otwiera PDF, Back kończy na Start z jednym
dokumentem i niezmienioną pierwszą instalacją. Bateria na końcu 45% / 29°C.

Następny kontrolowany kandydat w slice 1: provider zachowuje po jednym
zapamiętanym `State<DetailLayoutMetrics>` na drzewo. Obliczenie szerokości
etykiet i geometrii przez `derivedStateOf` zaczyna się przy pierwszym odczycie
komponentu, zamiast podczas kompozycji wejścia ekranu. Nie ma timera,
fallbacku ani ponownego pomiaru u każdego konsumenta. Cache szerokości jest
niezależny od wymiarów okna; font/etykiety/density/kierunek nadal go invalidują.
Przed akceptacją: pełny gate Kotlin, istniejąca macierz providera/geometrii
i kontrola fazy pomiaru z trace, buildy debug/benchmarkRelease, niezmienione
25 A / 25 B na F2, kontrola odświeżania oraz niezależny review. Kandydat nie
jest jeszcze poprawką potwierdzoną pomiarem; brak redukcji regresji oznacza
odrzucenie hipotezy, nie zmianę kryteriów.

Kontrola fazy w zachowanych śladach: checkpoint A/B ma po 500 natywnych
`TextLayout:initLayout` (20 na wejście), z czego po 200 (8 na wejście)
**poza** ancestor `AndroidOwner:measureAndLayout`. Scaffold-only A/B ma
po 1600 (64 na wejście), wszystkie wewnątrz tej fazy. To potwierdza zarówno
redukcję liczby pomiarów, jak i zmianę miejsca ich wykonania w checkpointcie;
nie przypisuje jeszcze tej fazie przyczynowo dodatkowych deadline.
Lokalne raporty `deadline-control-*-text-phase.json` zawierają tylko liczby.

Kandydat: ponowiony pełny gate Kotlin **PASS**, buildy debug/benchmarkRelease
i izolowanego androidTest **PASS**, niezależny read-only review aktualnego
diffu względem `940b88c8` bez potwierdzonych findingów. Do samodzielnego testu
pierwszego odczytu nie wprowadzono adaptera zamkniętego API font resolvera;
pozostała istniejąca macierz sześciu testów, a fazę sprawdzi trace. Testy te
nie pokrywają bezpośrednio asynchronicznej zmiany fontu; to jawna granica.
Dokładny debug checkpointu zachowano lokalnie przed aktualizacją telefonu
(`slice1-checkpoint-debug.apk`, SHA256
`3c6ba49934b0c6d75f731a35300137acb6a759babc0a532aed8fbba4fedb03e0`).

Macierz urządzeniowa kandydata na A065: **231/231 PASS** (10 klas), w tym
sześć testów wspólnych metryk, landscape/dock labels, OCR, signing recreation,
viewer oraz obie naprawione klasy standalone. Testy działają w izolowanym APK
modułu; nie zastępują pełnego workflow aplikacji. Log tylko lokalnie:
`slice1-deferred-metrics-device-tests.txt`. Animacje, routy, zachowanie OCR,
podpisów i Back nie były zmieniane.

Kontrola kandydata **deferred metrics** zakończona: instrumentacja 25 A / 25 B
PASS, 50 kompletnych śladów bez data loss; reporter i niezależna walidacja obu
okien PASS. Każdy ślad ma Vsync 8.333333 ms i expected budget 11.666667 ms.

| Blok | Okno | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|
| A | 220 ms | 8.380 / 10.371 | 160 / 338 | 47.337 | -2.323 / 16.882 |
| B | 220 ms | 8.142 / 9.701 | 162 / 346 | 46.821 | -2.569 / 11.337 |
| A | 350 ms | 8.380 / 10.371 | 261 / 805 | 32.422 | -4.413 / 10.421 |
| B | 350 ms | 8.142 / 9.701 | 269 / 813 | 33.087 | -4.426 / 9.871 |

Faza zmieniona zgodnie z hipotezą: po 500 natywnych pomiarów w A i B
(20 na wejście), **zero poza** `AndroidOwner:measureAndLayout`. Mimo to
deadline 350 ms pozostaje powyżej kontrolnego baseline 245/256 w obu blokach;
B jest także powyżej checkpointu 251. **Kandydat odrzucony**, cztery pliki
kodu/testu przywrócone do `940b88c8`; patch i APK pozostają tylko lokalnie.
Nie utożsamiać poprawnego przesunięcia fazy z naprawą janku ani zaliczeniem
akceptacji. `trace_error_count` A/B 63/45; nie usuwano prób.

Przywrócono dokładny debug checkpointu; na Start nadal jeden dokument F2,
pierwsza instalacja `2026-10-05 22:46:10`, bateria 48% / 30°C, USB.
Następna kontrola izoluje kolejność sesji, bez nowej zmiany produkcyjnej:
checkpoint A → baseline A → baseline B → checkpoint B, po 25 prób w każdym
bloku. To odwraca kolejność wariantów między A i B. Nie zmienia kryteriów,
animacji ani stanu danych. Odbudowany benchmark checkpointu ma SHA256
`756240ad9695ae8133e073e2fd8ca1dda5c5f14cc3728b46185eacdc93718e70`.

#### Przerwa i przekazanie — 2026-10-06

Na prośbę Rafaela po trwającej kontroli **nie uruchamiać kolejnych testów**;
praca wstrzymana do wznowienia. Cztery osobne instrumentacje kontroli
kolejności zakończyły się `OK (1 test)` każda (100 wejść łącznie). Jednak
użycie tego samego `additionalTestOutputDir` dla A i B oraz pobranie dopiero
na końcu było błędem zbierania: ponowne uruchomienie instrumentacji usunęło
ślady A. Lokalnie pozostało tylko **25 B baseline + 25 B checkpointu**,
po zero A. Nie uznawać tego za kompletną kontrolę kolejności i nie mieszać
jej z poprzednimi sesjami. Logi A/B są zachowane, ale nie zastępują trace.
Nie wykonano analizy nowych śladów ani ponownych prób po prośbie o przerwę.

Artefakty: `qa-detail-motion/deadline-control-counter-baseline/` oraz
`deadline-control-counter-slice1/`, cztery `*-instrumentation.txt`.
Po wznowieniu najpierw przeanalizować zachowane B; ewentualna nowa kompletna
kontrola musi mieć osobny katalog **dla każdej instrumentacji** i pobranie
natychmiast po każdym bloku. Nowe testy dopiero po wznowieniu przez Rafaela.

Stan kodu: checkpoint `7958673a`, diagnoza `5c7a7155`, naprawa dwóch hostów
testowych `940b88c8`. Kandydat deferred został wycofany; nie pozostawiono
żadnej nowej zmiany produkcyjnej. Naprawione klasy mają 9/9 PASS i pełny gate
Kotlin PASS. Odrzucony kandydat miał gate/buildy PASS, 231 testów PASS i 50
kompletnych prób benchmarka, lecz nie naprawił deadline. Przyczyna regresji
pozostaje nieustalona; nie przypisywać jej samemu ustawieniu 120 Hz ani
zmienionej fazie tekstu. Pełne workflow UI, cold-open i Baseline Profile nie
były uruchamiane. Dla tego zapisu wykonano tylko scoped diff / diff-check;
nowego docs gate nie uruchamiano ze względu na prośbę o przerwę.

Telefon po ostatniej instrumentacji dostał dokładny zachowany debug
checkpointu przez `install -r` i uruchomienie MainActivity na Start. Bez
odinstalowania, czyszczenia danych i zmiany ustawień Rafaela. F2 zachowany;
nie uruchamiano dodatkowego workflow QA po prośbie o przerwę. PR #169 nadal
OPEN, base `main`, head `9e594cba`, CI SUCCESS; lokalnych commitów nie pushowano.
Eksperymentalny worktree Scaffold-only jest zarchiwizowany z odzyskiwalnym
snapshotem, a jego lokalny branch ma nazwę
`archive/codex/detail-scaffold-isolation`. **Slice 1 nadal checkpoint, nie
Done. Slice 2 pozostaje nierozpoczęty.**

#### Analiza zachowanych bloków B — 2026-10-06

Punkt wyjścia: `codex/detail-entry-smoothness`, HEAD `0db14c24`, czyste drzewo.
Wykonano wyłącznie lokalną analizę istniejących śladów; **bez nowych testów,
buildów, instalacji ani kontaktu z telefonem**. Przerwa w testach pozostaje
w mocy. Analiza nie zastępuje brakujących A ani pełnej kontroli kolejności.

Oba katalogi kontroli mają po 25 unikalnych śladów B, indeksy 0–24, bez A.
Dla wszystkich 50 zachowanych wejść: kontrola marker/PDF-open/layout/
FrameTimeline PASS, brak zgłoszonego data loss. Niezależna diagnoza zgadza się
z niezmienionym reporterem dla count i pełnego rozkładu overrun w obu oknach
oraz max layout w 350 ms. Wszystkie spóźnione klatki mają dopasowane po tokenie
główne `doFrame` i `DrawFrames`. Vsync ma wyłącznie 8.333333 ms, a expected
budget wszystkich wybranych app frames wynosi 11.666667 ms.

| APK / blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| Baseline B | 220 ms | 25 | 8.477 / 13.198 | 143 / 336 | 42.560 | -4.347 / 16.040 |
| Checkpoint B | 220 ms | 25 | 7.040 / 8.279 | 165 / 350 | 47.143 | -2.412 / 13.919 |
| Baseline B | 350 ms | 25 | 8.477 / 13.198 | 256 / 807 | 31.722 | -4.494 / 10.001 |
| Checkpoint B | 350 ms | 25 | 7.040 / 8.279 | 263 / 809 | 32.509 | -4.454 / 9.962 |

W tej zachowanej parze B mediana max layout spada o **16.95%**, poniżej celu
25%; deadline count rośnie o **7 (+2.73%)** w 350 ms i **22 (+15.38%)** w
220 ms. Nie uzyskano redukcji deadline ani podstawy do akceptacji. Wyniki nie
zastępują poprzednich runów; nie łączyć ich w jedną próbę ani nie traktować
samego spadku p95 overrun jako zaliczenia kryterium count.

W 350 ms wzrost rozkłada się na **-3 AlreadyDrawn (167 → 164)** oraz **+10
z buforem (89 → 99)**. Małych przekroczeń ≤1 ms jest 25 → 26; wszystkie
kończą główne `doFrame` przed expected deadline. Zakończenia głównego
`doFrame` po deadline to 91 → 92. Wzrost tej pary nie powtarza więc samego
wcześniejszego wzrostu małych `AlreadyDrawn`; nie ustala produkcyjnej przyczyny.
Obserwowane natywne `TextLayout:initLayout`: baseline 1600, zero poza
`AndroidOwner:measureAndLayout`; checkpoint 500, z czego 200 poza tą fazą.
To odpowiada zachowanej implementacji eager checkpointu, nie wycofanemu
kandydatowi deferred.

Marker: baseline 349.523–351.149 ms, checkpoint 349.912–351.326 ms;
raport przycina oba do nominalnych okien. Błędy parsera: **133 / 148**.
W obu wariantach występują `power_rail_empty_packet`,
`track_event_state_invalid_track_uuid` i
`track_descriptor_conflicting_reservation`; baseline ma dodatkowo trzy
`systrace_parse_failure`. Nie odrzucono żadnej próby. Zgodność wymaganych
torów z reporterem nie dowodzi kompletności pozostałych torów runtime.

Artefakty tylko lokalnie: `qa-detail-motion/counter_b_analysis.py` i
`deadline-control-counter-B-analysis.json`. Raport eksportuje liczby oraz
techniczne klasyfikacje; bez nazw warstw/dokumentów, OCR, URI i treści.
Do Git trafia wyłącznie ten plan. Docs gate i scoped diff PASS; pełnego gate
Kotlin ani testów urządzeniowych nie powtarzano, bo nie zmieniano kodu Android
i obowiązuje przerwa w testach. Granice warstw, zależności i rozmiaru bez zmian.

**Slice 1 nadal checkpoint, nie Done; slice 2 nierozpoczęty.** Przyczyna
regresji pozostaje nieustalona. Zachowane B mają kolejność baseline →
checkpoint; bez A nie można sprawdzić wpływu jej odwrócenia. Po jawnym
wznowieniu testów przez Rafaela ewentualna kompletna kontrola musi zachować
osobny katalog i natychmiastowe pobranie dla każdej instrumentacji. Animacje
220/120 ms, F2 i stan telefonu pozostają bez zmian.

#### Wznowiona kontrola kolejności — 2026-10-06, fixture F3

Rafael jawnie wznowił testy. Stan początkowy: `b11086d2`, branch
`codex/detail-entry-smoothness`, czyste drzewo. Przy 24% baterii nie rozpoczęto
instrumentacji; oczekiwanie zatrzymano na czas szybkiego ładowania przez Rafaela.
Po ponownym podłączeniu: 37%, temperatura 33 → 32°C, systemowy Thermal Status 0.
Nie zmieniono kodu Android, benchmarka, CompilationMode.Partial ani animacji
220/120 ms. Zachowane APK baseline/checkpoint/debug mają zgodne podpisy;
SHA256 odpowiednio `7cb94af6e755a91390266e9465450a8dcf3ab9b9e679626c2012ab9a5db5d21f`,
`756240ad9695ae8133e073e2fd8ca1dda5c5f14cc3728b46185eacdc93718e70` i
`3c6ba49934b0c6d75f731a35300137acb6a759babc0a532aed8fbba4fedb03e0`.

**Korekta fixture:** dopiero kontrola końcowa wykazała dwie karty na Start;
wcześniejszy F2 jest drugi. Benchmark wybiera pierwszą kartę. Rafael potwierdził,
że nowy dokument był pierwszy przez wszystkie cztery bloki. Dzisiejszy fixture
nazywamy **F3**; porównanie obejmuje wyłącznie tę serię, nie wcześniejsze F2.
Nie sprawdzono pierwszej karty przed startem — to luka preflight, a nie dowód
niezmienności uzyskany z trace. Następne pomiary muszą przed pierwszą instalacją
sprawdzić liczbę kart i zgodność wybranego fixture lokalnie, bez ujawniania jego
nazwy, treści lub identyfikatora w raporcie. Nie usuwano ani nie przestawiano
żadnego dokumentu dla potrzeb testu.

Kolejność wykonana dokładnie: **checkpoint A → baseline A → baseline B →
checkpoint B**, po 25 wejść. Każda instrumentacja miała własny katalog na
telefonie i komputerze. Bezpośrednio po każdym bloku pobrano ślady i zapisano
manifest SHA256; dopiero potem uruchamiano kolejny blok. Cztery razy
`OK (1 test)`, 100 unikalnych śladów, indeksy 0–24 w każdym bloku.
Bateria/temperatura: checkpoint A 37%/32°C → 37%/31°C; baseline A
37%/31°C → 38%/31°C; baseline B i checkpoint B 38%/31°C → 38%/31°C.
Początkowe chłodzenie po szybkim ładowaniu pozostaje ograniczeniem porównania A.

| APK / blok | Okno | Wejścia | Max layout p50 / p95 (ms) | Deadline: spóźnione / wszystkie | Spóźnione (%) | Overrun p50 / p95 (ms) |
|---|---:|---:|---:|---:|---:|---:|
| Baseline A | 220 ms | 25 | 8.415 / 13.303 | 153 / 355 | 43.099 | -4.475 / 12.000 |
| Checkpoint A | 220 ms | 25 | 7.345 / 9.302 | 160 / 346 | 46.243 | -3.422 / 16.629 |
| Baseline B | 220 ms | 25 | 10.637 / 13.112 | 166 / 364 | 45.604 | -3.365 / 12.456 |
| Checkpoint B | 220 ms | 25 | 6.851 / 8.414 | 164 / 353 | 46.459 | -3.176 / 16.945 |
| Baseline A | 350 ms | 25 | 8.415 / 13.303 | 245 / 811 | 30.210 | -4.356 / 10.192 |
| Checkpoint A | 350 ms | 25 | 7.345 / 9.302 | 253 / 802 | 31.546 | -4.223 / 10.334 |
| Baseline B | 350 ms | 25 | 10.637 / 13.112 | 265 / 824 | 32.160 | -4.152 / 9.941 |
| Checkpoint B | 350 ms | 25 | 6.851 / 8.414 | 259 / 812 | 31.897 | -4.172 / 10.248 |

Redukcja mediany max layout: **A 12.72%, B 35.59%**. Deadline 350 ms:
**A +8, B -6**; 220 ms: **A +7, B -2**. Brak wymaganej redukcji deadline
30%, a cel layoutu 25% nie jest spełniony w obu blokach. Odwrócenie kolejności
nie usuwa pogorszenia A; ten wynik nie identyfikuje przyczyny w kodzie.
W 350 ms małe przekroczenia ≤1 ms rosną A 15 → 20, B 15 → 26, wszystkie
kończą główne doFrame przed deadline. Wszystkie spóźnione AlreadyDrawn:
A 166 → 160, B 174 → 165; spóźnione z buforem A 79 → 93, B 91 → 94.
Nie przypisywać tych zmian konkretnej operacji bez dalszej izolacji.

Walidacja 100/100: kompletne marker/PDF-open/layout/FrameTimeline, brak
zgłoszonego data loss, zgodność count i pełnych rozkładów overrun z niezmienionym
reporterem w obu oknach oraz max layout w 350 ms. Nie odrzucono żadnej próby.
**Odświeżanie potwierdzone licznikiem tylko w 98/100 śladów**: VsyncPeriod
8.333333 ms. Checkpoint A iter001 i baseline A iter021 nie mają żadnego licznika
odświeżania w całym trace. Ich dominujące odstępy expected SF wynoszą około
8.35 ms, a budżet expected app frames wszystkich 100 śladów to 11.666667 ms;
to zgodna poszlaka, nie zamiennik brakującego licznika. Nie deklarować pełnego
potwierdzenia 120 Hz dla wszystkich okien. Trace errors: checkpoint A 143,
baseline A 180, baseline B 145, checkpoint B 146; występują
`power_rail_empty_packet`, `track_descriptor_conflicting_reservation` i
`track_event_state_invalid_track_uuid`. Zgodność metryk nie dowodzi kompletności
pozostałych torów runtime.

Przywrócono dokładny debug checkpointu przez `install -r`, uruchomiono Start.
Końcowe drzewo UI potwierdza dwie karty, w tym wcześniejszy F2; pierwsza instalacja
nadal `2026-10-05 22:46:10`. Bez odinstalowania, czyszczenia danych i zmian
ustawień Rafaela. Nie wykonywano dodatkowego workflow QA po przywróceniu debug.
Surowe trace, prywatne UI i lokalne skrypty pozostają wyłącznie w ignorowanym
`qa-detail-motion/`; raport liczbowy:
`order-control-20261006-resumed/analysis.json`, walidacja `validation.txt`.
Do Git trafia wyłącznie ten plan. Granica prywatności: lokalna diagnostyka
urządzenia; do dokumentacji nie trafiają OCR, nazwy, treści, URI ani ID dokumentów.
Docs gate i scoped diff PASS. Pełnego gate Kotlin/buildów nie powtarzano:
nie zmieniono kodu Android i użyto zachowanych APK. Pełne workflow, cold-open
i Baseline Profile nadal poza wykonaną kontrolą. Limity rozmiaru kodu,
zależności i granice warstw bez zmian.

**Slice 1 nadal checkpoint, nie Done; slice 2 nierozpoczęty.** Przyczyna
regresji pozostaje nieustalona. Następna izolacja wymaga jawnego oznaczenia F3,
sprawdzenia fixture przed startem i stabilnych warunków termicznych; nie należy
akceptować slice 1 na podstawie samej poprawy layoutu w B.

#### Próg szumu i skład spóźnionych klatek — 2026-10-06

Wyłącznie lokalna analiza zachowanych raportów; **bez telefonu, buildów i
zmian kodu**. Uwzględniono wszystkie 14 bloków 120 Hz po 25 wejść: kontrolę
bieżącej sesji (S1), zachowane B (S2), kontrolę kolejności F3 (S3) oraz
Scaffold-only i deferred. Fixture S1/S2 to F2 lub niepotwierdzony; wyniki
podano osobno dla bloków, a łączone tylko jako test różnicy wariantów.

**Różnica łącznego deadline mieści się w szumie.** Deadline 350 ms tego samego
APK w różnych blokach: baseline 245/256/256/245/265 (rozstęp 20),
checkpoint 269/251/263/253/259 (rozstęp 18). Różnica par z tej samej sesji
(checkpoint − baseline, permutacja per wejście): S1 A +24 (p 0.12),
S1 B −5 (p 0.78), S2 B +7 (p 0.71), S3 A +8 (p 0.63), S3 B −6 (p 0.68).
95% przedział bootstrap jednej pary 25 wejść ma szerokość około ±27 klatek
(~±10%). Dwa bloki **tego samego** baseline różnią się nawet o +20 (p 0.21).
Łącznie, blok jako jednostka: +5.6 na blok (+2.2%), p 0.29. Wcześniejsze
„A +24 / B −5” i „A +8 / B −6” nie są więc dowodem regresji, ale też nie
dowodzą jej braku: przy SD ~2 klatek na wejście wykrycie efektu ~2% wymaga
rzędu tysiąca wejść na wariant. Kolejne pary po 25 prób nie rozstrzygną tego
pytania.

**Skład spóźnionych klatek, średnio na wejście (baseline → checkpoint,
po 125 wejść):**

| Klasa | Baseline | Checkpoint | Zmiana | p |
|---|---:|---:|---:|---:|
| Wszystkie spóźnione | 10.14 | 10.36 | +2.2% | 0.40 |
| `AlreadyDrawn` (Dropped Frame) | 6.72 | 6.60 | −1.8% | 0.56 |
| Z buforem | 3.42 | 3.76 | +10.1% | 0.045 |
| Główne `doFrame` po deadline | 4.03 | 3.57 | −11.5% | 0.0007 |
| Max layout (ms) | 10.08 | 6.84 | −32.2% | <0.0001 |

Około **66% spóźnionych klatek to `AlreadyDrawn`**: ~166 na blok, bez zmiany
między wariantami. Ta klasa nie zależy od kosztu layoutu (mechanizm opisany
wyżej). Cel −30% oznacza ≤177 na blok; sama klasa `AlreadyDrawn` wynosi
~166, więc osiągnięcie celu wymagałoby usunięcia prawie wszystkich pozostałych
spóźnionych klatek. Slice 1 istotnie zmniejsza koszt głównego wątku, ale
równocześnie rośnie liczba spóźnionych klatek z buforem, których główny
`doFrame` kończy się przed deadline (bloki: baseline 32/40/48/35/49,
checkpoint 52/53/48/48/48; p 0.078). Mediany etapów tych klatek
(`render`, start delay, koniec po `DrawFrames`) są zgodne między wariantami;
nie wskazują droższego RenderThread ani GPU.

**Trop do izolacji, nie przyczyna.** Systemowa klasyfikacja
`App Deadline Missed` wśród spóźnionych klatek: baseline 30/34/33/25/31,
wszystkie warianty z wydzielonym `DocumentDetailScaffold` (checkpoint,
Scaffold-only, deferred) 33–40 w każdym z 9 bloków; +5.1 na blok,
permutacja bloków p 0.003 (same pary S1–S3: p 0.023). Bloki Scaffold-only
i deferred nie miały przeplatanego baseline. Przyrost dotyczy drugiej klatki
wejścia (ciężka kompozycja, ~100–160 ms, +1.7 na blok) oraz późnych klatek
z RenderThread ~10 ms około 220 ms (+3 na blok). Liczba tych klatek
RenderThread waha się jednak silnie między blokami tego samego APK
(baseline 0.52–1.04 na wejście); zależy od tego, czy zdarzenie mieści się
w oknie. Nie przypisano jej konkretnej operacji.

**Wniosek:** obecne kryteria „≥30% mniej deadline” i „bez regresji” nie mają
zdefiniowanej tolerancji szumu dla count, a ich dominującą część stanowi klasa,
na którą slice 1 i 2 nie wpływają. To decyzja o kryteriach, a nie kolejny
wariant kodu; kryteriów nie zmieniono. Status: **slice 1 checkpoint, nie
Done; slice 2 nierozpoczęty.** Skrypt `qa-detail-motion/noise_floor.py` i wynik
`noise-floor-analysis.txt` tylko lokalnie; eksportują liczby i klasy techniczne,
bez nazw, treści, URI i identyfikatorów dokumentów.

**Decyzja 2026-10-06:** Rafael przyjął nowe kryteria (sekcja 4, supersedes)
oraz serię na urządzeniu: przeplatane baseline / Scaffold-only / checkpoint
w jednej sesji na F3, wszystkie sześć kolejności (6 rund × 3 bloki × 25 wejść),
osobny katalog i natychmiastowe pobranie po każdym bloku. Seria sprawdza
jednocześnie „bez regresji” checkpointu i trop granicy Scaffolda. Kod Android,
benchmark i animacje bez zmian.

#### Przeplatana seria F4 — 2026-10-07, wynik według nowych kryteriów

Seria w jednej sesji: baseline / Scaffold-only / checkpoint, 6 rund ze
wszystkimi kolejnościami, po 25 wejść na blok (150 na wariant). Te same
zachowane APK benchmarkRelease co wcześniej (SHA256 `7cb94af6…`, `15a78ca6…`,
`756240ad…`), `DetailEntryWarmBenchmark`, `CompilationMode.Partial()`,
reporter i animacje bez zmian. Osobny katalog i natychmiastowe pobranie po
każdym bloku.

**Fixture F4:** od rana na Start są trzy karty, a pierwsza to nowy dokument;
F3 jest druga. Seria mierzy F4 i nie jest łączona z F2/F3. Preflight i stan
końcowy: identyczny zestaw kart. Warunki: bateria 52 → 57% przy USB,
temperatura 24 → 32°C, Thermal Status 0. Tryb „Nie przeszkadzać” był
niedostępny; od trzeciej próby r4-scaffold Rafael wyłączył Wi‑Fi. Wykluczono
całą rundę 1 z 2026-10-06 (heads-up powiadomień) oraz 6 nieważnych prób
z 2026-10-07: 3 przez strażnik powiadomień, 1 przez ekran systemowy nad
aplikacją, 2 przez rozłączenie USB. Każdy wykluczony blok został powtórzony
w tym samym miejscu kolejności.

Walidacja **450/450 PASS**: zgodność count i pełnych rozkładów overrun
z reporterem w obu oknach, max layout. `VsyncPeriod` 8.333333 ms
i expected budget 11.666667 ms we wszystkich śladach; licznik odświeżania
brakuje w jednym śladzie (r5-checkpoint, indeks 23).

Różnica względem baseline, średnio na wejście, 350 ms, 95% bootstrap
w obrębie bloków (baseline: surowy 9.513, klasa aplikacji 5.000):

| Wariant | Surowy licznik | Klasa aplikacji | `AlreadyDrawn` | Z buforem, główny wątek na czas | Max layout, mediana |
|---|---:|---:|---:|---:|---:|
| Checkpoint | **+6.6%** [+2.5, +10.6] | **−7.3%** [−12.0, −2.5] | +1.0% [−3.8, +5.9] | **+36.4%** [+18.5, +54.3] | −33.0% |
| Scaffold-only | −2.0% [−5.9, +1.8] | −0.8% [−5.3, +3.6] | −2.0% [−7.1, +3.0] | −10.3% [−26.7, +6.5] | −13.4% |

**Werdykt.** Checkpoint **nie spełnia** „bez regresji”: górna granica
surowego licznika wynosi +10.6% (próg +5%), a cały przedział jest powyżej
zera. Regresja jest więc wykazana. Klasa przypisana aplikacji maleje istotnie
(−7.3%), ale do celu −30% daleko; cel dotyczy końca całej pracy, nie slice 1.
Scaffold-only spełnia „bez regresji” w obu metrykach. Trop
`App Deadline Missed` dla granicy Scaffolda się **nie potwierdził**
(−1.8% [−13.5, +9.8]).

**Lokalizacja regresji checkpointu.** Przyrost to spóźnione klatki z buforem,
w których główny `doFrame` kończy się przed deadline, skupione w oknie
**160–220 ms**: checkpoint 131, baseline 69, Scaffold-only 66 (na 150 wejść);
głównie `Buffer Stuffing` (184 / 118 / 111 w całym oknie). Checkpoint rysuje
więcej klatek UI: 18.21 na wejście wobec 17.36 (baseline) i 17.65
(Scaffold-only); start delay RenderThread p90 3.54 vs 2.11 ms. Czas
renderowania pojedynczej klatki jest zgodny (p50 4.24 vs 4.34 ms). To
dodatkowe klatki pod koniec slide, które czekają w kolejce buforów, a nie
cięższe klatki. Scaffold-only tego nie pokazuje, więc źródło leży w części
współdzielonych metryk checkpointu (provider na każde drzewo, w tym wymiana
OpeningShell → Screen). Konkretna linia kodu nie jest jeszcze ustalona.

Telefon: przywrócony dokładny debug checkpointu (`3c6ba499…`) przez
`install -r`, ekran Start, trzy karty bez zmian, pierwsza instalacja nadal
`2026-10-05 22:46:10`. Bez odinstalowania i czyszczenia danych. Ślady,
zrzuty UI, skrypty i raport tylko lokalnie w
`qa-detail-motion/interleaved-20261006/`; dokument eksportuje wyłącznie
liczby. Zmieniono tylko ten plan; kodu Android nie zmieniano.

**Slice 1 nadal checkpoint, nie Done; slice 2 nierozpoczęty.** Następna
izolacja (lokalnie, bez telefonu): ustalić zawartość dodatkowych klatek UI
w 160–220 ms checkpointu (recomposition, layout, animacja, invalidacja
providera) na zachowanych śladach tej serii.

#### Zawartość dodatkowych klatek checkpointu — 2026-10-07

Lokalna analiza 450 zachowanych śladów serii F4; bez telefonu i zmian kodu.
Dla każdej klatki głównego wątku policzono techniczne slice'y Compose
(`Recomposer:recompose`, `Compose:recompose`, `applyChanges`, `onForgotten`,
`Composer.dispose`, `TextLayout:initLayout`, `measureAndLayout`, draw)
i powiązano je po tokenie z FrameTimeline. Wejścia wyrównano do
`ACTION_UP` tapu (mediana ~133 ms od markera we wszystkich wariantach).
Okno 160–220 ms to więc pierwsze ~30–90 ms budowania Detail.

**Klatki checkpointu są lżejsze, a nie cięższe.** Druga klatka po `ACTION_UP`
ma 9 pomiarów tekstu wobec 25 w baseline i 5.28 vs 7.59 ms layoutu.
W 80 ms od `ACTION_UP` jest 21.7 vs 65.6 pomiarów tekstu i 15.4 vs 20.5 ms
layoutu na wejście. Kolejne klatki kończą się wcześniej, więc w tym samym
oknie mieści się ich więcej: 7.85 wobec 7.22 (Scaffold-only 7.35).
Przyrost to klatki z lekką rekompozycją.

**Zmiana kategorii, nie dodatkowa praca.** W pierwszych klatkach po
`ACTION_UP` część aktualizacji, które w baseline były pomijane jako
`AlreadyDrawn` (spóźnione z definicji), w checkpoincie dostaje własny bufor
i czeka w kolejce. Druga klatka: `AlreadyDrawn` 65% → 49%, spóźniona
z buforem 35% → 51%. Cały przyrost surowego licznika to `Buffer Stuffing`:
+0.57 na wejście [+0.32, +0.82] przy różnicy surowej +0.63.

**Na ekranie nie widać pogorszenia.** Liczono odstępy między wyświetlonymi
klatkami aplikacji (bez `Dropped Frame`):

| Metryka na wejście | Baseline | Scaffold-only | Checkpoint (różnica, 95% CI) |
|---|---:|---:|---:|
| Wyświetlone klatki, 0–350 ms | 25.47 | 25.39 | 25.89 (+0.42 [+0.12, +0.73]) |
| Wyświetlone klatki, 130–230 ms | 9.87 | 9.85 | 10.25 (+0.38 [+0.11, +0.65]) |
| Najdłuższa przerwa, 130–230 ms (ms) | 13.66 | 13.74 | 13.43 (−0.24 [−0.78, +0.32]) |
| Przerwy > 1.5 vsync (12.5 ms), 0–350 ms | 2.06 | 2.01 | 1.99 (−0.07 [−0.24, +0.09]) |
| `Buffer Stuffing` ze spóźnieniem, 0–350 ms | 1.95 | 1.89 | 2.53 (+0.57 [+0.32, +0.82]) |

Według [Perfetto FrameTimeline](https://github.com/google/perfetto/blob/main/docs/data-sources/frametimeline.md)
`Buffer Stuffing` jest raczej stanem niż jankiem. Aplikacja wysyła klatki,
zanim poprzednie zostały wyświetlone; obraz pozostaje płynny, a rośnie
opóźnienie prezentacji. Podczas slide nie ma wejścia użytkownika
po `ACTION_UP`.

**Wniosek:** wykazana „regresja” surowego licznika checkpointu wynika
z szybszego dostarczania lżejszych klatek do już zapełnionej kolejki buforów,
nie z cięższej pracy ani z widocznej przerwy. Surowy licznik overrun > 0
karze tę poprawę. Kryterium „bez regresji” dla surowego licznika,
przyjęte 2026-10-06, wymaga więc decyzji Rafaela; nie zmieniono go w tym
zapisie. Dodatkowo niesprawdzone pozostają czasy miniatury i page-ready
z sekcji 4. Skrypty `frame_content.py`, `frame_compare.py`,
`present_cadence.py` i wyniki pozostają lokalnie w
`qa-detail-motion/interleaved-20261006/`.

#### Zamknięcie slice 1 — 2026-10-07

Ocena checkpointu według kryteriów z decyzji 2026-10-07, ta sama seria F4
(6 przeplatanych rund, 150 wejść na wariant):

| Kryterium | Baseline | Checkpoint | Wynik |
|---|---:|---:|---|
| Klasa aplikacji, na wejście | 5.000 | −7.3% [−12.0, −2.5] | PASS (górna granica < +5%) |
| Wyświetlone klatki, 130–230 ms | 9.87 | +0.38 [+0.11, +0.65] | PASS (więcej klatek) |
| Najdłuższa przerwa, 130–230 ms | 13.66 ms | −0.24 [−0.78, +0.32] ms | PASS (+2.3% górna granica) |
| Przerwy > 1.5 vsync, 350 ms | 2.06 | −0.07 [−0.24, +0.09] | PASS (+4.4% górna granica) |
| Miniatura p50 / p95 od `ACTION_UP` | 37.3 / 51.9 ms | 36.6 / 48.3 ms | PASS (tolerancja 10 ms) |
| Pierwszy render strony p50 / p95 | 66.9 / 83.1 ms | 66.2 / 79.6 ms | PASS |
| Page-ready p50 / p95 | 89.2 / 104.8 ms | 88.2 / 103.6 ms | PASS |
| Mediana max `measureAndLayout` | 11.155 ms | 7.473 ms (−33.0%) | PASS (≥ 25%) |
| Surowy licznik (informacyjnie) | 9.513 | +6.6% [+2.5, +10.6] | wyłącznie `Buffer Stuffing` |

Wszystkie 450 wejść ma znaczniki miniatury i page-ready; ślad trwa co
najmniej 263 ms po `ACTION_UP`. Scaffold-only mieści się w tych samych
granicach (miniatura +0.1 / −0.6 ms, page-ready −0.4 / −0.8 ms).

Pełny gate Kotlin na `58b42d8e` (kod jak w `940b88c8`): **PASS**. Wcześniej
wykonane testy urządzeniowe slice 1 i naprawionych hostów pozostają
dowodem dla niezmienionego kodu. Geometria jest zgodna z baseline według
istniejącej macierzy testów providera. **Slice 1: Done.** Cel −30% dla klasy
aplikacji dotyczy końca całej pracy; po slice 1 wynosi −7.3%. Slice 2 nie
został rozpoczęty i czeka na decyzję Rafaela. Pełne workflow UI, cold-open
i Baseline Profile pozostają poza tym slice'em.


## 8. Slice 2 — 2026-10-07

Branch `codex/detail-entry-slice2-single-scaffold`, odbity od
`codex/detail-entry-smoothness` (PR #169, slice 0 + 1). PR slice 2 będzie
stacked na #169; przed merge #169 przestawić go na `main`.

### Implementacja i granice

Kod: `07028839`.

- `DocumentDetailRoute` nie kończy się już wcześniej dla Loading. Rysuje
  `DocumentDetailScreen` przez wewnętrzny `DocumentDetailRouteHost`: ekran
  jest jedną kompozycją od Loading, a efekty wymagające załadowanego
  dokumentu (`DocumentDetailViewerLifecycle`, `DocumentDetailEvents`) startują
  po wyjściu z Loading. Foldery są zbierane dopiero po Loading. ViewModel
  ustawia Loading tylko jako stan początkowy, więc efekty startują raz.
- `DocumentDetailOpeningShell` usunięty. Treść Loading to nadal
  `DetailOpeningContent` w `DocumentDetailBody` (wymiana treści
  Loading → Success pozostaje tematem warunkowego slice 3).
- Zachowanie Loading 1:1 (decyzja Rafaela 2026-10-07):
  - przycisk wstecz w top barze raportuje `detail_back_tap` i nawiguje
    bezpośrednio (`detailLoadingBackAction`, nowe pole
    `DocumentDetailTelemetryCallbacks.onDetailBackTap` z wartością domyślną);
  - systemowy Back zostaje przy NavHost: `BackHandler` podpisywania i
    `DocumentDetailPredictiveBackHandler` są wyłączone w Loading, także dla
    `signingMode` przywróconego po śmierci procesu;
  - overlaye i `DetailSnackbarHost` montują się dopiero po Loading;
    komunikat oczekujący we wspólnym `SnackbarHostState` pokazuje się po
    Success, Error lub FileNotFound i nie ginie;
  - żądania podpisu i przypomnienia nadal czekają na `documentId != null`.
- `DocumentDetailPdfWorkspaceEntry` przyjmuje callback `onOpen`; wywołanie
  ViewModelu przeniesione do `PdfViewerViewModel.openDetailDocument`. Reguła
  „jedno otwarcie na wejście, po pierwszym draw, tylko w foreground” bez zmian.
- Telemetria wejścia bez zmian: Scaffold w Loading zgłasza te same
  `shell_first_draw` i `preview_artifact_shown` co dawny shell; deduplikacja
  `DocumentWorkspaceTelemetry` przepuszcza pierwsze zdarzenie.
- Bez zmian: trasy, parametry nawigacji, animacje 220/120 ms, warunek
  `canAttach`, kolejność Back po załadowaniu, renderer i cache PDF.

### Testy i dowód mutacyjny

- `DetailRouteHostInstrumentedTest` (9 testów) hostuje
  `DocumentDetailRouteHost` z prawdziwym `DocumentDetailScreen`. Probe
  `DisposableEffect` w slocie ekranu i w efektach załadowanego dokumentu oraz
  identyfikator węzła semantyki przycisku wstecz w top barze; Loading →
  Success/Error/FileNotFound, Back w Loading i po nim, jednorazowe żądania
  podpisu/przypomnienia, telemetria, oczekujący snackbar w trzech stanach.
- `DetailPdfWorkspaceEntryInstrumentedTest` (6 testów): Success przed i po
  pierwszym draw, route w tle, wznowienie bez ponownego otwarcia, ostatnia
  strona przy podpisywaniu, brak pliku.
- A065, `:feature:document:connectedDebugAndroidTest` filtrowany do obu klas:
  15/15 PASS.
- Mutacje (każda czerwona, kod przywrócony z commita):
  A `key(isLoading)` wokół slotu ekranu w hoście → `screen mounts 1 vs 2`;
  B `key(isLoaded)` wokół `DocumentDetailScaffold` → zmiana węzła top baru;
  C snackbar host bez warunku → trzy testy oczekującego komunikatu;
  D Back w Loading przez ViewModel → `navigations 1 vs 0`;
  E efekty załadowanego dokumentu zawsze → `loaded effects during Loading 0 vs 1`.
- Trace nie jest dowodem liczby instancji: kilka wycinków `ScaffoldLayout`
  może pochodzić z jednego Scaffolda mierzonego wielokrotnie.

- Pełny gate `scripts/codex_check.ps1 -Mode kotlin` na `3fe1a584` (kod jak w
  `07028839`): **PASS**.
- Build `benchmarkRelease` slice 2 z `3fe1a584`: SHA256
  `44dd9964cca927e53683912107f6afa0dd106def8c8014fb6b8f3e0843920f77`.

### Pomiar — plan

Przeplatane A = slice 1 (`756240ad…`, kod `940b88c8`), B = slice 2, 6 rund
× 25 wejść na fixture F4, kolejność AB, BA, BA, AB, AB, BA. Ta sama
procedura i strażnicy co seria F4 (sekcja 7), kryteria z decyzji 2026-10-07.
Porównanie jest przyrostowe (slice 2 względem slice 1); porównanie z
baseline pokazuje efekt łączny i nie zastępuje go.

### Przeplatana seria slice 1 / slice 2 — 2026-10-07, wynik

20:28–21:15, A065, F4 (3 karty, preflight 3/3 zgodne), Wi‑Fi wyłączone, USB,
bateria 60–64%, 29–31 °C, Thermal 0, 120 Hz (Vsync 8.333 ms, budżet
11.666667 ms we wszystkich śladach). 12/12 bloków PASS przy pierwszej próbie,
0 alertów powiadomień, 300 śladów, `refresh_missing` puste. Po serii
przywrócono debug sprzed serii (`3c6ba499…`), pierwsza instalacja bez zmian.
Narzędzia: `analyze_interleaved.py 20261007-s2`,
`interleaved-20261007-s2/cadence_criteria.py` (bootstrap wejść w obrębie
bloków), `present_cadence.py`, `ready_times.py`.

| Kryterium (slice 2 − slice 1) | Slice 1 | Różnica [95% CI] | Wynik |
|---|---:|---:|---|
| Klasa aplikacji, na wejście | 4.507 | −0.127 (−2.8%) [−0.353, +0.107] | PASS (górna granica +2.4%) |
| Wyświetlone klatki, 130–230 ms | 10.007 | +0.053 [−0.173, +0.280] | PASS (gorsza strona −1.7%) |
| Najdłuższa przerwa, 130–230 ms | 13.671 ms | −0.264 [−0.763, +0.237] ms | PASS (+1.7%) |
| Przerwy > 1.5 vsync, 350 ms | 2.040 | +0.027 (+1.3%) [−0.133, +0.187] | **nie wykazano** (górna granica +9.2% > +5%) |
| Miniatura p50 / p95 od `ACTION_UP` | 36.0 / 49.9 ms | −0.0 / −0.4 ms | PASS |
| Pierwszy render strony p50 / p95 | 65.7 / 81.2 ms | −0.2 / −0.0 ms | PASS |
| Page-ready p50 / p95 | 88.3 / 103.5 ms | −0.8 / −0.2 ms | PASS |
| Mediana max `measureAndLayout` | 7.550 ms | 6.465 ms (−14.4%) | informacyjnie (przyrost) |
| Surowy licznik (informacyjnie) | 10.047 | +0.093 (+0.9%) [−0.313, +0.500] | — |
| `Buffer Stuffing`, 130–230 ms (informacyjnie) | 1.61 | −0.25 [−0.47, −0.03] | — |

Skład spóźnionych klatek na wejście: `AlreadyDrawn` 6.42 → 6.63, bufor +
główny wątek po deadline 1.88 → 1.94, bufor + główny wątek przed deadline
1.75 → 1.57, `App Deadline Missed` 1.15 → 1.23 (wszystkie CI obejmują zero).
Ślad trwa co najmniej 267 ms po `ACTION_UP`; wszystkie 300 wejść ma znaczniki
miniatury i page-ready.

Interpretacja: slice 2 nie zmienia mierzalnie ani klasy aplikacji, ani
kadencji. Zmniejsza najcięższy layout o kolejne 14%. Przerwy > 1.5 vsync
mają estymatę +1.3% z przedziałem obejmującym zero, ale połowa szerokości
przedziału (≈ 0.16 przerwy, ≈ 8% baseline) jest większa niż tolerancja +5%.
Przy tej mocy kryterium przechodzi tylko wtedy, gdy estymata jest wyraźnie
ujemna (slice 1: −0.07, górna granica +4.4%). Brak regresji dla tego
wskaźnika **nie jest wykazany**; decyzja o akceptacji należy do Rafaela.
Cel −30% klasy aplikacji nie jest osiągnięty (slice 1 −7.3% względem
baseline, slice 2 przyrostowo −2.8%, n.s.; wyników z różnych sesji nie
łączymy w jedną estymatę).

### Decyzja i zamknięcie — 2026-10-08

**Decyzja Rafaela 2026-10-08:** jednorazowy wyjątek dla slice 2 dotyczący
wskaźnika „przerwy > 1.5 vsync w 350 ms”. Wynik pozostaje zapisany jako
**brak regresji niewykazany**: estymata +0.027 przerwy na wejście (+1.3%
baseline 2.040), 95% CI [−0.133, +0.187], górna granica +9.2% > +5%. Ogólny
próg +5% i kryteria końcowe (sekcja 4) bez zmian. Nie uruchamiano kolejnej
serii pomiarowej.

- Pełne `:feature:document:connectedDebugAndroidTest` na A065 (kod
  `07028839`, ekran wybudzony, bez zmian rotacji w logcat): **303/303 PASS**.
  Obejmuje istniejące testy landscape, dock labels, OCR, signing recreation
  i `DocumentViewer`. `:app` nie ma testów instrumentacyjnych Detail.
- Device QA na A065, debug z `51bd5126` (kod jak w `07028839`), instalacja
  z zachowaniem danych: **PASS**. Wejście i Back (strzałka, systemowy,
  predictive, anulowany, Back w trakcie Loading ×3), podpisywanie z menu
  karty i Back w trybie podpisu, zapis podpisanej kopii i snackbar,
  przypomnienie z menu karty, OCR collapsed/half/expanded, share, wejścia
  z folderu/Ulubionych/Przypomnień, brak miniatury poprzedniego dokumentu,
  background/resume na stronie 3, Home w trakcie Loading, landscape, font
  150%/200%, usunięte animacje, DE/EN/PL. Bufor crash pusty.
- **Znany błąd sprzed slice 2 (poza zakresem):** przy włączonym App Lock
  PDF otwarty na stronie 3 po blokadzie i odblokowaniu wraca na stronę 1;
  bez App Lock strona zostaje. Ten sam wynik na debug slice 1
  (`3c6ba499…`). Prawdopodobna przyczyna: przy `StartupState.Locked`
  `AppShellContent` usuwa NavHost z kompozycji, a po odblokowaniu
  `DocumentDetailPdfWorkspaceEntry` ma wyzerowane `hasOpenedPdfWorkspace`
  i otwiera dokument ponownie od strony 0. App Lock to obszar chroniony —
  osobny slice.

**Slice 2: Done.** Warunek slice 3 (cel −30% klasy aplikacji
nieosiągnięty i montowanie preview/docka po Success jako istotny koszt)
trzeba przed jego startem potwierdzić w istniejących śladach serii
`20261007-s2`.

### Warunek slice 3 — analiza istniejących śladów, 2026-10-08

Bez nowej serii: 150 + 150 śladów `20261007-s2`, skrypt
`interleaved-20261007-s2/success_mount_phase.py`, wynik
`success-mount-phase.json` (lokalne, ignorowane). Ślady release nie mają
znacznika Success ani sekcji composable. Klatkę montowania Success wyznacza
pierwszy wycinek `compose:pager:*` na głównym wątku: pager preview powstaje
wyłącznie w Success i jest mierzony w klatce, która go komponuje. Znacznik
znaleziono w 150/150 wejść każdego wariantu, w żadnym przed tapem; mediana
188.5 ms od początku okna `DetailEntry.ClickWindow`. Klasa aplikacji jak
w sekcji 4.

| Slice 2, na wejście | Klasa aplikacji | Udział | Czas głównego wątku |
|---|---:|---:|---:|
| Przed Success: klatka tapu | 0.89 | 20% | p50 13.1 ms (recompose 4.6) |
| Przed Success: druga klatka (pierwszy layout Loading) | 0.99 | 23% | p50 14.4 ms (layout 5.1) |
| Przed Success: pozostałe | 0.76 | 17% | — |
| **Klatka montowania Success** | **0.64** | **15%** | p50 12.7 ms (layout 6.5, recompose 3.1) |
| Dwie następne klatki | 0.00 | 0% | — |
| Później (do 350 ms) | 1.09 | 25% | — |

Klatka montowania Success jest najcięższym layoutem wejścia w 73% wejść
i spóźnia się w 64%, ale niesie tylko 15% klatek klasy aplikacji (slice 1:
17%). Najcięższą klatką głównego wątku jest w 1.3% wejść. Pełne usunięcie
jej spóźnień dałoby najwyżej −0.64 na wejście (−14.6% względem slice 2).
Slice 3 nie usuwa komponowania treści Success, tylko wymianę kontenerów,
więc realny efekt będzie mniejszy. Dominujący pozostały koszt to dwie
pierwsze klatki po tapie (43%): komponowanie Detail z początkiem przejścia
oraz pierwszy layout ekranu Loading.

**Wniosek:** warunek slice 3 jest spełniony tylko częściowo. Montowanie
po Success pozostaje mierzalnym kosztem, ale nie dominującym, i samo nie
może domknąć celu −30%. Decyzja Rafaela: slice 3 w obecnym kształcie,
przekierowanie na dwie pierwsze klatki po tapie (nowy plan) albo
zamknięcie pracy z zapisanym wynikiem.

## 9. Dwie pierwsze klatki po tapie — diagnoza i kandydat, 2026-10-08

**Decyzja Rafaela 2026-10-08:** wariant (b). Slice 3 w obecnym kształcie
odłożony; kryteria końcowe (sekcja 4) bez zmian. Pełna seria A/B dopiero dla
konkretnej poprawki.

### Dowody

1. **Istniejące ślady release** (`20261007-s2`, 150 wejść slice 2,
   `interleaved-20261007-s2/first_frames_split.py`):
   - ACTION_DOWN ≈ 22 ms, ACTION_UP ≈ 132 ms od początku okna (UiAutomator
     trzyma palec ≈ 110 ms). Nawigacja startuje w obsłudze ACTION_UP:
     3.9 ms, z czego `onClick` 3.4 ms (warmup 0.2, `begin` + `navigate` 2.1).
     Klatka tapu zaczyna się 1.6 ms po końcu ACTION_UP.
   - Klatka tapu: p50 13.8 ms, spóźniona w 95%. CPU 12.6 ms, oczekiwanie na
     CPU (R/R+) 1.6 ms. Kompozycja 11.0 ms, layout 0.6, rysowanie 1.5,
     binder + `relayoutWindow` ≈ 2 ms (`FLAG_SECURE` dla Detail — obszar
     chroniony, poza zakresem).
   - Druga klatka: p50 15.1 ms, spóźniona w 99%. CPU 14.4 ms, oczekiwanie
     0.1 ms. Kompozycja 6.6, layout 3.4 (+1.8 subkompozycji), rysowanie 2.0.
   - Wniosek: koszt to praca CPU na głównym wątku, nie przydział CPU.
     Ślady release nie nazywają właściciela kompozycji.
2. **Profilowanie ze znacznikami** (branch lokalny
   `codex/detail-first-frames-probe`, `9d4b16bf`; jeden blok 25 wejść;
   `probe-20261008/probe_split.py`): klatka tapu **nie komponuje Detail**;
   9.1 z 9.8 ms jej kompozycji leży poza znacznikami ciał funkcji, czyli
   w rekompozycji zakresów wewnętrznych. Detail komponuje się dopiero
   w drugiej klatce (cel nawigacji 2.7 ms, layout Scaffolda Detail 3.6 ms).
   Cel `Documents` i `DocumentsRoute`/`DocumentsScreen` wykonują się
   ponownie w obu klatkach.
3. **Śledzenie kompozycji Compose** (ten sam branch, `34804e57`,
   `runtime-tracing`; jeden blok 25 wejść; `probe-20261008/composition_split.py`;
   czasy zawyżone przez śledzenie o ≈ 13%):

   | Właściciel | Klatka tapu | Druga klatka |
   |---|---:|---:|
   | Lista źródłowa: elementy lazy Home (karty) | 2.8 ms | 1.6 ms |
   | Lista źródłowa: lambdy `DocumentsScreenScaffold`, sekcje Home | 1.2 ms | 0.5 ms |
   | App Shell: `NavGraph`, zawartość `AppShellSurface` (z NavHost) | 2.7 ms | — |
   | Detail: cel nawigacji (ViewModele 1.1, `rememberDetailLayoutMetrics` 0.5) | 0 | 4.5 ms |
   | Detail: subkompozycja Scaffolda | 0 | 1.3 ms |

   Lista, która ma stać nieruchomo pod wjeżdżającym Detail, rekomponuje się
   w obu klatkach: ≈ 4.0 + 2.1 ms śledzonej kompozycji.

### Mechanizm (kod)

`BeamDocsAppNavHost` przy każdej rekompozycji shellu tworzy nowy
`AppNavGraphContext` i nową lambdę buildera `NavHost`. Navigation Compose
2.8.5 pamięta graf z kluczem `changedInstance(builder)`, więc buduje go od
nowa, a `NavController.setGraph` z równym grafem podmienia węzły
(`nodes.replace`) i destinacje wpisów back stacka
(`NavBackStackEntry.setDestination`) — sprawdzone w bajtkodzie 2.8.5. Widoczne cele komponują się wtedy ponownie z nowymi obiektami
`DocumentsRouteChrome`/`DocumentsRouteNavigation`. `DocumentsRoute` i
`DocumentsScreen` nie są pomijane, a rekompozycja schodzi do kart. Shell
rekomponuje się przy tapie (zmiana trasy) i w drugiej klatce (stan
przejścia). Dodatkowo `documentListDestinations` czyta `graph.chrome.*`
w czasie budowania grafu, więc dzisiejsza poprawność opiera się na tym
przebudowywaniu.

**Korekta po weryfikacji na urządzeniu (2026-10-08, sekcja 10).**
Przebudowa grafu jest prawdziwa, ale **nie jest główną przyczyną**. Sam
stabilny graf usunął ≈ 0.6 ms śledzonej kompozycji, a karty listy
dalej komponowały się w obu klatkach. Główna przyczyna:
1. NavHost 2.8.5 **z natury** wykonuje ponownie treść opuszczanego celu
   w obu klatkach wejścia (eksperyment z gołym NavHost: cel komponowany
   2 razy; dzieci z równymi parametrami są pomijane).
2. `DocumentsRouteChrome` i `DocumentsRouteNavigation` miały domyślne
   lambdy `= {}`. Na Androidzie (desugaring D8) każda konstrukcja tworzy
   nową instancję lambdy, więc obiekty parametrów nigdy nie były równe
   i `DocumentsRoute` (skippable, parametry stabilne wg raportu
   kompilatora) nie był pomijany. Na JVM ta sama lambda jest jedną
   instancją, więc test JVM tego nie wykrywa.

### Kandydat: lista źródłowa stoi podczas wejścia do Detail

**Zakres:** `app/.../navigation` — `BeamDocsAppNavHost` i grupy destinacji.
Graf nawigacji budowany raz na `navController`/`startDestination`;
zmienne wejścia shellu (`AppNavHostChrome`, `AppNavHostCallbacks`,
`PostScanReviewCallbacks`) czytane przez stan wewnątrz treści celu, a nie
przy budowaniu grafu. Cel listy dostaje te same instancje parametrów, gdy
wartości się nie zmieniły, więc `DocumentsRoute` jest pomijany. Bez zmian:
trasy, argumenty, przejścia 220/120 ms, kolejność Back, Detail, lista
i jej ViewModel.

**Oczekiwany efekt (szacunek, nie dowód):** ≈ 3.5 ms mniej w klatce tapu
(p50 13.8 → ≈ 10.5 ms, poniżej budżetu 11.67 ms) i ≈ 1.9 ms mniej
w drugiej (nadal powyżej budżetu). Górna granica ≈ −0.5 do −0.9 klatki
klasy aplikacji na wejście (≈ −11% do −20% względem slice 2). Może nie
domknąć celu −30%.

**Ryzyka:**
- Nieaktualne wartości w celach, które dziś czytają `graph.chrome.*` przy
  budowaniu grafu: padding shellu, `importPdfEnabled`, numer ponownego
  wyboru zakładki Folders. Każdy odczyt musi przejść do treści celu.
- Obszar nawigacji: każdy cel (Welcome, lista, Detail, post-scan,
  ustawienia, paywall) musi dalej dostawać aktualne callbacki shellu.
- Rekompozycja shellu z innych powodów (skan, App Lock, zaznaczanie) nie
  może zgubić aktualizacji celu.

**Sprawdzenie:**
1. Test instrumentacyjny: rekompozycja shellu bez zmiany wartości nie
   wykonuje ponownie treści celu listy (probe montowania/kompozycji jak
   w slice 2); zmiana paddingu, `importPdfEnabled` lub numeru ponownego
   wyboru dociera do celu. Dowód mutacyjny.
2. Przed pełną serią: jeden blok ze śledzeniem kompozycji na buildzie
   z poprawką — elementy lazy Home i lambdy `DocumentsScreenScaffold`
   nie występują w dwóch pierwszych klatkach.
3. Pełny gate Kotlin, `:feature:document` i `:app` androidTest, device QA
   (zakładki, zaznaczanie, skan/import, App Lock, Back z Detail).
4. Seria A/B jak w sekcji 7/8: A = slice 2, B = poprawka, kryteria
   z sekcji 4 bez zmian.

**Pominięte jako kandydaci:** `FLAG_SECURE` (≈ 2 ms, obszar chroniony);
tworzenie ViewModeli Detail i `rememberDetailLayoutMetrics` w drugiej
klatce (≈ 1.6 ms śledzone, mniejsze niż koszt listy); oczekiwanie na CPU
(≈ 1.6 ms w klatce tapu, bez wpływu kodu aplikacji).

## 10. Stabilna lista źródłowa i graf nawigacji — 2026-10-08

**Decyzja Rafaela 2026-10-08:** osobny slice stabilizacji buildera grafu
i parametrów destynacji, z zachowaniem aktualnych wartości i callbacków;
najpierw krótki profil, potem gate'y, device QA i A/B względem slice 2.
Kryteria końcowe bez zmian. Branch `codex/detail-entry-stable-nav-graph`
(od `df2fa75e`).

### Implementacja i granice

Kod `40a4c2da`, test `bbbc625d`.

- **Przyczyna główna** (korekta sekcji 9): domyślne lambdy `= {}`
  w `DocumentsRouteChrome`/`DocumentsRouteNavigation`
  (`:feature:document`, `DocumentsRouteBinding.kt`) zastąpione wspólnymi
  instancjami. Zmiana poza zatwierdzonym `app/.../navigation`, ale
  u właściciela klas; zachowanie bez zmian.
- **Graf:** `AppNavGraphHost` buduje graf raz na `graph`/`destinations`.
  `rememberAppNavShellInputs` przekazuje wartości shellu przez stan
  (getter `@Composable`, więc odczyt przy budowaniu grafu się nie
  kompiluje), a callbacki jako stabilne forwardery do najnowszej lambdy
  shellu. Każdy cel czyta `graph.chrome` w swojej treści.
- Bez zmian: trasy, argumenty, przejścia 220/120 ms, kolejność Back,
  Detail, lista i jej ViewModel. `FLAG_SECURE`, ViewModele Detail
  i `rememberDetailLayoutMetrics` poza zakresem.

### Profil przed gate'ami

Jeden blok 25 wejść ze śledzeniem kompozycji
(`probe-20261008/block4`, czasy zawyżone o ≈ 13%): `DocumentsRoute`,
`DocumentsScreen` i karty Home znikają z obu pierwszych klatek. Średnia
klatka tapu 16.8 → 10.6 ms, druga 16.5 → 15.0 ms (dominuje komponowanie
Detail, NavHost ≈ 4.4 ms). Sam stabilny graf (bez poprawki lambd) dał
≈ 0.6 ms, a karty dalej się komponowały.

### Testy i dowód mutacyjny

- `DocumentsRouteParamsEqualityInstrumentedTest` (`:feature:document`,
  2 testy): oba obiekty parametrów są równe przy dwóch konstrukcjach
  z wartościami domyślnymi. Musi działać na urządzeniu — na JVM lambda
  bezstanowa jest jedną instancją. Mutacja `= {}` → 2/2 FAIL.
- `AppNavGraphHostInstrumentedTest` (`:app`, 4 testy, uruchamiany przez
  `am instrument`, bez `connectedAndroidTest`): rekompozycja shellu
  z nowymi lambdami nie przebudowuje grafu ani nie komponuje celu;
  rekompozycja samego hosta zachowuje graf; zmiana paddingu,
  `importPdfEnabled` i numeru ponownego wyboru Folders dociera do celu;
  16 callbacków trafia do najnowszej lambdy. 4/4 PASS.
- Mutacje (każda czerwona, kod przywrócony z commita): B jeden callback
  chrome bez forwardera → `destination compositions 1 vs 4`; C forwarder
  z pierwszą lambdą → `scan-0`; D chrome czytany raz → padding 56 zamiast
  72; E wejścia shellu bez `remember` → `graph builds 1 vs 4` (3 testy);
  A' builder bez `remember` i z `@DontMemoize` → `graph builds 1 vs 4`
  w teście hosta. Pierwotna mutacja A (sam brak `remember`) przeżyła:
  strong skipping memoizuje lambdę buildera, więc nie była zmianą
  zachowania; stąd test rekompozycji hosta.

### Gate'y, testy urządzenia i device QA

- `codex_check.ps1 -Mode kotlin` i `-Mode ui` (lint) na `bbbc625d`:
  **PASS**; `git diff --check` czysty.
- `:feature:document:connectedDebugAndroidTest` na A065: pierwszy bieg
  299/305 — 6 przypadków w `DetailOcrCoverageNoticeInstrumentedTest`
  i `DetailOcrPanelActionsInstrumentedTest` z `No compose hierarchies
  found` (brak hierarchii Activity, nie asercja; przyczyna przerwania
  niepotwierdzona). Powtórka obu klas 48/48, ponowny pełny bieg
  **305/305 PASS**, ekran wybudzony, bez zmian rotacji.
- Device QA na A065 (debug i release z poprawką, dane zachowane):
  **PASS** — wejście i Back (strzałka, systemowy, predictive anulowany,
  szybkie tap → Back → tap), zakładki Start/Folders/Favorites/Reminders,
  ponowny wybór Folders, padding na dole list i Settings, zaznaczanie,
  wyszukiwanie chowające nawigację, menu karty ze scrimem, skaner
  i picker importu (anulowane), App Lock, landscape. Bufor crash pusty.
  Home pusty i przegląd po skanie nie były sprawdzane.
- Obserwacje sprawdzone na buildzie slice 2 (`44dd9964…`), **takie same
  przed poprawką** — osobne zadania: (1) przy wejściu do Detail bottom
  nav znika natychmiast, a lista pod wjeżdżającym Detail odsłania kartę
  spod nawigacji; (2) krótkie mrugnięcie całego ekranu po anulowaniu
  skanera; (3) lekkie drgnięcie na początku wejścia — na oko release
  slice 2 i release poprawki bez różnicy. Debug wygląda gorzej niż
  release; ocena wzrokowa tylko na release.

### Przeplatana seria slice 2 / poprawka — wynik

13:14–14:01, A065, A = slice 2 (`44dd9964…`), B = poprawka
(`c38d7d38…`, z `bbbc625d`), 6 rund × 25, kolejność AB, BA, BA, AB, AB,
BA. **Nowy fixture F5:** Home ma 4 karty, żadna nie jest równa
referencji F4 (biblioteka zmieniła się po serii `20261007-s2`); wyników
nie łączymy z wcześniejszymi seriami. Wi‑Fi wyłączone, USB, bateria
52–55%, 30–32 °C, Thermal 0, 120 Hz (budżet 11.666667 ms we wszystkich
śladach). 12/12 bloków PASS przy pierwszej próbie, 0 alertów
powiadomień, 300 śladów. Jeden ślad (`r5-navgraph`, iter 18) bez
informacji o odświeżaniu i z błędami parsowania systrace; analiza
wrażliwości bez niego nie zmienia żadnego wniosku (`sensitivity.py`).
Po serii przywrócono debug z poprawką, pierwsza instalacja bez zmian.
Narzędzia: `analyze_interleaved.py 20261008-s3`,
`interleaved-20261008-s3/cadence_criteria.py`, `present_cadence.py`,
`ready_times.py`, `sensitivity.py` (lokalne, ignorowane).

| Kryterium (poprawka − slice 2) | Slice 2 | Różnica [95% CI] | Wynik |
|---|---:|---:|---|
| Klasa aplikacji, na wejście | 4.053 | −0.213 (−5.3%) [−0.413, −0.013] | PASS (górna granica −0.3%) |
| Wyświetlone klatki, 130–230 ms | 9.807 | +0.413 (+4.2%) [+0.200, +0.633] | PASS (dolna granica nadal +2.0%) |
| Najdłuższa przerwa, 130–230 ms | 12.944 ms | −0.462 (−3.6%) [−1.036, +0.122] | PASS (+0.9%) |
| Przerwy > 1.5 vsync, 350 ms | 1.587 | −0.040 (−2.5%) [−0.187, +0.107] | **nie wykazano** (górna granica +6.7% > +5%; bez śladu iter 18: +5.3%) |
| Miniatura p50 / p95 od `ACTION_UP` | 36.8 / 50.1 ms | −5.2 / −10.1 ms | PASS |
| Pierwszy render strony p50 / p95 | 66.9 / 81.9 ms | −3.6 / −6.6 ms | PASS |
| Page-ready p50 / p95 | 85.1 / 102.1 ms | −5.7 / −10.0 ms | PASS |
| Mediana max `measureAndLayout` | 8.870 ms | 9.202 ms (+3.7%) | informacyjnie |
| Surowy licznik (informacyjnie) | 7.153 | +0.100 (+1.4%) [−0.180, +0.387] | — |

Skład spóźnionych klatek na wejście: `AlreadyDrawn` 4.41 → 4.47, bufor
+ główny wątek po deadline 1.63 → 1.53, bufor + główny wątek przed
deadline 1.11 → 1.25, `App Deadline Missed` 1.13 → 1.12 (wszystkie CI
obejmują zero). W całym oknie 350 ms wyświetlonych klatek +0.43
[+0.18, +0.69], najdłuższa przerwa −2.3 ms [−4.1, −0.6].

Interpretacja: poprawka zmniejsza klasę aplikacji o 5.3% (CI poniżej
zera), wyświetla więcej klatek w oknie 130–230 ms i skraca miniaturę
oraz page-ready o 5–10 ms. Przerwy > 1.5 vsync mają estymatę ujemną
(−2.5%), ale przedział jest szerszy niż tolerancja (połowa szerokości
≈ 0.15 przerwy, ≈ 9% baseline), więc brak regresji tego wskaźnika
**nie jest wykazany** — ta sama granica mocy co w slice 2. Najcięższy
layout rośnie o 3.7% (informacyjnie). Cel −30% klasy aplikacji nadal
nieosiągnięty.

### Decyzja i zamknięcie — 2026-10-08

**Decyzja Rafaela 2026-10-08:** wynik „przerwy > 1.5 vsync w 350 ms”
zapisany jako **brak regresji niewykazany** (estymata −0.040 przerwy na
wejście, −2.5% baseline 1.587, 95% CI [−0.187, +0.107], górna granica
+6.7% > +5%), slice zamknięty bez dodatkowych rund. To osobna decyzja
dla tego slice'a, nie zmiana kryteriów: próg +5% i kryteria końcowe
(sekcja 4) obowiązują dalej.

**Slice „stabilna lista źródłowa i graf nawigacji”: Done.**

## 11. Slice 4 — końcowa weryfikacja i zamknięcie, 2026-10-08

Branch `codex/detail-entry-final-verification` (od `20be3ce2`). Bez zmian
kodu aplikacji; od baseline `38b57066` do HEAD nie zmienił się żaden plik
w `data/`, więc podmiana APK przez `install -r` nie migruje bazy.

### Łączny wynik: baseline kontra stan końcowy

Seria przeplatana `interleaved-final-20261008`, 16:48–18:31, A065, fixture
F5 (po serii zrzut Home równy zrzutowi sprzed serii `20261008-s3`).
A = baseline slice 0 (`7cb94af6…`, kod `38b57066`), B = stan końcowy
(`c38d7d38…`, kod `bbbc625d`), 6 rund × 25, kolejność AB, BA, BA, AB,
AB, BA; 12/12 bloków PASS, 300 śladów, 120 Hz (budżet 11.666667 ms).

Przebieg i odstępstwa od procedury (zapisane w `series-notes.txt`):
- Unieważnione i powtórzone bloki: 3 × strażnik powiadomień, 1 ×
  strażnik temperatury (34 °C po trzech blokach przy baterii 35–36%).
  Źródło powiadomień: aplikacja planera podróży co 10 minut (:x3:05),
  także w trybie samolotowym; Rafael wyłączył je w trakcie serii.
- Od r2-baseline tryb samolotowy (wcześniej tylko Wi‑Fi wyłączone);
  od wznowienia przed każdym blokiem chłodzenie do ≤ 32 °C (strażnik bez
  zmian, > 33 °C) i start bloku tylko 0–340 s po pełnej minucie :x3:05.
  Oba warianty mają bloki w obu warunkach.
- 10 śladów (6 baseline, 4 final) bez informacji o odświeżaniu; analiza
  wrażliwości bez nich nie zmienia żadnego wniosku.

| Kryterium (stan końcowy − baseline) | Baseline | Różnica [95% CI] | Wynik |
|---|---:|---:|---|
| **Mediana max `measureAndLayout`** | 12.363 ms | 7.870 ms (**−36.3%**) | **cel −25% spełniony** |
| **Klasa aplikacji, na wejście** | 4.160 | −0.640 (**−15.4%**) [−0.840, −0.433] | poprawa istotna; **cel −30% nieosiągnięty** |
| Wyświetlone klatki, 130–230 ms | 9.947 | +0.620 (+6.2%) [+0.407, +0.840] | PASS |
| Najdłuższa przerwa, 130–230 ms | 13.200 ms | −0.538 (−4.1%) [−1.118, +0.039] | PASS (+0.3%) |
| Przerwy > 1.5 vsync, 350 ms | 1.693 | −0.040 (−2.4%) [−0.187, +0.107] | **nie wykazano** (górna granica +6.3%) |
| Miniatura p50 / p95 od `ACTION_UP` | 34.5 / 48.1 ms | −4.8 / −8.2 ms | PASS |
| Pierwszy render strony p50 / p95 | 65.3 / 82.2 ms | −9.0 / −12.0 ms | PASS |
| Page-ready p50 / p95 | 86.4 / 102.2 ms | −14.2 / −15.9 ms | PASS |
| Surowy licznik (informacyjnie) | 5.913 | −0.153 (−2.6%) [−0.467, +0.167] | — |

Skład spóźnionych klatek na wejście: `AlreadyDrawn` 3.46 → 3.21
[−0.467, −0.027], bufor + główny wątek po deadline 1.71 → 1.29
[−0.613, −0.227], bufor + główny wątek przed deadline 0.74 → 1.25
[+0.300, +0.727] (`Buffer Stuffing`: lżejsze klatki trafiają do pełnej
kolejki), `App Deadline Missed` 1.11 → 1.14 (n.s.). Bez śladów bez
informacji o odświeżaniu: klasa aplikacji −16.0% [górna −11.0%],
przerwy > 1.5 vsync −1.4% [górna +7.6%].

Interpretacja: praca spełnia cel layoutu i wyraźnie skraca drogę do
strony (page-ready −14 ms p50). Klasa aplikacji spada o 15%, połowę celu.
Pozostały koszt to druga klatka po tapie (komponowanie Detail,
sekcja 9). „Przerwy > 1.5 vsync” mają estymatę ujemną, ale przy tej
mocy pomiaru kryterium +5% nie daje się wykazać — tak samo jak w slice 2
i sekcji 10.

### Różne PDF, review i zamknięcie

- **Mały / duży PDF:** syntetyczne pliki przygotowane, serie **nie
  wykonane** — decyzja Rafaela 2026-10-08 (koszt pomiarów). **Brak
  miniatury** nie powstaje dla zdrowego PDF: `PendingScanThumbnailRenderer`
  zwraca `null` tylko po błędzie renderu; ścieżkę pokrywają testy
  instrumentacyjne z `thumbnailUri = null`. Pomiar na urządzeniu nie
  dotyczy.
- **Niezależny review** całego zakresu (`main...HEAD`, tylko odczyt):
  6 znalezisk, żadne nie zmienia zachowania. Najważniejsze: pozostałe
  domyślne `= {}` w klasach parametrów Compose (np. karta przypomnień),
  brak automatycznej kontroli tej reguły, ręcznie wypisane forwardery
  w `rememberAppNavShellInputs`. Decyzja o follow-upie należy do Rafaela.
- **Proces na przyszłość (decyzja Rafaela 2026-10-08):** zapisany
  w `BeamDocs_Development_Rules.md`, Verification Map.

**Slice 4: Done. Plan zamknięty** z wynikiem: cel layoutu spełniony,
cel klasy aplikacji osiągnięty w połowie (−15.4%), brak regresji czasu
miniatury i page-ready (poprawa), „przerwy > 1.5 vsync” niewykazane.
