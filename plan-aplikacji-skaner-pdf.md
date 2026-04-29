# Plan aplikacji mobilnej: prosty skaner dokumentów do PDF

## Cel produktu
Aplikacja ma umożliwiać bardzo szybkie zeskanowanie dokumentu, zapisanie go jako PDF i natychmiastowe udostępnienie go dalej przez systemowy Android Sharesheet, np. do maila, WhatsAppa, Drive lub innych zainstalowanych aplikacji.[cite:68][cite:116] Największą wartością produktu ma być prostota, mała liczba kroków i brak zbędnych funkcji na starcie, bo użytkownicy aplikacji skanujących najbardziej cenią szybkość, czytelność dokumentu, wygodny eksport i prosty przepływ pracy.[cite:48][cite:47][cite:90]

## Założenie MVP
Wersja MVP powinna być bardzo mała: skan dokumentu, podgląd, zapis PDF, lista dokumentów i udostępnianie gotowego pliku.[cite:48][cite:90] Funkcje bardziej rozbudowane, takie jak OCR, chmura, AI klasyfikacja, pełnotekstowe wyszukiwanie lub zaawansowana organizacja dokumentów, powinny zostać odłożone na kolejne iteracje, ponieważ nie są konieczne do sprawdzenia użyteczności produktu.[cite:48][cite:102][cite:91]

## Użytkownik docelowy
Na start aplikacja powinna być skierowana do zwykłego użytkownika, który chce skanować paragony, faktury, dokumenty prywatne, notatki i pojedyncze kartki do prostego archiwum lub szybkiego wysłania dalej.[cite:79][cite:85][cite:93] Taki scenariusz jest częsty i dobrze pasuje do lekkiego produktu typu utility, który nie wymaga konta, chmury ani złożonego wdrożenia.[cite:47][cite:100]

## Zakres funkcji

### MUST — MVP 1.0
| Obszar | Funkcja | Uzasadnienie |
|---|---|---|
| Skanowanie | Uruchomienie skanera dokumentów z użyciem ML Kit | ML Kit oferuje gotowy scanner flow dla Androida i upraszcza wdrożenie skanowania dokumentów.[cite:68][cite:65] |
| Obróbka | Auto-detekcja dokumentu, crop, korekcja perspektywy, podstawowe ulepszenie obrazu | To są podstawowe oczekiwania użytkowników skanerów dokumentów.[cite:90][cite:91] |
| Format | Zapis wyniku do PDF | PDF jest podstawowym formatem w tego typu aplikacjach.[cite:79][cite:94] |
| Zarządzanie | Lista zapisanych dokumentów | Użytkownik musi mieć prosty dostęp do wcześniejszych skanów.[cite:79][cite:99] |
| Akcje | Podgląd dokumentu | Pozwala szybko sprawdzić wynik przed dalszą akcją.[cite:79][cite:100] |
| Akcje | Rename dokumentu | To jedna z podstawowych operacji zarządzania plikami.[cite:79] |
| Akcje | Delete dokumentu | Podstawowa kontrola nad lokalnym archiwum.[cite:79] |
| Udostępnianie | Share PDF przez Android Sharesheet | To natywny i rekomendowany sposób wysyłania dokumentu do emaila, WhatsAppa i innych aplikacji.[cite:116][cite:118] |
| Przechowywanie | Lokalny zapis PDF bez logowania | Upraszcza MVP i wspiera prywatność oraz szybkość wdrożenia.[cite:100][cite:91] |
| UX | Auto-name pliku przy zapisie | Domyślna nazwa przyspiesza flow i zmniejsza liczbę decyzji po stronie użytkownika.[cite:95][cite:147] |

### SHOULD — po MVP
- Wielostronicowy PDF, czyli łączenie kilku skanów w jeden dokument.[cite:48][cite:98]
- Zmiana kolejności stron przed zapisaniem dokumentu.[cite:79][cite:98]
- Wyszukiwanie po nazwie dokumentu.[cite:79]
- Eksport do JPG oprócz PDF.[cite:79][cite:94]
- Proste ustawienia, np. domyślny filtr obrazu lub sposób nazewnictwa.[cite:95]

