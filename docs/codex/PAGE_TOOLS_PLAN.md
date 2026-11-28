# BeamDocs — plan narzędzi stron: trwały obrót, potem przycięcie

**Wersja:** 1.2 · **Data:** 23.10.2026, decyzje 26.11.2026, zakres R0 26.11.2026 · **Autor planu:** Claude dla Rafaela\
**Status:** PLAN, R0, R1 i R2 scalone (R0: dokumenty, sondy, pomiar na A065 i decyzje T1/T3 w sekcji 6 → R0 → Wyniki R0; R1: model układu i kodek payloadu v3; R2: zapis układu w rewizji); R4 (testy kopii zapasowej układu stron) scalone 27.11.2026 (#351, `44b6201b`); R3 podzielone na R3a/R3b/R3c (sekcja 6 → R3), R3a (pochodna baza edycji) scalone 27.11.2026 (#352, `827bcd03`), R3b (mapowanie K2 w edytorze, zdjęcie blokady R1) scalone 27.11.2026 (#355, `d8d7ee57`), R3c (komunikat o stronach bez OCR na numerach wyświetlanych) na `codex/page-tools-r3c`, czeka na PR i „scal”. Kod produkcyjny zmieniły R1, R2, R3a, R3b i R3c (domena, kodek, zapis rewizji, pochodna baza edycji, mapowanie w edytorze Fill, odczyt układu dla komunikatu OCR w Detail), stringi bez zmian; widoczna zmiana to tylko numery stron w komunikacie OCR (R3c). Kierunek (obrót przez `/Rotate`, przycięcie przez CropBox, model „niezmienny oryginał + aktualny wynik”) zgłosił Rafael 23.10.2026. **P1–P7 rozstrzygnięte 26.11.2026** (sekcja 4.1); żaden etap kodu nie rusza bez zgody na tabelę zakresu (sekcja 7). Miejsce w kolejności prac: `docs/codex/WORK_ORDER_PLAN.md` krok 1 (R0–R4, bez UI) i krok 3 (UI po Redesign B, razem ze zmianą kolejności stron).\
**Baza analizy:** `main` `c1bfd223` (#347). Fakty z sekcji 2 sprawdzone w kodzie 23.10.2026 (`16683576`) i ponownie 26.11.2026 (`c1bfd223`); przed każdym etapem sprawdzić je ponownie.\
**Miejsce w repo:** `docs/codex/PAGE_TOOLS_PLAN.md`, wpis w `docs/README.md` → Implementation Plans. Pozycja w Roadmapie: `BeamDocs_Roadmap.md` → Page tools.\
**Praca równoległa:** `docs/codex/FILL_SIGN_UX_POLISH_PLAN.md` (gałąź `codex/fill-sign-ux-polish`) — ten plan jej nie zmienia; kolizje plików w sekcji 8.

## 1. Problem i cel

Rafael zauważył na urządzeniu, że strony leżącej bokiem w zapisanym dokumencie nie da się trwale obrócić. Obrót i kadrowanie istnieją tylko w skanerze ML Kit, w trakcie skanowania. PDF zaimportowany albo dokument już zapisany nie ma żadnej drogi naprawy.

**Cel etapu 1:** użytkownik obraca wybraną stronę zapisanego dokumentu o 90° i zapisuje zmianę. Detail, miniatura, udostępnianie, druk, eksport, kopia A4 i kopia zapasowa pokazują stronę obróconą. Oryginał zostaje bajt w bajt. Treść strony nie jest rasteryzowana.

**Cel etapu 2 (warunkowy, P6):** przycięcie strony przez CropBox, bezstratne i odwracalne, bez przycinania rastra.

**Zmiana kolejności stron** jest w zakresie od decyzji z 26.11.2026 (sekcja 4.1: K1, P4-b): układ stron rewizji to permutacja stron źródła plus obroty, a UI obu narzędzi powstaje razem w kroku 3 `WORK_ORDER_PLAN.md`.

**Poza zakresem:** usuwanie, dzielenie i wyodrębnianie stron (pozostałe pozycje Page tools w Roadmapie); obrót o dowolny kąt; prostowanie perspektywy; wycinanie treści z pliku (redakcja); ponowny OCR; reguły Free/Pro; usunięcie trasy `pdfViewer/{id}`.

## 2. Stan obecny — sprawdzony w kodzie

Odświeżone 26.11.2026 na `c1bfd223`: wszystkie wiersze nadal prawdziwe, numery linii poprawione tam, gdzie kod się przesunął. Dwa wiersze na końcu są nowe (recenzja zakresu R0).

| Fakt | Dowód |
|---|---|
| Obrót i kadrowanie są tylko w skanerze ML Kit, w trybie pełnym | `core/scanner/.../ScannerOptionsFactory.kt:7` — `SCANNER_MODE_FULL`, wynik `RESULT_FORMAT_PDF`. W `feature/postscan` i `feature/scan` nie ma kodu obrotu strony (jedyne trafienie „rotat” w PostScan to komentarz o obrocie ekranu, `PostScanSmartLayout.kt:43`) |
| Import PDF i zapisany dokument nie mają drogi naprawy | Detail nie wysyła żadnego żądania obrotu; `rotationRequests` tworzy tylko `PdfViewerScreen.kt:109` |
| Obrót w przeglądarce jest tylko widokiem | `ZoomableDocumentTransformBox.rotateClockwise()` (`ui/document-contract/.../ZoomableDocumentTransformBox.kt:99`) zmienia lokalne `rotationDegrees`; przycisk w `PdfViewerScreen.kt:173-181` z etykietą `pdf_viewer_rotate_view` („Obróć widok” / „Ansicht drehen”) |
| `pdfViewer/{id}` jest nieosiągalne z UI z decyzji | `Routes.kt:18/31` istnieją (trasa zarejestrowana w `DocumentWorkspaceDestinations.kt:133`), ale nic nie wywołuje `Routes.pdfViewer(...)`; Project Memory → Document Detail: „reserved, UI-unreachable route by decision” (`DOCUMENT_OPEN_PERFORMANCE_PLAN.md` §10.1) |
| PDFBox jest w projekcie, tylko w `:data:signatures` | `gradle/libs.versions.toml:28` — `pdfboxAndroid = "2.0.27.0"`; jedyny `build.gradle.kts` z PDFBox: `data/signatures` |
| Fill and Sign trzyma niezmienne źródło + aktualny wynik tego samego dokumentu | `DocumentRevisionSigningRepository` renderuje zawsze ze źródła (`DocumentPdfPurpose.EDITOR`), publikuje przez `DocumentRevisionCommitter` (ten sam wiersz, `revision + 1`, odrzuca nieaktualny zapis, wycofuje stary wynik przez `ArtifactRetirement`, nigdy źródła) |
| Wybór źródło/aktualny ma jednego właściciela | `DocumentPdfSelector.usesSource()`: źródło dla `OCR`, `SMART`, `EDITOR`, `ORIGINAL_PREVIEW`, `ORIGINAL_SHARE`; aktualny dla `VIEW`, `SHARE`, `OPEN_EXTERNAL`, `PRINT`, `EXPORT`, `THUMBNAIL`, `A4_COPY`, `PLAIN_BACKUP` |
| Wiersz z aktualnym PDF musi mieć payload | `DocumentPdfSelector.validRevision()`: `currentPdfRef != null` wymaga `editingPayloadRef != null` |
| Payload elementów to kodek v2 związany ze źródłem | `EditableDocumentElementsCodec` (`VERSION = 2`) zapisuje `pageIndex`, `xPercent`, `yPercent`, `widthPercent`; dekodowanie wymaga zgodnego źródła, rewizji i liczby stron. Ten sam kodek czytają `BdbakRevisionEntries.kt:48` i `BdbakRestorePreparation.kt:179` |
| Pozycje elementów są w przestrzeni *widocznej* strony | `SignatureOverlayGeometry` liczy prostokąt po zastosowaniu `/Rotate` i CropBox, a macierz składa offset CropBox i obrót; stempel zawsze czyta się prosto |
| Istnieją testy podpisu na obróconej stronie | `SignedCopySaveCharacterizationTest.page_rotated_90_is_signed_by_overlay_upright`, `landscape_page_is_signed_by_overlay_in_place`, `OverlayTextLayerTest.overlay_signs_a_rotated_page_and_keeps_the_text_layer` (`data/signatures/src/androidTest`) |
| Zaszyfrowany (hasłem PDF) plik idzie ścieżką rastra | `SourcePdfStamper.kt:61-67` i `encrypted_document_falls_back_to_raster`: raster rysuje każdą stronę od nowa z `rotation = 0` i gubi warstwę tekstu |
| Zapis bez elementów oznacza „wróć do oryginału” | `saveRevision`: `if (elements.isEmpty()) return reset(...)`; `SignedCopyValidation`: brak stempli → `InvalidPlacement` |
| Limity przetwarzania | `PdfProcessingPolicy`: `MAX_SIGNING_PAGES = 30`, `MAX_PDF_PAGES = 150`, `MAX_PDF_FILE_BYTES = 50 MB` |
| Edytor wyświetla źródło | `PdfViewerViewModel.kt:272` — `PdfViewerVersion.EDITING_BASE` → `DocumentPdfPurpose.EDITOR` |
| Klucze pamięci podręcznych zmieniają się z plikiem | `PdfFirstPagePreviewCache` — odcisk z długości i `lastModified` pliku; `PdfPageRepository.openDocument` używa ponownie sesji tylko dla tej samej ścieżki. Nowa rewizja to nowy plik aktualny, więc nowy klucz |
| Geometria OCR jest w pikselach bitmapy strony źródła | `CanonicalOcrLayout` / `CanonicalOcrPage` (`domain/ocr`), `COORD_UNIT_BITMAP_PIXELS`; OCR renderuje źródło przez `PdfRenderer`, który stosuje `/Rotate`. Żaden ekran nie rysuje prostokątów OCR na stronie (użycie bbox tylko w kolejności czytania i segmentacji) |
| Cel `DocumentPdfPurpose.EDITOR` ma sześciu odbiorców, nie tylko podgląd Fill | Podgląd strony w Fill i wykrywanie pola podpisu (`PdfSigningRepository.kt:45`), renderer zapisu rewizji (`RevisionSigningSeams.kt:98`), miniatura przy resecie (`RevisionSigningSeams.kt:119`), migawka rewizji (`DocumentPdfSelector.kt:78`), ścieżki źródeł w kopii zapasowej (`BackupSnapshotRepositoryImpl.kt:67`), baza edycji w przeglądarce (`PdfViewerViewModel.kt:272`) |
| Wykrywanie pola podpisu zwraca stronę i geometrię względem wyrenderowanej strony | `DetectSignatureFieldUseCase.kt:17-20` renderuje przez `PdfSigningRepository.renderPage` (cel `EDITOR`) strony z `SignatureFieldScanPolicy.pagesToScan` (najwyżej `MAX_SCAN_PAGES = 3`, od ostatniej); `SignatureFieldSuggestion` niesie `pageIndex`, `xPercent`, `yPercent`, `widthPercent` |

## 3. Kierunek

### Obrót (etap 1)

- **Bezstratnie przez `/Rotate` strony PDF.** PDFBox zmienia tylko wartość obrotu w słowniku strony. Strumienie treści, warstwa tekstu, wektory i MediaBox zostają bez zmian. Bez rastra, także jako fallback: jeśli plik nie da się zapisać bezstratnie (np. zaszyfrowany hasłem PDF), obrót jest niedostępny i ekran mówi dlaczego (T2).
- **Kroki po 90° na stronę.** Obrót sumuje się modulo 360; cztery obroty dają stan wyjściowy.
- **Wejście z Detail**, na stronie w widoku (P4).
- **Słownictwo: „Obróć stronę”, nigdy „Zmień orientację”.** Prawdziwa strona pozioma (np. 842 × 595 pt) jest poprawna, tylko leży bokiem na ekranie telefonu; obrót ją przekręca, nie „naprawia orientacji”. Dostępność ogłasza wynik kątem, np. „Strona 2 obrócona o 90°”.

### Przycięcie (etap 2, warunkowo)

- **CropBox**, bezstratnie i odwracalnie: plik zachowuje całą stronę, zmienia się tylko widoczny obszar. Bez przycinania rastra.
- **Uczciwość i prywatność:** CropBox *ukrywa* krawędź, nie usuwa treści. Ukryty tekst zostaje w pliku, w udostępnionym PDF (inne przeglądarki mogą go pokazać albo skopiować) i w OCR źródła. UI nie może sugerować, że przycięcie usuwa dane; to nie jest redakcja.
- Czy etap 2 jest potrzebny, zwłaszcza dla importowanych PDF wektorowych — P6.

### Model przechowywania (rekomendacja P1-A)

Obrót i przycięcie stają się częścią **rewizji** tego samego dokumentu, tak jak elementy Fill and Sign:

```text
źródło (niezmienne, bajt w bajt)
  + układ stron rewizji (obrót na stronę; w etapie 2 CropBox)
  + elementy Fill and Sign (pozycje w przestrzeni strony po układzie)
  = aktualny PDF (widok, udostępnianie, druk, eksport, miniatura, A4, zwykła kopia)
```

- Układ stron trafia do zaszyfrowanego payloadu rewizji (kodek v3: układ + elementy). Bez nowej kolumny Room, bez nowego wpisu w archiwum `.bdbak` v3 — wymaga to jednak potwierdzenia w R0 (T1).
- Każdy zapis renderuje od nowa ze źródła: najpierw układ, potem stemple. Nigdy nie stempluje na spłaszczonym wyniku.
- Zapis idzie istniejącą drogą `DocumentRevisionCommitter`: dziennik, kontrola nieaktualnej rewizji, wycofanie poprzedniego wyniku dopiero po commicie.
- Jeden właściciel zapisu rewizji: `DocumentRevisionRepository.saveRevision` dostaje układ stron obok elementów. Druga, równoległa ścieżka zapisu dla obrotu byłaby kopią logiki chronionego obszaru (`AGENTS.md` → Protected Areas).

## 4. Decyzje Rafaela (P)

Tabela poniżej to analiza z 23.10.2026 (opcje i ówczesne rekomendacje). **Obowiązują decyzje z sekcji 4.1**; tam, gdzie się różnią (P4, P7), sekcja 4.1 ma pierwszeństwo.

| ID | Pytanie | Opcje | Rekomendacja | Przed |
|---|---|---|---|---|
| **P1** | Gdzie zapisać obrót? | **A** — część rewizji (niezmienne źródło + układ stron + elementy → aktualny wynik, jak Fill and Sign). **B** — nadpisać `/Rotate` w samym źródle. **C** — nowa kopia dokumentu | **A.** Oryginał zostaje bajt w bajt, więc „Udostępnij oryginał” i PDF z podpisem cyfrowym (np. z banku) nie tracą ważności podpisu; cała obsługa awarii (dziennik, nieaktualny zapis, wycofanie, kopia zapasowa v3) już istnieje. B wydaje się prostsze, ale wymaga nowej, niszczącej ścieżki podmiany źródła, przepięcia payloadu elementów na nowe źródło i łamie kontrakt „immutable source PDF” z Project Memory → Signatures. C dubluje dokument w bibliotece i limicie Free | R0 |
| **P1 skutki** | Co pokazuje „Pokaż oryginał”? | — | W A: oryginał tak, jak został zeskanowany/zaimportowany, czyli **nieobrócony**. „Pokaż oryginał” pojawia się także przy dokumencie, który ma tylko obrót. Zmienia to zdanie kontraktu Fill and Sign „Removing all elements and saving makes the original current again”: po zmianie wynik wraca do oryginału tylko wtedy, gdy nie ma ani elementów, ani obrotów | R0 |
| **P2** | Cofanie i powrót | **a** — sesja z „Zapisz” / „Anuluj” jak w Fill: obroty są szkicem w pamięci, jeden zapis = jedna rewizja; bez historii cofania; powrót przez dalsze obracanie, a „Pokaż oryginał” zawsze jest dostępny. **b** — każdy tap od razu zapisuje + „Cofnij” w snackbarze. **c** — pełna historia rewizji | **a.** Jeden render i jeden commit na sesję; zachowanie znane z Fill (pytanie przy wyjściu tylko przy zmianach). b renderuje i commituje cały PDF przy każdym tapnięciu (sekundy na dużym dokumencie). c to nowy model danych. Osobne „Przywróć oryginalne obroty” — nie w etapie 1; dodać, jeśli QA pokaże potrzebę | R1 |
| **P3** | Strona z elementami Fill and Sign | **a** — obrót strony z elementami jest zablokowany z wyjaśnieniem („Ta strona ma wypełnienia. Usuń je w »Wypełnij«, aby obrócić stronę”); inne strony tego dokumentu można obracać. **b** — przeliczyć pozycje elementów razem ze stroną. **c** — usunąć elementy strony po potwierdzeniu | **a.** Stempel zawsze czyta się prosto względem widocznej strony (`SignatureOverlayGeometry`), więc po obrocie nie da się go „zabrać” razem z treścią bez zmiany jego położenia wobec tekstu. b daje przesunięty podpis, c to nowa niszcząca akcja. Główna ścieżka „obróć, potem podpisz” działa w a bez ograniczeń | R2 |
| **P4** | Wejście i nazwa | **a** — „Więcej” → „Obróć stronę”, tryb w tym samym Detail na stronie w widoku: „Obróć” (90° w prawo), przewijanie do innych stron, „Zapisz” / „Anuluj”. **b** — „Więcej” → „Edytuj strony” z siatką miniatur wszystkich stron (przyszłe miejsce na kolejność/usuwanie/przycięcie) | **a** w etapie 1: najmniej nowego UI, ta sama powierzchnia co Fill, bez nowej trasy nawigacji. Nazwę wejścia dla etapu 2 (np. „Edytuj strony” z narzędziami Obróć/Przytnij) ustalić dopiero przy P6. Czy dodać też „w lewo” — po QA (trzy tapnięcia w prawo = jedno w lewo) | R4 |
| **P5** | OCR po obrocie | **a** — bez zmian: OCR i Smart zostają przy źródle (dzisiejszy kontrakt), bez ponownego OCR. **b** — ponowny OCR obróconych stron | **a** w etapie 1. Geometria OCR dalej pasuje do źródła, więc nic nie trzeba przeliczać. Jeśli R0 pokaże, że strona bokiem daje wyraźnie gorszy OCR, b wymaga osobnej zgody (zachowanie OCR w tle i reguły Smart to obszary chronione, a ręczny ponowny OCR został odrzucony 2026-09-13) | R0 (pomiar), decyzja po R0 |
| **P6** | Czy etap 2 (przycięcie) jest potrzebny? | **a** — odłożyć do pierwszego realnego przypadku po wdrożeniu obrotu. **b** — od razu po etapie 1, dla wszystkich PDF. **c** — tylko dla skanów, nie dla PDF wektorowych | **a.** Skany już mają kadrowanie w ML Kit. PDF wektorowe (wyciągi, faktury) rzadko potrzebują przycięcia, a CropBox niczego z nich nie usuwa (ryzyko fałszywego poczucia redakcji). Jeśli b/c: jeden mechanizm CropBox dla każdego PDF; c tylko ukrywa wejście, nie upraszcza kodu | po R5 |
| **P7** | Free / Pro | — | **Bez propozycji.** Rafael pisze nowy plan Free/Pro. Fakt do tego planu: obrót, tak jak Fill, nie tworzy wiersza, więc nie zmienia licznika dokumentów | przed R4 |

### 4.1 Decyzje Rafaela z 26.11.2026

Rafael: „tak” na propozycję agenta uzupełnioną o recenzję (P1–P7 z P4-b i trzema kontraktami poniżej). Faktyczne założenia z sekcji 2 sprawdzone ponownie 26.11.2026 na `main` `c1bfd223`: kodek elementów v2, reset przy pustych elementach (`DocumentRevisionSigningRepository.kt:84`), cele oryginału w `DocumentPdfSelector`, `MAX_SIGNING_PAGES = 30`, PDFBox tylko w `:data:signatures`.

| ID | Decyzja |
|---|---|
| **P1** | **A** — układ stron jest częścią rewizji; źródło niezmienne. |
| **P2** | **a** — sesja ze szkicem i „Zapisz” / „Anuluj”, jeden zapis = jedna rewizja. |
| **P3** | **a** dla obrotu — obrót strony z elementami zablokowany z wyjaśnieniem. Przestawienie takiej strony jest dozwolone: elementy podróżują ze stroną (kontrakt K2). |
| **P4** | **b** (zmiana względem rekomendacji z 23.10) — „Więcej” → „Edytuj strony” z siatką miniatur. Obrót i zmiana kolejności stron (`WORK_ORDER_PLAN.md` krok 3) mają jedno wejście i jedną sesję „Zapisz” / „Anuluj”. Ekran powstaje raz, po Redesign B, w nowym stylu. |
| **P5** | **a** — OCR i Smart zostają przy źródle, bez ponownego OCR; pomiar strony bokiem w R0 (kontrakt K3). |
| **P6** | **a** — przycięcie odłożone do pierwszego realnego przypadku; CropBox ukrywa treść, która zostaje w pliku. |
| **P7** | **Free** jako kierunek do kroku 6 (Free/Pro). Obrót i kolejność zapisują rewizję tego samego dokumentu, więc licznik dokumentów się nie zmienia. Ostateczne bramki ustala plan Free/Pro. |

**Kontrakty (obowiązują od R1):**

- **K1 — układ i reset (P1, P2).** Układ stron rewizji = **permutacja indeksów stron źródła** (kolejność wyświetlania) + **obrót dodatkowy przypisany do indeksu źródłowego** (0/90/180/270, dokładany do `/Rotate`, które strona ma w źródle). Permutacja jest pełna: bez usuwania i powielania stron. Payload v2 czyta się jako kolejność źródłowa i zerowe obroty dodatkowe. Zapis bez elementów przywraca oryginał (reset) **tylko**, gdy kolejność i obroty są takie jak w źródle. Gwarancja „bajt w bajt” (np. ważność podpisu cyfrowego z banku) dotyczy oryginału, nie aktualnego wyniku.
- **K2 — elementy podróżują ze stroną (P3).** `pageIndex` elementu w payloadzie oznacza **indeks źródłowy**, nie numer wyświetlany. Edytor Fill pracuje na bazie z zastosowanym układem (T1), więc przy zapisie przelicza numer wyświetlany na indeks źródłowy, a przy odczycie odwrotnie. Testy akceptacyjne: (1) po zmianie kolejności `1–2–3` na `3–1–2` podpis ze źródłowej strony 2 stoi w tym samym miejscu na stronie wyświetlanej jako 3; (2) element dodany na wyświetlanej stronie 3 w tym układzie trafia do źródłowej strony 2.
- **K3 — OCR przy źródle (P5).** Geometria i tekst OCR zostają w indeksach źródła. Każde miejsce, które odwołuje się do konkretnej strony OCR (np. numer strony, przejście do strony), przelicza indeks źródłowy na numer wyświetlany przez mapowanie z K1. Inwentarz takich miejsc w R0.

### Decyzje techniczne agenta (T) — do potwierdzenia pomiarem w R0, raportowane

| ID | Temat | Kierunek | Kryterium / koszt |
|---|---|---|---|
| T1 | Co widzi edytor Fill na obróconym dokumencie | **Pochodna baza edycji**: źródło + układ stron, zbudowana tą samą funkcją PDFBox co zapis, istnieje tylko na czas sesji edycji w bezpiecznym zakresie odczytu i znika przy wyjściu i App Lock. Alternatywa: trwała baza jako nowy artefakt (kolumna Room + migracja + wpis `.bdbak`) | Pochodna baza wygrywa, jeśli na A065 budowa dla 30 stron zajmuje ≤ 500 ms (mediana), osobno dla 30 stron obrazowych (skan) i 30 wektorowych; próg musi spełnić także skan obrazowy. Przekroczenie otwiera tylko ocenę wariantu trwałego i jego kosztu; migracja to osobna zgoda. Obrót w samym widoku (macierz w `PdfRenderer`) odrzucony: dwie implementacje „zastosuj obrót” musiałyby się zgadzać co do piksela z zapisem |
| T2 | Pliki zaszyfrowane hasłem PDF | Obrót niedostępny, z powodem w miejscu akcji; bez rastra | Rzadkie przy imporcie; raster przeczyłby „bezstratnie” |
| T3 | Limity | Dokument bez elementów: `MAX_PDF_PAGES` (150) i 50 MB, jeśli R0 zmierzy PDFBox load + save + render miniatury na A065 bez OOM; inaczej `MAX_SIGNING_PAGES` (30). Dokument z elementami ma dziś limit podpisu (30) | Pomiar 1/30/150 stron w R0. Próba T3: obrazowy PDF 150 rozróżnialnych stron tuż pod 50 MB; strona przeniesiona na początek i obrócona, zapis, ponowne otwarcie, miniatura produkcyjnym generatorem; miniatura pokazuje właściwą stronę z właściwym obrotem, bez OOM |
| T4 | Moduł | Funkcja układu stron obok `SourcePdfStamper` w `:data:signatures` (tam jest PDFBox), model układu w `:domain:documents`, kodek payloadu v3 dalej w `:domain:signatures`. Bez zmiany nazw modułów | Nazwa „signatures” dla narzędzi stron to zaakceptowany dług nazewniczy; nowa zależność PDFBox w innym module byłaby zmianą zależności |

### 4.2 Kontrakt odbiorców źródła (R0, 26.11.2026)

Recenzja zakresu R0 pokazała, że cel `DocumentPdfPurpose.EDITOR` czyta sześciu odbiorców (sekcja 2). Gdyby R3 globalnie zmieniło jego znaczenie na „źródło z zastosowanym układem”, kolejny zapis zastosowałby układ drugi raz (podwójny obrót, podwójna permutacja). Kontrakt dla każdego odbiorcy:

| Odbiorca | Czyta | Powód |
|---|---|---|
| Renderer zapisu rewizji (`RevisionSigningSeams.render`) | surowe źródło | Zapis zawsze składa źródło + układ + elementy od nowa (sekcja 3) |
| Miniatura przy resecie (`RevisionSigningSeams.sourceThumbnail`) | surowe źródło | Reset oznacza powrót do źródła (K1) |
| Migawka rewizji i ścieżki źródeł w kopii zapasowej (`DocumentPdfSelector.revisionSnapshot`, `BackupSnapshotRepositoryImpl`) | surowe źródło | Kopia niesie źródło + payload; układ jest w payloadzie, nie w pliku |
| „Pokaż oryginał”, „Udostępnij oryginał”, OCR, Smart | surowe źródło | P1-A, P5-a; bez zmian |
| Podgląd strony w Fill i baza edycji w przeglądarce | baza pochodna (T1): źródło + układ | Użytkownik Fill widzi strony w kolejności i obrocie wyświetlanym (K2) |
| Wykrywanie pola podpisu | ta sama baza pochodna i ta sama kolejność co podgląd Fill | Sugestia niesie geometrię względem wyrenderowanej strony; samo przeliczenie `pageIndex` przy dodatkowym obrocie postawiłoby podpis w złym miejscu. „Ostatnie strony” to ostatnie strony wyświetlane |

`EDITOR` zachowuje znaczenie „surowe źródło”. Baza pochodna dostaje w R3 osobny, jawnie nazwany dostawcę (R3a: `DocumentEditingBaseAccess`, bez nowej wartości `DocumentPdfPurpose`, bo `DocumentPdfSelector` żyje w `:data:documents` bez PDFBox); R3 przepina na nią tylko dwa ostatnie wiersze.

**Testy akceptacyjne (R3):**

1. Obróć i przestaw strony, zapisz; otwórz Fill ponownie, dodaj podpis, zapisz. Układ po drugim zapisie jest identyczny jak po pierwszym, a oryginał ma tę samą sumę kontrolną.
2. Dokument czterostronicowy: źródłowa strona 1 przeniesiona na koniec i obrócona, z polem podpisu poza środkiem. Wykrywanie wskazuje wyświetlaną stronę 4, a podpis staje na polu w podglądzie i w zapisanym PDF.

### 4.3 Inwentarz K3 i K2 (R0, 26.11.2026, `c1bfd223`)

Miejsca, które odwołują się do konkretnej strony OCR albo do `pageIndex` elementu.

**Do przeliczenia przez jedno mapowanie z K1 (numer wyświetlany ↔ indeks źródłowy):**

| # | Miejsce | Dziś | Po układzie | Etap |
|---|---|---|---|---|
| 1 | Komunikat o stronach bez OCR (`OcrCoverageNotice.kt:34-35`) | numery = indeks źródłowy + 1 | numer wyświetlany | R3c, zamknięte (`codex/page-tools-r3c`) |
| 2 | Kolejność tekstu w panelu OCR (`CanonicalOcrTextLayoutMapper.kt:22`) | strony w kolejności źródła | decyzja: kolejność wyświetlana (mapowanie) albo źródłowa (zapisana w dokumentach) | R5 |
| 3 | Przełączanie wersji widoku (`PdfViewerViewModel.showVersion` / `reloadDocument`, `:118-143`) | aktualny / oryginał / baza edycji otwierają ten sam indeks strony | po przestawieniu ten sam indeks to inna strona; przeliczyć przy przejściu między wersją wyświetlaną a źródłem | R3 |
| 4 | Etykieta dostępności elementu (`SigningElementLabels.kt:29`) | „strona N” = `pageIndex + 1` | numer wyświetlany | R3 |
| 5 | Wykrywanie pola podpisu (`DetectSignatureFieldUseCase.kt:17-20`) | renderuje źródło (`EDITOR`) | pracuje na bazie pochodnej (sekcja 4.2), więc strona i geometria są już wyświetlane; zapis przelicza jak każdy element | R3 |
| 6 | Stan edytora: `SignDocumentUiState.elementsOn`, `SigningElementsReducer`, `SignatureElementReducer`, `StampLimits` (na stronę), `SignatureScalePolicy.defaultPlacement` | indeks = strona źródła = strona wyświetlana | edytor pracuje na indeksie wyświetlanym; przeliczenie w jednym miejscu, na granicy odczytu i zapisu payloadu (K2) | R1 (mapowanie), R3 |
| 7 | Stemplowanie wyniku: `OverlaySigningStrategy.kt:47-49`, `RasterSigningStrategy.kt:57`, `SignedCopyValidation.kt:13` | `pageIndex` indeksuje stronę pliku wyjściowego | po permutacji w R2 strona wyjściowa = pozycja wyświetlana; renderer przelicza źródło → wyświetlanie przed stemplowaniem | R2 |
| 8 | Strona przywracana w Detail (`initialPage`, odświeżenie po `onRevisionSaved`) | indeks przeżywa zapis | po zapisie ze zmianą kolejności to inna strona; decyzja w zakresie R5 | R5 |

**Zostaje przy źródle, bez przeliczania (P5-a):** cały potok OCR i Smart — `OcrManager`, `OcrPageAssembler`, `PreSaveHeaderPageFrame` (tylko PostScan), `OcrStructuralSegmenter`, `LayoutAwareEntityFieldExtractor`, `LayoutAwareFieldExtractors` (`sourcePageIndex` wewnętrzny, nie trafia do UI), `DocumentEntityExtractor`, `DocumentTitleCandidateExtractor` („pierwsza strona” nazwy to strona 0 źródła), liczniki w `OcrFlowObserver`. Kopia zapasowa (`BdbakRevisionEntries`, `BdbakRestorePreparation`) przenosi `pageIndex` bez interpretacji; wystarczy kodek v3.

**Działa samo przez aktualny PDF:** miniatura i podgląd pierwszej strony, udostępnianie, druk, eksport, kopia A4. Wyszukiwanie (`DocumentSearchMatcher`) nie odwołuje się do stron.

**Skutek do opisania, nie do naprawy:** po zmianie kolejności miniatura pokazuje nową stronę 1, a nazwa Smart pochodzi z dawnej strony 1 (źródła). To zgodne z P5-a.

## 5. Interakcje i ryzyka

| Obszar | Wpływ | Postępowanie |
|---|---|---|
| Geometria OCR (`CanonicalOcrLayout*`) | Prostokąty są w pikselach bitmapy strony **źródła**. W P1-A źródło się nie zmienia | Ani przeliczania prostokątów, ani ponownego OCR (P5-a). Panel OCR czyta kolejność z geometrii źródła, czyli tak samo jak dziś. Ryzyko: tekst ze strony bokiem może być już dziś słaby — pomiar w R0 |
| Smart Organization | Nazwa i folder pochodzą z OCR źródła; nagłówek przed zapisem (`PreSaveHeaderPageFrame`) działa tylko w PostScan | Bez zmian. Obrót nie uruchamia Smart ani uczenia folderów |
| Elementy Fill and Sign | Pozycje w procentach widocznej strony; obrót zmienia widoczną szerokość i wysokość | P3-a: blokada strony z elementami; walidacja także w warstwie danych (zapis z obrotem strony, która ma element, kończy się `InvalidPlacement`), nie tylko w UI |
| Reset Fill | Dziś „brak elementów” = powrót do źródła | Zmienić na „brak elementów **i** kolejność źródłowa **i** brak obrotów” (K1); test, że usunięcie wszystkich elementów na obróconym lub przestawionym dokumencie zachowuje układ |
| Miniatury, Coil, podgląd 1. strony | Nowa rewizja = nowy plik aktualny + nowa miniatura (commit zawsze ją wymienia) | Te same klucze co w Fill (ścieżka, długość, `lastModified`). Test/QA: lista i Detail pokazują obrót bez ponownego uruchomienia aplikacji; obserwować znany błysk miniatury po powrocie |
| Udostępnianie, druk, eksport, A4, „Otwórz zewnętrznie” | Wszystkie biorą aktualny PDF | Bez zmian w ścieżkach. „Udostępnij oryginał” wysyła nieobrócony plik — tak ma być w P1-A |
| Kopia zapasowa `.bdbak` v3 | Dokument z samym obrotem ma aktualny PDF, źródło i payload (bez podpisu) | Kodek v3 czytany przez `BdbakRevisionEntries` i `BdbakRestorePreparation`. Testy: obrót przeżywa backup → restore; payload v2 dalej się odtwarza; zły układ (np. 45°, zła liczba stron) odrzuca restore przed publikacją. Zwykła kopia folderowa eksportuje aktualny (obrócony) PDF |
| Podpis cyfrowy w importowanym PDF | Każdy zapis PDFBox przepisuje plik, więc aktualny wynik traci ważność podpisu cyfrowego | P1-A zachowuje oryginał bajt w bajt. Komunikat w UI tylko jeśli QA pokaże taki przypadek (Fill ma dziś to samo zachowanie) |
| Bezpieczeństwo danych | Zapis nie może zgubić poprzedniej wersji | Istniejący commit rewizji: staging → dziennik → jedna transakcja Room → wycofanie starego wyniku po commicie. Testy: błąd renderu, błąd commitu, przerwanie procesu, nieaktualna rewizja — po każdym poprzednia wersja działa, nie ma sierot |
| Prywatność | Pochodna baza edycji (T1) to tekst jawny dokumentu | Tylko w bezpiecznym zakresie odczytu, czyszczona przy wyjściu i App Lock, nigdy w trasie, logu, `SavedStateHandle` ani FileProvider. Logi tylko liczniki i kody (`PrivacyLogger`) |
| Duże PDF | PDFBox ładuje cały dokument | T3 + pomiar; przy przekroczeniu limitu akcja pokazuje powód, nie znika |
| Prawdziwa strona pozioma | Użytkownik może pomylić „leży bokiem” z „źle obrócona” | Słownictwo „Obróć stronę”; obrót zawsze można cofnąć kolejnymi obrotami |
| Równoległy plan Fill UX | Te same pliki edytora i Detail | Sekcja 8 |

## 6. Etapy

Każdy etap: osobny commit (albo kilka) na `codex/page-tools-*`, osobny PR dla etapów z kodem, pełna bramka przed PR. QA na A065: PL i DE, 150 % i 200 % czcionki, pion i poziom. TalkBack na A065 nie jest sprawdzany na żywo; zamiast niego testy semantyki.

### R0 — baza, pomiar, kontrakt docelowy (dokumentacja + testy charakteryzujące)

- **Cel:** zmierzyć, zanim cokolwiek się zmieni; zapisać zatwierdzone decyzje jako *cel, niewdrożony* w dokumentach właścicielskich.
- **Fixture'y (syntetyczne, generowane w teście i usuwane po nim, bez prywatnych nazw):** strona A4 z treścią obróconą o 90° w obie strony (skan bokiem), prawdziwa strona pozioma 842 × 595, strona z `/Rotate 90`, strony z MediaBox i `/Rotate` dziedziczonymi z drzewa stron, PDF wektorowy z warstwą tekstu, PDF z hasłem właściciela, 1/30/150 stron obrazowych (JPEG ok. 320 KB na stronę, 150 stron tuż pod 50 MB) i wektorowych. Każda strona ma znacznik w lewym górnym rogu (czerwony na stronie oznaczonej), więc render pokazuje, która strona jest z przodu i w którą stronę jest obrócona.
- **Sondy (pomiar, nie bramka; włączane argumentem instrumentacji, każde inne uruchomienie je pomija):**
  - `PageLayoutCostProbeInstrumentedTest` (`:data:signatures`, argument `pageLayoutProbe=true`): mediana z 5 przebiegów po rozgrzewce dla `rotate_save` (obrót jednej strony + zapis) i `t1_base` (ostatnia strona na początek i obrócona, zapis, ponowne otwarcie), dla obrazów i wektorów po 1/30/150 stron, z pikiem sterty Javy i natywnej; próba T3 z miniaturą; kontrola kształtów (pozioma, `/Rotate 90`, 4 × 90°, hasło właściciela → odmowa, atrybuty dziedziczone). Układ stosuje funkcja testowa `ProbePageLayout` tymi samymi operacjami PDFBox, które zaplanowano dla R2; produkcyjna funkcja powstaje w R2.
  - `OcrSidewaysPageProbeInstrumentedTest` (`:data:ocr`, argument `ocrSidewaysProbe=true`): szablony kontraktowe image smoke (faktura i bank w każdym języku) jako czysty raster, z tych samych pikseli prosto, bokiem w prawo i bokiem w lewo, przez produkcyjny `OcrManager`; liczy odzyskane linie, tytuł i linie z cyframi (daty, kwoty). Wariant prosty to stan „po obrocie”, bo ćwierć obrotu to bezstratna permutacja pikseli.
  - Raporty (tylko liczby, kody i milisekundy) idą do dodatkowego wyjścia testu, które AGP ściąga do `<moduł>/build/outputs/connected_android_test_additional_output`. Komendy w sekcji 9.
- **Charakteryzacja:** bez nowych testów. Obecne zachowanie jest już przypięte: `DocumentRevisionSigningRepositoryTest` (`removing every element resets only an edited document`), `DocumentPdfSelectorTest` (macierz celów; `unmodified and reset revisions use source while malformed committed current never falls back`), `SignedCopySaveCharacterizationTest` (strona obrócona, pozioma, zaszyfrowana → raster), `OverlayTextLayerTest` (strona obrócona z warstwą tekstu), `EditableDocumentElementsCodecTest` (v2).
- **Inwentarz K3:** sekcja 4.3. **Kontrakt odbiorców źródła:** sekcja 4.2.
- **Dokumenty:** Project Memory → Signing (wpis „Signatures” w Current Screens) i Document Detail, viewer and share, App Flow → Document Detail i Sign Document, Security Architecture → Editable Document Revision Boundary — wpisy „target (R0; implementation pending)” z `supersedes` dla zdania o resecie Fill.
- **Bramki:** `codex_check.ps1 -Mode docs`, `git diff --check`, pełna bramka `-Mode kotlin` (kompiluje sondy); sondy na A065 (tylko testowe APK modułów-bibliotek, nigdy `:app:connected*`).
- **Gotowe:** wyniki T1, T3 i P5 z A065 w tym pliku i w PR, z decyzjami wynikającymi z T1 i T3.

#### Wyniki R0

**Suchy przebieg na emulatorze `BeamDocs_D1` (API 34, x86_64, sterta 192 MB), 26.11.2026, `cbb5bd97`.** Sprawdza tylko, czy sondy działają; emulator na szybkim hoście nie rozstrzyga T1 ani T3.

| Pomiar | Wynik |
|---|---|
| T1, 30 stron obrazowych (9,1 MB) / wektorowych | mediana 121 ms / 45 ms |
| Obrót + zapis, 150 stron obrazowych (45 MB) | mediana 557 ms, pik sterty Javy 81 MB |
| T3, 150 stron obrazowych tuż pod 50 MB | load 618 + układ 37 + zapis 483 + ponowne otwarcie 193 + miniatura 58 ms; bez OOM; miniatura pozioma, strona przeniesiona z przodu, obrót w prawo |
| Kształty | pozioma, `/Rotate 90`, 4 × 90°, hasło właściciela (odmowa), atrybuty dziedziczone: wszystkie OK; strumienie treści i MediaBox bez zmian |
| P5, 16 szablonów kontraktowych | prosto: 94/104 linii, tytuły 8/8, linie z cyframi 47/56; bokiem w prawo: 92/104, 8/8, 46/56; bokiem w lewo: 91/104, 7/8, 45/56 |

**A065 (API 36, sterta 256 MB), 26.11.2026, sondy z `cbb5bd97`, telefon na kablu.** Raporty: tylko liczby i kody; fixture'y syntetyczne, usunięte po przebiegu; instalowane były tylko testowe APK `:data:signatures` i `:data:ocr`.

| Pomiar | Wynik na A065 |
|---|---|
| **T1**, baza pochodna (ostatnia strona na początek i obrócona, zapis, ponowne otwarcie), 30 stron | skan (9,1 MB): mediana **60 ms** (58–60); wektor: **11 ms** (10–11) |
| T1 dla 150 stron | skan (45 MB): mediana 225 ms; wektor: 42 ms |
| Obrót jednej strony + zapis | 30 stron skanu: 64 ms; 150 stron skanu: 233 ms, pik zajętej sterty Javy 95 MB |
| **T3**, 150 stron skanu tuż pod 50 MB (45 MB) | load 262 + układ 31 + zapis 98 + ponowne otwarcie 127 + miniatura 56 = **574 ms**; bez OOM; miniatura pozioma, przeniesiona strona z przodu, obrót w prawo. Pik zajętej sterty Javy 196 z 256 MB (próbkowany odczyt zajętej sterty łącznie z nieposprzątanymi śmieciami po generowaniu fixture'u w tym samym teście; w pomiarach kosztu przy 150 stronach pik wynosił 95–96 MB) |
| Kształty | pozioma +90 → 90, `/Rotate 90` +90 → 180, 4 × 90° → stan wyjściowy, hasło właściciela → odmowa, atrybuty dziedziczone zachowane po przestawieniu; strumienie treści i MediaBox bez zmian |
| **P5**, 16 szablonów kontraktowych (faktura i bank, 8 języków), czysty raster 200 dpi | prosto: 95/104 linii, tytuły 8/8, linie z cyframi 49/56; bokiem w prawo: 92/104, 8/8, 46/56; bokiem w lewo: 93/104, 7/8, 48/56 |

Szczegóły P5: strona bokiem traci 2–3 linie na 104 i jeden tytuł na 8 (bank EN, bokiem w lewo). W kilku przypadkach strona bokiem odczytała więcej niż prosta (PL, NL). Największa strata to faktura FR bokiem w prawo: 3 zamiast 6 linii. Próba jest mała i syntetyczna (czysty raster), więc pokazuje kierunek, nie jakość na prawdziwych skanach.

**Decyzje z R0 (26.11.2026):**

- **T1 → baza pochodna.** 60 ms dla 30 stron skanu to ok. 12 % progu 500 ms; nawet 150 stron mieści się w 225 ms. Wariant trwały (kolumna Room, migracja, wpis `.bdbak`) nie jest potrzebny.
- **T3 → limit `MAX_PDF_PAGES` (150) i 50 MB dla dokumentu bez elementów.** Pełny przebieg 150 stron trwa 574 ms, bez OOM, z poprawną miniaturą. Dokument z elementami zostaje przy limicie podpisu (30). Uwaga dla R2: szczyt zajętej sterty w T3 sięgnął 196/256 MB, więc produkcyjna funkcja układu nie trzyma dwóch dokumentów PDFBox naraz, a test R2 powtarza próbę T3 w procesie aplikacji.
- **P5 → bez zmian (P5-a).** Strata OCR na stronie bokiem jest mała i niejednokierunkowa; pomiar nie daje podstaw do wniosku o ponowny OCR (P5-b wymagałby osobnej zgody).

### R1 — model układu stron i kodek payloadu v3 (domena, JVM)

Zakres zatwierdzony przez Rafaela 26.11.2026 („Ruszaj”, wariant A z czterema uzupełnieniami).

- **Pliki:** `PageLayout` w `:domain:documents` (K1: permutacja indeksów źródła + obrót dodatkowy na indeks źródłowy, 0/90/180/270; `identity`, `isSource`; jedyne mapowanie numer wyświetlany ↔ indeks źródłowy, K2, K3); `EditableDocumentElements` (pole `layout`, `reboundTo` zachowuje układ) i `EditableDocumentElementsCodec` → v3 (układ + elementy; zapis zawsze v3, v2 czyta się jako układ źródłowy); `RevisionPageLayoutRules` w `:domain:signatures` (reguły jako czyste funkcje, jeszcze niepodpięte do edytora — R3); `EditableRevision.layout`; `DocumentRevisionSigningRepository` (odczyt zwraca układ, zapis Fill pisze v3 z układem źródłowym, reset przez regułę K1).
- **Bez zmian:** sygnatura `saveRevision` — parametr układu przechodzi do R2. Schemat Room, format archiwum `.bdbak`, `DocumentRevisionCommitter`, renderer i PDFBox, edytor Fill, UI, stringi.
- **Blokada do R3:** zatwierdzony payload z układem innym niż źródłowy — `loadRevision` zwraca `Unreadable`, a `saveRevision` (z elementami i z pustą listą) zwraca `SaveFailed` przed renderem i publikacją. Edytor nie umie jeszcze pokazać układu, więc zapis po cichu by go zgubił. Blokada stoi przed gałęzią resetu.
- **Reguły:** obrót tylko wielokrotność 90; permutacja pełna (liczba stron w układzie = liczba stron dokumentu, każdy indeks raz); reset tylko bez elementów, przy kolejności źródłowej i zerowych obrotach (K1); strona z elementem nie może mieć innego obrotu niż w zatwierdzonej rewizji, ale może zmienić miejsce (P3-a, K2).
- **Zachowane archiwum:** `v4-f05345d6.bdbak` zapisane raz przez commit `f05345d6` (archiwum v4, payload elementów v2), jeden edytowany dokument (tekst + podpis); wiersz README, wpis `PreservedBdbakArchive`, przypadek JVM i urządzenia (Dev Rules → Backup And Restore Rules).
- **Testy:** round-trip v3 z układem `3–1–2` i obrotem; odczyt v2 ze stałych bajtów z `f05345d6`; odrzucenie złych wartości (45°, powtórzony lub brakujący indeks, długość układu ≠ liczba stron, indeks poza zakresem, nadmiarowe bajty, payload > 32 KiB, złe powiązanie); reguła resetu (sama zmiana kolejności lub sam obrót to nie reset); reguła P3; oba testy akceptacyjne K2 na poziomie modelu; blokada w repozytorium; układ `3–1–2` przeżywa backup → restore.
- **Bramki:** `:domain:documents:test`, `:domain:signatures:test`, `:data:signatures:testDebugUnitTest`, `:data:backup:testDebugUnitTest`, `:app:compileDebugKotlin`, `PreservedBdbakRestoreDeviceTest` na emulatorze, pełna bramka `-Mode kotlin` przed PR.
- **Chronione:** model danych (payload, bez migracji Room), semantyka zapisu (blokada). Obrót nie jest jeszcze nigdzie zapisywany.

### R2 — zapis obrotu w rewizji (dane, PDFBox)

- **Pliki:** `:data:signatures` — funkcja układu stron (PDFBox, bezstratna, odmawia przy szyfrowaniu, bez rastra), `PdfRevisionRenderer` (układ → stemple; ścieżka bez stempli), `DocumentRevisionSigningRepository.saveRevision` (jeden właściciel), `SignedCopyValidation` (brak stempli dozwolony, gdy jest układ); bez zmian w `DocumentRevisionCommitter` poza tym, czego wymaga payload.
- **Testy androidTest (emulator `BeamDocs_D1`, nie A065):** obrót zmienia tylko `/Rotate` (strumienie treści, MediaBox i warstwa tekstu bez zmian); zmiana kolejności przestawia strony w drzewie stron bez rastra; podpis ze źródłowej strony 2 po układzie `3–1–2` stoi w tym samym miejscu na stronie wyświetlanej jako 3 (K2, porównanie renderów); 4 × 90° = stan wyjściowy; obrót + podpis na tej samej rewizji czyta się prosto; prawdziwa strona pozioma; strona już z `/Rotate 90`; plik zaszyfrowany → odmowa, nie raster; źródło bajt w bajt po zapisie; strony z MediaBox, `/Rotate` i Resources dziedziczonymi z drzewa stron zachowują je po przestawieniu (atrybuty przypięte do strony przed wyjęciem z rodzica); stemple trafiają na stronę wyjściową według mapowania źródło → wyświetlanie (sekcja 4.3, pozycja 7).
- **Testy JVM:** nieaktualna rewizja, błąd renderu, błąd publikacji, anulowanie — poprzednia rewizja i pliki bez zmian, staging posprzątany; reset tylko bez elementów i bez obrotów.
- **Bramki:** `:data:signatures:testDebugUnitTest`, `:data:documents:testDebugUnitTest`, `:data:signatures:connectedDebugAndroidTest`, `-Mode kotlin`.
- **Chronione:** zapis (save semantics), niszcząca ścieżka wycofania (bez nowej — używa istniejącej).
- **Zakres zatwierdzony przez Rafaela 26.11.2026 („Ruszaj”), zbudowany:** `saveRevision(documentId, expectedRevision, layout: PageLayout?, elements)`; `null` = układ źródłowy (Fill do R3, R3 usuwa `null`), a zapis z `null` nad zatwierdzonym układem innym niż źródłowy i nad payloadem, który się nie dekoduje, kończy się `SaveFailed` przed renderem. Kolejność kontroli: dokument → odczyt zatwierdzonej rewizji → `Stale` → blokada payloadu → liczba stron układu = liczba stron dokumentu (`InvalidPlacement`) → P3-a względem **zatwierdzonego** układu (`InvalidPlacement`) → reset/render. Układ inny niż źródłowy stosuje `PageLayoutPdfWriter` (`:data:signatures`): jeden `PDDocument`, jeden zapis, atrybuty dziedziczone przypięte przed przestawieniem, bez rastra; każdy błąd (szyfrowanie, `/Rotate` nie ćwierć obrotu, inna liczba stron) → odmowa, wynik usunięty, poprzednia rewizja zostaje. Stemple mają w payloadzie indeks źródłowy, a na wynik trafiają przez `onDisplayPage(layout)` (repozytorium). `SignedCopyValidation` to jedna reguła rozmiaru pliku, limitów stron (układ bez stempli ≤ 150, ze stemplami ≤ 30) i zgodności liczby stron otwartego PDF z układem (`UnreadablePdf`). Testy: `DocumentRevisionLayoutSaveTest`, `SignedCopyValidationTest` (JVM), `PageLayoutSaveInstrumentedTest` (I1–I7 na `BeamDocs_D1`).
- **Uwaga dla R4:** do R3 żaden wywołujący nie podaje układu innego niż źródłowy (`SaveDocumentRevisionUseCase` przekazuje `loaded.layout`, dziś zawsze źródłowy), więc payload v3 z takim układem nie powstaje u użytkownika przed R3. R4 (testy kopii zapasowej z takim układem) zostaje osobnym krokiem przed R5.

### R3 — baza edycji i odczyt na obróconym dokumencie

**Podział (zatwierdzony przez Rafaela 27.11.2026, „Tak, ruszaj z R3a”, po recenzji kolegi):** R3a — pochodna baza edycji, bez zmian widocznych dla użytkownika (blokada R1 dalej odmawia układu innego niż źródłowy w Fill, a dokument z układem źródłowym czyta surowe `EDITOR` bajt w bajt jak dotąd); R3b — mapowanie K2 w edytorze, zdjęcie blokady R1, `layout` bez `null`; R3c — komunikat o stronach bez OCR (wiersz 1 inwentarza).

- **R3a, scalone 27.11.2026 (#352, `827bcd03`):** dostawca `DocumentEditingBaseAccess` (`:domain:documents`) z implementacją `DerivedEditingBaseProvider` (`:data:signatures`, tam jest PDFBox) zamiast nowej wartości `DocumentPdfPurpose` (`DocumentPdfSelector` w `:data:documents` nie ma PDFBox i nie może zależeć od `:data:signatures`; `DocumentPdfSelectorTest` bez zmian). Układ zatwierdzonej rewizji czyta jeden czytnik (`CommittedLayoutReader`, dekodowanie wydzielone z dwóch kopii w `DocumentRevisionSigningRepository`; blokada R1 bez zmian). Układ źródłowy → surowe `EDITOR`, nic się nie buduje; inny układ → `PageLayoutPdfWriter.write(źródło, temp, układ, brak stempli)` (ta sama funkcja co zapis), jedna baza na (dokument, rewizja), pojedynczy lot, publikacja przez przeniesienie pliku tymczasowego tylko po sukcesie. Katalog `cacheDir/EditingBase/` (`EditingBaseStore`, `:core:storage`) nie jest w `file_paths.xml` ani w korzeniach `ShareManager` (`SecureDocumentRead/` jest eksportowany, więc baza nie może tam leżeć). Czyszczenie: `release` przy wyjściu z edycji, po `onRevisionSaved` i w `onCleared` przeglądarki; App Lock (`clearReadableCaches`, z epoką, która blokuje publikację budowy w toku); zimny start (`EditingBaseLeftoverOwner`). Przeglądarka: `EDITING_BASE` i `PdfSigningRepository.renderPage` czytają bazę; udostępnij/drukuj/otwórz w dostają bieżący plik, nigdy bazę (także po `resolveAgain`); przełączanie oryginał ↔ bieżący/baza mapuje stronę przez `PageLayout` (`PdfViewerVersionPages`, wiersz 3 inwentarza K3). Kontrakt: `BeamDocs_Security_Privacy_Architecture.md` → „Derived editing base”; wiersz w `PROTECTED_DECISION_REGISTRY.md`. Testy: `DerivedEditingBaseProviderTest`, `CommittedLayoutReaderTest`, `EditingBaseStoreTest`, `PdfViewerVersionPagesTest`, `PdfViewerViewModelTest`, `ShareManagerTest`, `AndroidSensitiveOperationCacheCleanerTest`, `ProcessLeftoverSweepTest`, `ProcessLeftoverOwnerBindingTest`, `FileProviderHardeningConfigTest` (JVM) i `DerivedEditingBaseInstrumentedTest` (AC2, `BeamDocs_D1`).
- **R3b, scalone 27.11.2026 (#355, `d8d7ee57`):** edytor Fill pracuje na indeksach wyświetlanych; jedyne mapowanie w `SigningRevisionMapping` (`withRevision`: źródło → wyświetlanie i rewizja otwarta z układem; `revisionElements()`: wyświetlanie → źródło). Wczytany układ trafia do `saveRevision` bez zmian; `EditableRevision.layout` i układ w `saveRevision` bez `null`. Blokada R1 zdjęta: zatwierdzony układ inny niż źródłowy otwiera się i zapisuje; payload, który się nie dekoduje, dalej odmowa; dokument bez stron → `Unreadable`; „brak payloadu = układ źródłowy” rozstrzyga jedno miejsce (`CommittedRevision.readPayload`), wspólne dla repozytorium i `CommittedLayoutReader`. Wykrywanie pola: szew `SignatureFieldTextRecognizer` (ML Kit w produkcji), geometria i strona są wyświetlane, bo `renderPage` czyta bazę pochodną. Wiersze 4, 5 i 6 inwentarza K3 zamknięte. Kontrakt: `BeamDocs_Project_Memory.md` → „Fill on the displayed layout”. Testy: `SignDocumentPageLayoutTest`, `DocumentRevisionSigningRepositoryTest`, `DocumentRevisionLayoutSaveTest`, `SaveDocumentRevisionUseCaseTest` (JVM), `FillOnPageLayoutInstrumentedTest` (oba testy akceptacyjne z sekcji 4.2 na `BeamDocs_D1`; rozpoznawanie ML Kit nie jest objęte testem). Etykieta TalkBack „strona N” liczona w czystym pomocniku (`spokenPageNumber`), bez testu Compose.
- **R3c, zbudowane na `codex/page-tools-r3c` (28.11.2026, zakres rev 4 zatwierdzony przez Rafaela 28.11.2026, „Tak, wariant B”):** komunikat o stronach bez OCR podaje numery wyświetlane rewizji pokazanej w Detail, tylko przez `PageLayout.displayIndexOf` (K3; OCR dalej na źródle, P5-a). Kolejność decyzji: pokrycie nieznane albo pełne → brak komunikatu; `Source` → indeks źródłowy + 1; `Applied` → numer wyświetlany, indeks spoza układu albo pokrycie innej liczby stron niż układ → sam tytuł; `Unknown` → sam tytuł. Układ czyta `CommittedPageLayoutQuery` (`:domain:documents`) w implementacji `CommittedLayoutReader` przez `DocumentRevisionReader.withLayoutPayload`: sam payload edycji, nigdy podpis, dekodowanie na tym samym kontekście IO, wymazanie w `finally`; inna rewizja niż pokazana, zła liczba stron, brak wiersza albo payload nieczytelny → `Unknown`. Klasyfikacja „brak / zdekodowany / niedekodowalny” wydzielona do `classifyCommittedPayload` (wspólna dla `readPayload` i nowego odczytu). Zapytanie tylko przy JSON-ie OCR i `revision > 0`; błąd → `Unknown`, bez logu. Panel łączy pokrycie z układem tylko z tego samego JSON-u; przy różnicy zostaje ostatni zgodny komunikat (wariant B, `chooseOcrCoverageNotice`). Wiersz 1 inwentarza zamknięty. Poza zakresem: luka wymazania w `DocumentRevisionReader.read()` (osobny slice prywatności; zamknięta 28.11.2026 na `codex/revision-read-wipe`, PR #PRNUM: `read()` zeruje każdy odszyfrowany bufor na każdym wyjściu bez zwrócenia `Read`, w tym przy anulowaniu na granicy `withContext`; wpis „Full revision read” w `BeamDocs_Security_Privacy_Architecture.md`) i rozwiązywanie miniatury w `CommittedLayoutReader.read(documentId)`. Testy: `OcrCoverageNoticeTest`, `OcrViewerTextTest`, `CommittedLayoutReaderTest`, `DocumentRevisionReaderTest`, `DocumentDetailViewModelTest` (JVM), `DetailOcrCoverageNoticeLayoutInstrumentedTest` (`BeamDocs_D1`).
- **Poprawione fakty (R3a):** pierwotny plan mówił o celu „za selektorem” — selektor nie ma PDFBox, stąd dostawca; „bezpieczny zakres odczytu” dla bazy nie wystarcza, bo `SecureDocumentRead/` jest korzeniem `FileProvider`.
- **Pliki (całe R3, pierwotnie):** wariant T1 wybrany w R0 — dostawca pochodnej bazy za `DocumentPdfAccess`/selektorem pod osobnym, jawnie nazwanym celem (`EDITOR` zostaje surowym źródłem, sekcja 4.2), `PdfViewerViewModel` (`EDITING_BASE`), `PdfSigningRepository.renderPage` (podgląd Fill i wykrywanie pola); czyszczenie przy wyjściu i App Lock; pozycje 1, 3, 4, 5 i 6 inwentarza K3 (sekcja 4.3).
- **Testy:** oba testy akceptacyjne z sekcji 4.2 (drugi zapis nie stosuje układu ponownie; wykrywanie pola na stronie przeniesionej i obróconej); macierz celów `DocumentPdfSelector` (OCR/SMART/ORIGINAL_*/EDITOR dalej źródło), `DocumentPdfSelectionBoundaryTest`; podpis postawiony na obróconej stronie w edytorze ląduje w tym samym miejscu w aktualnym PDF (porównanie renderów); element dodany w edytorze na wyświetlanej stronie 3 przy układzie `3–1–2` zapisuje się jako źródłowa strona 2 (`pageIndex` 1) (K2); baza znika po wyjściu i po App Lock.
- **Bramki:** `:data:documents:testDebugUnitTest`, `:feature:document:testDebugUnitTest`, `:feature:document:connectedDebugAndroidTest` (wybrane), `-Mode kotlin`. R3a dodatkowo: `:data:signatures`, `:domain:documents`, `:core:storage`, `:feature:signatures` (testy jednostkowe), `:app:testDebugUnitTest` (powiązania i architektura), `:data:signatures:connectedDebugAndroidTest` (`DerivedEditingBaseInstrumentedTest` na `BeamDocs_D1`).
- **Chronione:** prywatność/bezpieczny odczyt; App Lock bez zmian zachowania.

### R4 — kopia zapasowa

- **Pliki:** `:data:backup` — `BdbakRevisionEntries`, `BdbakRestorePreparation` przez kodek v3; bez zmiany formatu archiwum.
- **Kolejność wdrożenia:** odczyt v3 w kopii zapasowej musi być na `main`, zanim zapis v3 trafi do użytkownika (żadna wersja aplikacji nie może pisać payloadu, którego jej własny restore nie przyjmie). R2 i R4 lądują razem albo R4 przed włączeniem zapisu.
- **Testy:** obrót i zmiana kolejności przeżywają backup → restore (merge-as-new); payload v2 odtwarza się jak dziś; zły układ → restore odrzucony przed publikacją, biblioteka bez zmian; zwykła kopia folderowa = aktualny PDF.
- **Bramki:** `:data:backup:testDebugUnitTest`, `-Mode kotlin`.
- **Chronione:** backup/restore.
- **Zakres zatwierdzony przez Rafaela 27.11.2026 („Tak, ruszaj”), zbudowany — tylko testy i dokumenty, bez zmiany kodu produkcyjnego w żadnym module:** odczyt i zapis v3 w kopii zapasowej już używają jednego `BdbakRevisionBinding.decode` → `EditableDocumentElementsCodec.decode(…, pageCount)`, więc R4 przypina kontrakt testami (żadnej luki, która wymagałaby poprawki). Testy:
  - A1 (`RevisionArchiveRestoreTest.aBrokenPageLayoutInTheArchivedPayloadFailsBeforeAnythingIsReserved`): uwierzytelnione, poza tym poprawne archiwum, w którym jedyną wadą jest układ w payloadzie rewizji (obrót 45°, powtórzony, brakujący i spoza zakresu indeks, długość układu różna od liczby stron) → `restored = 0, failed = 1` i nic nie zarezerwowane ani zapisane; kontrola `theSameArchiveWithAnUnbrokenPageLayoutRestores` (to samo archiwum bez wady przechodzi).
  - A1b (`PopulatedLibraryRestoreFailureTest.anAuthenticatedArchiveWithABrokenPageLayoutRefusesTheWholeRestore`): poprawny dokument przed dokumentem ze złym układem, na zapełnionej bibliotece → cały restore odrzucony (`COMMIT_FAILED`), stan równy stanowi sprzed restore, zero rezerwacji; łapie częściowy restore pierwszego dokumentu.
  - A2 (`RevisionArchiveRestoreTest.aBackupRunsPageLayoutRestoresFromTheArchiveItWrote`, `aLayoutOnlyRevisionRestoresFromTheArchiveABackupRunWrote`): bajty zapisane przez `RunEncryptedBackupUseCase` (prawdziwy planer i writer) → etap → plan → zatwierdzenie; kolejność `3–1–2` i obrót 90° na właściwym indeksie źródłowym, powiązanie z nowym źródłem i nową migawką podpisu; rewizja tylko z układem: pusta lista elementów, brak migawki podpisu.
  - A3 (już pokryte, bez nowego testu): payload v2 odtwarza się jako układ źródłowy — `PreservedBdbakArchiveRestoreTest.aV4ArchiveWithAV2ElementsPayloadRestoresTheEditedDocument` i `PreservedBdbakRestoreDeviceTest` (D1, R1). A4 (już pokryte): kopia folderowa = aktualny PDF — macierz celów `DocumentPdfSelectorTest` (`PLAIN_BACKUP`, selektor nie czyta payloadu) i `ExternalPdfBackupWriterTest`.
  - Dowód mutacją: dopuszczenie 45° w `PageLayout.of` → czerwone `aBrokenPageLayoutInTheArchivedPayloadFailsBeforeAnythingIsReserved` (przypadek „rotation 45”) i A1b; zgubienie układu w `reboundTo` → czerwone oba testy A2 i `aPageLayoutSurvivesBackupAndRestoreUnchangedApartFromRebinding`. Po przywróceniu zielone. Nowy preserved archiwum nie powstaje (R4 nie zmienia formatu ani payloadu). Bliźniak urządzeniowy A1b w `BdbakRestoreFailureDeviceTest` poza zakresem (ta sama ścieżka odmowy co niedekodowalny payload).

### R5 — UI w Detail

> **Zmienione przez P4-b (26.11.2026):** zamiast trybu „Obróć stronę” na stronie w widoku powstaje ekran „Edytuj strony” z siatką miniatur, na którym są obrót i zmiana kolejności, z jedną sesją „Zapisz” / „Anuluj”. Budowany w kroku 3 `WORK_ORDER_PLAN.md`, po Redesign B. Czy siatka potrzebuje nowej trasy nawigacji (obszar chroniony), rozstrzyga tabela zakresu R5. Szczegóły plików i zachowania poniżej opisują wariant a i trzeba je przepisać przed R5.

- **Pliki:** `DetailOverflowSheetContent.kt` (wejście P4), tryb obracania na powierzchni Detail (nowy plik, nie dopisywać do plików bliskich limitu), `DocumentDetailViewModel.kt` (326/400 — stan trybu w osobnym holderze), komunikat po zapisie (`fill_sign_changes_saved` albo nowy klucz), nowe klucze `core/ui/src/main/res/values*/strings.xml` we wszystkich 8 językach (en, pl, de, es, fr, it, nl, pt).
- **Zachowanie:** strona w widoku; „Obróć” obraca podgląd od razu (szkic); przewijanie do innych stron; „Zapisz” wyłączone bez zmian; wyjście ze zmianami pyta Zapisz / Odrzuć / Kontynuuj jak w Fill; strona z elementami — wyjaśnienie zamiast akcji (P3); dokument ponad limitem lub zaszyfrowany — powód zamiast akcji; w poziomie przyciski w bocznej kolumnie (reguła Detail z 2026-09-14).
- **Testy:** stan trybu (JVM), semantyka i ogłoszenie obrotu (instrumented), pytanie przy wyjściu, blokada P3.
- **QA A065:** skan bokiem → obrót → zapis → lista/Detail/udostępnienie/druk; prawdziwa strona pozioma; obrót, potem podpis; podpis, potem próba obrotu tej strony; „Pokaż oryginał”; App Lock w trakcie trybu; PL/DE 150 %/200 %, pion/poziom.
- **Bramki:** `:app:testDebugUnitTest --tests "*localization*"`, testy `:feature:document`, `-Mode kotlin`, bramka UI przed PR.
- **Chronione:** główny przepływ, akcje Detail, klucze lokalizacji (tylko nowe klucze; `pdf_viewer_rotate_view` zostaje).

### R6 — zamknięcie etapu 1

- Wpisy „target” w dokumentach właścicielskich zmienić na „implemented”; status w tym planie i w `docs/README.md`; pozycja Roadmapy. Otwarte pozostałości QA zapisane w statusie.

### Etap 2 — przycięcie (tylko po P6 = b/c)

- **C0:** spike CropBox: renderer Androida, miniatura, A4, podpis (`SignatureOverlayGeometry` już uwzględnia offset CropBox); pomiar; tekst ukryty przez CropBox w udostępnionym pliku (potwierdzenie ryzyka prywatności).
- **C1:** układ stron rozszerzony o CropBox w kodeku (v3 albo v4, zależnie od tego, czy C0 pokaże potrzebę zmiany formatu); te same reguły P3 i resetu.
- **C2:** UI kadrowania w trybie stron, z wyraźnym tekstem, że przycięcie ukrywa krawędzie i nie usuwa treści.
- **C3:** zamknięcie jak R6.

## 7. Obszary chronione — tabela zakresu do zatwierdzenia

| Obszar (`AGENTS.md`) | Co się zmienia | Etap | Co zostaje nietknięte |
|---|---|---|---|
| Semantyka zapisu (scan/import/save) | Nowy rodzaj rewizji: układ stron. Reset tylko przy pustej liście elementów, zerowych obrotach dodatkowych **i** kolejności źródłowej; samo przestawienie stron przy pustej liście elementów to pełnoprawna rewizja | R1–R2 | Skan, import, PostScan, zapis nowego dokumentu, nazwy plików |
| Model danych | Payload rewizji v3 (zaszyfrowany); bez migracji Room przy T1 = pochodna baza | R1, R4 | Schemat Room, kolumny artefaktów, format archiwum `.bdbak` |
| Przepływ niszczący | Brak nowej akcji usuwającej; wycofanie poprzedniego wyniku przez istniejący `ArtifactRetirement` | R2 | Usuwanie dokumentów, kosz, usuwanie zbiorcze |
| Główne przepływy | Nowa akcja „Edytuj strony” w „Więcej” w Detail i ekran z siatką miniatur (P4-b); ewentualna nowa trasa rozstrzygana w zakresie R5 | R5 | Rail Udostępnij/Wypełnij/Przypomnij, `pdfViewer/{id}` |
| Podpisy / Fill and Sign | Zdanie kontraktu o resecie (K1); blokada obrotu strony z elementami; `pageIndex` elementu jako indeks źródłowy i mapowanie w edytorze (K2) | R1–R3 | Umieszczanie elementów, źródła podpisu, limity, rendering bitmapowy (D3) |
| Prywatność / bezpieczeństwo | Pochodna baza edycji w bezpiecznym zakresie odczytu | R3 | FileProvider, App Lock, secure window, logi |
| Backup / restore | Kodek v3 w odczycie i zapisie wpisów rewizji | R4 | Format archiwum, kryptografia, merge-as-new |
| Lokalizacja | Tylko nowe klucze | R5 | Istniejące klucze, w tym `pdf_viewer_rotate_view` |
| OCR w tle, Smart Organization | Nic w działaniu OCR (P5-a); odwołania do stron OCR przeliczane przez mapowanie (K3) | R0 (inwentarz), R3/R5 | OCR zostaje przy źródle, brak ponownego OCR |
| Billing / Free-Pro | Nic teraz; kierunek Free (P7) wpisany do kroku 6 | — | Licznik dokumentów, bramki Pro |

## 8. Kolejność i kolizje z planem Fill UX

- Etapy R0, R1, R2 i R4 nie dotykają plików z `FILL_SIGN_UX_POLISH_PLAN.md` (gesty, ramka, pasek, `PdfViewerPageContent.kt`, `SignDocumentSession.kt`, `DetailEditor*`).
- R3 dotyka `PdfViewerViewModel` i drogi wejścia edytora; R5 dotyka Detail i `strings.xml`. Oba ruszyć dopiero po scaleniu pakietu A planu Fill UX albo uzgodnić rozłączne pliki przed startem.
- `docs/README.md` → Implementation Plans: obie gałęzie dopisują wpis na górze listy; konflikt jest tekstowy i trywialny.

## 9. Weryfikacja — podsumowanie

| Etap | Komendy |
|---|---|
| R0 | `codex_check.ps1 -Mode docs`, `git diff --check`, `codex_check.ps1 -Mode kotlin` (kompiluje sondy); sondy na A065: `.\gradlew.bat :data:signatures:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.signatures.data.PageLayoutCostProbeInstrumentedTest" "-Pandroid.testInstrumentationRunnerArguments.pageLayoutProbe=true"` oraz `.\gradlew.bat :data:ocr:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.ocr.data.OcrSidewaysPageProbeInstrumentedTest" "-Pandroid.testInstrumentationRunnerArguments.ocrSidewaysProbe=true"` (do obu można dodać `gitCommit=<sha>`) |
| R1 | `:domain:documents:test`, `:domain:signatures:test`, `:data:signatures:testDebugUnitTest`, `:data:backup:testDebugUnitTest`, `PreservedBdbakRestoreDeviceTest` na emulatorze, `-Mode kotlin` |
| R2 | `:data:signatures:testDebugUnitTest`, `:data:documents:testDebugUnitTest`, `:data:signatures:connectedDebugAndroidTest`, `-Mode kotlin` |
| R3 | `:data:documents:testDebugUnitTest`, `:feature:document:testDebugUnitTest`, wybrane `connectedDebugAndroidTest`, `-Mode kotlin`; R3a także `:data:signatures`, `:domain:documents`, `:core:storage`, `:feature:signatures`, `:app:testDebugUnitTest` i `DerivedEditingBaseInstrumentedTest` na `BeamDocs_D1` |
| R4 | `:data:backup:testDebugUnitTest`, `-Mode kotlin` |
| R5 | testy `:feature:document`, `:app:testDebugUnitTest --tests "*localization*"`, `-Mode kotlin`, bramka UI, QA A065 |

Komendy i tryby bramek: `docs/codex/COMMANDS.md`.

## 10. Status

| Etap | Stan |
|---|---|
| Plan 1.0 | Napisany 23.10.2026 na `codex/page-tools-plan` |
| Plan 1.1 | 26.11.2026: P1–P7 rozstrzygnięte (sekcja 4.1, P4-b, kontrakty K1–K3); następny R0 po zgodzie na jego tabelę zakresu |
| Plan 1.2 | 26.11.2026: zakres R0 zatwierdzony przez Rafaela (wariant A: dokumenty + sondy w jednym PR, z poprawkami z recenzji); sekcja 2 odświeżona na `c1bfd223`; kontrakt odbiorców źródła (4.2); inwentarz K3 (4.3) |
| R0 | Gotowe na `codex/page-tools-r0` (26.11.2026): dokumenty, kontrakt odbiorców źródła, inwentarz K3, sondy; A065: T1 → baza pochodna (60 ms), T3 → 150 stron / 50 MB bez elementów (574 ms, bez OOM), P5 → bez zmian. Scalone 26.11.2026 (#348, `f05345d6`) |
| R1 | Scalone 26.11.2026 (#349, `837154b0`): `PageLayout`, kodek payloadu v3, reguły K1/P3-a/K2, blokada układu innego niż źródłowy do R3, archiwum `v4-f05345d6.bdbak` |
| R2 | Gotowe na `codex/page-tools-r2` (26.11.2026): zapis układu w rewizji (`PageLayoutPdfWriter`, mapowanie stempli K2, P3-a i liczba stron w repozytorium, limity w `SignedCopyValidation`); testy JVM i I1–I7 na `BeamDocs_D1`. Scalone 26.11.2026 (#350, `9aec0e50`) |
| R4 | Gotowe na `codex/page-tools-r4` (27.11.2026): testy kopii zapasowej układu stron (A1, A1b, A2) i dowód mutacją, bez zmiany kodu produkcyjnego. Scalone 27.11.2026 (#351, `44b6201b`) |
| R3a | Gotowe na `codex/page-tools-r3` (27.11.2026): pochodna baza edycji (dostawca, katalog prywatny, czyszczenie, przeglądarka i `renderPage`, mapowanie strony przy przełączaniu wersji), bez zmian widocznych dla użytkownika. Scalone 27.11.2026 (#352, `827bcd03`) |
| R3b | Gotowe na `codex/page-tools-r3b` (27.11.2026): mapowanie K2 w edytorze Fill, zdjęcie blokady R1, układ bez `null`, szew rozpoznawania dla wykrywania pola. Scalone 27.11.2026 (#355, `d8d7ee57`) |
| R3c | Gotowe na `codex/page-tools-r3c` (28.11.2026): numery wyświetlane w komunikacie o stronach bez OCR, odczyt samego układu z payloadu edycji (bez podpisu, wymazany na kontekście IO), wariant B przy przejściu `Loaded` → `Enriched`; JVM i `DetailOcrCoverageNoticeLayoutInstrumentedTest` na `BeamDocs_D1`. Czeka na PR i „scal” |
| R5, R6 | TODO |
| Etap 2 (C0–C3) | Zależny od P6 |