### LATER — V2 / premium
- OCR i searchable PDF.[cite:48][cite:102]
- AI klasyfikacja dokumentów, np. paragon, faktura, notatka, ID.[cite:91]
- Chmura i synchronizacja z Google Drive, Dropbox lub OneDrive.[cite:48][cite:79]
- Hasło lub szyfrowanie dokumentów.[cite:48][cite:91]
- Tagi, foldery, inteligentne archiwum i pełnotekstowe wyszukiwanie.[cite:79][cite:102]
- Eksport do Word, TXT lub innych formatów.[cite:48]

## Główny flow użytkownika
1. Użytkownik otwiera aplikację i widzi listę zapisanych dokumentów oraz główny przycisk „Skanuj”.[cite:79]
2. Po kliknięciu uruchamia się scanner flow oparty o ML Kit.[cite:68]
3. Użytkownik skanuje dokument, a system wykonuje auto-crop i poprawę obrazu.[cite:68][cite:90]
4. Użytkownik widzi podgląd wyniku i może go zapisać jako PDF.[cite:79][cite:100]
5. Podczas zapisu aplikacja nadaje domyślną nazwę pliku, np. `Scan_YYYY-MM-DD_HH-mm.pdf`, z opcją ręcznej zmiany nazwy.[cite:95][cite:147]
6. Po zapisaniu użytkownik może udostępnić dokument przez Android Sharesheet albo wrócić do listy dokumentów.[cite:116][cite:120]

## Ekrany frontendowe

### Documents / Home Screen
To główny ekran aplikacji i jednocześnie lista dokumentów zapisanych lokalnie.[cite:79] Powinien zawierać przycisk „Skanuj”, listę dokumentów, podstawowe informacje o pliku oraz szybkie wejście do podglądu dokumentu.[cite:79][cite:99]

**Elementy ekranu:**
- Top app bar z nazwą aplikacji.
- Floating Action Button lub duży CTA „Skanuj dokument”.
- Lista dokumentów z nazwą, datą utworzenia i ewentualnie liczbą stron.
- Empty state: brak dokumentów + przycisk „Skanuj pierwszy dokument”.
- Tap na element listy otwiera szczegóły dokumentu.

### Scan Flow
Sam ekran kamery nie musi być tworzony od zera, bo ML Kit dostarcza gotowy flow skanowania dokumentów.[cite:68][cite:65] Po stronie aplikacji trzeba przygotować uruchomienie skanera i odebranie wyniku zwróconego do aplikacji.[cite:68]

**Co musi obsłużyć frontend:**
- Start skanera.
- Loader lub stan oczekiwania.
- Obsługa sukcesu, anulowania i błędu.
- Przekazanie wyniku do warstwy zapisu.

### Document Preview / Details Screen
To ekran po zapisie albo po wejściu z listy dokumentów.[cite:79][cite:100] Powinien pokazywać podgląd dokumentu i najważniejsze akcje użytkownika.[cite:79]

**Elementy ekranu:**
- Nazwa dokumentu.
- Data utworzenia.
- Podgląd pierwszej strony lub podgląd PDF.
- Akcje: Zmień nazwę, Udostępnij, Usuń.
- Przyciski drugorzędne lub menu overflow dla mniej ważnych akcji.

### Dialog Rename
To prosty dialog z polem tekstowym i walidacją nazwy pliku. Taka operacja jest ważna, bo użytkownicy często chcą szybko nazwać dokument przed wysłaniem go dalej.[cite:79][cite:95]

### Empty, Loading i Error states
Aplikacja powinna mieć dopracowane stany puste i błędy, bo utility app jest oceniana przez użytkownika głównie przez płynność i brak frustracji.[cite:95][cite:96] Trzeba przewidzieć brak dokumentów, anulowanie skanu, brak możliwości zapisu pliku i błędy udostępniania.[cite:96]

## Architektura frontend
Dla tej aplikacji najbardziej sensowne będzie lekkie podejście: Jetpack Compose + MVVM + StateFlow + Repository, bez ciężkiej, pełnej Clean Architecture na start.[cite:69][cite:81] Taka architektura zachowuje porządek, ale nie spowalnia developmentu prostego MVP.[cite:69][cite:78]

### Stos frontendowy
- Jetpack Compose do UI.[cite:69]
- ViewModel do logiki prezentacji i obsługi stanów ekranu.[cite:69]
- StateFlow do reprezentacji stanu UI.[cite:69]
- Navigation Compose do nawigacji między ekranami.
- Hilt do dependency injection.[cite:81]
- Coroutines do zadań asynchronicznych.

### Zasada: zero hardkodowanych kolorów w ekranach
Wszystkie kolory muszą pochodzić wyłącznie z `MaterialTheme.colorScheme.*` lub z tokenów zdefiniowanych w `ScannerAppTheme`. Zakaz używania literałów `Color(0xFF...)` poza plikiem `Color.kt`.

Dozwolone:
- `MaterialTheme.colorScheme.primary`
- `MaterialTheme.colorScheme.error`
- `MaterialTheme.colorScheme.surface`
- `MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)` – modyfikacja alpha na tokenie jest ok

Zabronione:
- `Color(0xFF3D369C)` bezpośrednio w Composable
- `Color.Red`, `Color.Blue`, `Color.Gray` – generyczne stałe Compose
- Jakikolwiek hex poza `Color.kt`

Dzięki temu Dark Mode, zmiany palety i przyszłe redesigny nie wymagają grzebania w każdym ekranie z osobna.

### Proponowana struktura pakietów
```text
com.example.scannerapp
├── core
│   ├── common
│   ├── ui
│   ├── file
│   ├── navigation
│   ├── analytics
│   └── errors
├── scanner
│   ├── data
│   ├── ui
│   └── scannerapi
├── documents
│   ├── data
│   ├── domain
│   └── ui
└── share
    └── data
```

### ViewModel-e
- `DocumentsViewModel` — pobiera listę dokumentów, obsługuje usuwanie i przejście do szczegółów.
- `ScanViewModel` — koordynuje start skanera, odbiera wynik i zapisuje dokument.
- `DocumentDetailViewModel` — obsługuje rename, share i delete dla pojedynczego dokumentu.

### UiState
Każdy ekran powinien mieć własny `UiState`, np. `DocumentsUiState`, `ScanUiState`, `DocumentDetailUiState`, aby uniknąć logiki rozsypanej po Composable’ach. Takie podejście dobrze działa przy Compose i MVVM, bo stan jest czytelny, testowalny i łatwy do odtworzenia.[cite:69][cite:78]

## Architektura backendowa
W tej aplikacji „backend” nie oznacza serwera, tylko lokalną warstwę danych i integracji systemowych. W MVP najlepiej zbudować backend lokalny, bez kont, bez API i bez chmury, bo najważniejsze jest szybkie dowiezienie podstawowego use case’u.[cite:100][cite:91]

### Składniki backendu lokalnego
- `DocumentsRepository` jako centralny punkt dostępu do dokumentów.
- `DocumentsDao` w Room do metadanych dokumentów.
- `PdfFileManager` do zapisu i odczytu plików PDF w storage aplikacji.
- `ScannerClient` jako wrapper na ML Kit Document Scanner.[cite:68]
- `ShareManager` do tworzenia `Intent.ACTION_SEND` dla PDF.[cite:116]
- `AnalyticsTracker` do eventów produktowych.[cite:182]
- `ErrorTracker` do błędów fatalnych i non-fatal.[cite:177][cite:180]

### Model danych
Przykładowy model encji:

```kotlin
data class DocumentItem(
    val id: Long,
    val fileName: String,
    val fileUri: String,
    val createdAt: Long,
    val pageCount: Int
)
```

Przykładowa encja Room:

```kotlin
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileUri: String,
    val createdAt: Long,
    val pageCount: Int
)
```

### Odpowiedzialności repository
`DocumentsRepository` powinno odpowiadać za:
- pobieranie listy dokumentów,
- zapis nowego dokumentu po zakończeniu skanu,
- zmianę nazwy dokumentu,
- usuwanie wpisu z bazy oraz fizycznego pliku,
- pobranie pojedynczego dokumentu do podglądu lub udostępnienia.

To pozwala utrzymać `ViewModel` cienki i zapobiega wrzucaniu logiki plików bezpośrednio do UI.[cite:69][cite:78]

## Udostępnianie dokumentów
Android zaleca używanie sharesheet do wysyłania treści do innych aplikacji, a dla plików należy stosować `content URI` i bezpieczne udostępnianie przez `FileProvider`.[cite:116][cite:118] W praktyce należy zbudować jedną centralną funkcję `sharePdf(document)` tworzącą `Intent.ACTION_SEND`, ustawiającą MIME type `application/pdf`, `EXTRA_STREAM` oraz `FLAG_GRANT_READ_URI_PERMISSION`.[cite:116][cite:124]

### Założenie UX dla share
Po zapisaniu dokumentu użytkownik powinien widzieć dwie główne ścieżki:
- `Udostępnij`
- `Zapisz i wróć`

To dobrze odpowiada realnemu zachowaniu użytkowników, którzy często skanują dokument tylko po to, by od razu wysłać go do maila, WhatsAppa lub innej aplikacji.[cite:79][cite:92]

## Szczegóły techniczne implementacji

### ML Kit
ML Kit Document Scanner udostępnia gotowy scanner flow i wykonuje m.in. przechwytywanie dokumentu, wykrywanie krawędzi, crop, filtry, obrót oraz poprawę jakości skanu.[cite:68][cite:65] Dzięki temu aplikacja nie musi budować własnego, ciężkiego pipeline’u kamery i przetwarzania obrazu, co znacznie upraszcza development MVP.[cite:68][cite:73]

### Przechowywanie plików
Pliki PDF powinny być zapisywane lokalnie w app-specific storage, a w bazie należy przechowywać jedynie metadane i referencję do pliku. Takie podejście upraszcza zarządzanie dokumentami i nie wymaga backendu serwerowego na starcie.[cite:100][cite:91]

### Room
Room powinien przechowywać metadane potrzebne do wyświetlenia listy dokumentów i wykonania podstawowych akcji, np. nazwę pliku, URI, datę utworzenia i liczbę stron. To w zupełności wystarcza dla MVP utility app.[cite:79][cite:99]

## Plan wdrożenia etapami

### Etap 1 — fundament projektu
- Utworzenie projektu Android.
- Konfiguracja Compose, Hilt, Room i Coroutines.
- Konfiguracja Firebase Analytics i Crashlytics.[cite:182][cite:177]
- Przygotowanie struktury pakietów i nawigacji.

### Etap 2 — skanowanie
- Integracja z ML Kit Document Scanner.[cite:68]
- Obsługa startu, wyniku, anulowania i błędu.
- Generowanie `flow_id` przy starcie skanu.[cite:188][cite:194]
- Zapis wyniku jako PDF.

### Etap 3 — lista dokumentów
- Room + DAO + Repository.
- Lista dokumentów na ekranie głównym.
- Empty state i loading state.
- Domyślne auto-name przy zapisie.[cite:95][cite:147]

### Etap 4 — szczegóły dokumentu
- Podgląd dokumentu.
- Rename.
- Delete.
- Share przez Android Sharesheet.[cite:116][cite:118]
- Eventy analytics i logowanie błędów dla głównych akcji.[cite:182][cite:177]

### Etap 5 — polishing
- Obsługa edge case’ów.
- Uporządkowanie stanów UI.
- Testy manualne flow skanuj → zapisz → udostępnij.
- Weryfikacja KPI i poprawności eventów.
- Ikona, nazwa, prosty onboarding lub tooltipy tylko jeśli potrzebne.

## Testy
Najważniejsze testy dla MVP powinny obejmować:
- zapis jednego dokumentu,
- zmianę nazwy,
- usunięcie dokumentu,
- udostępnienie PDF przez Gmaila lub WhatsAppa,
- poprawne zachowanie po anulowaniu skanowania,
- poprawne odświeżenie listy po powrocie do ekranu głównego,
- poprawne logowanie eventów `scan_started`, `pdf_saved`, `share_clicked`, `share_failed`,
- poprawne raportowanie błędów non-fatal do Crashlytics.[cite:177][cite:182]

W tego typu produkcie kluczowe są testy end-to-end głównego flow użytkownika, bo nawet drobne opóźnienia lub błędy w zapisie i udostępnianiu mocno obniżają użyteczność aplikacji.[cite:95][cite:96]

## Co świadomie wyciąć z pierwszej wersji
Z pierwszej wersji należy świadomie wyciąć wszystkie funkcje, które nie wspierają bezpośrednio głównego flow „zeskanuj, zapisz, wyślij”. Dotyczy to OCR, chmury, AI klasyfikacji, kont użytkownika, zaawansowanych ustawień, tagowania, folderów i dodatkowych formatów eksportu.[cite:48][cite:91][cite:102]

## Proponowana definicja produktu
Najprościej opisać ten produkt tak: lokalny, szybki i prosty skaner dokumentów do PDF na Androida, z natywnym udostępnianiem dokumentów przez Android Sharesheet do maila, WhatsAppa i innych aplikacji.[cite:116][cite:120]

## Metryki sukcesu MVP
MVP powinno być oceniane nie tylko przez to, czy działa technicznie, ale przez to, czy dostarcza wartość szybko i bez frustracji. Dla aplikacji skanującej najważniejsze są szybkość wejścia do akcji, czas dostarczenia gotowego PDF i stabilność działania, bo to one realnie decydują o przewadze nad większymi aplikacjami.[cite:141][cite:149][cite:95]

### Proponowane KPI
- **Time to scan start** — czas od otwarcia aplikacji do uruchomienia skanera; cel: poniżej 2 sekund.[cite:149]
- **Time to PDF ready** — czas od zakończenia skanu do zapisanego PDF; cel: poniżej 5–7 sekund.[cite:95][cite:149]
- **Activation rate** — procent użytkowników, którzy po wejściu do aplikacji zapisali pierwszy PDF; to główna metryka dojścia do wartości produktu.[cite:141][cite:142]
- **Share rate** — procent zapisanych dokumentów, które zostały udostępnione dalej przez systemowy sharesheet; ta metryka pokazuje, czy aplikacja dobrze wspiera główny use case „zeskanuj i wyślij”.[cite:141][cite:148]
- **Crash-free users / sessions** — monitorowanie stabilności przez Firebase Crashlytics; celem powinien być poziom bardzo bliski 100%.[cite:146][cite:151]
- **Save/share failure count** — liczba błędów przy zapisie PDF oraz udostępnianiu dokumentu.[cite:149][cite:153]
- **ANR / hangs** — monitorowanie zawieszeń przy skanowaniu, zapisie i udostępnianiu.[cite:149][cite:153]

### Definicja sukcesu MVP
Za sukces MVP należy uznać sytuację, w której użytkownik jest w stanie wejść do aplikacji, szybko wykonać pierwszy skan, bezproblemowo zapisać PDF i w razie potrzeby od razu go udostępnić. To oznacza, że kluczową metryką produktu nie jest liczba ekranów czy liczba funkcji, ale skuteczność głównego flow użytkownika.[cite:141][cite:145]

## Decyzje UX

### Auto-name pliku
Domyślne automatyczne nazewnictwo pliku powinno być włączone od początku, ponieważ zmniejsza liczbę decyzji po stronie użytkownika i przyspiesza zapis dokumentu. W praktyce dobrym formatem startowym będzie na przykład `Scan_2026-04-28_14-32.pdf`, z opcją ręcznej zmiany nazwy tylko wtedy, gdy użytkownik tego potrzebuje.[cite:95][cite:147]

### Priorytet UX nad liczbą funkcji
Produkt powinien wygrywać nie liczbą funkcji, ale czasem wykonania zadania, małą liczbą kliknięć i niskim poziomem frustracji. W tej kategorii aplikacji prostszy i szybszy flow może być większą przewagą konkurencyjną niż bardziej rozbudowany zestaw opcji.[cite:48][cite:95][cite:149]

## Edge cases i recovery flow
Stabilność aplikacji będzie zależała nie tylko od poprawnego happy path, ale również od tego, jak zachowa się produkt przy anulowaniu skanu, błędach ML Kit, błędach zapisu i problemach z udostępnianiem plików. Dobre praktyki mobilnego error handling zakładają, że użytkownik nie może zostać w ślepym zaułku i zawsze powinien dostać prostą drogę odzyskania kontroli, np. powrót, retry lub czytelny komunikat.[cite:154][cite:155][cite:167]

### Kluczowe scenariusze brzegowe
- **Scan cancelled** — użytkownik anuluje skan; aplikacja wraca do ekranu głównego bez żadnych side effects, bez zapisywania pustego dokumentu i bez tworzenia rekordu w bazie.[cite:154][cite:159]
- **Scan error** — ML Kit lub powiązane komponenty zwracają błąd; aplikacja pokazuje prosty komunikat i akcję `Spróbuj ponownie`.[cite:162][cite:154]
- **Save error** — zapis PDF się nie powiedzie, np. z powodu problemu ze storage; aplikacja pokazuje błąd, pozwala ponowić próbę i nie tworzy uszkodzonego rekordu dokumentu.[cite:160][cite:154]
- **Share error** — systemowy share intent nie powiedzie się lub nie ma aplikacji zdolnej obsłużyć udostępniania; aplikacja pokazuje komunikat i pozwala wrócić do szczegółów dokumentu bez utraty pliku.[cite:154][cite:167]
- **Missing file** — rekord istnieje w bazie, ale plik został usunięty lub jest niedostępny; aplikacja pokazuje komunikat i umożliwia usunięcie martwego wpisu z listy.[cite:160][cite:167]
- **No storage space** — urządzenie nie ma wolnego miejsca; aplikacja powinna przerwać zapis, pokazać czytelny komunikat i nie pozostawić częściowo zapisanego pliku.[cite:160]
- **Configuration change / process recreation** — po zmianie orientacji lub odtworzeniu procesu stan ekranu nie powinien się rozsypać, dlatego logika stanu powinna pozostać w `ViewModel` i być odporna na rekreację UI.[cite:163][cite:160]

### Zasady obsługi błędów
- Komunikaty powinny być krótkie, zrozumiałe i nietechniczne.[cite:155][cite:158]
- Każdy błąd powinien prowadzić do konkretnej akcji: retry, dismiss, back albo cleanup.[cite:154][cite:167]
- Aplikacja nie powinna tworzyć „martwych” rekordów dokumentów po nieudanym zapisie.[cite:160][cite:163]
- Po błędzie użytkownik powinien wracać do przewidywalnego stanu aplikacji, najlepiej do Home albo do ekranu szczegółów dokumentu.[cite:154][cite:155]

### Przykładowe komunikaty UX
- `Nie udało się zakończyć skanowania. Spróbuj ponownie.`[cite:158]
- `Nie udało się zapisać dokumentu PDF.`[cite:154]
- `Nie znaleziono aplikacji do udostępnienia pliku.`[cite:167]
- `Plik dokumentu jest niedostępny.`[cite:160]

### Testy edge case'ów
Do planu testów należy dopisać sprawdzenie zachowania aplikacji w scenariuszach anulowania skanu, błędu skanera, błędu zapisu, usuniętego pliku, błędu sharesheet oraz braku miejsca w pamięci. W praktyce to właśnie takie sytuacje bardzo często decydują o tym, czy aplikacja jest odbierana jako stabilna i godna zaufania.[cite:154][cite:164]

## Monitoring i analytics hook
KPI powinny być spięte z realnymi danymi z aplikacji, dlatego plan produktu powinien zawierać warstwę monitoringu i analityki zdarzeń. Firebase Analytics pozwala logować własne eventy, a Firebase Crashlytics wspiera raportowanie błędów fatalnych i non-fatal oraz dodawanie własnych logów i kontekstu do raportów.[cite:182][cite:177][cite:180]

### Cele monitoringu
- mierzenie głównego flow użytkownika,
- pomiar czasu i punktów odpadu,
- wykrywanie niestabilności przy skanie, zapisie i udostępnianiu,
- powiązanie KPI z realnym zachowaniem użytkowników.[cite:175][cite:181]

### Minimalny zestaw eventów
- `scan_started`[cite:169]
- `scan_cancelled`[cite:169]
- `scan_completed`[cite:169]
- `pdf_save_started`[cite:182]
- `pdf_saved`[cite:182]
- `pdf_save_failed`[cite:177]
- `share_clicked`[cite:182]
- `share_completed`[cite:182]
- `share_failed`[cite:177]

### Error logging
Do Crashlytics powinny trafiać przynajmniej:
- błędy ML Kit,
- błędy zapisu PDF,
- błędy share intent,
- błędy typu missing file,
- wyjątki non-fatal związane z głównym flow aplikacji.[cite:177][cite:180]

### Mapowanie eventów do KPI
- `time to scan start` — mierzony od wejścia do aplikacji do `scan_started`.[cite:149][cite:182]
- `time to PDF ready` — mierzony od `scan_completed` do `pdf_saved`.[cite:149][cite:182]
- `activation rate` — liczony jako udział użytkowników, którzy osiągnęli `pdf_saved`.[cite:141][cite:142]
- `share rate` — liczony jako relacja `share_clicked` do `pdf_saved`.[cite:141][cite:148]
- `failure rate` — wyliczany na podstawie `pdf_save_failed`, `share_failed` oraz raportów Crashlytics.[cite:177][cite:180]

### Warstwa techniczna monitoringu
Dobrą praktyką będzie wydzielenie cienkiej warstwy technicznej, np. `AnalyticsTracker`, `ErrorTracker` lub `MonitoringFacade`, tak aby logika eventów nie była rozsypana po Composable'ach i ekranach. Dzięki temu nazwy eventów, parametry i logowanie błędów pozostają spójne i łatwe do rozwijania.[cite:175][cite:181]

## Event context
Same eventy i podstawowe parametry nie zawsze wystarczają do analizy pełnego przebiegu działania użytkownika, dlatego warto dodać wspólny kontekst dla zdarzeń. W praktyce najlepsze rozwiązanie to połączenie automatycznego kontekstu sesji z Firebase Analytics oraz własnego `flow_id` dla pojedynczego procesu skanowania.[cite:189][cite:190][cite:188]

### Session context
Firebase Analytics i tak automatycznie przypisuje zdarzenia do sesji aplikacji, dlatego w MVP nie ma potrzeby budowania własnego globalnego identyfikatora sesji na siłę. Taki automatyczny session context zwykle wystarcza do podstawowej analizy zachowania użytkownika.[cite:189][cite:190]

### Flow context
Własny `flow_id` powinien być generowany przy rozpoczęciu flow skanowania i dołączany do wszystkich kolejnych eventów związanych z tym samym przebiegiem. Dzięki temu można prześledzić pojedynczą ścieżkę użytkownika od rozpoczęcia skanu do zapisu PDF, udostępnienia albo błędu.[cite:188][cite:194]

### Eventy powiązane z flow_id
Ten sam `flow_id` powinien trafiać do:
- `scan_started`[cite:169]
- `scan_cancelled`[cite:169]
- `scan_completed`[cite:169]
- `pdf_save_started`[cite:182]
- `pdf_saved`[cite:182]
- `pdf_save_failed`[cite:177]
- `share_clicked`[cite:182]
- `share_completed`[cite:182]
- `share_failed`[cite:177]

### Zalecane parametry eventów
Poza `flow_id` warto przewidzieć jeszcze:
- `source_screen`,
- `page_count`,
- `error_type`,
- `result`,
- opcjonalnie `share_target`, jeśli można go wiarygodnie ustalić bez komplikowania logiki.[cite:173][cite:175]

### Zasady bezpieczeństwa danych
`flow_id` powinien być krótkotrwałym, technicznym identyfikatorem bez powiązania z użytkownikiem, adresem e-mail, numerem telefonu lub identyfikatorem urządzenia. Android zaleca ostrożność przy identyfikatorach i danych użytkownika, dlatego kontekst analityczny powinien być możliwie neutralny i nieidentyfikujący.[cite:191]

## Ostateczna rekomendacja
Najbardziej sensowna pierwsza wersja produktu to lokalny skaner dokumentów PDF na Androida z bardzo szybkim wejściem do skanu, automatycznym nazewnictwem pliku, natywnym udostępnianiem przez Android Sharesheet oraz lekką architekturą Compose + MVVM + Repository. Taki zakres odpowiada realnym oczekiwaniom użytkowników i minimalizuje ryzyko przeinżynierowania projektu.[cite:48][cite:68][cite:116][cite:69]

## Monetyzacja: Free + Pro
Najbardziej sensowny model monetyzacji dla tej aplikacji to freemium: darmowa wersja powinna dawać pełną podstawową wartość produktu, a wersja Pro powinna sprzedawać wygodę, rozszerzony workflow i brak reklam. Takie podejście dobrze pasuje do aplikacji utility, w których zbyt agresywny paywall lub reklamy w krytycznym flow szybko psują UX i retencję.[cite:217][cite:219][cite:229]

### Free
Wersja darmowa powinna zawierać:
- pełny podstawowy skan PDF,
- auto crop i podstawowe ulepszenie obrazu,
- zapis PDF,
- lista dokumentów,
- rename,
- delete,
- share przez Android Sharesheet,
- banner reklamowy na Home / Documents screen.[cite:214][cite:219][cite:242]

### Pro
Wersja Pro powinna zawierać:
- brak reklam,
- multi-page PDF,
- reorder pages,
- JPG export,
- później OCR jako mocniejszy feature premium.[cite:224][cite:212][cite:222]

### Strategia reklam
Reklamy w wersji Free powinny być lekkie i kontrolowane. Najbezpieczniejszym rozwiązaniem na start będzie banner umieszczony na ekranie Home, z dala od głównych przycisków i bez wchodzenia w konflikt z krytycznymi akcjami użytkownika. Utility app powinna unikać reklam przerywających podstawowy task użytkownika.[cite:242][cite:246][cite:235]

### Reklamy w krytycznym flow
W pierwszej wersji nie należy pokazywać reklam w trakcie:
- skanowania,
- podglądu i zapisu PDF,
- udostępniania dokumentu.

Taki układ chroni najważniejszy flow produktu: zeskanuj, zapisz, wyślij.[cite:229][cite:250]

### Interstitiale
Interstitial można rozważyć dopiero później i tylko po testach. Jeśli zostanie wdrożony, powinien pojawiać się bardzo rzadko, wyłącznie w naturalnym breakpoincie i nigdy przy pierwszym użyciu, w trakcie skanowania ani bezpośrednio przed share.[cite:227][cite:229][cite:231]

### Zasada produktowa
Serce produktu nie może być zablokowane ani reklamą, ani paywallem. Użytkownik w wersji Free musi być w stanie realnie zeskanować dokument, zapisać PDF i wysłać go dalej, a Pro powinno być dla niego ulepszeniem, a nie odblokowaniem podstawowej użyteczności.[cite:217][cite:226][cite:229]

## Lokalizacja (i18n)

### Strategia
Aplikacja obsługuje lokalizację przez standardowy system Android Resource Qualifiers.

- `values/strings.xml` – angielski (EN) jako domyślny fallback dla wszystkich nieobsługiwanych języków.
- `values-pl/strings.xml` – polski (PL) jako język priorytetowy na starcie.

### Zasada doboru języków
MVP startuje z EN + PL. Po premierze należy monitorować dane geograficzne z Firebase Analytics (kraj instalacji / country parametr w eventach). Jeśli pojawi się statystycznie istotny ruch z konkretnego kraju, dodać kolejny język jako osobny folder `values-XX/strings.xml`.

### Co podlega tłumaczeniu
- Wszystkie stringi widoczne dla użytkownika (etykiety, komunikaty, przyciski, dialogi, empty states, error messages).
- Content descriptions dla dostępności (TalkBack).

### Co NIE jest tłumaczone
- `file_provider_authority` – techniczny identyfikator, `translatable="false"`.
- Nazwy plików generowanych automatycznie (format `Scan_yyyy-MM-dd_HH-mm.pdf` jest neutralny językowo).
- Identyfikatory eventów analitycznych (zawsze EN, niezależnie od języka urządzenia).

### Kolejne języki (po MVP)
Do dodania na podstawie danych z Firebase Analytics – typowi kandydaci dla tej kategorii aplikacji utility: DE (Niemcy), UK (ukraiński), RU.
