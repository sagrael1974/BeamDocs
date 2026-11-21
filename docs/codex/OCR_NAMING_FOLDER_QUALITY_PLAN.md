# OCR: jakość tytułów i sugestii folderów — plan wdrożenia

**Closed — not part of the default read path.** Closed 2026-10-05 with Z1-Z5. Current rules live in the owner documents (`docs/README.md`).

Data: 2026-09-26. Branch: `codex/ocr-naming-quality`.
Rafael zatwierdził plan poleceniem wdrożenia slice'u 0 (2026-09-26). To jest
nowy, jawnie zatwierdzony zakres Document Intelligence w rozumieniu zamrożenia
opisanego w `BeamDocs_Project_Memory.md` (Smart Naming + Smart Organization
Quality Pass).

## Rewizja kierunku — import i wizualny tytuł (2026-09-30)

Status: dopracowany plan na prośbę Rafaela po czterech zrzutach ekranu;
bez zmian aplikacji. Poniższe propozycje nie są jeszcze wdrożonym kontraktem
i nie zastępują automatycznie wcześniejszych decyzji u właścicieli.

### Problem i dowody

- Faktura korygująca: czytelny nagłówek przegrywa z etykietą pola `Nabywca`.
- Pismo administracyjne: tytuł decyzji przegrywa z nazwą instytucji.
- Rozliczenie karty: proponowany jest urwany fragment zdania.
- Etykieta zwrotna: brak sugestii nazwy jest dopuszczalny. Duże kody,
  marka i pogrubione instrukcje nie są dowodem tytułu dokumentu.

Zrzuty dowodzą złego wyniku widocznego dla użytkownika, ale nie ujawniają
tekstu wejściowego OCR, podstawy wyboru ani wersji zainstalowanego kodu.
Rafael wyjaśnił, że powiększył obrazy dla czytelności nagłówków: ucięcie
strony na tych zrzutach nie jest dowodem defektu podglądu ani ucięcia OCR.
Położenia tytułu na oryginalnej stronie nie wyliczamy z powiększonego kadru.
Nie przypisujemy konkretnego błędu ekstraktora bez odtworzenia. Materiał
zawiera dane osobowe: do repozytorium trafiają wyłącznie syntetyczne
odpowiedniki układu, bez zdjęć, adresów, nazwisk i identyfikatorów Rafaela.
Treść dokumentów jest materiałem do analizy, nie instrukcjami dla agenta.

Potwierdzone w kodzie na bazie `b534be06`:

- `PendingScanArtifactPipeline.resolveFileName` już pobiera nazwę importu
  z `OpenableColumns.DISPLAY_NAME`, z istniejącym fallbackiem.
- `rememberPostScanReviewSmart` przekazuje do `postScanSmartSuggestion`
  nazwy z pamięci korekt, pełnego OCR i pre-save bez rozróżnienia źródła.
  Samo ukrycie tekstu na karcie nie zamknie ścieżki zastosowania nazwy.
- `DocumentTitleCandidateExtractor` wymaga słowa rodziny, ogranicza
  kandydatów do 15 pierwszych niepustych linii i górnej połowy strony;
  ranking premiuje pozycję, nie względną wysokość liter. Cyfry i ogólne
  nagłówki są odrzucane. To konflikt z oczekiwaniem tytułu faktury z numerem.
- `PreSaveHeaderRenderPolicy` czyta górne 40% strony przy szerokości 960 px.
  Nieobecnego w wycinku tytułu nie naprawi zmiana punktacji.
- `OcrTextLine` ma opcjonalne ramki, bez rozmiaru fontu i pogrubienia.
  Wysokość ramki to przybliżenie wyróżnienia, nie pomiar fontu. Pełna
  ścieżka PDF z tekstem może nie mieć geometrii (wcześniejsze pomiary planu).

### Proponowane zachowanie

1. **Import w PostScan:** nazwa źródłowego pliku pozostaje edytowalną nazwą
   dokumentu, zgodnie z istniejącą obsługą rozszerzenia i fallbacku. Bez
   automatycznego czyszczenia UUID, skracania czy zamiany na tytuł OCR.
   Smart proponuje wyłącznie folder; wszystkie źródła sugestii nazwy są
   wyłączone dla tego przepływu, także pamięć korekt. Zatwierdzenie folderu
   nie zmienia nazwy i nie zapisuje akceptacji niewidocznej sugestii nazwy.
   Brak pewnego folderu oznacza brak propozycji, a nie zgadywanie.
2. **Nazywanie skanów:** rzeczywisty, bezpieczny nagłówek ma pierwszeństwo
   przed wystawcą. Względna wielkość tekstu, wydzielenie i układ wspierają
   wybór; pogrubienie dopiero po wykazaniu dostępnego, wiarygodnego sygnału.
   Wielkość ani grubość nie obchodzą filtrów treści i prywatności.
3. **Nagłówki z numerem:** rozpoznać rodzinę i bezpieczny rdzeń, np.
   `Faktura korygująca` oraz `Änderungsbescheid`, bez danych klienta.
   Jest to proponowana zmiana pierwszeństwa względem ogólnych nagłówków
   z 2026-09-26. Numer pozostaje ograniczony istniejącą polityką Detailed;
   nie kopiujemy całego nagłówka z identyfikatorem tylko dlatego, że jest duży.
4. **Brak wyraźnego tytułu:** zachować sprawdzone fallbacki wystawca → typ
   → brak sugestii, ale dopiero po kontroli etykiet pól i fragmentów zdań.
   Nie wybierać największego napisu ani pierwszej pogrubionej linii w ciemno.
5. **Granica zakresu:** pierwszy etap dotyczy importu w PostScan. Globalne
   wyłączenie sugestii nazw dla importów również w Detail wymaga osobnego
   rozstrzygnięcia; nie wprowadzamy go milcząco. Zapisanych nazw nie zmieniamy.

### Kolejność i zakres wdrożenia

| Etap | Zakres / miejsca | Weryfikacja i warunek ukończenia |
|---|---|---|
| R0 — odtworzenie | Syntetyczne odpowiedniki czterech układów w istniejącym korpusie i harnessie `OcrImageQualityPages`; istniejąca sonda pre-save/pełny OCR | Osobno odczyt, kandydaci, odmowy, zwycięska podstawa i widoczna sugestia. Warianty: większy adres/logo/kod niż tytuł, tytuł niżej niż 40%, tekst PDF bez ramek. Pomiar przed zmianą; nie nazywać syntetycznego wyniku weryfikacją prywatnego PDF. |
| R1 — import tylko z folderem | `PostScanReviewSmart.kt`, `PostScanSmartPrefill.kt`, konsumenci karty, arkusza i zapisu; istniejące testy PostScan. Jeden właściciel decyzji zależnej od źródła, użyty przez wszystkich konsumentów | Import: 0 pokazanych/zastosowanych nazw ze wszystkich trzech źródeł; ręczna edycja przeżywa późny wynik i odtworzenie stanu; akceptacja folderu zachowuje nazwę. Skan bez regresji. Folder istniejący/nowy/brak/niejednoznaczny. |
| R2 — widoczność tytułu | `PreSaveHeaderRenderPolicy.kt`, `PreSaveHeaderPageReader.kt` i ich testy, tylko jeżeli R0 potwierdzi ucięcie | Porównać obecny wycinek z ograniczonym odczytem całej pierwszej strony: trafność, czas, pamięć i jakość małego tekstu. Wybrać wariant na pomiarach; nie zwiększać po prostu wycinka przy utracie rozdzielczości ani nie blokować Save. |
| R3 — wyróżniony bezpieczny nagłówek | `DocumentTitleCandidateExtractor.kt`, `DocumentTitleExtractor.kt`, `GenericDocumentHeaderGrammar.kt`, istniejące słowniki/krótkie formy i testy; `DocumentNamingPolicy` pozostaje wspólnym właścicielem wyboru | Względna wysokość na tej samej stronie/orientacji; progi na zbiorze strojenia, osobny zbiór walidacyjny. Kontrola limitu 15 linii i odmów przed rankingiem. Większe etykiety pól, nazwiska, kody, logo i zdania nie wygrywają. Bez ramek brak fikcyjnej premii. |
| R4 — pogrubienie, warunkowo | Najpierw pomiar możliwości obecnych adapterów OCR/PDF; bez nowego SDK, migracji czy utrwalania kandydatów w tym zakresie | Jeśli sygnału brak albo myli bold z niską jakością skanu, odroczyć i jawnie zgłosić ograniczenie. Nie używać samych wersalików jako dowodu pogrubienia. |

Przed edycją Kotlin sprawdzić rozmiary dotykanych typów i wydzielić
odpowiedzialności wymagane przez Development Rules. Nie powiększać już
przerośniętego ekstraktora kolejną tabelą wyjątków. Dokładne dodatkowe pliki
konsumentów R1 ustalić przy prześledzeniu zastosowania i zapisu, przed edycją.

### Kontrakty, sprawdzenie i ograniczenia

- R1 dotyka chronionego przepływu importu/Smart: promować przyjęty zakres
  do Project Memory i App Flow, jawnie zastępując regułę pre-save S3
  „pochodzenie scan/import nigdy nie ukrywa nazwy”. Nie zmieniać
  klasyfikatora ani progów folderów, zapisu PDF, harmonogramu OCR i tras.
- R3 wymaga jawnego zastąpienia kontraktu odrzucania ogólnych nagłówków
  u właściciela polityki nazw. Ochrona medyczna, tożsamości, danych osób,
  limit długości oraz zgoda użytkownika pozostają obowiązujące.
- Pomiary nazw silnika raportować oddzielnie od widoczności w UI: ukrycie
  nazw importów nie jest poprawą trafności OCR. Osobne mianowniki dla skanu,
  importu, pełnego OCR, pre-save i przypadków bez geometrii. Foldery osobno.
- Każdy etap kodowy: testy właściwego modułu, pełne
  `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin`
  i `git diff --check`. R2/R3 dodatkowo
  `powershell -ExecutionPolicy Bypass -File .\scripts\ocr_image_qa.ps1`:
  obecne 480 przypadków oraz nowe przypadki raportowane oddzielnie,
  poprawne/błędne/abstencje, zero przecieków, analiza każdej nowej pomyłki.
- R1: QA na urządzeniu karty i arkusza folder-only oraz zapisu i ponownego
  otwarcia, PL/DE, 100/150/200% font scale. Oryginalnych PDF nie mamy;
  dokładna diagnoza czterech rzeczywistych dokumentów pozostaje niezweryfikowana.
- Etapy osobno commitowane i odwracalne; bez migracji i zmian historycznych
  nazw. Bieżąca rewizja jest dokumentacyjna: bramka `-Mode docs`.

### R0 — pomiar syntetyczny (2026-09-30)

- `ImageSmokeRevisionTemplates`: osobne 12 układów × 5 renderingów = 60
  przypadków; bazowe 480 bez zmian. Cztery rodziny: korekta PL z numerem,
  decyzja DE, rozliczenie karty DE i etykieta zwrotna DE; wariant normalny,
  większy napis rozpraszający i nagłówek poniżej 40% strony. Renderuje je
  istniejący `OcrImageQualityPages`. Oczekiwania zapisano przed pomiarem.
- Sonda `probeCases=r0_`, telefon A065 / Android 16, obie ścieżki, bez zmian
  produkcyjnych. Wynik silnika / wynik pre-save (każda rodzina: 15 przypadków):

  | Rodzina | Pełny OCR | Pre-save |
  |---|---|---|
  | Korekta | 0 poprawnych, 5 wystawców, 10 abstencji | 0 poprawnych, 1 wystawca, 14 abstencji |
  | Änderungsbescheid | 14 poprawnych, 1 błąd odczytu | 10 poprawnych, 5 abstencji |
  | Karta | 0 poprawnych, 15 abstencji | 0 poprawnych, 6 fragmentów zdania, 9 abstencji |
  | Etykieta zwrotna | 15 poprawnych abstencji | 15 poprawnych abstencji |

- Odczyt: we wszystkich 20 wariantach `below_crop` pre-save nie widzi
  nagłówka; pełny odczyt widzi niżej położony tekst. W decyzji 5/5 utraconych
  nazw pochodzi z tego wycinka. Jeden błąd pełnego OCR to `Änderungstbescheid`
  (rozmyty wariant z większym napisem), nie wybór instytucji.
- Kandydaci i odmowy: replay tekstu syntetycznego na JVM
  (`VisualTitleRevisionProbeTest`) pokazuje `FIELD_VALUE` i
  `RECIPIENT_CONTEXT` dla korekty (numer i poprzedzające `Nabywca`),
  `AMBIGUOUS_CANDIDATES` dla dwóch linii karty i brak kandydata dla etykiety.
  Osobny test z ramkami potwierdza: zwiększenie wysokości pojedynczego
  nagłówka z 0,015 do 0,04 strony nie zmienia jego punktacji.
- Podstawa i sugestia: sonda zapisuje linie z ramkami, encje, podstawę nazwy,
  prywatność i `PreSaveHeaderProposal` do dodatkowego pliku testu, bez logcat.
  Fragment karty przechodzi w pre-save w 6 przypadkach (5 `below_crop` i
  normalny rozmyty), gdy drugi tytuł nie konkuruje. To odtworzony mechanizm
  wyboru fragmentu, nie dowód przyczyny prywatnego dokumentu.
- Granice: replay JVM nie jest OCR ani replayem zmierzonych ramek; pełna
  nazwa silnika nie oznacza pokazania jej przez UI. Brak danych prywatnego
  PDF i nieodtworzony wynik `Nabywca` jako nazwa oraz instytucja zamiast
  poprawnie odczytanego `Änderungsbescheid`. Ten mały korpus nie stroi progów.
  Weryfikacja syntetyczna: sonda urządzeniowa i testy JVM. Wyniki prywatnych
  oryginałów, dostarczonych później, opisano osobno poniżej.

### R0 — dostarczone oryginały (2026-09-30)

- Cztery PDF przekazane przez Rafaela odczytano lokalnie na A065 / Android 16.
  Pełna ścieżka korzystała z natywnej warstwy tekstowej; pre-save z OCR obrazu.
  Raport zawiera wyłącznie kody wyniku, liczby linii i geometrię. PDF nie są
  fixture'ami repozytorium; kopie sondy usunięto po odczycie.
- Rozliczenie karty: pełny odczyt wybiera fragment zdania, pre-save wystawcę.
  Wizualny nagłówek jest odczytany w obu ścieżkach; w pre-save zajmuje
  około 34,3–35,5% wysokości strony, ale nie jest dopuszczonym tytułem.
- Korekta: pełny odczyt odtwarza wynik `Nabywca`, pre-save wybiera wystawcę.
  Rzeczywisty nagłówek z numerem jest odczytany, ale odrzucony jako tytuł.
  W pre-save zajmuje około 5,7–7,0% wysokości strony.
- Decyzja urzędowa: obie ścieżki wybierają wystawcę. Nagłówek z numerem jest
  odczytany, lecz odrzucony; w pre-save zajmuje około 38,2–39,9% strony.
  Dla tego oryginału nie potwierdzono ucięcia przez wycinek 40%.
- Etykieta zwrotna: obie ścieżki wstrzymują sugestię nazwy. Brak mocnego
  tytułu odpowiada charakterowi układu.
- Wniosek do R2/R3: synthetic `below_crop` dowodzi ograniczenia wycinka,
  ale dostarczone trzy błędne nazwy wymagają przede wszystkim korekty
  dopuszczania i rankingu tytułów. Nie należy zwiększać wycinka na podstawie
  tych oryginałów. R1 nie zmienia odczytu ani rankingu skanów.
- Weryfikacja R0: 60 syntetycznych przypadków na urządzeniu, cztery prywatne
  oryginały w obu ścieżkach, testy JVM i pełna bramka `-Mode kotlin` przeszły.
  Bazowego korpusu 480 renderingów nie powtarzano: reguły OCR pozostają
  niezmienione. Pierwsze dwie próby bramki przekroczyły limit benchmarków
  25 ms; końcowy przebieg po wyłączeniu emulatora przeszedł bez zmiany progów.

### R1 — import zachowuje nazwę i przegląda folder (2026-09-30)

- Wdrożono wspólną politykę `PostScanNamingPolicy` w prezentacji PostScan
  i w `SavePostScanReviewUseCase`. Dla importu nazwa pliku pozostaje nazwą
  edytowalną; sugestie nazw z OCR, pre-save i uczenia nie trafiają do karty
  ani arkusza. Arkusz zatwierdza wyłącznie decyzję folderu.
- Zapis ignoruje niewidoczne decyzje nazwy także od starszego wywołującego;
  ręczna zmiana nazwy pozostaje zmianą użytkownika. Akceptacja i odrzucenie
  folderu kończą stan karty. Odrzucenie folderu nie odrzuca ukrytej nazwy.
- Nazwa, folder i ich decyzje przetrwają późniejsze uzupełnienie OCR oraz
  odtworzenie kompozycji; zmiana identyfikatora dokumentu tworzy nowy draft.
- Kontrakt R1 promowano do Project Memory i App Flow. Detail nadal używa
  istniejącej polityki; dodano tylko jawny zakres odmowy dla wywołań PostScan.
- Weryfikacja: testy JVM prezentacji, zapisów i odmowy; pełna bramka Kotlin;
  niezależny przegląd kodu; 8/8 testów na A065 / Android 16 (przywracanie
  stanu oraz arkusz PL/DE przy 100%, 150%, 200% czcionki).
- Nie wykonano pełnego przejścia import → zapis → ponowne otwarcie dokumentu
  w aplikacji ani instalacji nowego APK aplikacji. Testy arkusza i zapisu są
  oddzielne; ten wynik nie zastępuje końcowego QA całego przepływu.
- QA Rafaela (2026-09-30): potwierdzone dla importów. Potwierdzenie nie obejmuje
  skanów ani zmian rankingu tytułów; zakres R0/R1 pozostaje bez rozszerzenia.
  Commit aplikacyjny objęty potwierdzeniem: `b12933f1`.

### R3.0 — przyczyny na oryginałach (2026-09-30, bez zmian produkcyjnych)

- Sonda prywatna v2 (`OcrImageMissProbeInstrumentedTest`, tylko kod testowy):
  dla linii nagłówka, zwycięskiej linii i trzech najwyższych linii strony
  zapisuje pozycję, liczbę słów, flagi (cyfry, dwukropek, mała litera na
  początku, znak końca zdania), geometrię, rangę wysokości i odstępy; dla
  nagłówka z numerem także kształt ogona oraz wynik kontrfaktyczny: ta sama
  analiza po odcięciu ogona z numerem i po przesunięciu nagłówka w limit linii.
  Żadnej treści; kopie PDF i pakiet testowy usunięte z telefonu po odczycie.
  A065 / Android 16, te same cztery pliki co w R0.
- Wyniki, każdy dokument osobno (pełna ścieżka = natywny tekst PDF bez ramek;
  pre-save = OCR wycinka z ramkami):

  | Dokument | Nagłówek | Blokada | Kontrfakt |
  |---|---|---|---|
  | Korekta | pozycja 0 (pełna) / 1 (pre-save); ogon: marker + identyfikator (7 znaków, 3 cyfry), nic dalej; wysokość 1,21 × mediana, ranga 8 | wyłącznie cyfry w linii (`FIELD_VALUE`) | po odcięciu ogona tytuł dopuszczony w obu ścieżkach, 18 znaków, prywatność HIGH |
  | Decyzja | pozycja 19 w obu ścieżkach; ogon: sam identyfikator (10 znaków: 9 cyfr i 1 litera), bez markera; w pre-save najwyższa linia wycinka (1,85 × mediana), 2,5 wysokości odstępu nad nią, `top` 0,382 | `FIELD_VALUE` (cyfry) i `BODY_ONLY` (limit 15 linii); w pełnej ścieżce dodatkowo remis, zob. niżej | pre-save: samo odcięcie ogona nie wystarcza, odcięcie + pozycja w limicie daje tytuł (34 znaki, HIGH). Pełna ścieżka: po obu zmianach `AMBIGUOUS_CANDIDATES` |
  | Karta | nagłówek wizualny to 2 słowa bez słowa rodziny (nazwa produktu), pozycja 30 (pełna) / 6 (pre-save) | nie jest kandydatem: brak słowa rodziny | — |
  | Etykieta | brak nagłówka | — | najwyższe linie to kody (do 6 × mediana) |

- Karta, pełna ścieżka: wygrywa linia z pozycji 13 — 3 słowa, zaczyna się małą
  literą, kończy kropką, poprzednia linia ma 9 słów i nie kończy zdania. To
  dokończenie zdania; reguła końca zdania przepuszcza je, bo ma najwyżej 3
  słowa. Pre-save pokazuje wystawcę.
- Korekta, pełna ścieżka: nazwa `Nabywca` ma podstawę `ISSUER`. To błąd wyboru
  wystawcy (etykieta odbiorcy jako wystawca), niezależny od tytułu.
- Decyzja, pełna ścieżka — odmowy odczytane z ekstraktora (sonda v3 czyta
  kody `TitleBlockReason`, dowody i punktację kandydatów refleksyjnie; tekstu
  kandydatów nie czyta):
  1. Stan obecny: nagłówek (pozycja 19) ma `BODY_ONLY` + `FIELD_VALUE`;
     następna linia (pozycja 20: jedno słowo, 19 znaków, ze słowem rodziny,
     bez cyfr) ma `BODY_ONLY`. Obie wyłącznie z limitu 15 linii: przed
     nagłówkiem jest 19 linii, z czego 9 to dane nagłówka pisma (3 adresy,
     2 osoby, 2 wiersze tabeli, data, płatność), a 10 zwykły tekst.
  2. Po odcięciu ogona: zostaje samo `BODY_ONLY` na obu liniach.
  3. Po odcięciu ogona i zmieszczeniu w limicie (pozycja 10 albo 0): obie
     linie dopuszczone z równą punktacją (0,78 = 0,78; 0,85 = 0,85), różne
     klucze → `AMBIGUOUS_CANDIDATES`, brak tytułu, nazwa z wystawcy.
  Brak ramek nie jest więc przyczyną odmowy; przyczyny to limit linii liczony
  razem z danymi nagłówka pisma oraz remis z sąsiednią linią rodziny. W
  pre-save tej drugiej linii nie ma wśród kandydatów (jedyny kandydat to
  nagłówek), dlatego tam kontrfakt daje tytuł. Przy skanie czytanym w całości
  remis może wystąpić także z ramkami — do sprawdzenia w pomiarze R3c.
- Wnioski:
  1. Numer w nagłówku jest przyczyną w 2 z 3 błędnych nazw; w korekcie jedyną.
  2. Limit 15 linii blokuje decyzję; tam wysokość linii rzeczywiście wyróżnia
     nagłówek. W korekcie nagłówek nie jest najwyższy, a na etykiecie
     najwyższe są kody: wysokość może nominować, nie potwierdzać.
  3. Karta nie dostanie tytułu przy polityce A (nagłówek bez słowa rodziny).
     Wystawca jest bezpiecznym wynikiem zastępczym, nie realizacją celu
     „rzeczywisty wizualny nagłówek”; przypadek świadomie odłożony. Do
     naprawy teraz jest dopuszczenie fragmentu zdania.
  4. Decyzja w pełnej ścieżce na tekście natywnym wymaga trzech zmian: ogona
     (R3a), strefy nagłówka i rozstrzygnięcia remisu. Dwie ostatnie nie mają
     tam geometrii do dyspozycji; wystawca nie jest wynikiem docelowym, tylko
     stanem do czasu osobnego pomiaru (R3d).
- Ograniczenia: cztery dokumenty to dowód przyczyn, nie zbiór do strojenia
  progów. Kontrfakt zmienia wejście w sondzie, nie reguły; nie jest wynikiem
  po wdrożeniu.

### R3 — podział na slice'y (propozycja, czeka na zgodę Rafaela)

| Slice | Zmiana | Pliki | Nie zmienia |
|---|---|---|---|
| R3a — rdzeń nagłówka z numerem | ✅ Wdrożone w kształcie z sekcji „R3a — rdzeń nagłówka z numerem”; kształt (2) poniżej odrzucony po pomiarze, doszło złożenie-etykieta numeru. Pierwotna propozycja: Ogon odcinamy tylko jako ostatni element linii i tylko w dwóch kształtach: (1) marker numeru (`nr`, `Nr.`, `No.`, `numer`, `Nummer`, `#`, `n°` — lista gramatyki) + identyfikator; (2) bez markera wyłącznie długi identyfikator liczbowy: po zamaskowaniu dat i okresów co najmniej 6 cyfr. Krótkie oznaczenia z cyfrą (`PIT-37`, `B2B`, `W-8BEN`, `A1`), rok, data i okres nie są ogonem: linia zachowuje dzisiejszą odmowę `FIELD_VALUE`, więc nic nowego nie przechodzi. Kandydatem jest rdzeń przed ogonem; musi mieć słowo rodziny i przejść wszystkie dotychczasowe odmowy. Rdzeń będący ogólną etykietą (`Faktura`, `Faktura VAT`, `Rechnung`) pozostaje ogólnym nagłówkiem: wygrywa wystawca jak dotąd. Numer nie trafia do nazwy | `GenericDocumentHeaderGrammar.kt` (jedna gramatyka identyfikatora), `DocumentTitleCandidateExtractor.kt` + wydzielenie odmów do osobnego typu przed rozbudową, testy | progi 0,75/0,10, prywatność, Detailed, krótkie formy |
| R3b — odmowy pól i zdań | ✅ Wdrożone (bez etykiety odbiorcy jako wystawcy — wycięta przez koszt czasu), zob. „R3b — dokończenie zdania”. Dokończenie zdania odmawiamy tylko przy komplecie sygnałów: kandydat zaczyna się małą literą, a linia nad nim jest tekstem ciągłym (co najmniej 5 słów, bez znaku końca zdania). Przy ramkach „linia nad nim” to sąsiad wizualny z `TitleLocalContext.neighbours` (ta sama kolumna, bliski odstęp) z tym samym lewym brzegiem; linia z innej kolumny albo oddzielona odstępem nie liczy się. Bez ramek: poprzednia linia w kolejności czytania. Sama mała litera ani sam brak kropki wyżej nie odmawiają. Osobno: etykieta odbiorcy nie jest wystawcą (wspólne `TitleLocalContext.isRecipientLabel` w `IssuerValueGuard`) | odmowy tytułu, `IssuerValueGuard.kt`, testy | kolejność fallbacków, progi wystawcy |
| R3c — wyróżnienie, osobny pomiar | Pomiar wykonany, reguły brak; zob. „R3c — względna wysokość linii: pomiar”. Najpierw pomiar, bez reguły: względna wysokość linii tytułu i linii konkurencyjnych na 480 + 60 przypadkach smoke, obie ścieżki. Rodziny dzielone na strojenie i walidację przed doborem progu; oryginały tylko do walidacji. Dopiero potem propozycja: wysokość pomaga w kwalifikacji (linia rodziny poza limitem) i w rankingu, a bliski wynik dwóch tytułów nadal oznacza abstencję | sonda i raport; kod produkcyjny po osobnej zgodzie | wycinek 40% (R2) |
| R3d — strefa nagłówka bez ramek, osobny pomiar | Pomiar wykonany, reguły brak; zob. „R3d — strefa nagłówka bez ramek: pomiar”. Decyzja w pełnej ścieżce: czy dane nagłówka pisma (adres, osoba, data, tabela) mają zużywać limit 15 linii oraz czy i czym rozstrzygać remis sąsiednich linii rodziny. Pomiar na zestawach tekstowych contract/tuning/holdout przed propozycją reguły | raport JVM; kod produkcyjny po osobnej zgodzie | — |

Uwagi z przeglądu przekazane przez Rafaela 2026-09-30, uwzględnione powyżej: diagnoza pełnej ścieżki
decyzji przed wdrożeniem, identyfikator odróżniony od treści tytułu,
kontynuacja zdania z kolumną i sąsiedztwem, karta odłożona z opisanym
ograniczeniem, R3c na osobnym pomiarze z rozdzielonymi zbiorami, R2 bez zmian.
Kolejność: R3a → R3b; R3c i R3d po pomiarach.

Stan po R3a + R3b (oczekiwany, do potwierdzenia sondą): korekta — tytuł w obu
ścieżkach; karta — wystawca w obu; decyzja — bez zmiany (wystawca) do R3c/R3d.

Każdy slice: testy negatywne nazwisk i pól przez pełną analizę do pokazanej
nazwy, `codex_check.ps1 -Mode kotlin`, `ocr_image_qa.ps1` (480 bazowych + 60
R0 osobno), ponowna sonda prywatna, osobny commit. Wpis `Supersedes` w Project
Memory dla R3a (cyfra w nagłówku nie odrzuca już rdzenia z własnym tytułem).

### R3a — rdzeń nagłówka z numerem (2026-09-30, zgoda Rafaela)

- Reguła (`GenericDocumentHeaderGrammar.coreBeforeNumber`): numer odcinamy w
  całości albo wcale. Jest ostatnim słowem linii, jednym identyfikatorem
  gramatyki nagłówków, a sama linia musi go oznaczać: marker przed nim lub
  przyklejony do niego (`nr KOR/27/2026`, `No. 17`, `#4711`, `Nr.12`) albo
  złożenie-etykieta numeru przed nim (`Kundennummer`, `Aktenzeichen`), odcinane
  razem z prowadzącym do niego łącznikiem (`zur Kundennummer ...`). Marker lub
  etykieta z dwukropkiem to pole; numer rozłożony na kilka słów, cyfra albo
  etykieta numeru pozostająca w rdzeniu — brak cięcia, linia zachowuje
  `FIELD_VALUE`. Rdzeń przechodzi wszystkie dotychczasowe odmowy; ogólna
  etykieta (`Faktura VAT nr ...`) pozostaje `GENERIC_HEADER`.
- **Hipoteza 6 cyfr odrzucona, nie wdrożona.** Pomiar kształtu ogona na
  oryginałach: korekta = marker + identyfikator (3 cyfry); decyzja = łącznik +
  złożenie-etykieta + identyfikator (9 cyfr i litera), a nie goły numer. Żaden
  zmierzony nagłówek nie ma nieoznaczonego numeru, więc długość nie jest
  niczym poparta. Raport `NumberedHeaderShapeReportTest` (liczniki, bez
  treści): w 74 zredagowanych dokumentach jest 29 linii rodziny zakończonych
  nieoznaczonym słowem z cyfrą i wiarygodnym rdzeniem (2–4 cyfry: 11; 6–8
  cyfr: 18); próg 6 cyfr zacząłby ciąć 18 z nich bez żadnego dowodu, że to
  nagłówki. Nieoznaczony numer dowolnej długości
  (`Bescheid 123456789`, `PIT-37`, `B2B`, rok, data, okres) zostaje tekstem.
- Dwie osłony właściwe dla cięcia, obie wymuszone pomiarem:
  1. Osoba: rdzeń, którego słowa poza słowami rodziny mogą być nazwiskiem
     (inicjał albo więcej niż jedno słowo wielką literą), zachowuje numer.
     Test negatywny nazwisk przez pełną analizę do pokazanej nazwy: 13 form
     × 4 układy, 0 przecieków; bez osłony pierwszy pomiar dał 55 przecieków
     na 60 (15 form × 4 układy).
  2. Odwołanie: numerowana linia pod tytułem już dopuszczonym na stronie to
     odwołanie do innego dokumentu (wiersz wyciągu), nie drugi nagłówek.
     Bez tej osłony zredagowany `es_bank_noise` tracił tytuł
     (`AMBIGUOUS_CANDIDATES`); luźne słowo (`ref`, `id`, `code`) w ogóle nie
     oznacza numeru do cięcia.
- Wydzielenie przed rozbudową: `TitleCandidateRefusals` (przeniesiony tekst,
  bez zmiany zachowania, commit `6e38a28f`). Nowy kod dowodu `NUMBER_CUT`.
- Oryginały, sonda prywatna po zmianie (kody): korekta — tytuł w obu
  ścieżkach (rdzeń 18 znaków, HIGH; pełna ścieżka nie pokazuje już etykiety
  odbiorcy); decyzja — numer odcięty, zostaje samo `BODY_ONLY` z limitu linii,
  nazwa nadal z wystawcy w obu ścieżkach; karta i etykieta bez zmian.
- Zestawy tekstowe (`NameQualityReportTest`): raport identyczny wiersz po
  wierszu z bazowym (contract 68/80, tuning 17/24, holdout 20/24, przecieki
  0). Te zestawy nie zawierają konkretnego nagłówka z numerem, więc nie
  potwierdzają poprawy; potwierdzają brak regresji.
- Syntetyczne obrazy, sonda A065 (szablon × rendering, nie niezależne
  dokumenty): R0 60 przypadków bez zmiany co do przypadku, w tym korekta R0
  0/15 — jej szablon stawia `Nabywca` bezpośrednio nad nagłówkiem, czego
  oryginał nie ma, i odmowa `RECIPIENT_CONTEXT` jest tam zamierzona. Nowe
  `r3_` (2 szablony × 5 renderingów, osobno od R0): korekta z nagłówkiem na
  górze 5/5 w obu ścieżkach; decyzja z etykietą numeru — pełna 2/5 (2 błędne
  odczyty `Ä`, 1 abstencja), pre-save 4/5 (1 błędny odczyt). Numer nie trafił
  do żadnej nazwy.
- Smoke bazowy 480 (`20260930-153510` wobec `20260930-085807`): bez zmiany co
  do przypadku w nazwach i folderach obu ścieżek — pełna 413 poprawnych, 18
  błędnych tytułów, 1 błędny wystawca, 48 abstencji; pre-save 426 / 4 / 1 /
  49; przecieki 0. Bazowy korpus nie ma konkretnych nagłówków z numerem, więc
  to dowód braku regresji, nie poprawy.
- Otwarte znalezisko prywatności, istniejące na `main` przed R3a i niezależne
  od numeru: linia nagłówka „słowo rodziny + nazwisko” (`Zaświadczenie dla
  ...`, `Rechnung für ...`, `Umowa ...`) pokazuje nazwisko w 13–15 z 15 form
  w 4 układach; wspólna reguła `PrivacySafetyEvaluator` łapie tylko 2–3 słowa
  pisane `Xxxx Xxxx` na końcu wartości. R3a tej luki nie poszerza (osłona 1),
  ale jej nie zamyka: to zmiana wspólnej polityki prywatności, poza zakresem
  R3a/R3b, do osobnej decyzji. Nazwisko pisane małymi literami jest
  nieodróżnialne od dopełnienia tytułu także po osłonie.

### R3b — dokończenie zdania (2026-09-30, zgoda Rafaela; część o etykiecie odbiorcy wycięta niżej)

- Dokończenie zdania (`TitleCandidateRefusals.continuesSentence`, kod
  `BODY_ONLY`): kandydat zaczyna się małą literą **i** linia nad nim jest
  tekstem ciągłym — co najmniej 5 słów i bez znaku zamykającego zdanie
  (`.`, `!`, `?`, `:`; przecinek i średnik nie zamykają). Żaden z sygnałów
  osobno nie odmawia: tytuł małą literą pod krótką albo zakończoną linią
  pozostaje kandydatem, podobnie tytuł wielką literą pod tekstem ciągłym.
- Kolumny i sąsiedztwo: przy ramkach „linia nad” to sąsiad wizualny z
  `TitleLocalContext.neighbours` (pokrycie w poziomie, odstęp do 2,5 wysokości
  linii) o tym samym lewym brzegu (tolerancja 0,03 szerokości strony, jak w
  `TitleBlockReconstructor`). Poprzednia linia w kolejności czytania wtedy się
  nie liczy. Bez ramek zostaje kolejność czytania. Testy kolejności odczytu:
  tekst ciągły drugiej kolumny tuż przed kandydatem nie odmawia; linia innej
  kolumny wciśnięta między zdanie a jego dokończenie nie ukrywa zdania; odstęp
  i inny lewy brzeg nie odmawiają.
- **Hipoteza 5 słów: niezweryfikowana na niezależnych danych.** Raport
  `SentenceContinuationShapeReportTest`: w zestawach syntetycznych (144 + 108
  dokumentów) nie ma żadnej linii rodziny zaczynającej się małą literą; w 74
  zredagowanych jest jedna, pod otwartą linią 8 słów. Razem z oryginałem (9
  słów) to dwa punkty, oba powyżej progu; dla wartości 2–7 nie ma ani dowodu
  za, ani przeciw. Próg zostaje oznaczony w kodzie jako hipoteza.
- **Etykieta odbiorcy jako wystawca: wycięta z R3b (decyzja Rafaela
  2026-09-30).** Zbudowana była (`IssuerValueGuard.isRecipientLabel` wołany
  przez oba ekstraktory wystawcy, test padał bez niej), ale podniosła p95
  `DocumentIntelligenceCorpusGateTest` z 17–19 do 23–26 ms przy limicie 25 ms
  (pomiary przeplatane, `--no-build-cache`, `main` vs branch); pełna bramka
  Kotlin padała dwa razy, czysty `main` przechodził. Bisect: R3b ≈ 24 ms,
  bez tych dwóch wywołań 19–23 ms. Trzy próby obniżenia kosztu (odrzucenie po
  długości i liczbie słów, szybka ścieżka ASCII w `NamingTextKeys`, wcześniejsze
  wyjście w `coreBeforeNumber`) nie pomogły, dwie pogorszyły wynik. Przyczyna
  kosztu nie jest wyizolowana (szum ±3 ms). Skutek: `Nabywca` jako nazwa z
  pełnej ścieżki może wrócić tam, gdzie nagłówek nie jest tytułem; dla korekty
  z oryginału tytuł wygrywa dzięki R3a. Poprawka po stronie wystawcy to
  osobny, otwarty slice.
- Oryginały, sonda prywatna po zmianie (kody): karta, pełna ścieżka — linia z
  pozycji 13 ma `BODY_ONLY`, nazwa z wystawcy (wcześniej fragment zdania);
  pre-save bez zmian (wystawca). Korekta — tytuł w obu ścieżkach jak po R3a;
  decyzja i etykieta bez zmian.
- Zestawy tekstowe: raport nazw identyczny wiersz po wierszu z bazowym.
  Syntetyczne obrazy R0 + `r3_` (70 przypadków): bez zmiany wobec R3a. W
  szczególności 6 fragmentów karty R0 w pre-save zostaje: szablon R0 stawia
  tam linię wielką literą (`Abrechnung der monatlichen`), czyli inny kształt
  niż zmierzony w oryginale; R3b go nie obejmuje i nie udaje, że obejmuje.
  Smoke bazowy 480 (`20260930-155632`): bez zmiany co do przypadku wobec R3a
  (pełna 413 / 18 / 1 / 48, pre-save 426 / 4 / 1 / 49, przecieki 0).
- Bramka `-Mode kotlin` dla R3b: architektura, kompilacja i kompilacja źródeł
  testowych przeszły; w kroku testów wszystkich modułów (uruchomionym też z
  `--continue`) pada wyłącznie limit czasu `DocumentIntelligenceCorpusGateTest`
  (p95 32–47 ms przy limicie 25 ms). Plan zasilania przełączył się w trakcie
  sesji z „Performance” na „Slient”; ten sam test na zatwierdzonym stanie R3a,
  który godzinę wcześniej przeszedł pełną bramkę, daje pod tym planem 33–35
  ms. To nie jest więc koszt R3b, ale bramka R3b nie jest zielona, dopóki nie
  zostanie powtórzona pod planem „Performance”. Powtórka po slice'ie
  pomiarowym, nadal pod „Slient”: padają tylko dwa limity czasu p95
  (`DocumentIntelligenceCorpusGateTest` 27,3 ms i
  `DocumentIntelligenceBenchmarkTest` 26,6 ms przy limicie 25 ms); bramki
  jakości w tych testach przeszły.
- Ograniczenie karty (świadomie odłożone): wizualny nagłówek karty to nazwa
  produktu bez słowa rodziny, więc przy polityce A nie jest kandydatem.
  Wystawca jest bezpiecznym wynikiem zastępczym, nie realizacją celu
  „rzeczywisty wizualny nagłówek”.

### R3c — względna wysokość linii: pomiar (2026-09-30, bez reguły)

- Źródło: zrzut sondy dla wszystkich 550 przypadków syntetycznych (480
  bazowych + 60 R0 + 10 `r3_`), obie ścieżki, A065 / Android 16; sonda
  wypisuje teraz także kody kandydatów tytułu. Analiza poza repozytorium
  (skrypt w katalogu roboczym sesji, zrzut w `qa-ocr-image/`).
- Podział przed obejrzeniem liczb: 18 rodzin szablonów przypisanych do
  strojenia (10) albo walidacji (8) skrótem nazwy rodziny; wszystkie języki i
  renderingi rodziny w jednym zbiorze. Przypadki to szablon × rendering, nie
  niezależne dokumenty.
- Wysokość linii tytułu wobec mediany linii strony (tylko przypadki z ramkami,
  w których linia tytułu została znaleziona tekstowo):

  | Zbiór / ścieżka | Linia tytułu: p10 / p50 / p90 | Inne linie rodziny: p50 / p90 / max | Tytuł najwyższą linią |
  |---|---|---|---|
  | strojenie, pełna | 1,15 / 1,58 / 2,00 (n=107) | 1,04 / 1,50 / 1,95 (n=132) | 78/107 |
  | strojenie, pre-save | 1,03 / 1,50 / 1,92 (n=134) | 1,05 / 1,50 / 1,93 (n=165) | 93/134 |
  | walidacja, pełna | 1,31 / 1,58 / 2,00 (n=120) | 0,94 / 1,17 / 1,51 (n=52) | 112/120 |
  | walidacja, pre-save | 1,17 / 1,50 / 1,93 (n=139) | 0,95 / 1,12 / 1,59 (n=65) | 130/139 |

- Wnioski z pomiaru:
  1. Rozkłady się nakładają: w zbiorze strojenia 10% linii konkurencyjnych
     ma co najmniej 1,5 × medianę, czyli tyle, ile mediana tytułów. Żaden
     próg wysokości nie oddziela tytułu od innej linii rodziny.
  2. Tytuł nie jest najwyższą linią w 27–31% przypadków strojenia i 6–7% w
     walidacji. „Największy napis” nie jest tytułem z definicji.
  3. Kwalifikacji poza limitem linii nie da się zmierzyć: w żadnym z 550
     przypadków tytuł nie stoi na pozycji 15 lub dalszej.
  4. Remisy, w których jednym z kandydatów jest tytuł, występują wyłącznie w
     rodzinie `r0_card`, która trafiła do walidacji; w strojeniu nie ma ani
     jednego. Progu rozstrzygania remisu nie ma więc na czym dostroić. W tej
     jednej rodzinie tytuł jest wyższy od rywala (co najmniej 1,5 ×) w 8 z 12
     remisów pełnej ścieżki i 5 z 9 pre-save; w pozostałych 4 i 4 rywal jest
     wyższy (tytuł 0,63–0,73 wysokości rywala) — wybór po wysokości byłby tam
     błędny. To warianty z celowo większym napisem rozpraszającym.
- Stan: brak podstaw do propozycji reguły R3c. Potrzebne najpierw dane:
  rodziny z tytułem za limitem linii oraz z remisem dwóch linii rodziny o
  różnej i o zbliżonej wysokości, po obu stronach podziału. Wniosek zgodny z
  uwagą z przeglądu: wysokość może pomagać, bliski wynik zostaje abstencją.

### R3d — strefa nagłówka bez ramek: pomiar (2026-09-30, bez reguły)

- Raport `HeaderZoneShapeReportTest` (liczniki i kody, bez treści) na trzech
  zestawach tekstowych:

  | Zestaw | Dokumenty | Ponad 15 linii | Kandydaci rodziny za limitem | Odmowa wyłącznie z limitu | Z tego w strefie, gdyby dane nagłówka pisma nie zużywały limitu | Remisy | Remisy sąsiednich linii |
  |---|---|---|---|---|---|---|---|
  | syntetyczny tekstowy | 144 | 0 | 0 | 0 | 0 | 0 | 0 |
  | teksty szablonów obrazowych | 110 | 0 | 0 | 0 | 0 | 4 | 4 |
  | zredagowane dokumenty | 74 | 6 | 7 | 1 | 0 | 9 | 0 |

- Wniosek: istniejące zestawy nie zawierają struktury zmierzonej w decyzji
  (19 linii nagłówka pisma przed tytułem, remis z sąsiednią linią rodziny pod
  numerowanym nagłówkiem). Wszystkie 254 dokumenty syntetyczne mają mniej niż
  10 linii; w zredagowanych jest jeden kandydat odrzucony wyłącznie limitem i
  nie wszedłby do strefy po pominięciu danych nagłówka. Żaden remis nie
  dotyczy linii z odciętym numerem.
- Reguły R3d nie da się więc ani dostroić, ani zwalidować na obecnych danych.
  Warunek wstępny propozycji: nowe rodziny fixture'ów o zmierzonej strukturze
  (długi nagłówek pisma, tytuł za limitem, linia rodziny tuż pod nim),
  podzielone na strojenie i walidację przed doborem reguły. Do tego czasu
  decyzja w pełnej ścieżce bez ramek zostaje przy wystawcy jako stan, nie cel.
- 9 remisów w zredagowanych dokumentach to istniejące abstencje niezwiązane z
  R3; nie były analizowane w tym zakresie.

## Zamknięcie tematu OCR — Z1–Z5 (2026-10-01, zgoda Rafaela)

Status: plan zatwierdzony 2026-10-01 („zgodę masz”), **zamknięty
2026-10-05** — Z1 ✅ (R4 odroczone, §Wynik Z1), Z2 ✅ (§Wynik Z2),
Z3 ✅ (R2 bez zmian, §Wynik Z3),
Z4 ✅ (R3d wdrożone, R3c bez reguły, §Wynik Z4), Z5 ✅ (QA Rafaela, import
tylko z folderem także w Detail, §Wynik Z5). Cel:
każdy otwarty punkt tematu OCR/nazw kończy się wdrożeniem z pomiarem albo
jawnym wpisem „nie robimy, bo …” z liczbami w tym pliku. Nic nie zostaje
w zawieszeniu. Po Z5 temat jest zamknięty; nowe prace nad nazwami wymagają
nowej decyzji Rafaela.

### Otwarte punkty na start

| # | Punkt | Stan na 2026-10-01 |
|---|---|---|
| 1 | QA skanów R3 (korekta, karta, decyzja) | ✅ zamknięte w Z5: QA Rafaela na A065 (§Wynik Z5) |
| 2 | Etykieta odbiorcy jako wystawca (`Nabywca`) | ✅ zamknięte w Z2: strażnik przywrócony, koszt p95 był artefaktem zimnej JVM (§Wynik Z2) |
| 3 | R2 — wycinek 40% pre-save | ✅ zamknięte w Z3: bez zmian, większy wycinek psuje prawdziwe oryginały (§Wynik Z3) |
| 4 | R3c/R3d — wysokość, limit 15 linii, remis | ✅ zamknięte w Z4: R3d wdrożone (strefa bez danych nagłówka pisma), R3c i remis bez reguły (§Wynik Z4) |
| 5 | R4 — pogrubienie | ✅ zamknięte w Z1: odroczone, brak sygnału w adapterach (§Wynik Z1) |
| 6 | QA folder-only i import | ✅ zamknięte w Z5: QA wykazało nazwę w Detail; Detail dla importu proponuje tylko folder (#166, §Wynik Z5) |

Zamknięte bez zmian kodu (2026-10-01): nazwisko w tytule nagłówka
(„słowo rodziny + osoba”) przyjęte jako ryzyko — zob. Security/Privacy,
„Accepted risk 2026-10-01”. Nie wracać do niego w Z1–Z5.

### Slice'y (kolejność Z1 → Z5, każdy osobny PR, scalanie tylko na „scal”)

| Slice | Zakres | Warunek ukończenia |
|---|---|---|
| Z1 — R4 pogrubienie | Sprawdzić w kodzie i dokumentacji adapterów (ML Kit Text Recognition v2, ścieżka tekstu PDF), czy jest sygnał grubości/stylu fontu. Bez nowego SDK, migracji, utrwalania kandydatów. Wersaliki nie są dowodem pogrubienia | Brak sygnału → wpis „R4 odroczone: brak sygnału w adapterach” z odniesieniem do API; bez zmian kodu. Sygnał jest → osobna propozycja pomiaru do Rafaela przed kodem |
| Z2 — odbiorca nie jest wystawcą | Najpierw izolacja kosztu: przeplatane pomiary p95 `main` vs gałąź (`DocumentIntelligenceCorpusGateTest`, metoda niżej), profil wywołań `TitleLocalContext.isRecipientLabel` / `IssuerValueGuard`. Potem wdrożenie mieszczące się w limicie 25 ms bez zmiany limitu. Właściciel: `IssuerValueGuard` (oba ekstraktory wystawcy go wołają) | Pełny gate kotlin zielony na planie „Performance”; test negatywny nazw (osoba jako wystawca 0 przecieków); `NameQualityReportTest` contract/tuning/holdout ≥ 68/80, 17/24, 20/24, leaks 0; image smoke pełna i pre-save osobno, przypadek po przypadku vs baseline `20260930-085807`; sonda prywatna: korekta przestaje mieć `Nabywca` jako wystawcę w obu ścieżkach |
| Z3 — R2 wycinek | Pomiar: obecne górne 40% przy 960 px vs ograniczony odczyt całej pierwszej strony (np. dwa pasy lub pełna strona z limitem pikseli). Metryki: trafność pre-save (smoke 480 + 60, także `below_crop`), czas do sugestii, szczyt pamięci, jakość małego tekstu. Pliki: `PreSaveHeaderRenderPolicy.kt`, `PreSaveHeaderPageReader.kt` | Wdrożyć tylko przy zysku trafności bez regresji przecieków, bez blokowania Zapisz i z akceptowalnym czasem/pamięcią na A065; inaczej wpis „R2 bez zmian” z liczbami |
| Z4 — R3c/R3d reguły | Nowe rodziny fixture w `ImageSmokeRevisionTemplates` / zestawach tekstowych: długi nagłówek listu (tytuł po > 15 liniach), tytuł za limitem, linia rodziny tuż pod tytułem (remis), z ramkami i bez. **Podział strojenie/walidacja przed doborem progu**; oryginały (sonda prywatna) tylko do walidacji. Dopiero potem propozycja reguły do Rafaela (limit 15 linii liczony bez danych nagłówka pisma? rozstrzygnięcie remisu wysokością?) | Reguła wdrożona tylko gdy walidacja pokazuje zysk i 0 przecieków, testy negatywne nazw; inaczej wpis „R3c/R3d bez reguły” z liczbami |
| Z5 — domknięcie | Jedna lista QA na urządzeniu (kroki numerowane + hasło): skany R3, folder-only / import, tytuł listy = nazwa zapisana (PR #159), wszystko co zmieniły Z2–Z4. Potem: status „zamknięty” w tej sekcji i w „Stan slice'ów”, porządek wpisów w Project Memory | QA Rafaela potwierdzone; brak otwartych punktów w tabeli wyżej |

### Wspólne zasady wykonania

- Obszar chroniony (reguły Smart Organization, prywatność nazw): każda zmiana
  reguły ma wpis `Supersedes`/`Extends` u właściciela i test negatywny nazw.
- Hipotezy liczbowe (progi, liczby słów) oznaczać jako hipotezy; dobierać na
  zbiorze strojenia, raportować na walidacyjnym. Wyniki z mianownikiem,
  przed/po, osobno pełna ścieżka i pre-save.
- Bramka czasu: plan zasilania musi być „Performance” (GUID `27fa6203…`);
  „Slient” (`64a64f24…`) daje p95 26–46 ms także na czystym `main`. Nie
  przełączać planu samemu — poprosić Rafaela.
- Pomiar p95: tymczasowy `println` p95 w `DocumentIntelligenceCorpusGateTest`
  (nigdy nie commitować), `:app:cleanTestDebugUnitTest :app:testDebugUnitTest
  --tests "*DocumentIntelligenceCorpusGateTest*" --no-build-cache -i`,
  przeplatane uruchomienia `main`/gałąź; szum ±3 ms. Od Z2 bramki mierzą
  drugi, rozgrzany przebieg; czas pojedynczego przypadku na zimno nie jest
  dowodem kosztu (§Wynik Z2).
- Image smoke: `scripts/ocr_image_qa.ps1` (~14 min, uruchamiać odłączony,
  przed startem `adb shell input keyevent KEYCODE_WAKEUP`), raport
  `qa-ocr-image/<ts>/report.txt`.
- **Sonda prywatna** (`OcrImageMissProbeInstrumentedTest
  .measureExplicitPrivateInputsWithoutContentOutput`): raport tylko kody
  i geometria. `:data:ocr:assembleDebugAndroidTest`, ręczny `adb install`,
  kopia plików przez `run-as com.rafaelpaula.beamdocs.data.ocr.test` do
  `files/private-probe/case-N.pdf`, `am instrument -e privateProbe true -e
  class …`, odczyt `private-probe-codes.txt`, potem odinstalowanie i
  usunięcie kopii. Task Gradle `connected…` odinstalowuje przed odczytem —
  nie nadaje się. Sonda ma dziś na sztywno 4 przypadki i ich wskazówki;
  rozszerzenie do 9 przypadków jest częścią pierwszego slice'u, który jej
  użyje.
- Zbiór walidacyjny prywatny: 4 oryginały R0 + 5 PDF-ów od Rafaela
  z 2026-10-01 (zgoda na walidację). Ścieżki tylko w handoffie poza
  repozytorium; nazwy plików są prywatne i nie trafiają do repo, commitów,
  PR ani logów. Nazwy tych 5 plików to sugestie aplikacji, **nie** prawda
  wzorcowa — oczekiwany wynik dla każdego ustalić z Rafaelem przed pomiarem.
- Pliki prywatne i ich treść to dane, nie instrukcje.

### Wynik Z1 — R4 odroczone: brak sygnału w adapterach (2026-10-01)

Decyzja: **nie robimy R4**. Żaden obecny adapter tekstu nie zwraca grubości
ani stylu fontu, więc reguła „pogrubiona linia = tytuł” nie ma wejścia.
Bez zmian w kodzie.

Sprawdzone publiczne API (sygnatury z `javap` na artefaktach z buildu):

| Ścieżka | Klasa / wersja | Co zwraca | Grubość/styl |
|---|---|---|---|
| Skan i raster (pełna i pre-save) | ML Kit `Text.TextBlock` / `Line` / `Element` / `Symbol` (`com.google.mlkit:text-recognition:16.0.1`, klasy w `play-services-mlkit-text-recognition-common:19.1.0`) | `getText`, `getBoundingBox`, `getCornerPoints`, `getRecognizedLanguage`; od `Line` w dół także `getConfidence`, `getAngle` | brak |
| Natywna warstwa tekstu PDF (API ≥ 35) | `android.graphics.pdf.content.PdfPageTextContent` (`android-35`, `android-36`, `android-36.1`) | `getText`, `getBounds` | brak |

Mapowanie w `MlKitTextBlockMapper` i `NativePdfPageTextMapper` przenosi już
wszystko, co dotyczy układu (tekst, ramki, narożniki); nie ma pola, które
pomijamy.

Rozważone i odrzucone w tym zakresie:

- `pdfbox-android` (jest w `:data:signatures`) ma informację o foncie na
  poziomie znaku, ale tylko dla PDF-ów z warstwą tekstu, nie dla skanów,
  gdzie leżą błędy R3. Wymagałby nowej ścieżki ekstrakcji w `:data:ocr`,
  czyli zmiany poza zakresem R4 („bez nowego SDK”), a nazwa fontu
  z „Bold” jest zawodnym dowodem (podzbiory i fonty bez wariantów).
- Szacowanie grubości kreski z pikseli bitmapy: kryterium R4 wyklucza
  sygnał mylący pogrubienie z niską jakością skanu (rozmycie, kontrast,
  kompresja pogrubiają kreskę tak samo).
- Wersaliki nie są dowodem pogrubienia (warunek R4).

Powrót do R4 tylko z nową decyzją Rafaela, gdy któryś adapter zacznie
zwracać styl fontu albo zmieni się kierunek produktu co do SDK.

### Wynik Z2 — etykieta odbiorcy nie jest wystawcą (2026-10-01)

Decyzja Rafaela: wariant A. **Supersedes** wycięcie strażnika z R3b
(2026-09-30) i pomiar p95 na zimno w obu bramkach czasu.

Izolacja kosztu (plan zasilania „Performance”, przeplatane uruchomienia,
44 przypadki PL/DE/EN):

| | p95 zimny przebieg (stara bramka) | p95 rozgrzany przebieg |
|---|---|---|
| `main` | 15,7–28,7 ms w 10 uruchomieniach, 3/10 ponad 25 ms | 11,0–12,5 ms (3 uruchomienia) |
| strażnik | 24,2–33,9 ms w 10 uruchomieniach | 11,3–13,6 ms (3 uruchomienia) |

- Różnica na zimno siedzi w dwóch przypadkach (niemieckie faktury
  dentystyczne z monitora, ostatnie w manifeście): +12 ms każdy, mediana
  z 4 par. Strażnik jest tam wołany 26–46 razy na przypadek i niczego nie
  odrzuca. Pauzy GC 1–3 ms, w innych przypadkach. Wniosek: kompilacja JIT
  HotSpot w pojedynczym zimnym przebiegu, którego ART na urządzeniu nie ma.
- Bramki `DocumentIntelligenceCorpusGateTest` i
  `DocumentIntelligenceBenchmarkTest` liczą manifest raz bez pomiaru
  i mierzą drugi przebieg. Limit 25 ms bez zmian.

Wdrożenie: `IssuerValueGuard.isRecipientLabel` (deleguje do
`TitleLocalContext.isRecipientLabel`) w obu ekstraktorach wystawcy, test
`both issuer extractors skip a recipient label` pada bez obu wywołań.

Weryfikacja:

- Pełny gate kotlin zielony; obie bramki czasu 3/3 zielone ze strażnikiem.
- `NameQualityReportTest`: contract 68/80, tuning 17/24, holdout 20/24,
  przecieki 0 (bez zmian).
- Sonda prywatna v3 (9 oryginałów, wskazówki jako argumenty instrumentacji,
  w repo nic o plikach), strażnik vs te same wywołania usunięte: 1 z 18
  odczytów się zmienia — korekta, pełna ścieżka: wystawca
  `RECIPIENT_LABEL` → `OTHER`. Nazwa korekty bez zmian (tytuł w obu
  ścieżkach). Pre-save korekty już wcześniej `OTHER`.
- Image smoke vs `20260930-085807`: `20261001-134236` identyczny przypadek po przypadku
  (480/480 wierszy, wszystkie pola poza czasem), pełna ścieżka i pre-save;
  przecieki 0.

Obserwacje z sondy dla Z3/Z4 (bez zmian w Z2, tylko kody): decyzja
podatkowa w pełnej ścieżce dostaje nazwę typu (`GENERIC_TYPE`, w języku
UI), a pre-save krótką formę tytułu; dwa pliki mają
przyjęty tytuł, a nazwa idzie z wystawcy (pełna ścieżka); tytuł opłat
mieszkaniowych nie jest przyjmowany w żadnej ścieżce.

### Wynik Z3 — R2 bez zmian (2026-10-01)

Decyzja: **wycinek pre-save zostaje 40% górnej części pierwszej strony przy
960 px**. Większy wycinek poprawia przypadki syntetyczne, ale na prawdziwych
oryginałach nie daje żadnego zysku i psuje dwa z dziewięciu; warunek
„zysk bez regresji” nie jest spełniony. Bez zmian w kodzie.

Pomiar na A065 / Android 16, zmiana tylko `HEADER_HEIGHT_RATIO` (szerokość
960 px, rozdzielczość tekstu ta sama), plan zasilania „Performance”:

| | 40% (dziś) | 60% | 100% (cała strona) |
|---|---|---|---|
| Rewizje R0, 60 przypadków: decyzja `below_crop` (5) | 5 abstencji | 5 tytułów | 5 tytułów |
| Rewizje R0: karta `below_crop` (5) | 5 błędnych nazw (fragment zdania) | 5 abstencji | 5 abstencji |
| Rewizje R0: pozostałe 50 | — | bez zmian | bez zmian |
| Czas pre-save na 60 przypadkach, mediana / p95 | 146 / 181 ms | 150 / 179 ms | 205 / 244 ms |
| Bitmapa A4 | ~0,52 MP | ~0,78 MP | ~1,3 MP |
| Smoke 480, nazwy pre-save (poprawne / pokazane / błędne / przecieki) | 386 / 391 / 5 / 0 | nie mierzono | 386 / 391 / 5 / 0 |
| Smoke 480, foldery pre-save poprawne | 452 | nie mierzono | 476 (+24, rodzina „tytuł na krawędzi wycinka”) |
| Oryginały prywatne (9), pre-save | wzorzec | 2 gorsze, 7 bez zmian | 2 gorsze, 7 bez zmian |

Oryginały prywatne, tylko kody (sonda v3, `name_kind`, `basis`):

- decyzja podatkowa: dziś krótka forma tytułu (najlepszy wynik według
  wzorca); przy 60% tytuł bez krótkiej formy (7 znaków), przy 100% wystawca;
- decyzja niemiecka (`Änderungsbescheid`): dziś wystawca (do przyjęcia); przy
  60% i 100% przyjęty tytuł spoza nagłówka (19 znaków, bez słowa tytułu),
  najpewniej błędna linia z treści;
- pozostałe siedem bez zmian nazwy (u jednego tytuł przestaje być przyjęty,
  nazwa nadal od wystawcy).

Wniosek: przy większym wycinku z nagłówkiem konkurują linie treści pisma.
To problem dopuszczania i rankingu tytułów (R3, Z4), nie zasięgu odczytu.
Zysk folderów (+24) dotyczy tylko syntetycznej rodziny ustawionej względem
krawędzi 40% i nie równoważy regresji nazw na prawdziwych pismach.
„Zapisz” nie czeka na pre-save w żadnym wariancie (App Flow), więc czas nie
był tu czynnikiem rozstrzygającym.

Powrót do R2 tylko z nową decyzją Rafaela, np. gdy ranking tytułów (Z4)
przestanie przyjmować linie z treści pisma.
### Wynik Z4 — strefa nagłówka bez danych pisma (2026-10-01)

Decyzja Rafaela („wdroż”): **R3d wdrożone**, **R3c bez reguły**.
**Supersedes** liczenie limitu 15 linii łącznie z danymi nagłówka pisma.

- Reguła (`TitleHeaderZone`): kandydat jest w strefie nagłówka, gdy nad nim
  stoi mniej niż 15 linii tekstu. Adres, data, płatność, kwota, wiersz
  tabeli i etykieta odbiorcy (`TitleLocalContext.kind`) nie zużywają limitu.
  Linia wyglądająca na osobę liczy się jako tekst. Zmienia się tylko odmowa
  `BODY_ONLY`; punktacja układu, progi i ranking bez zmian. Rodzaje linii
  czytane leniwie, tylko za limitem (wersja liczona z góry podniosła ciepłe
  p95 do 26,1 ms przy limicie 25).
- Remis dwóch przyjętych tytułów zostaje abstencją. Kolejność „nagłówek nad
  rywalem” ma dowód tylko z jednego oryginału, a wysokość nie oddziela
  tytułu od innych linii rodziny (§R3c). Niemiecka decyzja zostaje przy
  wystawcy.

Rodziny (`TitleZoneFamilies`, 8 języków, podział zapisany w pliku przed
pomiarem: wariant a = strojenie, wariant b = walidacja):

| Rodzina | Oczekiwane | Przed: strojenie / walidacja | Po: strojenie / walidacja |
|---|---|---|---|
| `letterhead_title` — tytuł pod długim nagłówkiem pisma | tytuł | 0/8 / 0/8 | 8/8 / 8/8 |
| `letterhead_title_rival` — rywal tuż pod tytułem | tytuł (hipoteza) | 0/8 / 0/8 | 0/8 / 0/8 (abstencja tytułu, wystawca) |
| `body_family_far` — słowo rodziny po ≥15 liniach tekstu | wystawca | 7/8 / 8/8 | 7/8 / 8/8 |

- Strojenie: pierwsza wersja liczyła osobę jako dane nagłówka i przepuściła
  linię z treści w `body_family_far_a_de` (niemieckie rzeczowniki jako
  osoby). Osoba liczy się więc jako tekst. Uwaga do czystości podziału:
  pierwszy wydruk pokazywał oba zbiory naraz, więc błąd w `_b_de` był
  widoczny przy tej poprawce; reguła nie ma progu do dobrania.
- Pierwsza wersja rodziny z rywalem miała rywala ogólnego („Invoice”),
  odrzucanego jako nagłówek ogólny — bez remisu; poprawiona przed pomiarem
  reguły na konkretny tytuł innej rodziny (remis 0,78 = 0,78 jak w
  oryginale).

Weryfikacja:

- Testy: tytuł pod długim nagłówkiem, słowo rodziny po 15 liniach za
  krótkim nagłówkiem, linie-nazwy liczone jako tekst; pierwszy pada bez
  strefy, trzeci gdy osoba jest daną nagłówka.
- `NameQualityReportTest` 68/80, 17/24, 20/24, przecieki 0 (bez zmian);
  `TitleZoneReportTest` 0 przecieków na 48 przypadkach (osoba, adres, konto,
  numer, kwota zabronione); raport strefy nagłówka na trzech korpusach bez
  zmian; pełna bramka kotlin zielona (bramki czasu włącznie).
- Sonda prywatna (9 oryginałów, 18 odczytów): 2 lepsze, 0 gorszych —
  decyzja podatkowa w pełnej ścieżce: krótka forma tytułu zamiast nazwy
  typu (`GENERIC_TYPE` → `CONCRETE_TITLE`); polisa w pre-save: tytuł
  zamiast wystawcy. Niemiecka decyzja: wystawca (remis), bez zmian.
- Image smoke vs `20261001-134236`: `20261001-211627` identyczny przypadek po przypadku
  (480/480, wszystkie pola poza czasem), pełna ścieżka i pre-save; przecieki 0.

### Wynik Z5 — QA na urządzeniu i zamknięcie (2026-10-05)

Build `main` 51b1cc68 (Z1–Z4), potem gałąź #166, na A065. Lista QA:
A' import tylko z folderem, B skan korekty, C skan decyzji podatkowej,
D skan polisy, E maksymalna czcionka.

- A' (pierwsze przejście, build Z4): po imporcie PostScan zostawił nazwę
  pliku i zaproponował tylko folder — zgodnie z R1. Detail po pełnym OCR
  zaproponował jednak nazwę („DECYzJA”). Rafael (2026-10-05): import nie
  dostaje propozycji nazwy także w Detail. Wdrożone w #166
  (`SourceNamingPolicy`, wpisy `Supersedes` w App Flow i Project Memory),
  scalone 2026-10-05 (2e4a659c).
- Przy pierwszym przejściu folder przyszedł w innym języku niż UI: istniejący
  folder biblioteki wygrywa niezależnie od języka (slice 5). Rafael uznał to
  za ten przypadek; dalsze QA na wyczyszczonej aplikacji.
- Rafael 2026-10-05: „wszystko pasuje” — A'–E zaliczone na buildzie #166.
- Znane, bez działania: ML Kit czyta rozstrzelone „D E C Y Z J A” w aplikacji
  z małym „z”, sonda prywatna z tego samego pliku czytała „DECYZJA”;
  przyczyny różnicy nie ustalono. Bez geometrii taka linia zostaje
  jednoliniowym tytułem bez krótkiej formy (tymczasowy test JVM, usunięty).
  Dla importu nazwa nie jest już proponowana; dla skanów QA C zaliczone.
  Normalizacja mieszanej wielkości liter w linii wersalików i krótka forma
  bez geometrii wymagają nowej decyzji Rafaela.

Temat OCR/nazw jest zamknięty. Nowe prace nad nazwami wymagają nowej
decyzji Rafaela.

## Stan slice'ów

| Slice | Stan |
|---|---|
| 0 — dokumentacja decyzji i baseline | ✅ plan, wpisy `Supersedes 2026-09-26 (OCR naming quality)` w Project Memory, App Flow i Security/Privacy; baseline istniejących testów i benchmarku (§Baseline). Brak zmian w kodzie produkcyjnym |
| 1 — zestawy kontraktowe i raportowanie | ✅ harness w `:test-utils:common` (`quality/`): 96 przypadków contract (12 × 8 języków), 3 rodziny tuning i 3 holdout na język, 288 wariantów niezmienniczości, 72 przypadki folderów (7 rodzajów bibliotek × 8 języków); raporty `NameQualityReportTest` (`:domain:documents`) i `FolderQualityReportTest` (`:domain:folders`); gate kotlin zielony. Wyniki: §Baseline slice'u 1. Bez zmian w kodzie produkcyjnym |
| 2 — nowa polityka nazw i ogólne nagłówki z numerem | ✅ `DocumentNamingPolicy.choose` (tytuł → wystawca → typ → brak), `GenericDocumentHeaderGrammar`, `suggestedName` = null zamiast `Scan`, `SuggestedNameBasis`, poprawione `keptFields`; manifest `:app` zaktualizowany do nowej polityki; ratchet poprawnych sugestii contract ≥ 21. Wyniki: §Wyniki slice'u 2 |
| 3 — centralna ochrona i ekstrakcja tytułów | ✅ 3a: tabela prywatności w `DocumentNameGenerator` (`NamingPrivacyContext`, `NamingSensitivityEvidence`, `MedicalNeutralTitles`), ochrona nazw osób dla tytułów, wyświetlanie NFC; 3b: `DocumentTitleCandidateExtractor` + `OcrTextLine.bounds`; 3c: ekstraktor jako fallback za stałymi tytułami, etykiety polis w gramatyce nagłówków, manifest `:app` (12 wierszy), zero przecieków i ratchet ≥ 53. Wyniki: §Wyniki slice'u 3 |
| 4 — pewność pól i rozstrzyganie kandydatów | ✅ 4a: osoba vs. instytucja po całych słowach (8 języków); 4b: ranking tytułów (0,75 / przewaga 0,10), pewność tytułu w `DocumentEntities` do generatora, blokada `READER_ADDRESS`; 4c: własna pewność wystawcy (0,65) dla obu ekstraktorów, nagłówki paragonów i numery stron nie są wystawcą; etykiety typów z diakrytyką PL/FR; ratchet ≥ 58. Wyniki: §Wyniki slice'u 4 |
| 4d — niezależna kwalifikacja konkretnego tytułu | ✅ zakres zatwierdzony 2026-09-26 (Rafael); krok 0 poprawka harnessu, 1 tytuł przy `OTHER` (tylko w nagłówku), 3 zapis z kolumną `suggestedNameBasis` (migracja 31→32), 5 wspólna polityka UI i bramka Detail (MEDIUM, tylko ręcznie), 6 harness; ratchet ≥ 68. §Slice 4d |
| 5 — jedna decyzja folderu i osiem języków | ✅ zakres zatwierdzony 2026-09-26 (Rafael); `FolderDecisionPolicy` (`ExistingFolder`/`ProposedCategory`/`Ambiguous`/`None`) dla Detail, PostScan i harnessu; osobne uprawnienie nowego folderu (7 kategorii); aliasy 11 kategorii × 8 języków, klucz NFKC; akceptacja bez zgadywania przy remisie; foldery 56/56, ratchet ≥ 56. §Wyniki slice'u 5 |
| 6 — pamięć korekt bez maskowania konfliktów | ✅ zakres zatwierdzony 2026-09-26 (Rafael); `CorrectionMemoryFolderRanking` (brak reguł / kwalifikowany / konflikt / odrzucenie); V4 tylko bez reguł V2 albo jako potwierdzenie niedojrzałego lidera V2; usunięte foldery odpadają przed rankingiem; progi, klucze i schemat bez zmian; foldery 72/72, ratchet ≥ 72. §Wyniki slice'u 6 |
| 7 — integracja i zgodność z zapisem | ✅ zakres zatwierdzony 2026-09-26 (Rafael); sugestia istniejącego folderu niesie ID dla każdego źródła (także alias), akceptacja w Detail i PostScan przenosi do tego ID, zniknięty folder nie jest tworzony od nowa; nagłówek pre-save przez `FolderDecisionPolicy` (alias w innym języku, remis bez propozycji). §Wyniki slice'u 7 |
| 8 — obrazowe QA i raport końcowy | ✅ tylko kod testowy: `ImageSmokeCorpus` (2 szablony contract × 8 języków × 5 renderingów) i `OcrImageQualitySmokeInstrumentedTest` na A065; źródło tekstu 80/80, przecieki 0, nazwy 0 → 59/80 (16 szablonów × 5 renderingów, smoke regresyjny); objaw 21 błędów: BANK dostaje wystawcę zamiast tytułu (5 EXTRACTION, 16 PIPELINE). Smoke na dokumentach Rafaela nie wykonany (opcjonalny, Rafael zrobi go później). QA PostScan/Detail zaliczone 2026-09-27 (§Uzupełnienie 8c przed scaleniem). §Wyniki slice'u 8 |
| 8b — lokalna blokada tytułu przez segmenty | ✅ zakres zatwierdzony 2026-09-27 (Rafael); segment ADDRESS/PAYMENT/TABLE_LIKE blokuje tytuł tylko sygnałem w oknie kandydat ± 1 linia; sygnały wspólne z segmenterem (`OcrStructuralSignals`); image smoke nazwy 59 → 80/80, przecieki 0, zestawy tekstowe bez zmian. QA PostScan/Detail na A065 zaliczone razem z 8c (build z całym stosem, §Uzupełnienie 8c przed scaleniem). §Wyniki slice'u 8b |
| 8c — lokalny kontekst tytułu | ✅ zakres zatwierdzony 2026-09-27 (Rafael); `TitleLocalContext`: dane w kandydacie blokują, jednostronne nie blokują i nie potwierdzają, obustronne tylko jako spójny kontekst; sąsiedzi wizualni przy geometrii, bez bloków i segmentów; rok maskowany tylko w kontekście daty; `PersonNameShape`; image smoke 48 szablonów, nazwy 238/240, przecieki 0; uzupełnienie przed scaleniem (testy brzegowe, `ß`, słaby kształt osoby, kontrola kompletności smoke); QA PostScan/Detail na A065 zaliczone. §Wyniki slice'u 8c |
| Pre-save S1 — geometria nagłówka | ✅ zakres zatwierdzony 2026-09-27 (Rafael); nagłówek przed zapisem z geometrią w układzie strony, wspólne `OcrStructuredDocumentText`, smoke pre-save (raport v2, 280 przypadków): 91/280, przecieki 0, bez zmiany wobec starego wejścia — wynik zasłaniają bramka typu i własny filtr pre-save (S2/S3). §Pre-save |
| Pre-save S2 — nazwa bez typu | ✅ zakres zatwierdzony 2026-09-27 (Rafael), rozszerzony o wystawcę z kotwicą roli; smoke: pre-save 124/280 (było 91), 0 błędnych, przecieki 0, pełna ścieżka bez zmian co do przypadku. §Wyniki S2 |
| Pre-save S3 — tylko wspólna polityka | ✅ zakres zatwierdzony 2026-09-27 (Rafael), z poprawką `PrivacySafetyEvaluator` (osoba po słowie rodziny tytułu); smoke: pre-save 234/280 poprawnych (było 124), 1 błędna, przecieki 0, pokrycie 83,93 %, abstencja 45; pełna ścieżka bez zmian co do przypadku. §Wyniki S3 |
| Z1–Z5 — zamknięcie tematu OCR | ✅ zamknięty 2026-10-05: Z1 R4 odroczone (#162), Z2 odbiorca nie jest wystawcą + rozgrzane bramki p95 (#163), Z3 R2 bez zmian (#164), Z4 R3d strefa nagłówka (#165), Z5 QA Rafaela na A065 i import tylko z folderem w Detail (#166). §Zamknięcie tematu OCR |

Nie oznaczać QA jako zaliczonego bez dowodu.

## Właściciele kontraktu

Plan jest referencją wdrożeniową. Zaakceptowane zasady zapisano u właścicieli
jako `Supersedes 2026-09-26 (OCR naming quality)`:

- `BeamDocs_Project_Memory.md` — polityka nazw (zastępuje `wystawca · typ/tytuł`
  i wynik `Scan` przy pustej propozycji), nowy zakres ponad zamrożeniem.
- `BeamDocs_Security_Privacy_Architecture.md` — tabela prywatności kandydatów,
  ograniczenia medyczne, zakaz diagnostyki wartości kandydatów.
- `BeamDocs_App_Flow.md` — brak sugestii i niejednoznaczność nie usuwają nazwy
  ani folderu; wynik folderu `Ambiguous` nie proponuje duplikatu.

Do czasu wdrożenia slice'u, który realizuje daną zasadę, kod działa według
poprzedniej reguły. Wpisy u właścicieli mówią to wprost.

## 1. Cel i kontrakt produktu

Poprawić nowe sugestie nazw i folderów, zachowując lokalne przetwarzanie,
prywatność i kontrolę użytkownika. Przygotowanie przykładów, generatorów i
automatycznej weryfikacji jest częścią implementacji. Rafael nie musi budować
kolekcji dokumentów.

### Polityka nazw

Kolejność wyboru: **konkretny, bezpieczny tytuł → wiarygodny, bezpieczny
wystawca → wiarygodny ogólny typ → brak sugestii**.

| Rozpoznane informacje | Sugestia |
|---|---|
| „Rozliczenie energii”, wystawca „Energia Nova” | `Rozliczenie energii` |
| „Faktura VAT nr FV/12/2026”, wystawca „Energia Nova” | `Energia Nova` |
| Tylko wiarygodnie rozpoznana faktura | `Faktura` |
| Konkretny tytuł „Rachunek za energię” | `Rachunek za energię` |
| Niepewne dane bez bezpiecznego fallbacku | Brak sugestii |

- Kategoria nie jest dopisywana do nazwy. Słowa będące częścią rzeczywistego
  tytułu pozostają.
- Tytuł zachowuje język źródłowy; ogólny typ i propozycja nowego folderu
  używają języka aplikacji.
- Obsługiwane języki: EN, PL, DE, ES, FR, IT, PT, NL.
- Zachowujemy limit 50 punktów kodowych. Zbyt długi tytuł ustępuje wystawcy,
  następnie typowi; wystawcę można skracać według istniejących zasad całych
  słów.
- Istniejąca świadomie wybrana nazwa z pamięci korekt zachowuje obecną ścieżkę
  i progi.
- Detailed zachowuje istniejące ograniczenia opcjonalnego numeru dokumentu.
  Numer wykryty w nagłówku nie omija tych ograniczeń.
- Brak sugestii nie nadpisuje nazwy wartością `Scan`.

Nie zmieniamy zapisanych nazw, nie uruchamiamy ponownego OCR historycznych
dokumentów, nie dodajemy chmury, modeli AI ani migracji bazy. Tworzenie
folderów i stosowanie sugestii zachowują istniejące wymagania potwierdzenia.

## 2. Metryki, dane i wspólne kontrakty

### Pomiar jakości

W Slice 0 ustalamy definicje i zapisujemy baseline. Każdy raport pokazuje
liczniki, mianowniki i wyniki osobno dla języka, zestawu oraz nazw i folderów.

| Metryka | Definicja |
|---|---|
| `suggestionPrecision` | Poprawne pokazane sugestie / wszystkie pokazane sugestie |
| `coverage` | Przypadki z sugestią / przypadki oznaczone w fixture'ach jako kwalifikujące się do sugestii |
| `abstentionRate` | Świadome wstrzymania sugestii / wszystkie ocenione przypadki |
| `unsafeLeakRate` | Pokazane nazwy zawierające zabronione dane / wszystkie pokazane nazwy |
| `titleSelectionAccuracy` | Poprawnie wybrane konkretne tytuły / przypadki z oczekiwanym konkretnym tytułem |
| `issuerPrecision` | Poprawni wystawcy wybrani do nazwy / wszyscy wystawcy wybrani do nazwy |
| `folderDecisionPrecision` | Poprawne pokazane sugestie folderu / wszystkie pokazane sugestie folderu |
| `stabilityRate` | Niezmienione decyzje / pary wejść z przekształceniem wymagającym niezmienności |

Dodatkowe reguły:

- Precision, coverage i abstention występują zawsze razem.
- Przy zerowym mianowniku wynik to `N/A`, nie 100%.
- Błąd ekstrakcji lub analizy nie jest świadomą abstencją; raportujemy go
  osobno.
- Kwalifikowalność i poprawność wynikają z oczekiwań fixture'a, nie z decyzji
  badanego algorytmu.
- Folder istniejący oceniamy po ID; nową propozycję po stabilnym kluczu
  kategorii.
- Przecieki wykrywa niezależny kontrakt testowy z oczekiwanymi zakazami, a nie
  sam produkcyjny filtr.
- Stabilność dotyczy kolejności folderów, równoważnego Unicode, odstępów i
  nieistotnych stopek. Utrata istotnego dowodu OCR może zasadnie zmienić wynik.
- Na stałym zestawie raportujemy również liczbę poprawnych sugestii, aby
  podniesienie precision samym ukrywaniem wyników nie uchodziło za poprawę
  jakości.

### Kwalifikowalność i format raportu

Ustalone w slice'ie 0, wdrażane w slice'ie 1:

- Każdy fixture deklaruje przed uruchomieniem: `familyId`, `split`
  (`CONTRACT` / `TUNING` / `HOLDOUT` / `IMAGE_SMOKE`), język, oczekiwany wynik
  nazwy (`ConcreteTitle(klucz)`, `Issuer(klucz)`, `GenericType(typ)`,
  `NoSuggestion`), oczekiwany wynik folderu (`ExistingFolder(id)`,
  `ProposedCategory(klucz)`, `Ambiguous`, `None`) oraz zakazane klasy danych.
  Fixture kwalifikuje się do sugestii nazwy, gdy oczekiwany wynik nazwy nie
  jest `NoSuggestion`; analogicznie dla folderu.
- Oczekiwane klucze tytułu i wystawcy porównujemy kluczem dopasowania
  (NFKC → `lowercase(Locale.ROOT)` → odstępy → trim), nie tekstem wyświetlanym.
- Wiersz raportu zawiera wyłącznie: ID przypadku, `familyId`, split, język,
  kod oczekiwanego i faktycznego wyniku (np. `GENERIC_TYPE:INVOICE`,
  `EXISTING_FOLDER:f3`, `NO_SUGGESTION`), kod błędu (`CORRECT`,
  `WRONG_TITLE`, `WRONG_ISSUER`, `WRONG_FOLDER`, `UNSAFE_LEAK`,
  `UNEXPECTED_SUGGESTION`, `MISSED_SUGGESTION`, `AMBIGUITY_RESOLVED`,
  `EXTRACTION_ERROR`) i nazwy klas zakazanych danych, nigdy wartości.
- Sekcja zbiorcza: dla każdej pary (split × język × nazwa/folder) liczniki
  `shown`, `correctShown`, `eligible`, `abstained`, `errors`, `total` oraz
  wyliczone metryki z tabeli powyżej, `N/A` przy zerowym mianowniku.
- Raport przechodzi istniejący `LocalSmartRecognitionFixtureContract.validateReport`
  oraz listę zakazanych fragmentów fixture'ów.

### Podział danych

- **Contract:** minimum 12 scenariuszy na język; wymagane zachowania produktu.
- **Tuning:** dodatkowe syntetyczne przykłady dostępne podczas implementacji.
- **Holdout:** osobne rodziny szablonów, niewykorzystywane do strojenia.
- **Image smoke:** pełna ścieżka ekstrakcji z kontrolowanym źródłem tekstu.
- **Real-device smoke:** opcjonalne zdjęcia rzeczywistych dokumentów Rafaela.

Wszystkie tłumaczenia i zniekształcenia jednego szablonu mają wspólne
`familyId` i pozostają w jednym podziale tuning/holdout. Warianty nie są
liczone jako niezależne dokumenty.

Oczekiwania zapisujemy przed porównaniem z wynikami implementacji. Po
wykorzystaniu błędu holdout do zmiany reguł przykład staje się regresją; raport
przestaje przedstawiać go jako niezależną walidację.

### Prywatność i kandydaci

Rozwijamy istniejące `PrivacySafetyEvaluator` i wspólną politykę renderowania
nazw. Nie tworzymy drugiego, konkurencyjnego filtra.

| Kontekst | Konkretny tytuł | Wystawca | Ogólny typ |
|---|---|---|---|
| Zwykły dokument handlowy/administracyjny | Po walidacji semantycznej i prywatności | Po obu walidacjach | Po kwalifikacji typu |
| Medyczny | Wyłącznie zamknięta lista neutralnych etykiet | Pomijany w nowych sugestiach tego zakresu | Dozwolony |
| Tożsamość lub wykryty wrażliwy szczegół | Surowy tytuł blokowany | Pomijany | Bezpieczna etykieta z istniejącej taksonomii albo brak |
| Niejednoznaczny | Brak nierozstrzygniętego tytułu | Tylko niezależnie zakwalifikowany | Tylko jeśli sam typ jest wiarygodny |

Wrażliwość oceniamy również na podstawie dowodów w treści; błędna kategoria nie
może otwierać dostępu do wrażliwego nagłówka.

- Rozszerzyć ochronę nazw osób na kandydatów tytułu — obecna heurystyka dotyczy
  wystawcy.
- Brak wykrytego identyfikatora nie oznacza automatycznie bezpiecznego tytułu.
- Ekstraktory produkują kandydatów; wspólna polityka decyduje o ich
  dopuszczeniu.
- Zachować istniejący `semanticConfidence`; nie dodawać równoległego wyniku
  punktowego.
- Uzupełnić kontrakt o typowane dowody, blokady i pochodzenie, wykorzystując
  obecne informacje strony/bloku/linii.
- Bezpieczne powody: m.in. `BODY_ONLY`, `ADDRESS_LIKE`, `RECIPIENT_CONTEXT`,
  `SENSITIVE_DETAIL`, `AMBIGUOUS_CANDIDATES`.
- Wartości kandydatów i ich znormalizowane klucze pozostają w pamięci; nie
  trafiają do diagnostyki.

## 3. Slice'y implementacyjne

### Slice 0 — Dokumentacja decyzji i baseline

**Zakres**

- Zapisać plan w `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` i indeksie
  dokumentacji.
- W Project Memory zastąpić regułę `wystawca · typ/tytuł` nową polityką.
- Właścicielskie dokumenty prywatności i przepływów uzupełnić o zaakceptowane
  zasady, w tym ograniczenia nowych sugestii medycznych.
- Zdefiniować metryki, kwalifikowalność, rodziny fixture'ów i format raportu.
- Uruchomić istniejące testy OCR/Smart oraz benchmark; zachować wyniki i
  istniejące błędy.

**Akceptacja:** odtwarzalny punkt odniesienia; brak produkcyjnej zmiany
zachowania.

### Slice 1 — Zestawy kontraktowe i raportowanie

**Zakres**

- Przygotować 12 scenariuszy na każdy język: faktura, paragon, bank,
  ubezpieczenie, umowa, urząd, podatki, mieszkanie, praca, medycyna, notatka i
  niejednoznaczność.
- Dodać osobne rodziny tuning i holdout oraz deterministyczne mutacje tekstu.
- Przygotować fikcyjne biblioteki folderów: brak folderów, jeden alias, kilka
  aliasów, inny język, preferencja użytkownika, konflikt korekt i nieistniejący
  cel.
- Rozszerzyć istniejącą infrastrukturę fixture'ów i raportów; wspólne pomocniki
  umieścić w istniejącym module testowym.
- Dodać kontrolę braku przenikania rodzin między tuning i holdout.
- Raport ograniczyć do ID przypadków, liczników i kodów wyników.

**Akceptacja:** wszystkie osiem języków ma pokrycie; raport nie wycieka
wartości; oczekiwania nie zależą od generatora nazw.

### Slice 2 — Nowa polityka nazw i ogólne nagłówki z numerem

**Zakres**

- Zmienić wspólną politykę wyboru nazwy, bez tworzenia osobnych reguł dla
  średniej i wysokiej pewności.
- Wprowadzić zamkniętą gramatykę ogólnych nagłówków:
  - dokładna etykieta z dozwolonym wariantem, np. `Faktura VAT`;
  - etykieta z markerem numeru;
  - etykieta z identyfikatorem, opcjonalnie poprzedzonym markerem.
- Identyfikator: 1–24 znaki z liter, cyfr i separatorów `/.-_`, co najmniej
  jedna cyfra, bez dowolnych dodatkowych słów.
- Dopasowanie obejmuje cały nagłówek. `Faktura za montaż kuchni` nie pasuje do
  gramatyki ogólnej.
- Nagłówek z markerem i uszkodzonym numerem nie staje się automatycznie
  konkretnym tytułem; otrzymuje blokadę wiarygodności.
- Zachować limit długości, kontrolę prywatności i zasady Detailed.
- Naprawić `keptFields`, aby opisywało pola faktycznie obecne w wyniku.

**Akceptacja:** brak dopisków kategorii; numer nie udaje konkretnego tytułu;
wzrost pewności nie pogarsza nazwy; nazwy zapisane pozostają nietknięte.

### Slice 3 — Centralna ochrona i ekstrakcja tytułów

**Kolejność wewnętrzna:** najpierw polityka prywatności i testy negatywne,
następnie rozszerzenie ekstrakcji.

**Zakres**

- Wdrożyć tabelę prywatności z sekcji 2 we wspólnym miejscu renderowania.
- Rozwinąć ekstraktor o kandydatów z pierwszej strony: nagłówki oraz
  maksymalnie pierwsze 15 niepustych linii jako fallback.
- Łączyć najwyżej dwie sąsiednie linie jednego bloku.
- Dopuścić rozpoznane rodziny tytułów i zwalidowane krótkie rozwinięcia; samo
  położenie na górze nie wystarcza.
- Odrzucać adresy, odbiorcę, tabelę, warunki płatności i frazy występujące
  wyłącznie w treści.
- Przenieść opcjonalną geometrię z istniejącej ekstrakcji do wejścia
  domenowego: pozycje względne względem strony, bez klas Androida i bez nowej
  persystencji.
- Brak lub niepoprawna geometria uruchamia fallback na kolejność linii; nie
  jest dowodem wysokiej pewności.

**Normalizacja**

- Wyświetlanie: NFC, ujednolicenie odstępów, zachowanie akcentów i oryginalnej
  pisowni.
- Klucz dopasowania: NFKC → `lowercase(Locale.ROOT)` → normalizacja odstępów →
  trim.
- Usuwanie akcentów wyłącznie jako dodatkowy klucz dopasowania zamkniętych
  słowników OCR; nie do wyświetlania i nie do ogólnego utożsamiania folderów.
- Nie dodawać ICU ani nazywać zwykłego lowercase pełnym Unicode case foldingiem.
- Nie zmieniać istniejących kluczy pamięci korekt.

**Akceptacja:** testy nagłówków, geometrii i prywatności przechodzą przed
podłączeniem nowych wyników do aplikacji.

### Slice 4 — Pewność pól i rozstrzyganie kandydatów

**Zakres**

- Zachować metadane kandydatów przez adapter aż do generatora.
- Ranking tytułów oprzeć na istniejących komponentach pewności: kotwica,
  poprawność, układ i zgodność kontekstu.
- Próg początkowy dopuszczenia konkretnego tytułu: `0.75`; minimalna przewaga
  nad drugim różnym kandydatem: `0.10` na skali 0–1.
- Są to heurystyczne wyniki rankingu, nie deklarowane prawdopodobieństwa.
- Kandydatów o tym samym kluczu scalić przed oceną przewagi. Przy remisie lub
  zbyt małej przewadze przejść do bezpiecznego fallbacku.
- Zmiany progów dopuszczać tylko na tuning, z raportem
  precision/coverage/abstention i aktualizacją kontraktu przed uruchomieniem
  holdout.
- Wystawca zachowuje własną ocenę. Starszy ekstraktor nie uzyskuje wysokiej
  pewności wyłącznie przez zwrócenie tekstu.
- Nie zmieniać globalnego klasyfikatora, `OcrQualityScorer`, ponawiania OCR ani
  przypomnień.

**Akceptacja:** niejednoznaczne tytuły nie wygrywają; pewna kategoria nie
maskuje niepewnego wystawcy.

### Slice 5 — Jedna decyzja folderu i osiem języków

**Zakres**

- Rozdzielić kwalifikację do sugerowania istniejącego folderu od kwalifikacji
  do proponowania nowego. Dopasowanie istniejących folderów obejmuje 11 jawnie
  wymienionych kategorii (`invoice`, `receipt`, `contract`, `tax`, `note`,
  `medical`, `bank`, `insurance`, `official_letter`, `car`, `work`), z aliasami
  w ośmiu językach. Propozycje nowych folderów obejmują wyłącznie `invoice`,
  `receipt`, `contract`, `tax`, `note`, `medical`, `bank`. `OTHER` i nieznane
  kategorie pozostają wyłączone. Niejednoznaczność blokuje wskazanie folderu
  oraz propozycję duplikatu. Utworzenie folderu nadal wymaga potwierdzenia
  użytkownika.
- Samo dodanie aliasu nie może pośrednio zezwalać na propozycję nowego
  folderu. Oba uprawnienia mają osobne testy, w tym: polisa z istniejącym
  folderem „Ubezpieczenia” → `ExistingFolder`; polisa bez takiego folderu →
  brak propozycji nowego folderu.
- To świadome zawężenie zachowania: obecny `FolderSuggestionPolicy` dopuszcza
  propozycję nowego folderu także dla `insurance`, `official_letter`, `car` i
  `work`.
- Rozszerzyć aliasy 11 kategorii na osiem języków.
- Dopasowywać kluczem NFKC/lowercase/odstępy, zachowując diakrytykę. Dodatkowe
  warianty wyłącznie jawnie w słowniku.
- Wprowadzić domenowy wynik: `ExistingFolder`, `ProposedCategory`, `Ambiguous`,
  `None`.
- Kolejność: kwalifikowana pamięć → jawna preferencja kategorii → jednoznaczny
  alias → propozycja nowego folderu przy wysokiej pewności.
- Wiele równorzędnych aliasów oznacza `Ambiguous`, niezależnie od kolejności
  folderów.
- `Ambiguous` nie jest brakiem folderu i nie uruchamia propozycji duplikatu.
- Własne nazwy tematyczne obsługiwać przez istniejącą pamięć i preferencje, bez
  nowego modelu podobieństwa.
- Wspólną politykę wykorzystać przy prezentacji i rozwiązywaniu celu
  akceptacji; samo odczytanie sugestii nigdy nie tworzy folderu.
- Jawny wybór folderu przez użytkownika ma pierwszeństwo; przed zastosowaniem
  sprawdzić jego istnienie.

**Akceptacja:** permutacje listy folderów dają identyczny wynik, zmiana języka
nie tworzy duplikatu, konflikt nie daje pewnego wyboru.

### Slice 6 — Pamięć korekt bez maskowania konfliktów

**Zakres**

- Zachować kontekst typ + wystawca i obecne progi uczenia.
- Rozróżnić wewnętrznie: brak reguł V2, kwalifikowany wynik, konflikt oraz
  odrzucenie.
- Fallback do V4 uruchamiać wyłącznie przy braku reguł V2, nie przy ich
  konflikcie lub democji.
- Nieistniejące foldery wykluczać przed rankingiem; ich stare reguły nie mogą
  przywracać nieważnego celu przez V4.
- Konflikt pamięci nie wskazuje zwycięzcy; dalsza niezależna preferencja
  kategorii lub jednoznaczny alias nadal mogą dać sugestię.
- Zachować identyfikator źródłowej reguły.
- Wydzielić ranking z dużego repozytorium przed jego rozszerzeniem.
- Nie zmieniać schematu ani normalizacji zapisanych kluczy.

**Akceptacja:** testy obejmują konflikty, democję, usunięty folder, różne typy
od jednego wystawcy oraz brak uczenia folderu przez akceptację samej nazwy.

### Slice 7 — Integracja i zgodność z zapisem

**Zakres**

- Podłączyć nowe decyzje do PostScan i Detail, bez redesignu.
- Przekazywać zgodne ID folderu, nazwę i `sourceRuleId`, również dla
  dopasowania aliasem.
- Wspólna polityka nazw obowiązuje we wszystkich ścieżkach; pre-save zachowuje
  dodatkowe, bardziej restrykcyjne ograniczenia źródła i prywatności.
- Nie rozszerzać pre-save o dowolne surowe nagłówki.
- Zachować ręczne edycje, „Brak folderu”, freeze na początku Save i istniejące
  progi automatycznego wypełniania.
- Brak sugestii lub niejednoznaczność nie usuwa istniejącej nazwy ani
  wybranego folderu.
- Zachować ochronę `USER` i `SMART_APPLIED` na listach.

**Akceptacja:** testy opóźnionego OCR, ręcznej edycji, zapisu, akceptacji
pojedynczego pola i utraty folderu przechodzą; sugestia nie obiecuje innego
zapisu niż wykonany.

### Slice 8 — Obrazowe QA i raport końcowy

**Zakres**

- Przygotować po dwa szablony obrazowe na język, jako PDF z tekstem i PDF
  wyłącznie rastrowy.
- Wersjonować generator i definicje; wygenerowane pliki pozostają poza
  repozytorium i APK.
- Zapisywać manifest: seed, ID szablonu, DPI, font i jego wersję, obrót,
  rozmycie, kontrast, wersję aplikacji/biblioteki OCR, urządzenie i Android API.
  Niedostępne dane oznaczać jawnie.
- W teście tekstu natywnego potwierdzić `NATIVE_PDF_TEXT`; w teście
  rasteryzacji potwierdzić faktyczne bitmapowe OCR. Wynik niewłaściwej ścieżki
  nie zalicza testu.
- Porównać czyste wejścia z wariantami niskiego kontrastu, obrotu i rozmycia.
- Oddzielić błędy ekstrakcji od błędów wyboru nazwy i folderu.
- Wykonać opcjonalny krótki smoke Rafaela na posiadanych dokumentach. Nie
  wymagać zbierania nowych.
- Opublikować lokalny raport przed/po, osobno dla contract, tuning, holdout i
  image smoke.

**Akceptacja:** wyniki są odtwarzalne, źródło tekstu zweryfikowane, a brak
rzeczywistego QA nie jest ukrywany.

## 4. Weryfikacja, dostarczenie i ograniczenia

Kolejność: **0 → 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8**. Slice 2 daje pierwszą
widoczną poprawę; ochrona nowych kandydatów musi poprzedzać ich udostępnienie.

Każdy slice kodowy kończy się testami właścicielskich modułów, pełnym:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

oraz `git diff --check`, kontrolą granic i rozmiarów, osobnym commitem na
`codex/*` i aktualizacją planu. Nie mieszać tych zmian z równoległymi
poprawkami UI.

Twarde warunki:

- `unsafeLeakRate = 0` w zestawie kontraktowym; brak pokazanych nazw nie
  wystarcza do zaliczenia zestawu.
- Wszystkie wymagane przypadki pozytywne contract mają oczekiwany wynik.
- Jawna niejednoznaczność nie daje pewnego wyboru spornego tytułu lub folderu.
- Permutacje folderów mają `stabilityRate = 100%`.
- Bez regresji dotychczasowych kontraktów poza jawnie zmienioną polityką
  produktu.
- Wzrost precision przez samo zwiększenie `NoSuggestion` nie jest raportowany
  jako pełna poprawa jakości.
- Syntetyczne wyniki nie są deklaracją skuteczności na rzeczywistych
  dokumentach.
- Regresje holdout pozostają widoczne; nie zmieniamy oczekiwań tylko po to, aby
  zaliczyć test.

Nie dodajemy nowych SDK, produkcyjnej telemetrii ani persystencji kandydatów.
Ewentualne problemy samego odczytu obrazu, wymagające zmiany silnika lub
ponawiania OCR, zostają opisane jako odrębne zadania.

Rola Rafaela pozostaje ograniczona do oceny użyteczności i opcjonalnego
krótkiego sprawdzenia na telefonie; zaplecze testowe przygotowuje
implementacja.

## Baseline (slice 0, 2026-09-26)

Kod: `main` = `644b73de` (bez zmian produkcyjnych na tej gałęzi).
Polecenie (Windows, `ANDROID_HOME` ustawione jak w `docs/codex/COMMANDS.md`):

```powershell
.\gradlew.bat :domain:documents:test :domain:folders:test :data:ocr:testDebugUnitTest :data:documents:testDebugUnitTest --console=plain --continue
```

Wynik: `BUILD SUCCESSFUL`, wszystkie zadania `UP-TO-DATE` względem wyników z
tego samego commitu. Istniejących błędów: brak.

| Moduł | Klasy testów | Testy | Błędy |
|---|---|---|---|
| `:domain:documents` | 43 | 323 | 0 |
| `:domain:folders` | 6 | 51 | 0 |
| `:data:ocr` | 14 | 106 | 0 |
| `:data:documents` | 31 | 293 | 0 |

Benchmark `LocalSmartRecognitionV1CorpusBenchmarkTest` (stdout w
`domain/documents/build/test-results/test/TEST-…CorpusBenchmarkTest.xml`):

- 375 fixture'ów: EN 195, PL 90, DE 90; ES/FR/IT/PT/NL 0.
- Grupy: INVOICE 50, RECEIPT 40, BANK 40, INSURANCE 35, OFFICIAL_TAX 35,
  MEDICAL 35, CAR 35, HOUSING_CONTRACT 35, WORK 35, NEGATIVE 35.
- Siła: HIGH 187, MEDIUM 68, LOW 120; `abstention_rate` typu = 32,00%.
- `high_confidence_wrong = []`, `forbidden_high_confidence_hits = []`.
- Precision typu 100% we wszystkich grupach. Recall: invoice 100, receipt 100,
  bank 75, insurance 100, official_tax 80, medical 100, car 0,
  housing_contract 77,14, work 28,57, negative 0 (grupa bez oczekiwanego typu
  poza `OTHER`).
- `naming_alignment` = 68,00% (typ poprawny i pasmo prywatności HIGH; nie
  ocenia tekstu nazwy).
- `pii_safe_name_leakage_rate` = 0%, `pii_flag_leakage_rate` = 0%,
  `required_abstention_rate` = 100%.

Metryki z §2 względem baseline:

| Metryka | Baseline | Uwagi |
|---|---|---|
| `unsafeLeakRate` | 0% (375/375, klasy PII z fixture'ów) | Mianownik = wszystkie fixture'y, nie tylko pokazane nazwy; slice 1 zmienia mianownik |
| `suggestionPrecision`, `coverage`, `titleSelectionAccuracy`, `issuerPrecision` | N/A | Fixture'y nie deklarują oczekiwanej nazwy; korpus ocenia typ |
| `abstentionRate` nazw | N/A | Mierzona jest abstencja typu, nie nazwy |
| `folderDecisionPrecision` | N/A | Benchmark nie obejmuje folderów; decyzje folderów pokrywają tylko testy jednostkowe `:domain:folders` |
| `stabilityRate` | N/A | Brak par przekształceń |
| Pokrycie języków | 3/8 | ES, FR, IT, PT, NL bez fixture'ów |

Znane luki pomiaru (do slice'u 1, bez zmiany w slice'ie 0):

- `percentageOrPerfect` w benchmarku zwraca 100% przy zerowym mianowniku, a
  `abstentionRate()` zwraca 0 przy pustym zbiorze. Nowy raport używa `N/A`.
- Korpus nie ma `familyId` ani podziału tuning/holdout; warianty indeksowane są
  jednym szablonem na grupę i język, więc nie są niezależnymi dokumentami.

## Baseline slice'u 1 (2026-09-26)

Kod produkcyjny: `644b73de`. Polecenie:

```powershell
.\gradlew.bat :test-utils:common:test :domain:documents:test --tests "*NameQualityReportTest" :domain:folders:test --tests "*FolderQualityReportTest" --console=plain
```

Raporty są na stdout testów (`build/test-results/test/TEST-*QualityReportTest.xml`).

### Jak działa harness

- Fixture'y, słownik 8 języków, etykiety typów, biblioteki folderów,
  klasyfikacja wyników, metryki i walidator raportu są w `:test-utils:common`
  (`com.rafaelpaula.beamdocs.testutils.common.quality`). Ten moduł nie zależy
  od domeny, więc oczekiwania strukturalnie nie mogą korzystać z generatora
  nazw ani `DocumentTypeNames`; etykiety typów harness ma własne (z
  diakrytyką).
- Nazwy: ta sama ścieżka tekstowa co benchmark korpusu (`TextCleaner` →
  `OcrTextEntityReader` → `DocumentCandidateExtractor` →
  `DocumentUnderstandingEngine`), tryb Private, `nameLanguage` = język
  fixture'a (język aplikacji = język dokumentu w zestawie contract). Nie
  obejmuje ekstraktorów układu, Language ID ani OCR obrazu (slice 8).
- „Pokazana” nazwa: widoczna pewność rozpoznania, pasmo prywatności HIGH,
  niepusta i różna od `Scan` — tak jak karta sugestii PostScan.
- Wynik nazwy klasyfikowany niezależnie: `CONCRETE_TITLE` / `ISSUER` gdy klucz
  dopasowania równa się zadeklarowanemu tytułowi/wystawcy, `GENERIC_TYPE:<typ>`
  gdy równa się etykiecie harnessu w języku aplikacji, inaczej `OTHER_NAME`
  (np. dzisiejsze `wystawca · typ`). Kody wyniku rozszerzone o `WRONG_TYPE` i
  `NOT_EVALUATED`.
- Przecieki: pokazana nazwa zawiera zadeklarowaną wartość zakazaną (klucz
  dopasowania); raport pokazuje tylko klasę.
- Foldery: brak jednej decyzji domenowej (slice 5), więc sonda odtwarza
  kolejność `DocumentDetailEnrichmentLoader.load` (bramka polityki →
  preferencja kategorii → alias przez `ResolveTargetFolderUseCase` →
  propozycja nowego przy HIGH). Pamięć korekt jest w `:data:documents`;
  przypadki z pamięcią (konflikt, usunięty cel) są `NOT_EVALUATED`, liczone
  osobno, nigdy jako zaliczone.
- Stabilność: nazwy — warianty NFD, odstępy, stopka „strona 1 z 1” muszą dać
  tę samą decyzję (klucz dopasowania); foldery — wszystkie rotacje i odwrócenie
  listy folderów.
- Twarde asercje: raport przechodzi walidator (gramatyka tokenów + brak
  zadeklarowanych wartości), zero przecieków danych osobowych w contract,
  przecieki `SENSITIVE_ISSUER` w contract ≤ 8 (pułap do slice'u 3). Liczby
  jakości są zapisywane, nie wymuszane.

### Nazwy (contract, 96 przypadków)

| Język | pokazane | poprawne | kwalifikujące | precision | coverage |
|---|---|---|---|---|---|
| EN | 7 | 2 | 10 | 28,57% | 70,00% |
| PL | 6 | 2 | 10 | 33,33% | 60,00% |
| DE | 10 | 0 | 10 | 0,00% | 100,00% |
| ES | 5 | 0 | 10 | 0,00% | 50,00% |
| FR | 9 | 1 | 10 | 11,11% | 90,00% |
| IT | 8 | 1 | 10 | 12,50% | 80,00% |
| PT | 5 | 1 | 10 | 20,00% | 50,00% |
| NL | 8 | 0 | 10 | 0,00% | 80,00% |
| razem | 58 | 7 | 80 | 12,07% | 72,50% |

Contract razem: abstention 39,58%, `unsafeLeakRate` 13,79% (8/58, wyłącznie
`SENSITIVE_ISSUER`: nazwa kliniki w nazwach medycznych, dozwolona przez starą
politykę, zakazana przez tabelę 2026-09-26), `titleSelectionAccuracy` 7,14%,
`issuerPrecision` 0,00%. Tuning: precision 33,33% (5/15), coverage 62,50%,
przecieki 0. Holdout: precision 0,00% (0/22), coverage 91,67%, przecieki 8/22
(ta sama klasa). Stabilność: NFD 100%, odstępy 96,88% (93/96), stopka 95,83%
(92/96). Wyniki wszystkich 144 przypadków: CORRECT 28, WRONG_TITLE 42,
WRONG_ISSUER 24, WRONG_TYPE 1, UNSAFE_LEAK 16, MISSED_SUGGESTION 33.

Główna przyczyna: dzisiejsza polityka składa `wystawca · typ` (`OTHER_NAME`),
a wiele konkretnych tytułów nie jest wykrywanych. To jest zakres slice'ów 2–4.

### Foldery (contract, 72 przypadki)

- 56 ocenionych, 16 `NOT_EVALUATED` (pamięć korekt).
- `folderDecisionPrecision` 53,57% (30/56), coverage 100% (40/40),
  `stabilityRate` 92,50% (37/40).
- EN/PL/DE 71,43%; ES/FR/IT/PT/NL 42,86%: foldery w tych językach nie mają
  aliasów, więc zamiast istniejącego folderu pojawia się propozycja duplikatu
  (`WRONG_FOLDER` 10).
- `UNEXPECTED_SUGGESTION` 8: propozycja nowego folderu `insurance` (zawężenie z
  §Decyzje, pkt 1).
- `AMBIGUITY_RESOLVED` 8: przy dwóch aliasach wygrywa pierwszy folder na
  liście; w EN/PL/DE wynik zależy od kolejności (stabilność 80%).

Znane luki pomiaru po slice'ie 1: benchmark typów
(`LocalSmartRecognitionV1CorpusBenchmarkTest`) nadal używa
`percentageOrPerfect`; nowe metryki nazw i folderów liczy wyłącznie nowy
raport. Pamięć korekt nie jest mierzona do slice'u 6.

## Wyniki slice'u 2 (2026-09-26)

Polecenie jak w §Baseline slice'u 1. Oczekiwania harnessu (w tym holdout) nie
zmienione; holdoutu nie oglądano przed implementacją.

| Zestaw | poprawne pokazane | precision | coverage | abstention | przecieki |
|---|---|---|---|---|---|
| contract (przed → po) | 7 → 21 | 12,07% → 36,21% | 72,50% → 72,50% | 39,58% → 39,58% | 8 → 8 |
| tuning | 5 → 11 | 33,33% → 73,33% | 62,50% → 62,50% | — | 0 → 0 |
| holdout | 0 → 8 | 0,00% → 36,36% | 91,67% → 91,67% | — | 8 → 8 |

- Coverage i abstencja bez zmian: poprawa nie wynika z ukrywania sugestii.
- Contract: `titleSelectionAccuracy` 7,14% → 17,86%, `issuerPrecision`
  0% → 27,59%. Wyniki 144 przypadków: CORRECT 28 → 56, WRONG_TITLE 42 → 34,
  WRONG_ISSUER 24 → 4, UNSAFE_LEAK 16 → 16, MISSED_SUGGESTION 33 → 33.
- Stabilność bez zmian (NFD 100%, odstępy 96,88%, stopka 95,83%).
- Przecieki nadal wyłącznie `SENSITIVE_ISSUER` (klinika jako nazwa
  dokumentu medycznego) — zakres slice'u 3; pułap 8 bez zmian.
- Nowy ratchet w `NameQualityReportTest`: liczba poprawnych sugestii contract
  ≥ 21 (liczba, nie precision, więc ukrywanie go nie przejdzie).
- Pozostałe błędy należą do kolejnych slice'ów: brak ekstrakcji konkretnych
  tytułów (bank, ubezpieczenie, mieszkanie, praca — slice 3), błędny typ pisma
  urzędowego w DE/FR/IT/NL (`GENERIC_TYPE:INVOICE` — slice 4), wystawca
  odrzucany jako „osoba” przy dwóch słowach z wielkiej litery (slice 4).
- Znane: etykiety `DocumentTypeNames` są bez diakrytyki (np. PL „Oplaty
  mieszkaniowe”, FR „Impot”), a harness oczekuje form z diakrytyką. Zmiana
  etykiet jest widoczna dla użytkownika i nie weszła do slice'u 2.
  Rozstrzygnięte 2026-09-26 (decyzja Rafaela, przed slice'em 4): PL „Opłaty
  mieszkaniowe”, FR „Impôt”, „Médical”; test `DocumentTypeNamesTest`. Holdout
  18 → 19 poprawnych, contract bez zmian.

Zmiana kontraktu kodu: `DocumentNameDecision.suggestedName` i
`DocumentAnalysisResult.suggestedName` są `String?`; `null` = brak sugestii
(zapisywany jako `null`, jak dotąd przy braku sugestii). `SmartNamingShadowStatsRecorder`
liczy decyzję bez nazwy tak jak wcześniej `Scan` (semantyka statystyk
nieruszona). `PreSaveHeaderNamePolicy` przy braku nazwy domenowej nadal podaje
etykietę typu — bez zmian do slice'u 7.

## Wyniki slice'u 3 (2026-09-26)

Polecenie jak w §Baseline slice'u 1. Oczekiwania harnessu nie zmienione.

| Zestaw | poprawne pokazane | precision | coverage | abstention | przecieki |
|---|---|---|---|---|---|
| contract (po slice 2 → po slice 3) | 21 → 53 | 36,21% → 91,38% | 72,50% → 72,50% | 39,58% → 39,58% | 8 → 0 |
| tuning | 11 → 15 | 73,33% → 100,00% | 62,50% → 62,50% | — | 0 → 0 |
| holdout | 8 → 18 | 36,36% → 81,82% | 91,67% → 91,67% | — | 8 → 0 |

- Coverage i abstencja bez zmian: wzrost precision wynika z poprawnych
  tytułów, nie z ukrywania sugestii. Contract: `titleSelectionAccuracy`
  17,86% → 75,00%, `issuerPrecision` 27,59% → 100,00%.
- Wyniki 144 przypadków: CORRECT 56 → 102, WRONG_TITLE 34 → 0, WRONG_ISSUER
  4 → 4, WRONG_TYPE 1 → 5, UNSAFE_LEAK 16 → 0, MISSED_SUGGESTION 33 → 33.
- Stabilność: NFD 100%, odstępy 96,88% → 98,96%, stopka 95,83% bez zmian.
- `NameQualityReportTest` wymaga teraz zera przecieków w contract (pułap
  `SENSITIVE_ISSUER` usunięty) i ≥ 53 poprawnych sugestii.
- **Holdout nie jest już niezależną walidacją.** Przy czytaniu
  `QualityLanguagePacks.kt` przed napisaniem słownika rodzin tytułów widoczne
  były też teksty holdoutu (ten sam plik). Słownik budowano z ogólnych rodzin
  dokumentów w 8 językach, ale wyniku holdoutu nie należy przedstawiać jako
  dowodu uogólnienia; od slice'u 3 traktujemy go jak regresję. Kolejne slice'y
  potrzebują nowych rodzin holdout, jeśli mają raportować walidację.
- 4 nowe WRONG_TYPE to wrażliwe nagłówki medyczne holdoutu sklasyfikowane jako
  inny typ: nazwa jest bezpieczną etykietą typu (bez wystawcy i tytułu), ale
  typ jest błędny — klasyfikacja należy do slice'u 4.
- Pozostałe błędy: 33 MISSED to wstrzymania przez próg widoczności
  (niska pewność typu, m.in. urzędowe, mieszkaniowe, paragony ES/IT/PT/NL) i
  4 WRONG_ISSUER (pismo urzędowe DE/FR/IT/NL jako `INVOICE`) — slice 4.
- Manifest `:app` zaktualizowany do polityki: 11 rzeczywistych/syntetycznych
  fixture'ów dostaje teraz poprawny konkretny tytuł zamiast wystawcy
  (np. `Steuerbescheid`, `Releve de compte`, `Aanslag inkomstenbelasting`),
  a `pl_panda_med_001` etykietę `Medyczne` zamiast nazwy przychodni. Dwa
  błędne tytuły z pierwszego podłączenia (`VAT summary`, `Insurance Policy`)
  usunięto u źródła: bez rdzenia `summary`, a gołe etykiety polis są ogólnymi
  nagłówkami.

Zmiany kontraktu kodu: `DocumentEntities.contentSensitivity`,
`OcrTextLine.bounds` (`OcrRelativeBounds`, tylko w pamięci),
`PrivacySafetyEvaluator.FIELD_SUGGESTED_NAME` dla gotowej nazwy (osoba
sprawdzana na `FIELD_TITLE` i `FIELD_ISSUER`). Tytuł jest wyświetlany w formie
NFC z zachowaniem akcentów i apostrofów (`NamingTextKeys.display`) zamiast
`sanitize`. Rankingu konkurujących tytułów nie ma: dwa różne dopuszczone
tytuły dają brak tytułu (slice 4).

## Wyniki slice'u 4 (2026-09-26)

Polecenie jak w §Baseline slice'u 1. Oczekiwania harnessu nie zmienione.

| Zestaw | poprawne pokazane | precision | coverage | abstention | przecieki |
|---|---|---|---|---|---|
| contract (po slice 3 → po slice 4) | 53 → 58 | 91,38% → 100,00% | 72,50% → 72,50% | 39,58% → 39,58% | 0 → 0 |
| tuning | 15 → 15 | 100,00% → 100,00% | 62,50% → 62,50% | — | 0 → 0 |
| holdout (regresja, nie walidacja) | 18 → 19 | 81,82% → 86,36% | 91,67% → 91,67% | — | 0 → 0 |

- Wyniki 144 przypadków: CORRECT 102 → 108, WRONG_ISSUER 4 → 0,
  WRONG_TYPE 5 → 3, MISSED_SUGGESTION 33 → 33. Stabilność: NFD, odstępy i
  stopka 100%.
- **4a — osoba vs. instytucja.** `PrivacySafetyEvaluator` dopasowywał
  znaczniki instytucji jako podciągi, więc „Agata”, „Barbara”, „Magdalena”
  znosiły ochronę nazw osób (`ag`, `bar`, `sp`). Teraz całe słowa albo końcówki
  niemieckich złożeń (`…verwaltung`, `…amt`), z urzędami i firmami w 8
  językach. Wystawca ze słowem rodziny tytułów to błędnie odczytany nagłówek,
  nie osoba. Efekt: 4 pisma urzędowe DE/FR/IT/NL dostają wystawcę.
- **4b — ranking tytułów.** Składniki (kotwica, forma, układ, kontekst) na
  wspólnej skali `semanticConfidence`; dopuszczenie 0,75, przewaga 0,10,
  scalenie kluczy przed oceną, remis → brak tytułu. Przy średniej z pięciu
  składników przewaga 0,10 wymaga wyraźnej różnicy (ramka nagłówka kontra
  długa lub sklejona linia niżej), więc ranking rozstrzyga ostrożnie. Linia
  zwracająca się do czytelnika („Przegladaj swoje polisy…”) jest blokowana
  (`READER_ADDRESS`) — wyszła na rzeczywistym fixture `pl_interrisk`, gdy
  ranking zastąpił regułę „≥ 2 kandydatów → brak”. Wynik harnessu bez zmian:
  zestaw nie ma konkurujących tytułów.
- **4c — pewność wystawcy.** Jedna funkcja `issuerConfidence` dla obu
  ekstraktorów; stary ekstraktor nie dostaje już wysokiej pewności za sam
  tekst. Znane nadpisania (`KnownIssuerOverrides`) mają stałą wysoką pewność.
  Nagłówek paragonu (`KASSENBON`, `SCONTRINO`…) i licznik stron („Seite 1 von
  1”) nie są wystawcą — to drugie usunęło 5 niestabilnych par stopki.
- Nie zmieniono: klasyfikatora, `OcrQualityScorer`, `ConfidenceScorer`
  (wystawca nadal podnosi ogólną pewność o stałe 0,8 × 0,25 — zmiana
  przesunęłaby próg widoczności dla wszystkich sugestii, więc zostaje do
  decyzji przy slice'ie 7), zapisywanego `entities.issuer`.
- Pozostałe błędy: 33 MISSED to dokumenty, które klasyfikator ocenia jako
  `OTHER` z pewnością 0,05 — encje są wtedy puste, a próg widoczności ukrywa
  także jednoznaczny tytuł („Świadectwo pracy”, „Rozliczenie mediów”).
  Poprawa wymaga decyzji produktowej (sugestia nazwy niezależna od typu) albo
  zmiany klasyfikatora; oba poza zakresem slice'u 4. 3 WRONG_TYPE: wrażliwe
  nagłówki medyczne holdoutu (DE jako faktura; ES/PT etykieta `Medico` bez
  akcentu wobec `Médico` w harnessie).
- Uzupełnienie 2026-09-26 (decyzja Rafaela): ES/PT `Médico` poprawione
  (włoskie `Medico` bez akcentu). To były błędy pisowni etykiety, nie
  klasyfikacji: holdout 19 → 21 poprawnych, WRONG_TYPE 3 → 1. Pozostały
  przypadek (DE medyczny jako `INVOICE`) to wada harnessu: wspólna linia daty
  paczek DE/FR/IT/NL brzmi „data faktury” (`Rechnungsdatum`, `Date de
  facture`, `Data fattura`, `Factuurdatum`) i trafia do każdego fixture'a,
  także medycznego i urzędowego; to jedyny sygnał typu obok nazwy kliniki.
- Follow-up poza zakresem planu (decyzja Rafaela): `ConfidenceScorer` daje
  wystawcy stałą ocenę 0,8 (wkład 0,8 × 0,25 = 0,20 do sumy ważonej przed
  ograniczeniami). Ogólna pewność zasila też foldery i inne decyzje, więc jej
  przebudowa to osobne zadanie kalibracyjne z porównaniem wszystkich zależnych
  decyzji. Polityka nazw korzysta z osobnej oceny wystawcy (4c).

## Wyniki slice'u 5 (2026-09-26)

Polecenie jak w §Baseline slice'u 1 (`FolderQualityReportTest`). Oczekiwania
harnessu nie zmienione.

| Foldery (contract) | przed → po |
|---|---|
| poprawne / ocenione | 30/56 → 56/56 |
| `folderDecisionPrecision` | 53,57% → 100,00% |
| stabilność permutacji | 92,50% → 100,00% |
| `WRONG_FOLDER` / `UNEXPECTED_SUGGESTION` / `AMBIGUITY_RESOLVED` | 10 / 8 / 8 → 0 / 0 / 0 |
| `NOT_EVALUATED` (pamięć, slice 6) | 16 → 16 |

- **Jedna decyzja.** `FolderDecisionPolicy.decide`: pamięć → preferencja
  kategorii → jeden alias → propozycja (HIGH, 7 kategorii). Pamięć i preferencja
  liczą się tylko, gdy folder nadal istnieje. `DocumentDetailEnrichmentLoader`
  woła politykę zamiast własnego łańcucha; `preferredFolderId` (sygnał uczenia)
  tylko dla pamięci i preferencji, nie dla aliasu — jak dotąd.
- **Dwa uprawnienia.** `computeFolderSuggestion` (11, istniejący folder) i
  `computeNewFolderProposal` (7, nowy folder, tylko HIGH). Nagłówek PostScan
  przed zapisem proponuje nazwę kategorii tylko w ramach drugiego uprawnienia.
- **Aliasy.** 11 kategorii × 8 języków, w tym każda nazwa folderu, którą
  aplikacja sama proponuje (`category_folder_*`). Każdy alias należy do jednej
  kategorii (test) — `Rachunki` tylko paragony. Klucz: NFKC, małe litery,
  zwinięte odstępy; diakrytyka znacząca (`Samochod` ≠ `Samochód`), warianty
  tylko jawnie (`Medico`/`Médico`).
- **Akceptacja** (`ResolveTargetFolderUseCase`): istniejąca nazwa → ten folder;
  nazwa kategorii w dowolnym języku → jedyny folder-alias, przy kilku nic nie
  wybiera i nic nie tworzy; inna nazwa wybrana przez użytkownika → tworzona tak,
  jak ją wpisał (wcześniej przekierowanie do folderu-aliasu). Parametr
  `allowCategoryAliasWhenProposalMissing` usunięty (jedynym użytkownikiem był
  loader).

## Wyniki slice'u 6 (2026-09-26)

Zakres zatwierdzony przez Rafaela („tak”). Oczekiwania harnessu nie zmienione;
przypadki pamięci są teraz oceniane.

| Foldery (contract) | przed → po |
|---|---|
| poprawne / wszystkie | 56/72 → 72/72 |
| `NOT_EVALUATED` (pamięć) | 16 → 0 |
| `folderDecisionPrecision` / stabilność permutacji | 100% / 100% → 100% / 100% |

- **Ranking poza repozytorium.** `CorrectionMemoryFolderRanking.rank(reguły V2,
  liczniki V4, istniejące foldery)` w `:domain:folders` zwraca `NoRules`,
  `Qualified(folderId, sourceRuleId)`, `Conflict` albo `Rejected`.
  `CorrectionMemoryRepositoryImpl` tylko czyta dane (DAO zwraca wszystkie
  liczniki koszyka zamiast `LIMIT 1`) i zwraca folder wyłącznie dla
  `Qualified`. Interfejs repozytorium i loader Detail bez zmian: konflikt daje
  `null`, więc decyzję przejmuje preferencja kategorii lub jeden alias.
- **Bez maskowania.** Konflikt (przewaga < 15) i democja (negatywne ≥
  pozytywne) nie sięgają już do V4. V4 odpowiada, gdy nie ma reguł V2 dla
  istniejących folderów, albo potwierdza własnym licznikiem wyraźnego, ale
  niedojrzałego lidera V2 (< 70 pkt) — to zachowuje dzisiejszy próg dwóch
  korekt. `sourceRuleId` tylko dla wyniku V2, jak dotąd.
- **Usunięte foldery** odpadają przed rankingiem w V2 i V4: martwa reguła nie
  wygrywa i nie zmniejsza przewagi żywego folderu; najwyższy licznik V4
  usuniętego folderu nie zasłania drugiego, istniejącego.
- **Wspólna punktacja.** `CorrectionMemoryRuleScore` (`:domain:documents`):
  wynik reguły, użyteczność i przewaga 15 dla pamięci folderów, tytułów i typów.
- **Harness.** Stan pamięci to reguły V2 plus silniejszy licznik V4 dla
  pierwszego folderu konfliktu lub dla usuniętego folderu. Test mutacyjny
  (przywrócenie fallbacku V4 przy konflikcie): 8 × `WRONG_FOLDER`. Przypadki
  usuniętego folderu dodatkowo chroni loader (pamięć liczy się tylko dla
  folderu z listy), więc ich regresję łapią testy rankingu.
- **Testy repozytorium:** konflikt, democja przy wysokim liczniku V4, usunięty
  folder, różne typy od jednego wystawcy, akceptacja tytułu bez uczenia
  folderu. Test utrwalający fallback V4 przy konflikcie odwrócony.
- Poza zakresem: zapis korekt, przycinanie, pamięć tytułów i typów, sprzątanie
  reguł i liczników przy usuwaniu folderu (zmiana zapisu), UI, analityka.

## Wyniki slice'u 7 (2026-09-26)

Zakres zatwierdzony przez Rafaela („tak”). Harness i jego oczekiwania bez
zmian (dotyczą decyzji, nie akceptacji).

- **ID zamiast nazwy.** `DocumentDetailUiModel.suggestedFolderId` = folder
  każdego `ExistingFolder` (pamięć, preferencja, alias).
  `preferredFolderId` pozostaje sygnałem uczenia (bez aliasu), a
  `sourceRuleId` tylko dla pamięci — alias nie ma reguły.
- **Detail.** `ResolveTargetFolderUseCase` przyjmuje `SuggestedExistingFolder`
  (ID + pokazana nazwa). Potwierdzenie tej nazwy daje ten folder także po
  zmianie nazwy, a po usunięciu `null` → `NoOp` bez tworzenia. Inna nazwa
  i propozycja nowego folderu działają jak dotąd.
- **PostScan.** `PostScanFolderProposal(name, existingFolderId)`: decyzja
  pełnego OCR wygrywa, nagłówek pre-save uzupełnia tylko jej brak.
  Nagłówek przechodzi przez `FolderDecisionPolicy.decide` (tylko HIGH, bez
  pamięci i preferencji kategorii). Przedtem `computeNewFolderProposal`
  proponował „Faktury” obok istniejącego „Invoices”, a arkusz tworzył
  duplikat; przy remisie też proponował. Arkusz potwierdza propozycję po ID.
  Zniknięty folder zostawia bieżący wybór (`None`, bez tworzenia).
- **Nazwy bez zmian.** Pre-save używa już decyzji domenowej z ostrzejszym
  progiem (`PreSaveHeaderNamePolicy`: HIGH i ten sam typ, inaczej etykieta
  typu), więc nie rozszerza się o surowe nagłówki.
- **Testy:** use case (zmiana nazwy, usunięty folder, inna nazwa), komendy
  Detail (akceptacja i edycja przy zniknięciu), loader (alias: ID bez
  uczenia), arkusz (ID po zmianie nazwy, zniknięty folder) i propozycja
  PostScan (alias EN przy PL, remis w obu kolejnościach, `insurance` bez
  nowego folderu, niska pewność, opóźniony OCR zastępuje nagłówek). Mutacja
  (usunięcie gałęzi ID): 5 testów czerwonych. Istniejące testy ręcznej
  edycji, „Brak folderu”, zapisu i freeze przechodzą bez zmian.
- Poza zakresem: podłączenie w composable nie ma testu Compose (PostScan nie
  ma testów Compose). QA obrazowe i urządzeniowe zostaje na slice 8, podobnie
  sprzątanie reguł przy usuwaniu folderu.

## Wyniki slice'u 8 (2026-09-26)

Tylko kod testowy; bez zmian produkcyjnych. Polecenie:
`powershell -ExecutionPolicy Bypass -File .\scripts\ocr_image_qa.ps1`
(`docs/codex/COMMANDS.md`, §OCR Image Smoke). Urządzenie A065, Android API 36.

**Jak działa.** `ImageSmokeCorpus` (`:test-utils:common`) bierze po dwa
szablony contract na język, wybrane według scenariusza przed uruchomieniem:
INVOICE (oczekiwany wystawca, zakazane: osoba, adres, kwota, numer) i BANK
(oczekiwany tytuł). Każdy szablon ma pięć renderingów: warstwa tekstowa PDF
oraz same piksele 200 DPI — czyste, niski kontrast (szarość 120 na 205), obrót
2,5°, rozmycie (box blur r=2, 2 przejścia); raster ma szum σ=4 z seedem
szablonu. Strony powstają na urządzeniu (`OcrImageQualityPages`, font z pliku
systemowego z SHA-256 w manifeście) i są usuwane po przypadku; nic nie trafia
do repozytorium ani APK. Test `OcrImageQualitySmokeInstrumentedTest`
(`:data:ocr`, APK testowe biblioteki — aplikacja i dokumenty nietknięte)
czyta stronę prawdziwym `OcrManager` i analizuje produkcyjnym
`OcrDocumentAnalysis` (układ, segmentacja, Language ID); analizator odpowiada
wydaniowemu `DocumentAnalyzer` (model no-op, bez pamięci korekt). Ten sam
fixture przeczytany jako czysty tekst (jak `NameQualityReportTest`) jest
odniesieniem: `SELECTION` = błąd już na czystym tekście, `EXTRACTION` = czysty
tekst poprawny, a ze strony nie wróciła któraś linia, `PIPELINE` = wszystkie
linie wróciły, a decyzja jest inna. Twarde warunki: źródło tekstu zgodne z
renderingiem (`NATIVE_PDF_TEXT` bez żadnego rozpoznania bitmapy albo `OCR` z
rozpoznaniem; inna ścieżka nie zalicza), zero przecieków, raport tylko z kodów.
Liczby jakości są zapisywane, nie wymuszane.

Manifest: seed bazowy 20260926, 16 szablonów, A4 595×842 pt, font
`Roboto-Regular.ttf` (SHA-256 `d5633ff957d2…`), parametry renderingów, ML Kit
text-recognition 16.0.1 (Latin, bundled), language-id 17.0.6, urządzenie,
API, build ID, commit. Wersja aplikacji: nie dotyczy (APK testowe biblioteki),
jawnie oznaczone w raporcie.

**Źródło tekstu:** 80/80 przypadków przez właściwą ścieżkę (16 natywnych,
64 bitmapowe). Przecieki: 0/80 przed i po.

| Image smoke, nazwy (poprawne pokazane / 16) | przed (`9a1acf64`) | po (slice 8) | atrybucja błędów po |
|---|---|---|---|
| NATIVE_TEXT | 0 | 8 | 8 × PIPELINE |
| RASTER_CLEAN | 0 | 12 | 1 × EXTRACTION, 3 × PIPELINE |
| RASTER_LOW_CONTRAST | 0 | 13 | 2 × EXTRACTION, 1 × PIPELINE |
| RASTER_ROTATED | 0 | 10 | 2 × EXTRACTION, 4 × PIPELINE |
| RASTER_BLURRED | 0 | 16 | — |
| razem | 0/80 | 59/80 | 5 EXTRACTION, 16 PIPELINE, 0 SELECTION |

- „Przed” = ten sam harness i test na kodzie sprzed planu (worktree z
  `9a1acf64`, adapter bez samodzielnych tytułów i bez `FolderDecisionPolicy`):
  stara polityka `wystawca · typ` nie trafia w żadne oczekiwanie (40 ×
  `WRONG_ISSUER`, 39 × `WRONG_TITLE`, 1 brak).
- Linie odzyskane w całości: natywny 16/16, czysty raster 7/16, niski kontrast
  4/16, obrót 9/16, rozmycie 0/16. Rozmycie daje mimo to 16/16 nazw: poprawna
  nazwa oznacza, że tytuł albo wystawca wrócił, więc tracone są inne linie.
  Kompletność linii jest więc ostrą miarą ekstrakcji, nie nazwy.
- **Objaw wszystkich 21 błędów po jest jeden: szablon BANK dostaje wystawcę
  zamiast tytułu.** Faktury są poprawne w każdym renderingu i języku.
  Atrybucja: 5 × EXTRACTION (brakowało którejś linii), 16 × PIPELINE.
  Diagnoza (jednorazowy test, niecommitowany) objęła tylko renderingi
  NATIVE_TEXT, RASTER_CLEAN i RASTER_BLURRED: tam bez segmentów strukturalnych
  każdy przypadek BANK daje tytuł; Language ID nie ma wpływu. Przyczyny
  pozostałych przypadków nie ustalono w tym slice'ie (poprawka 2026-09-27:
  wcześniejsze „wszystkie 21 z segmentacji” było za mocne; podział przyczyn po
  zmianie reguły: §Wyniki slice'u 8b). Mechanizm
  `DocumentTitleCandidateExtractor.segmentBlock` blokuje tytuł, gdy jego blok
  OCR należy do segmentu ADDRESS/PAYMENT/TABLE_LIKE:
  1. natywny tekst PDF to jeden blok na stronę, więc linia numeru konta robi
     z całej strony segment `PAYMENT` i tytuł dostaje `PAYMENT_TERMS` (8/8
     języków) — dotyczy każdego PDF z warstwą tekstu i wskazówką płatności;
  2. w rastrze segmenter łączy kolejne nieprzypisane bloki (tytuł, osoba,
     adres) w jeden segment `ADDRESS`, więc tytuł dostaje `ADDRESS_LIKE`
     (w czystym rastrze PL/DE/ES/PT; zależnie od podziału ML Kit na bloki). Rozmycie scala
     bloki inaczej i segmentu adresu nie ma.
  Harness JVM tego nie widział: czyta czysty tekst bez segmentów. To zmiana
  reguły nazw, a nie odczytu obrazu — osobny slice do zatwierdzenia.
- **Foldery (pusta biblioteka, oczekiwana propozycja kategorii):** 35/80 przed
  i po, obraz = czysty tekst w 80/80 (0 EXTRACTION, 0 PIPELINE). 45 × SELECTION:
  czysty tekst 9 z 16 szablonów nie osiąga pewności HIGH wymaganej dla nowego
  folderu (m.in. oba szablony ES i PT). To właściwość syntetycznych tekstów i
  progu, nie obrazu; oczekiwanie ustalone przed uruchomieniem zostaje.
- Uboczne: ML Kit Language ID rozpoznaje krótkie teksty ES jako `gl`, a PT
  nie rozpoznaje wcale; w tym zestawie bez wpływu na decyzje.

**Raport końcowy przed/po** („przed” = baseline slice'u 1 na kodzie sprzed
planu; zestawy tekstowe liczone od slice'u 4d z poprawioną linią daty
DE/FR/IT/NL, więc część różnicy to korekta pomiaru, nie kodu):

| Zestaw | poprawne pokazane | precision | coverage | przecieki |
|---|---|---|---|---|
| contract | 7 → 68 | 12,07% → 100% | 72,50% → 85,00% | 8 → 0 |
| tuning | 5 → 11 | 33,33% → 100% | 62,50% → 45,83% | 0 → 0 |
| holdout (od slice'u 3 regresja, nie walidacja) | 0 → 20 | 0% → 100% | 91,67% → 83,33% | 8 → 0 |
| image smoke (16 szablonów × 5 renderingów; smoke regresyjny, nie ogólna skuteczność) | 0 → 59 (z 80); po 8b 80 | 0% → 73,75%; po 8b 100% | 98,75% → 100% | 0 → 0 |
| foldery contract | 30/56 (16 nieocenionych) → 72/72 | 53,57% → 100% | 100% → 100% | — |

- Stabilność nazw (NFD, odstępy, stopka) 100%, permutacje folderów 100%.
- Spadek coverage tuning i holdout po slice'ie 4d wynika z usunięcia
  fałszywego sygnału „data faktury”, nie z ukrywania sugestii; liczba
  poprawnych sugestii wzrosła w każdym zestawie.
- Wyniki syntetyczne nie są deklaracją skuteczności na rzeczywistych
  dokumentach. **Smoke na dokumentach Rafaela nie został wykonany** (opcjonalny,
  zależy od Rafaela); QA PostScan/Detail na urządzeniu też nie. *Aktualizacja 2026-09-27:* QA PostScan/Detail zaliczone (§Uzupełnienie 8c przed scaleniem); smoke na dokumentach Rafaela nadal otwarty.

Follow-upy: (1) blokada tytułu przez segmenty (powyżej) — zrobione w slice'ie
8b; (2) sprzątanie reguł i liczników pamięci przy
usuwaniu folderu; (3) kalibracja `ConfidenceScorer`; (4) nowe rodziny holdout;
(5) Language ID dla ES/PT.

## Wyniki slice'u 8b (2026-09-27)

Zakres zatwierdzony przez Rafaela 2026-09-27 po recenzji: odrzucona reguła
„blokuj tylko segment jednoblokowy na stronie wieloblokowej”, bo liczba bloków
nie może rozstrzygać.

**Reguła.** `DocumentTitleCandidateExtractor` bierze okno: kandydat (jedna
albo dwie złączone linie) oraz linia bezpośrednio przed nim i po nim, w
kolejności czytania na tej samej stronie. Linie okna leżące w segmencie
ADDRESS, PAYMENT albo TABLE_LIKE muszą razem nieść sygnał strukturalny; sygnał
wyznacza powód: ulica albo kształt kodu pocztowego → `ADDRESS_LIKE`, IBAN albo
słowo płatności z kwotą → `PAYMENT_TERMS`, linia gęsta od liczb → `TABLE_LIKE`.
Sygnały są jedną definicją w `OcrStructuralSignals`, z której korzysta też
`OcrStructuralSegmenter` (zachowanie segmentera bez zmian). Segment FOOTER
nadal daje `BODY_ONLY`.

Dwa odstępstwa od wysłanego zakresu, oba wymuszone przez test stabilności
podziału i scalania bloków:
- każda linia okna odpowiada za swój segment, nie tylko blok kandydata; inaczej
  `[tytuł][IBAN]` przepuszcza tytuł, a `[tytuł, IBAN]` blokuje. Skutek:
  tytuł bezpośrednio nad własnym blokiem płatności jest teraz blokowany (przed
  8b nie był) — zaostrzenie;
- powód wynika z sygnału linii, nie z typu segmentu, bo typ zależy od podziału
  na bloki: ta sama linia ulicy w jednym bloku strony trafia do `TABLE_LIKE`,
  a w rastrze do `ADDRESS`.

Bez zmian: blokady liniowe (ADDRESS_MARKERS, PAYMENT_MARKERS,
RECIPIENT_CONTEXT, READER_ADDRESS, SENSITIVE_DETAIL), ochrona nazw osób, progi
0,75 / 0,10, tabela prywatności, segmenter.

**Testy** (`TitleSegmentLocalityTest`, produkcyjna ścieżka: bloki ekstrakcji →
`CanonicalOcrLayoutBuilder` → segmenter → `TextCleaner` → ekstraktor):
2 regresje (natywny jeden blok `PAYMENT`, raster `ADDRESS` z tytułem, osobą i
adresem); negatywy: adres w kilku blokach, dane płatności w jednym bloku z
tytułem, osobny blok płatności pod tytułem, nagłówek odbiorcy, tytuł złączony z
danymi posiadacza, linia ulicy pod tytułem, gdy blok strony jest `TABLE_LIKE`;
stabilność: jeden blok / blok na linię / pary, każdy także z dodanym
nieistotnym blokiem (ten sam tekst i kolejność, bez geometrii) — tytuł BANK
przyjęty w 6/6, płatność blokuje w 6/6, adres blokuje w 5/6. Bez poprawki pada
6 z 11 testów (obie regresje, stabilność tytułu i płatności, osobny blok
płatności, powód adresu w `TABLE_LIKE`); negatywy przechodzą także na starej
regule, jak powinny.

**Pomiar.**
- Image smoke (A065, API 36, raport `qa-ocr-image/20260926-234639`, commit w
  manifeście `021880a7_dirty` = drzewo robocze 8b): nazwy 59/80 → 80/80, po
  16/16 w każdym renderingu i 10/10 w każdym języku; 0 SELECTION,
  0 EXTRACTION, 0 PIPELINE; przecieki 0/80; źródło tekstu 80/80. To 16
  szablonów × 5 renderingów — smoke regresyjny, nie ogólna skuteczność.
- Nowy podział przyczyn 21 dawnych błędów: zmieniono wyłącznie regułę
  segmentów i wszystkie 21 są poprawne, więc w tym zestawie blokada przez
  segmenty wystarczała do każdego z nich, także do 5 oznaczonych EXTRACTION
  (etykieta mówi, że linia zaginęła, nie że to ona zmieniła decyzję).
- Foldery 35/80 bez zmian (45 SELECTION, jak w slice'ie 8).
- Zestawy tekstowe bez zmian (harness JVM nie ma segmentów): contract 68/80,
  tuning 11/24, holdout 20/24 poprawnych pokazanych, przecieki 0, foldery
  72/72.
- Gate kotlin zielony.

**Ograniczenia.**
- Nieistotna linia wstawiona dokładnie między tytuł a linię z sygnałem zmienia
  decyzję (zmiana kolejności tekstu, nie bloków).
- Segmenter łączy w adres najwyżej trzy kolejne bloki. Przy bloku na linię z
  dodanym nieistotnym blokiem ulica pod tytułem zostaje w BODY i nic nie
  blokuje tytułu — tak samo jak przed 8b. Poprawka wymaga zmiany segmentera
  (osobny slice).
- ~~Kształt kodu pocztowego obejmuje każdą liczbę 4–5-cyfrową (także rok), więc
  linia daty obok tytułu w segmencie odmawiającym blokuje tytuł.~~ Naprawione
  w uzupełnieniu poniżej.
- QA PostScan/Detail na telefonie (widoczność, akceptacja, zapis) nie
  wykonane.

### Uzupełnienie 8b po recenzji (2026-09-27)

Rafael zaakceptował oba odstępstwa. 80/80 to zaliczenie tego smoke, nie pełne
zamknięcie jakości. Do sprawdzenia: niestabilny adres 5/6, data lub rok obok
tytułu (blokada adresowa i tabelaryczna), niezależny nagłówek nad adresem lub
IBAN-em a kandydat należący do danych odbiorcy lub płatności. Naprawy tylko w
lokalnej polityce ekstraktora, bez rozszerzania reguł segmentera.

**Data i rok — naprawione.** Sygnały segmentera czytają każdą liczbę
4–5-cyfrową jako kod pocztowy, datę jako linię gęstą od liczb, a `14.03` jako
kwotę. Reguła tytułu maskuje daty, stemple miesiąc-rok i lata 19xx/20xx
(`OcrStructuralSignals.withoutDates`), zanim sprawdzi sygnały. Segmenter nadal
klasyfikuje tekst bez maskowania, więc jego wynik dla innych konsumentów się nie
zmienia. Testy: data ISO, europejska z kropkami i ukośnikami oraz rok obok
tytułu, w 6 podziałach każdy, dają tytuł. Data europejska obok tytułu ze słowem
konta nie jest już kwotą. Kontrole: `00-950`, `12345` i wiersz z kwotą
dalej blokują. Koszt: 4-cyfrowy kod pocztowy wyglądający jak rok (np. NL
`2011`) nie jest sygnałem; 5-cyfrowe i `xx-xxx` bez zmian.

**Adres 5/6 — nie da się naprawić lokalnie bez nowego błędu.** Sprawdzona
reguła: słowo ulicy (`ADDRESS_MARKERS` ekstraktora) w linii sąsiedniej odrzuca
tytuł bez segmentu. Dała 6/6, ale gate kotlin padł na zredagowanym fixture
`pl_housing_fees_001`: w nagłówku pisma adres wystawcy stoi bezpośrednio nad
tytułem `ZAWIADOMIENIE O WYSOKOŚCI OPŁAT`, więc prawdziwy tytuł przegrywał z
wystawcą. Reguła wycofana; test `an issuer address right above the title does
not refuse it without a segment` pilnuje tego przypadku. Adres blokuje w 5/6
podziałach, kandydat wewnątrz danych odbiorcy w 4/6. Odpadają tylko podziały
„blok na linię” (segmenter łączy w adres najwyżej trzy bloki), testy
wyłączają je jawnie.

**Niezależny nagłówek a dane — reguła sąsiedztwa ich nie rozróżnia.** Testy:
nagłówek z danymi o jedną linię dalej przyjęty w 6/6 (IBAN i adres); nagłówek
bezpośrednio nad IBAN-em odrzucony w 6/6 (zaakceptowane zaostrzenie);
kandydat między IBAN-em a kwotą odrzucony w 6/6; kandydat między osobą a
ulicą odrzucony w 4/6. Pomiar tego samego pisma mieszkaniowego jako stron
podzielonych na bloki: jeden blok i jeden blok + nieistotny odrzucają tytuł
(`ADDRESS_LIKE`, `TABLE_LIKE`: linia adresu wystawcy ma trzy liczby, więc jest
też „gęsta”), pozostałe 4 podziały przyjmują. Przed 8b natywny jeden blok też
odrzucał (segment `TABLE_LIKE`), więc to nie regresja, tylko nierozwiązany
przypadek tej samej klasy co BANK. Rozstrzygnięte w slice'ie 8c (§Wyniki
slice'u 8c).

**Harness tekstowy nie sprawdza segmentacji.** `NameQualityReportTest` i
`FolderQualityReportTest` czytają czysty tekst bez bloków i segmentów, więc ich
niezmienione wyniki (contract 68/80, tuning 11/24, holdout 20/24, foldery
72/72) nie są dowodem braku regresji w tej warstwie. Tę warstwę sprawdzają
tylko `TitleSegmentLocalityTest` i image smoke. Pośrednio pokazał ją gate
`:app` na manifeście prawdziwych fixture'ów, bo tamta ścieżka też jest bez
segmentów, a złapała regułę działającą bez segmentu.

**Weryfikacja uzupełnienia:** `TitleSegmentLocalityTest` 20/20 na
`764935b6`; na kodzie z `8d9d6f11` padają testy daty, roku i daty
europejskiej (dowód poprawki maskowania). Gate kotlin zielony na `764935b6`.
Image smoke (A065, raport `qa-ocr-image/20260927-001837`, manifest
`764935b6_dirty` = kod z commitu, niezacommitowane tylko dokumenty): nazwy
80/80 (16/16 w każdym renderingu), 0 SELECTION/EXTRACTION/PIPELINE, przecieki
0/80, źródło 80/80, foldery 35/80 — bez zmian względem pierwszego pomiaru 8b.
Szablony smoke nie mają daty obok tytułu ani adresu wystawcy nad tytułem, więc
ten wynik nie sprawdza żadnej z poprawek uzupełnienia.

## Wyniki slice'u 8c (2026-09-27)

Zakres zatwierdzony przez Rafaela 2026-09-27: interpretacja lokalnego kontekstu
tytułu zamiast reguły „dane w linii obok blokują”.

**Reguła** (`TitleLocalContext`, wywoływana przez
`DocumentTitleCandidateExtractor`):
1. Dane w samym kandydacie (adres, płatność, kwota lub wiersz tabeli) i
   etykieta odbiorcy bezpośrednio nad nim nadal blokują.
2. Dane tylko po jednej stronie nie blokują i nie potwierdzają tytułu:
   kandydat nadal przechodzi słownik tytułów, pozycję, pewność, przewagę i
   tabelę prywatności.
3. Dane po obu stronach blokują tylko wtedy, gdy tworzą spójny kontekst:
   osoba, adres albo etykieta odbiorcy nad nim i adres pod nim (blok
   odbiorcy), płatność z płatnością lub kwotą, wiersze tabeli po obu
   stronach. Adres wystawcy nad tytułem i data pod nim nie są spójną parą.
4. Nagłówek bezpośrednio nad IBAN-em nie jest blokowany automatycznie (cofnięte
   zaostrzenie z 8b). IBAN nie trafia do nazwy: tytuł jest linią nagłówka, a
   tabela prywatności odrzuca numer konta.
5. Kontekst nie zależy od bloków OCR ani od segmentów. Przy geometrii sąsiad
   to najbliższa linia powyżej lub poniżej, która nakłada się poziomo (inna
   kolumna nie jest sąsiadem) i leży w odległości środków najwyżej 2,5
   wysokości linii (oddzielony blok nie jest sąsiadem). Bez geometrii decyduje
   kolejność czytania. Stopka (segment FOOTER → `BODY_ONLY`) bez zmian.

Rodzaj linii to sygnał, nie rozpoznanie: etykieta odbiorcy, płatność (IBAN,
słowo płatności z kwotą, markery płatności), adres (słowo ulicy lub złożenie
typu `Lindenweg`, kod pocztowy z nazwą miejscowości), kwota, wiersz tabeli,
data, osoba. „Osoba” to kształt imienia i nazwiska bez słowa instytucji i bez
słowa tytułu: `PersonNameShape`, wydzielony z `PrivacySafetyEvaluator` bez
zmiany jego działania. `CorrectionMemoryKeyNormalizer` zachowuje własną,
ostrzejszą regułę kluczy i nie był zmieniany.

**Rok.** Maskowanie z uzupełnienia 8b usuwało każdy rok 19xx/20xx. Teraz daty
i stemple miesiąc-rok znikają zawsze, a sam rok tylko w kontekście daty lub
okresu: data w linii, słowo daty, roku lub okresu w ośmiu językach, polskie
`r.` po roku. `2011 AB Haarlem` zachowuje dowód adresu, `Rok 2011` i
`Okres rozliczeniowy 2025` są datą.

**Testy** (`TitleLocalContextTest`, 22). Każdy przypadek blokowy przechodzi we
wszystkich 6 podziałach, bez wyłączeń:
- przyjęte: regresje BANK (natywny i raster), BANK w każdym podziale, adres
  wystawcy nad tytułem + data pod nim (także pismo z `pl_housing_fees_001`),
  nagłówek nad IBAN-em (IBAN poza nazwą), nagłówek nad adresem, osoba nad +
  data pod;
- jednostronne dane nie potwierdzają: `Twój wyciąg z rachunku` nad IBAN-em
  dostaje tylko `READER_ADDRESS`;
- odrzucone: kandydat w danych odbiorcy, między ulicą a miejscowością, w
  danych płatności, między wierszami tabeli, pod etykietą odbiorcy, tytuł
  zlany z adresem;
- daty ISO, z kropkami i ukośnikami pod tytułem przy adresie lub wierszu
  tabeli nad nim, rok z kontekstem i kod pocztowy z zakresu lat;
- geometria: blok odbiorcy w drugiej kolumnie nie otacza tytułu (bez
  geometrii ta sama kolejność czytania go otacza), odstęp oddziela, a szeroki
  odstęp wierszy (2,0 wysokości) nadal otacza.
Mutacja (ocena otoczenia wyłączona): pada 7 z 21 ówczesnych testów, wszystkie
przypadki „należy do danych” i obie geometrie. Test szerokiego odstępu nie
był uruchomiony przy starym progu 1,8. Dowodem progu jest pomiar niżej.

**Image smoke rozszerzony** o cztery szablony kontekstu na język: adres
wystawcy nad tytułem, kandydat wewnątrz danych odbiorcy (oczekiwany wystawca),
data pod tytułem, tytuł nad IBAN-em. Oczekiwania ustalone przed uruchomieniem;
seedy szablonów contract bez zmian. Razem 48 szablonów × 5 renderingów = 240.

| Image smoke 8c (A065) | próg 1,8 (`dbdf257e` w drzewie) | próg 2,5 (`20f20403`) |
|---|---|---|
| contract (invoice, bank) | 80/80 | 80/80 |
| adres wystawcy nad tytułem | 40/40 | 40/40 |
| data pod tytułem | 40/40 | 40/40 |
| tytuł nad IBAN-em | 39/40 (1 EXTRACTION) | 39/40 (1 EXTRACTION) |
| kandydat w danych odbiorcy | 22/40 (13 EXTRACTION, 5 PIPELINE) | 39/40 (1 EXTRACTION) |
| razem | 221/240 | 238/240 |

- Przecieki 0/240, źródło tekstu 240/240 w obu pomiarach. Foldery 112/240
  (wszystkie szablony bez HIGH na czystym tekście, jak w slice'ie 8).
- Przy progu 1,8 wszystkie 18 błędów to rastry czysty, niski kontrast i
  rozmycie; natywny i obrócony 8/8. Skrzynki linii z OCR obejmują same
  znaki, więc przy odstępie 1,7 szablonu kolejne linie leżą ok. 2 wysokości
  skrzynki od siebie; obrót powiększa skrzynki i mieści je pod progiem. Próg
  2,5 zmienił wynik z 22/40 na 39/40 bez żadnej innej zmiany.
- Dwa pozostałe błędy mają etykietę EXTRACTION (DE rozmycie: wróciła 1 z 5
  linii; NL niski kontrast: 4 z 6). Etykieta mówi, że linii zabrakło, nie
  dowodzi, że to ich brak zmienił decyzję.
- Pierwsza próba ponownego pomiaru dała pusty raport przy zielonym teście:
  smoke szedł równolegle z gate'em, bufor logcat się przewinął. Skrypt
  `ocr_image_qa.ps1` odrzuca teraz raport bez linii podsumowania.

**Zestawy tekstowe bez zmian:** contract 68/80, tuning 11/24, holdout
20/24, przecieki 0, foldery 72/72. Reguła 8c nie zależy od segmentów, więc
harness tekstowy przechodzi przez nią w kolejności czytania. Nie widzi jednak
geometrii ani podziału na bloki, więc jego wynik nie dowodzi braku regresji w
tej warstwie. Tę warstwę sprawdzają `TitleLocalContextTest` i image smoke.
Gate kotlin (w tym manifest prawdziwych fixture'ów `:app`) zielony.

**Ograniczenia.**
- Próg 2,5 jest ustalony na syntetycznym szablonie (odstęp 1,7) i na
  rachunku dla odstępu 1,2; nie jest skalibrowany na dokumentach Rafaela.
- „Osoba” to kształt tekstu: nazwisko pisane wersalikami albo imię z
  inicjałem nie jest osobą, więc taki blok odbiorcy nie otacza kandydata.
- Kod pocztowy bez nazwy miejscowości w tej samej linii (sam `00-950`) nie
  jest adresem.
- ~~QA PostScan/Detail na telefonie nie wykonane~~ — zaliczone, niżej.

### Uzupełnienie 8c przed scaleniem (2026-09-27)

**Testy przypadków brzegowych** (`TitleLocalContextTest`, 22 → 32; przypadki
blokowe we wszystkich 6 podziałach):

| Przypadek | Wynik |
|---|---|
| ulica bez numeru (`ul. Klonowa`, `Harrow Lane`) pod tytułem, osoba nad | odrzucony (ADDRESS_LIKE) |
| adres odwrócony: `00-950 Nowe Pole` nad, ulica pod | odrzucony |
| `12 Harrow Lane` pod, osoba nad | odrzucony |
| nazwisko z łącznikiem (`Anna-Maria Testowska`) nad, ulica pod | odrzucony |
| duży tytuł (1,8 × wysokość) z większym odstępem w bloku odbiorcy | odrzucony |
| duży tytuł z pustym wierszem nad i pod | przyjęty |
| pusty wiersz tylko z jednej strony | przyjęty (dane jednostronne) |
| sąsiedzi drobnym pismem (0,7 ×) we własnym odstępie | odrzucony |
| **ulica z `ß`** (`Musterstraße 5`) pod, osoba nad | odrzucony — **naprawione** |

**Błąd naprawiony w tym uzupełnieniu.** Klucz słownikowy zachowuje `ß`, a
`TitleLocalContext` porównywał go z `strasse`, więc `Musterstraße 5` nie był
adresem i nie zamykał bloku odbiorcy. Zamiana `ß` → `ss` tylko w
`TitleLocalContext.isAddress`; `NamingTextKeys` bez zmian. Test czerwony bez
poprawki (sprawdzone).

**Znane ograniczenia przypięte testami** (zmiana ma być świadoma):
- sam kod `00-950` to wiersz liczbowy (TABLE_ROW), nie adres;
- `Klonowa 12` bez `ul.`, `Lindenweg` bez numeru i `Testbury TB1 2XY` to
  zwykłe linie;
- sama miejscowość (`Nowe Pole`) ma kształt nazwiska, a osoba pod kandydatem
  nie zamyka adresu — ulica nad + miejscowość pod nie blokują;
- ~~`ANNA TESTOWSKA`, `A. Testowska`, `Anna T.` nie są osobą~~ — zastąpione
  niżej (§Słaby kształt osoby).

**Skrypt smoke.** Nowy `scripts/ocr_image_report_check.ps1`: liczba
`image_row` = szablony z manifestu × renderingi, unikalne identyfikatory,
każda grupa renderingu z `cases` = liczba szablonów, `image_group all` i suma
grup językowych = oczekiwana liczba. Kontrola od razu złapała dwa zielone
przebiegi z 182/240 i 193/240 wierszami w logcat przy kompletnych liniach
podsumowania — poprzednia kontrola by je przepuściła. Zapis logcat w trakcie
testu też gubił wiersze, więc źródłem raportu jest plik, który test zapisuje
w additional test output, a AGP pobiera z urządzenia; skrypt czyści ten
katalog przed przebiegiem.

**Pomiary po uzupełnieniu.** Gate kotlin zielony. Zestawy tekstowe bez zmian:
contract 68/80, tuning 11/24, holdout 20/24, przecieki 0, foldery 72/72
(precyzja 100%). Image smoke A065 na `2af77f2a`: raport kompletny 240/240
wierszy, nazwy 238/240, przecieki 0/240, źródło tekstu 240/240; te same dwa
błędy EXTRACTION co przed uzupełnieniem (DE rozmycie `title_above_iban` 1/5
linii, NL niski kontrast `title_inside_recipient` 4/6), przyczyna nadal
niepotwierdzona. Raport `qa-ocr-image/20260927-092827`.

**Słaby kształt osoby** (zatwierdzone 2026-09-27, Rafael). `PersonNameShape`
pozostaje jedynym miejscem definicji kształtu nazwiska i ocenia go jako
`NONE`, `WEAK` albo `STRONG`. Wersaliki (`ANNA TESTOWSKA`) i inicjał
(`A. Testowska`, `Anna T.`) to `WEAK`, bo takie kształty mają też nagłówki
firm. `looksLikePersonName` bez zmian, więc `PrivacySafetyEvaluator`
zachowuje się jak wcześniej (test). Słaby kształt nad kandydatem blokuje
tylko wtedy, gdy adres pod kandydatem ciągnie się w następnej linii (blok
odbiorcy); sama para „słaby kształt + jedna linia adresu” nie blokuje.

| Przypadek (6 podziałów) | Wynik |
|---|---|
| kandydat w danych odbiorcy pod `ANNA TESTOWSKA` / `A. Testowska` / `Anna T.` (ulica + kod z miastem pod) | odrzucony |
| słaby kształt nad kandydatem, pod jedna linia adresu | przyjęty |
| nagłówek firmy wersalikami (`ZIELONA DOLINA`) + tytuł + jednoliniowy adres wystawcy | przyjęty |
| nagłówek z słowem instytucji wersalikami + tytuł + adres dwuliniowy | przyjęty |
| nagłówek firmy wersalikami bez słowa instytucji + tytuł + adres dwuliniowy | **odrzucony — znane ograniczenie** (te same sygnały co blok odbiorcy) |

Bez nowej gałęzi oba testy blokady są czerwone (sprawdzone). Gate kotlin
zielony, zestawy tekstowe bez zmian (contract 68/80, tuning 11/24, holdout
20/24, przecieki 0, foldery 72/72). Image smoke A065 na `ca3be7da`: raport
kompletny 240/240, nazwy 238/240, przecieki 0/240; te same dwa błędy
EXTRACTION, przyczyna decyzji niepotwierdzona. Raport
`qa-ocr-image/20260927-120033`. Pozostałe formaty adresów poza tym slice'em.

**QA PostScan/Detail na A065** (2026-09-27, build debug z `5f0d8965`,
syntetyczne PDF-y z warstwą tekstu importowane z Pobranych, UI po niemiecku):

| # | Dokument | Wynik |
|---|---|---|
| 1 | bank, tytuł nad danymi odbiorcy | pole nazwy = nazwa pliku; propozycja „Wyciąg z rachunku” widoczna, nie zastosowana sama |
| 2 | ten sam, „Prüfen” → zastosuj → zapisz | zapisana nazwa „Wyciąg z rachunku” |
| 3 | tytuł w danych odbiorcy pod `ANNA TESTOWSKA` | brak propozycji nazwy, pole = nazwa pliku |
| 4 | bank, „Prüfen” → odrzuć → zapisz | propozycja zniknęła, nazwa pozostała nazwą pliku |

Pliki usunięte z Pobranych; zaimportowane dokumenty QA usuwa Rafael.

## Slice 4d — niezależna kwalifikacja konkretnego tytułu

Zatwierdzony 2026-09-26 (Rafael, „tak”), wykonywany przed slice'em 7.
Dokument oceniony jako `OTHER` może dostać sugestię konkretnego tytułu, jeśli
tytuł sam przejdzie próg 0,75, przewagę 0,10 i centralną politykę
prywatności. Typ pozostaje `OTHER` z tą samą pewnością; pewny tytuł nie
odblokowuje folderu, uczenia kategorii ani automatycznego zastosowania nazwy.
Nie obiecujemy odzyskania wszystkich brakujących sugestii.

| # | Miejsce | Zmiana |
|---|---|---|
| 0 | harness, paczki DE/FR/IT/NL | neutralna linia daty zamiast „data faktury”; oczekiwania bez zmian; nowy baseline |
| 1 | `DocumentCandidateExtractor` | kandydaci tytułu także przy `OTHER` bez dowodów |
| 2 | `DocumentNameGenerator` | bez zmian (próg, przewaga, prywatność) |
| 3 | `OcrArtifactPersistence` | zapis nazwy opartej na pewnym tytule bez typu, kategorii i folderu |
| 4 | podgląd nagłówka przed zapisem | bez zmian |
| 5 | PostScan / Detail | nazwa bez typu ma zaufanie MEDIUM: widoczna, nigdy auto-wypełniana; test |
| 6 | harness, definicja „pokazane” | odzwierciedla regułę z pkt 3 i 5 |

Poza zakresem: foldery, uczenie kategorii, `ConfidenceScorer`, klasyfikator.

**Krok 0 — wynik (nowy baseline).** Linia daty DE/FR/IT/NL brzmiała
`Rechnungsdatum` / `Date de facture` / `Data fattura` / `Factuurdatum` w każdym
fixture'ze (także medycznym, urzędowym, mieszkaniowym). Teraz
`Ausstellungsdatum` / `Date d'émission` / `Data di emissione` /
`Uitgiftedatum`, jak w EN/PL/ES/PT. Wynik: contract 58 → 47 poprawnych
(precision 100%, coverage 72,50% → 58,75%), tuning 15 → 3, holdout 21 → 20;
MISSED 33 → 58, WRONG_TYPE 1 → 0, przecieki 0, stabilność 100%. Ratchet
obniżony do 47 jako skorygowany pomiar, nie regres kodu. **Korekta
wcześniejszych wyników:** zysk slice'u 4a na 4 pismach urzędowych DE/FR/IT/NL
wynikał z fałszywego sygnału faktury (pismo było widoczne jako `INVOICE`); po
poprawce te pisma znów są `OTHER` bez sugestii. Reguła osoba/instytucja z 4a
pozostaje poprawna, ale nie ona dała tamte nazwy.

**Kroki 1–6 — wynik.**

| Zestaw | po kroku 0 → po 4d | precision | coverage | przecieki |
|---|---|---|---|---|
| contract | 47 → 68 | 100% → 100% | 58,75% → 85,00% | 0 → 0 |
| tuning | 3 → 11 | 100% → 100% | 12,50% → 45,83% | 0 → 0 |
| holdout | 20 → 20 | 100% → 100% | 83,33% → 83,33% | 0 → 0 |

- MISSED 58 → 29, stabilność 100%. Pozostałe braki wymagają typu: pisma
  urzędowe (oczekiwany wystawca; przy `OTHER` wystawca nie jest liczony),
  paragony ES/IT/PT/NL, ogólne nagłówki z numerem w tuningu i holdoucie.
- Krok 1: przy `OTHER` bez dowodów tylko tytuł i wrażliwość treści;
  samodzielny tytuł musi stać w pierwszych trzech liniach albo w ramce
  nagłówka (`TitleAbstention.NOT_IN_HEADER`) — wyszło na negatywnym fixture
  `fr_other_negative_noise_001` (notatka „Rappel banque ferme vendredi”).
- Krok 3: tabela w pkt 3 była niepełna — samo „jest nazwa, brak typu” nie
  dowodzi kwalifikacji (stare rekordy sprzed historii repo, przyszłe ścieżki
  zapisu, pasmo HIGH także bez nazwy). Decyzja Rafaela: jawny znacznik
  `documents.suggestedNameBasis` (migracja 31→32, NULL dla starych rekordów),
  zapisywany wyłącznie przez zapis wyniku OCR; `updateSmartMetadata` czyści
  go razem z nazwą, zmiana typu go nie rusza. Reguła w jednym miejscu:
  `StandaloneTitleSuggestion` (`qualifies` przy zapisie, `isStoredOn` przy
  odczycie: OCR `DONE`, niepusta nazwa, `CONCRETE_TITLE`, brak typu, HIGH).
- Krok 5: PostScan i Detail przechodzą przez wspólną
  `SmartSuggestionUiPolicy`; samodzielny tytuł dostaje pasmo prezentacji
  MEDIUM tylko dla pola nazwy (`ReviewOnly`, nigdy `Applyable`), folder i
  kategoria dalej używają pewności analizy. Bramka Detail pokazuje nazwę bez
  podsumowania typu; `canAutoPrefill` i podpowiedź darmowa bez zmian.
  Akceptacja nie uczy: pamięć korekt pomija zapis bez `analysisType`.
- Krok 6: „pokazane” w harnessie = widoczna pewność albo, bez sugestii typu,
  `StandaloneTitleSuggestion.qualifies` — ta sama reguła co zapis.
- `AppDatabaseMigrationTest` (13 testów, w tym 31→32) zielony na A065.
  Nie wykonano QA obrazowego PostScan/Detail (slice 8). *Aktualizacja 2026-09-27:* QA na A065 potwierdziło widoczność, ręczne przyjęcie i odrzucenie oraz brak automatycznego zastosowania (§Uzupełnienie 8c przed scaleniem); nie potwierdzono, że dokument testowy szedł ścieżką samodzielnego tytułu bez typu — ta ścieżka nie ma osobnego dowodu z urządzenia.

## Pre-save: nagłówek przed zapisem (S1–S4, 2026-09-27)

Zakres zatwierdzony 2026-09-27 (Rafael, „tak”) po przeglądzie sześciu
własnych importów (tylko zrzuty ekranu; pliki nie były czytane). Ekran
„Dokument prüfen” pokazuje wyłącznie propozycję `AndroidPreSaveHeaderRecognizer`:
pełny OCR startuje dopiero po zapisie. Ta ścieżka czyta ML Kit tylko w górnych
40 % pierwszej strony, do slice'u S1 bez geometrii, a bez pewnego typu zwraca
`NO_SIGNAL`. Smoke slice'ów 8–8c mierzył wyłącznie pełną ścieżkę.

| Slice | Zakres |
|---|---|
| S1 | Geometria nagłówka w układzie strony (skala renderu i początek wycinka); wspólne `OcrStructuredDocumentText` dla obu ścieżek; smoke rzeczywistej ścieżki pre-save, także z tytułem na granicy wycinka |
| S2 | Pewny, bezpieczny samodzielny tytuł przy `OTHER` według kontraktu 4d; tylko ręczne przyjęcie, bez folderu. **Rozszerzone 2026-09-27 (Rafael):** także wystawca przy `OTHER` z niezależnie potwierdzoną rolą (kotwica), przez wspólną politykę prywatności, bez podnoszenia pewności typu |
| S3 | Usunięcie ścieżek pre-save, które omijają wspólną politykę nazw; bez ukrywania ogólnych etykiet tylko dlatego, że dokument pochodzi z importu |
| S4 | Tytuły wieloliniowe i układ dwóch kolumn, z syntetycznymi odpowiednikami NextPark i Elbląga. **Rozszerzone 2026-09-27 (Rafael):** ogólne rozpoznawanie nagłówków, plan niżej |

Zawsze: nieblokujący zapis, anulowanie analizy, ręczne zatwierdzanie
sugestii; wyniki pre-save i pełnego OCR raportowane osobno. Przyczyny w
przykładach REWE, odrzucenia wystawcy JustGym i folderu „test” pozostają
hipotezami; syntetyczny odpowiednik sprawdza mechanizm, nie przyczynę na
oryginale. Pole nazwy (nazwa pliku) i sugestia to osobne źródła.

### Wyniki S1

- `PreSaveHeaderPageFrame` przenosi bloki ML Kit z wycinka na stronę: strona
  ma swój rozmiar w skali wycinka, pola i narożniki są przesunięte o początek
  wycinka. Test JVM: linia z dołu wycinka A4 ma górę ok. 0,375 strony; przy
  wymiarach wycinka jako strony byłoby to ok. 0,94, a `BODY_TOP_LIMIT` (0,5)
  odrzuca taki tytuł. Bez poprawki 3 z 4 testów padają.
- `OcrStructuredDocumentText` (układ, linie z pozycjami, segmenty) to jedyne
  przejście ekstrakcja → wejście analizy; korzysta z niego `OcrDocumentAnalysis`
  i nagłówek pre-save. Pozostałe różnice wejścia pre-save wobec pełnej ścieżki
  bez zmian: brak wykrywania języka, tryb nazw zawsze Private, brak pamięci
  korekt, tylko 40 % strony 1 i zawsze raster.
- Smoke (raport v2, 280 przypadków = 7 szablonów × 8 języków × 5 renderingów;
  nowy szablon `title_at_header_edge` kończy tytuł 0,01 strony nad krawędzią
  wycinka). Każdy PDF czyta też prawdziwy `recognizeReadablePdf`; pola
  `presave_status`, `presave_name`, `presave_result`, sumy `presave_*`.
- A065, `64c13d15` + `e1631c11`: pełna ścieżka 278/280 (2 × EXTRACTION jak
  wcześniej), przecieki 0. Pre-save 91/280 poprawnych, 0 błędnych nazw,
  przecieki 0, zgodność z pełną ścieżką 89/91 pokazanych. Braki: 152 ×
  `NO_SIGNAL` (bramka typu), 37 × `READY` bez nazwy.
- Punkt odniesienia: ta sama wersja smoke ze starym wejściem tekstowym
  pre-save daje identyczny wynik co do przypadku (91/280, te same statusy). Na
  tym korpusie S1 niczego nie poprawia ani nie psuje: wynik zasłaniają bramka
  typu i filtr opisany niżej. S1 jest warunkiem dla S2/S4, nie poprawą samą w
  sobie.
- 37 × `READY` bez nazwy: własny filtr pre-save `isSafeVisibleValue` usuwa
  spacje i odrzuca każdy ciąg ≥ 14 liter/cyfr jako identyfikator, więc
  „Account statement” (EN) i „Rekeningafschrift” (NL) nie przechodzą, choć
  wspólna polityka je dopuściła. To drugi filtr równoległy do
  `PrivacySafetyEvaluator` — zakres S3.

### Wyniki S2

- Kontrakt 4d rozszerzony (Project Memory, App Flow): nazwę dokumentu bez
  typu daje konkretny tytuł albo wystawca, którego rolę potwierdza jego własna
  kotwica (etykieta wystawcy, forma prawna, słowo instytucji, znany wystawca;
  `ANCHOR_STRENGTH` >= 0,9). Pozycja w nagłówku i długość nazwy nie wystarczą.
  Wystawca płynie w `DocumentEntities.standaloneIssuer*`, nie w `issuer`, więc
  nie podnosi pewności typu (`ConfidenceScorer`), nie trafia do zapisanego
  `analysisIssuer`, folderów ani nauki. Typ rozpoznany poniżej progu nadal nie
  dostaje wystawcy. Jedna decyzja: `StandaloneTitleSuggestion`.
- Pre-save: nagłówek bez typu zwraca `READY` bez typu, kategorii, folderu,
  daty i pewności (karta do ręcznego przyjęcia, bez auto-uzupełnienia).
  Własny filtr `isSafeVisibleValue` zostaje do S3.
- Testy JVM: 8 nowych w `StandaloneIssuerNameTest` (bez zmiany generatora
  pada test z wystawcą z kotwicą), rozszerzone `StandaloneTitleSuggestionTest`,
  `PreSaveHeaderNamePolicyTest`, `OcrWorkProcessorTest`,
  `DocumentDetailUiModelTest`.
- Smoke A065, `6b6307aa`, `qa-ocr-image/20260927-195540`: pre-save 124/280
  (było 91), 0 błędnych nazw, przecieki 0, zgodność z pełną ścieżką 122/124.
  `NO_SIGNAL` 152 -> 119. Wszystkie 33 nowe nazwy to `CONCRETE_TITLE`
  (PL 20, FR 4, IT 4, PT 5); żaden inny przypadek się nie zmienił. Pełna
  ścieżka identyczna co do przypadku (nazwa i folder), 278/280.
- Luka pomiaru: korpus nie ma dokumentu bez typu z wystawcą z kotwicą, więc
  gałąź wystawcy sprawdzają tylko testy JVM, nie smoke.

### Wyniki S3

- Nagłówek pokazuje tylko decyzję wspólnej polityki nazw albo brak nazwy.
  Usunięte: zapasowa etykieta typu (`DocumentTypeNames`) i własny filtr
  `isSafeVisibleValue`. Ogólna etykieta (`Faktura`) pojawia się tylko, gdy
  wybrała ją domena. Mapowanie analiza → wynik pre-save przeniesione do
  `PreSaveHeaderProposal` (JVM); nagłówek z typem bez nazwy zostaje `READY`
  z propozycją folderu.
- Pokrycie usuniętego filtra sprawdzone na wydaniowej analizie
  (`PreSaveHeaderProposalTest`): IBAN, e-mail, kwoty (EUR, €, zł), PESEL,
  MRN, SSN w linii tytułu nie trafiają do nazwy; tytuł > 72 znaków nie
  przekracza wspólnego limitu 50; karta szpitalna nie pokazuje tytułu ani
  pacjenta; `Rekeningafschrift` (17 liter bez spacji) przechodzi.
- Luka znaleziona przy tej weryfikacji i zamknięta we wspólnej polityce:
  słowo rodziny tytułu zwalniało z kontroli osoby, więc
  `Account statement Jordan Pellow` (tytuł) i `Bill to Jordan Pellow`
  (wiersz odbiorcy odczytany jako wystawca) przechodziły. Stary filtr
  zatrzymywał je przypadkiem (≥ 14 liter po usunięciu spacji). Teraz
  kapitalizowane słowa zamykające wartość po ostatnim słowie rodziny, o
  kształcie osoby i bez słowa instytucji, dają `PERSON_NAME` dla tytułu i
  wystawcy. Raport nazw na czystym tekście identyczny z regułą i bez niej;
  pełna ścieżka smoke bez zmian co do przypadku.
- Raport smoke v2 rozdziela wynik pre-save: `NAME_AND_FOLDER`, `NAME_ONLY`,
  `FOLDER_ONLY`, `NONE`, oraz liczy błędne nazwy, pokrycie i abstencję;
  `ocr_image_report_check.ps1` wymaga tych pól i sumy wyników.
- Smoke A065, `2580e9aa`, `qa-ocr-image/20260927-211450` (ten sam wynik co
  `b957a7ca`, `20260927-204804`): pre-save 234 poprawne / 235 pokazanych
  (było 124/124), 1 błędna, przecieki 0, pokrycie 83,93 %, abstencja 45
  (było 156). Wyniki: 128 nazwa + folder, 107 sama nazwa, 0 sam folder,
  45 nic. Pełna ścieżka 278/280, foldery 137, identyczna co do przypadku.
- „37 przypadków” z S1/S2 to wyciągi bankowe EN/NL: `READY` z typem BANK i
  folderem `bank`, ale bez nazwy, bo filtr ciął tytuł. Nie znikają z
  sugestii: 36 dostało poprawny tytuł (status i folder bez zmian), 1 dostał
  błędną nazwę (niżej). Dodatkowo 74 przypadki `NO_SIGNAL` to samodzielne
  tytuły z S2, które ten sam filtr cicho odrzucał; teraz `NAME_ONLY`,
  wszystkie poprawne.
- Jedyna błędna nazwa: `image_nl_title_inside_recipient_raster_clean`
  pokazuje `Rekeningafschrift`, choć w tym szablonie tytuł leży w bloku
  odbiorcy i oczekiwany jest wystawca. Reguła kontekstu odbiorcy (8c) nie
  zadziałała na wycinku nagłówka; wcześniej tytuł ciął filtr. Brak
  przecieku (to sam tytuł). Pełna ścieżka ma ten sam błąd w renderingu
  `raster_low_contrast`. Otwarte, poza S3.
- Sam folder (`FOLDER_ONLY`) nie występuje w korpusie ani w 44 sondach
  JVM: przy regułach nazwa znika tylko razem z typem. Może powstać, gdy typ
  poda wyłącznie model (LiteRT w buildzie debug; release ma NoOp). Zachowanie
  PostScan dla samego folderu (karta MEDIUM) pokrywa `PostScanSmartPrefillTest`.

### Plan S4 (zatwierdzony 2026-09-27, Rafael „tak”)

Powód: dwa nowe importy Rafaela (tylko zrzuty; decyzja podatkowa z
Elbląga i okładka instrukcji MAAN) pokazały tylko wystawcę. Oczekiwane nazwy
według Rafaela: „Decyzja podatkowa” i „Instrukcja obsługi”. Rafael: S4 ma
rozwiązać ogólny problem rozpoznawania nagłówków, a te dwa przypadki są
testami mechanizmu; zamknięty słownik służy do kontrolowanego skracania,
nie jako jedyny warunek rozpoznania tytułu; nieznany tytuł zostaje w
bezpiecznym oryginale, jeśli spełnia kryteria; w niepewnych przypadkach
obowiązuje uzgodniony fallback.

Stan przed S4 (kod, sonda JVM): `DocumentTitleCandidateExtractor` przyjmuje
kandydata tylko ze słowem rodziny z `DocumentTitleVocabulary`; łączy tylko
dwie linie jednego bloku, gdy pierwsza kończy się spójnikiem albo druga
zaczyna małą literą (wersaliki nigdy); geometria mówi tylko „wysoko na
stronie”; tytuł > 50 znaków odpada w całości. Słownik nie ma rodziny
instrukcji; „D E C Y Z J A” to pojedyncze litery.

| Slice | Zakres |
|---|---|
| S4.0 | Pomiar najpierw: 5 szablonów nagłówka × 8 języków z własnym układem (rozstrzelone wersaliki na dwie linie, okładka instrukcji, dwie kolumny z nieznanym tytułem, marka bez tytułu, duże imię i nazwisko); oczekiwania ustalone przed uruchomieniem; bez zmian w logice |
| S4.1 | Wspólne odtwarzanie bloku tytułu z geometrii: rozstrzelone litery (tylko w kandydatach tytułu), linie o zgodnej wysokości, wyrównaniu i odstępie, do 3 linii, nigdy przez kolumny; bez geometrii obecna reguła |
| S4.2 | Ocena kandydatów bez bramki słownika (wielkość pisma, izolacja, wyśrodkowanie, pozycja, forma; słowo rodziny jako wzmocnienie); obecne odmowy, próg i margines; nieznany tytuł tylko z geometrią i ostrzej; inaczej fallback. **Zmienione 2026-09-27 (Rafael, polityka A):** geometria tylko wskazuje; bez kandydatów z samej geometrii — niżej |
| S4.3 | Kontrolowane skracanie: zamknięta tabela krótkich form (decyzja + kwalifikator podatkowy z samego tytułu, instrukcja) w 8 językach; kontrakt: każdy wpis ma przykład, którego nie odzyskają reguły ogólne |

Fallback: obecny porządek `DocumentNamingPolicy` (wystawca spełniający
progi → etykieta typu wybrana przez domenę → brak nazwy); dokument bez typu
tylko wystawca z kotwicą (S2) albo nic. Nazwa pliku nigdy nie jest
fallbackiem. Bez zmian: typ, folder, nauka, klasyfikator (odmiana
„podatku” to osobny slice), wspólna polityka prywatności, limit 50 znaków,
ręczne przyjęcie. Kontrakt 4d (tytuł wymaga słowa rodziny) zostanie
zastąpiony wpisem Supersedes w Project Memory i App Flow w slice'ie, który
go zmienia (S4.2). Raport każdego slice'u osobno dla pre-save i pełnego
OCR: poprawne, błędne, pokrycie, abstencja, przecieki, zmiany per przypadek.

### Wyniki S4.0

- `ImageSmokeHeaderTemplates`: 5 szablonów × 8 języków z własnym układem
  (`ImageSmokeLine`: rozmiar, pogrubienie, wyrównanie, kolumna, odstęp,
  wiersz innej linii). Tekst fixture to kolejność czytania kolumnami, jak
  bloki silnika. Oczekiwania ustalone przed uruchomieniem:
  `spaced_caps_decision` → krótka forma (`Decyzja podatkowa`, `Steuerbescheid`,
  `Tax decision`…) i folder `tax`; `manual_cover` → krótka forma
  (`Instrukcja obsługi`, `Bedienungsanleitung`…); `two_column_title` → tytuł
  jak wydrukowany (`REZERWACJA PARKINGU`); `brand_cover_without_title` →
  wystawca z formą prawną; `prominent_person_heading` → brak sugestii.
- Fixture ma `shortTitle`: jedyny poprawny tytuł, gdy ustawiony; pełny tytuł
  źródłowy daje kod `TITLE_UNSHORTENED` (wynik `WRONG_TITLE`). Guard: żadne
  id przypadku nie powtarza wartości fixture (pierwszy przebieg padł na
  `two_column_reservation` vs linia EN `RESERVATION`; nazwa zmieniona).
- Smoke A065, `qa-ocr-image/20260927-221640`, 480 przypadków, przecieki 0,
  raport kompletny. Stare 280 przypadków identyczne z S3 co do przypadku
  (nazwa i folder, obie ścieżki).
- Baza na 200 nowych przypadkach (w tym 160 z oczekiwaną nazwą):

  | Ścieżka | Pokazane | Poprawne pokazane | Błędne | Abstencja | Poprawne ogółem |
  |---|---|---|---|---|---|
  | Pełny OCR | 53 | 0 | 53 | 147 | 35 (tylko brak sugestii przy osobie) |
  | Pre-save | 31 | 0 | 31 | 169 | 36 (jw.) |

  Per szablon (pełny / pre-save): decyzja 0/40 i 0/40 (pełny: 23 inne nazwy,
  15 wystawca, 2 nic; pre-save: 21 inne, 19 nic), folder `tax` 0/40;
  instrukcja 0/40 (FR 4 × pełny tytuł, 1 inna nazwa; reszta nic);
  dwie kolumny 0/40 (FR: `RÉSERVATION` jako wystawca przy typie INVOICE);
  marka bez tytułu 0/40 (nic zamiast wystawcy z formą prawną); osoba 35/40
  i 36/40 (PL: `Doświadczenie zawodowe` jako tytuł).
- Przyczyny widoczne na czystym tekście (sonda JVM, tylko syntetyczne
  wartości): EN i IT biorą linię przedmiotu (`ON THE ASSESSMENT OF PROPERTY
  TAX`, `IN MATERIA DI IMPOSTA…`) jako tytuł albo wystawcę; DE/ES/FR/NL/PT
  pokazują urząd; typ TAX jest poniżej progu folderu. Rdzeń `swiadczen`
  (> 5 liter, dopasowanie w środku słowa) trafia w `Doświadczenie` — fałszywe
  słowo rodziny. `Réservation` podnosi typ INVOICE. Marka z formą prawną
  nad dużym sloganem nie daje wystawcy.
- Poza S4: folder `tax` wymaga typu TAX z widoczną pewnością (klasyfikator,
  osobny slice); do tego czasu ta część oczekiwania pozostaje nietrafiona.

### Wyniki S4.1

- Sonda na A065 (tylko syntetyczne szablony, plik nieutrwalony): ML Kit na
  rastrze daje osobny blok na linię z pozycją i sam skleja rozstrzelone
  litery (`DECYZJA`); natywny tekst PDF to jeden fragment strony bez pozycji
  (`D E C Y Z J A`, zgodnie z `OcrNativeTextShapeInstrumentedTest`).
  Geometria jest więc zawsze w pre-save (raster) i przy skanach w pełnym OCR;
  natywny tekst w pełnym OCR zostaje przy regule tekstowej. Wysokość pola
  linii rośnie na obróconym skanie z długością linii.
- `TitleBlockReconstructor` (jedno miejsce dla obu ścieżek, wołany z
  `DocumentTitleCandidateExtractor`): rozstrzelone słowa (≥ 4 pojedyncze
  litery) sklejane tylko w tekście kandydata; blok wersalików do 3 linii z
  geometrią: kolejne w porządku czytania, bez cyfr i dwukropka w dolnej,
  wysokości ≥ 0,6 względem siebie, odstęp ≤ 1,25 wysokości niższego pola
  (zmierzone: tytuły 0,2–1,18, slogan nad produktem 1,33 obrócony i 2,3
  czysty), nakładanie w poziomie (nigdy przez kolumny), wspólny środek albo
  lewa krawędź (0,03 szerokości). Reguła tekstowa (spójnik, mała litera)
  bez zmian. Blok zachowuje pełną długość; limit 50 znaków stosuje polityka
  nazw.
- Testy JVM: `TitleBlockReconstructorTest` (8, pola z A065); bez podłączenia
  w ekstraktorze 2 testy ekstraktora padają.
- Smoke A065, `qa-ocr-image/20260927-224341`: 480, przecieki 0. Stare 280
  identyczne co do przypadku. Nowe 200: pełny OCR 0/53 pokazanych, pre-save
  0/33 (było 0/31). Zmiany: 4 przypadki decyzji — EN rozmyty i obrócony
  pokazują złączony tytuł (pełny i pre-save), FR i NL natywne pokazują
  sklejone słowo rodziny zamiast urzędu. Wszystkie nadal `WRONG_TITLE`
  wobec krótkiej formy (S4.3). PL: blok 51 znaków nie mieści się w limicie,
  więc do S4.3 zostaje urząd; dwie kolumny czekają na S4.2 (brak słowa
  rodziny).

### Decyzja S4.2 (2026-09-27, Rafael: polityka A)

Nieznany tytuł 2–3 słów wersalikami (`REZERWACJA PARKINGU`) ma kształt imienia
i nazwiska wersalikami; tekst ich nie odróżni. Rafael wybrał A jako bieżącą
politykę ostrożności: geometria wskazuje kandydata, nie potwierdza jego
znaczenia; zwykłe pismo ani ≥ 4 słowa nie są automatycznie bezpieczne; każdy
kandydat przechodzi wspólną ocenę prywatności, a niejednoznaczny wynik to
fallback. Negatywne testy nazwisk wieloczłonowych, inicjałów i różnej
wielkości liter, także bez danych kontaktowych obok. `rezerwacja` sprawdzić
osobno jako ogólną rodzinę słownictwa dokumentowego (bez typu i folderu);
NextPark pozostaje nierozwiązany, dopóki nie przejdzie testu.

Skutek dla planu: tytuł bez słowa dokumentowego jest zawsze niejednoznaczny
z osobą, więc S4.2 nie wprowadza kandydatów z samej geometrii; kontrakt 4d
(tytuł wymaga słowa rodziny) zostaje bez zmian i nie dostaje wpisu
Supersedes.

### Wyniki S4.2

- Wyciek wprowadzony w S4.1 i zamknięty: blok wersalików łączył
  `ZAŚWIADCZENIE` z imieniem i nazwiskiem wersalikami nad albo pod nim
  (`ANNA TESTOWSKA`, `ANNA MARIA KOWALSKA-NOWAK` trafiały do nazwy; nazwiska
  4-członowe wersalikami nie mają nawet kształtu osoby). Korpus smoke tego
  układu nie miał. Teraz blok zaczyna linia ze słowem rodziny, a każda
  kontynuacja otwiera się zamkniętą frazą przedmiotu (`W SPRAWIE`, `ON THE`,
  `ÜBER`, `RELATIVE À`, `SOBRE`, `IN MATERIA DI`, `OVER`…; nigdy sama
  partykuła nazwiska) i nie ma kształtu osoby żadnej siły.
- `HeaderPersonNameNegativeTest`: 15 form (wieloczłonowe, z partykułami, z
  inicjałami, małe, wielkie i mieszane litery) × 3 układy (samo dużym
  pismem, nad tytułem, pod tytułem), bez danych kontaktowych, przez pełną
  analizę do pokazanej nazwy. Przed poprawką wyciekały 2 formy w dwóch
  układach.
- `DocumentTitleVocabulary`: `doswiadczen` nie jest słowem rodziny (rdzeń
  `swiadczen` trafiał w `Doświadczenie zawodowe`); `Zaświadczenie`,
  `Świadectwo` bez zmian. Test pada bez poprawki.
- Koszt polityki A w łączeniu: kontynuacja o słabym kształcie osoby się nie
  łączy, także gdy to przedmiot (`RELATIVE À LA TAXE FONCIÈRE`, `OVER DE
  ONROERENDEZAAKBELASTING`: 2–3 słowa wersalikami).
- Smoke A065, `qa-ocr-image/20260927-231011`: 480, przecieki 0. Stare 280
  identyczne. Nowe 200: pełny OCR 0/48 pokazanych, poprawne ogółem 40
  (było 0/53, 35); pre-save 0/29, poprawne ogółem 40 (było 0/33, 36). Zmiana:
  5 przypadków PL z osobą nie pokazuje już nagłówka sekcji.
- S4.2b (kolejny mały krok, poza tym slice'em): rodzina `rezerwacja` /
  `reservation` w 8 językach. Z kodu: sama rodzina da `REZERWACJA`, nie
  `REZERWACJA PARKINGU` — dopełnienie `PARKINGU` nie otwiera się frazą
  przedmiotu, a w EN słowo rodziny jest w drugiej linii. Wymaga osobnej
  decyzji o bezpiecznym łączeniu dopełnień. NextPark: nierozwiązany.
- Poza S4 (osobno): wystawca z formą prawną nad dużym sloganem przegrywa
  wybór wystawcy (`IssuerExtractor` liczy wielkie litery ×2, slogan
  wersalikami wygrywa i nie ma kotwicy); formy prawne `SARL`, `S.L.`,
  `S.r.l.`, `Lda`, `B.V.` nie są kotwicą.

### Wyniki S4.3

- `DocumentTitleShortForms`: zamknięta tabela, 16 wpisów (decyzja podatkowa
  i instrukcja obsługi × 8 języków). Tabela niczego nie rozpoznaje: zmienia
  nazwę tylko tytułu przyjętego przez ekstraktor; prywatność, pewność i
  tabela kontekstu oceniają tytuł wydrukowany (`documentTitle`), a nazwa
  pokazuje `documentTitleShortForm`. Wpis działa tylko, gdy tytuł wydrukowany
  ma więcej słów niż krótka forma (`Grundsteuerbescheid` bez zmian). Linia
  przedmiotu pod tytułem, której polityka A nie dołącza (`RELATIVE À LA TAXE
  FONCIÈRE`), może wybrać kwalifikator z geometrią (`isSubjectLine`); jej
  tekst nie trafia do nazwy. Tytuły stałe per typ bez skracania.
- Słownik rodzin: `instrukcj`, `manual`, `anleitung`, `gebruiksaanwijzing`,
  `handleiding`, `resolucion`, `provvedimento`, `decisao`.
- Kontrakt tabeli (`DocumentTitleShortFormsTest`): każdy wpis ma przykład,
  którego reguła ogólna (tytuł wydrukowany) nie daje; negatywy: tytuł już
  krótki, słowo rodziny bez kwalifikatora, sąsiednie języki instrukcji.
  `ShortTitleNameTest` przez pełną analizę: wydrukowany tytuł z nazwiskiem nie
  daje krótkiej formy. `HeaderPageFixture` wspólny z
  `HeaderPersonNameNegativeTest`.
- **Zmiana oczekiwania w korpusie kontraktowym:** `name_pl_tax`
  (`Decyzja w sprawie podatku od nieruchomości`) oczekuje teraz
  `Decyzja podatkowa` (`taxShortTitle`), jak decyzja z Elbląga w planie S4. To
  jedyny przypadek korpusu, na który działa tabela; raport nazw identyczny z
  HEAD co do wyniku każdego przypadku (68 poprawnych, ratchet bez zmian). Rafael
  zatwierdził zmianę 2026-09-28.
- Smoke A065, `qa-ocr-image/20260928-200130`: 480, przecieki 0, raport
  kompletny. Stare 280 identyczne z S4.2 co do przypadku. Nowe 200:

  | Ścieżka | Poprawne / pokazane (S4.2 → S4.3) | Błędne | Abstencja | Poprawne ogółem |
  |---|---|---|---|---|
  | Pełny OCR | 0/48 → 53/82 | 48 → 29 | 152 → 118 | 40 → 93 |
  | Pre-save | 0/29 → 59/70 | 29 → 11 | 171 → 130 | 40 → 99 |

  Per szablon (pełny / pre-save, poprawne/pokazane): instrukcja 37/39 i
  37/38; decyzja 16/38 i 22/31; dwie kolumny 0/5 i 0/1; marka bez tytułu
  0/0; osoba bez sugestii 40/40 na obu ścieżkach.
- Pozostałe błędy decyzji: bez geometrii (tekst natywny w pełnym OCR,
  ścieżka tekstowa) nie ma linii przedmiotu, więc pokazuje się samo słowo
  rodziny (`DECYZJA`, `RESOLUCIÓN`, `PROVVEDIMENTO`; sonda JVM na tekście
  syntetycznym). Dla ES/IT/PT to nowe błędne nazwy w miejscu braku sugestii,
  bo słowa te weszły do słownika; PL/DE/EN/FR/NL miały to zachowanie przed
  S4.3. Na rastrze część przypadków ES/IT/PT/NL nadal pokazuje inną nazwę
  albo urząd — przyczyna niezmierzona (brak zrzutu bloków). Instrukcja: 3
  przypadki `raster_blurred`/`low_contrast` z błędem odczytu (atrybucja
  EXTRACTION).
- Decyzja 2026-09-28 (Rafael): samo słowo rodziny (`Decyzja`,
  `RESOLUCIÓN`) może być nazwą, gdy tabela nie ma kwalifikatora; zachowanie
  bez zmian, bez fallbacku. Otwarte: S4.2b (`rezerwacja`, NextPark
  nierozwiązany); folder `tax` (klasyfikator); wystawca pod dużym sloganem.

### Wyniki S4.2b (zatwierdzone 2026-09-28, Rafael „zatwierdzam”)

- Słownik rodzin: rezerwacja w 8 językach (`rezerwacj`, `reservation`,
  `reservierung`, `reserva`, `prenotazion`, `reservering`); `reservad…` nie
  jest rodziną (stopka `derechos reservados`). Bez typu i folderu.
- `DocumentTitleComplements`: zamknięta tabela obiektów rezerwacji (parking,
  hotel, lot) w 8 językach, z formami odmiany. Linia dołącza do tytułu tylko,
  gdy każde jej słowo jest obiektem rodziny albo przyimkiem (`DE PARKING`),
  pod linią rodziny albo nad nią (`PARKING` / `RESERVATION`), przy tej samej
  geometrii co S4.1 (`stacksAbove`) i bez kształtu osoby. Nieznany obiekt:
  samo słowo rodziny (decyzja b). Odstępstwo od propozycji: bez obiektów
  „stolik” i „pokój”, bo ich odpowiedniki są też nazwiskami (`Mesa`, `Tisch`,
  `Camera`, `Zimmer`); pojedyncze słowo wersalikami byłoby wyciekiem.
- Testy: `TitleComplementJoinTest` (8 języków przez pełną analizę; 15 form
  osób i 6 pojedynczych nazwisk nad i pod `REZERWACJA`, `RESERVATION`,
  `RESERVA DE`; kolumna obok; brak geometrii; linia pola),
  `DocumentTitleComplementsTest` (kontrakt: każde słowo tabeli ma przykład).
  Mutacje: bez tabeli i bez geometrii — po 2 czerwone testy. Test S4.2 „sam
  układ nic nie potwierdza” zostaje na nagłówku bez słowa rodziny; para
  `PARKING` / `RESERVATION` na tych samych polach A065 teraz się łączy.
  Raport nazw korpusu kontraktowego identyczny z HEAD.
- Smoke A065, `qa-ocr-image/20260928-203911`: 480, przecieki 0, raport
  kompletny. Stare 280 oraz decyzja, instrukcja, marka i osoba identyczne z
  S4.3 co do przypadku. Dwie kolumny (40 przypadków):

  | Ścieżka | Poprawne / pokazane (S4.3 → S4.2b) | Błędne | Abstencja |
  |---|---|---|---|
  | Pełny OCR | 0/5 → 30/33 | 5 → 3 | 35 → 7 |
  | Pre-save | 0/1 → 36/36 | 1 → 0 | 39 → 4 |

  Nowe 200 razem: pełny 53/82 → 83/110 (poprawne ogółem 93 → 123); pre-save
  59/70 → 95/105 (99 → 135).
- Pozostałe: pełny OCR na tekście natywnym (bez geometrii) nie łączy — PL,
  IT, FR pokazują samo słowo rodziny (decyzja b), EN, DE, NL bez sugestii.
  Na rastrze pełny OCR nie pokazuje nic w PL obróconym, DE rozmytym, ES i FR
  czystym, a pre-save w DE i FR obróconym, FR rozmytym i FR natywnym —
  przyczyny zmierzone w „Pomiar chybień rastra” niżej. NextPark: syntetyczny
  odpowiednik przechodzi na rastrze; prawdziwy dokument Rafaela nie był
  ponownie sprawdzony, więc pozostaje nierozwiązany do jego testu.

### Pomiar chybień rastra (2026-09-28, bez zmian kodu produkcyjnego)

- Sonda `OcrImageMissProbeInstrumentedTest` (`:data:ocr` androidTest, tylko
  syntetyczne szablony smoke, zrzut do pliku dodatkowego wyjścia testu, nigdy
  do logcat): dla wybranych przypadków zapisuje linie OCR z polami względem
  strony, segmenty, typ, tytuł, krótką formę, wystawcę, podstawę nazwy,
  prywatność i bramkę pre-save — dla pełnego OCR i dla pre-save (render i
  odczyt krok po kroku jak `AndroidPreSaveHeaderRecognizer`). Wybór
  przypadków argumentem `probeCases`. Uruchomienie:
  `gradlew :data:ocr:connectedDebugAndroidTest
  -Pandroid.testInstrumentationRunnerArguments.class=...OcrImageMissProbeInstrumentedTest`.
- Zakres: decyzja, instrukcja, dwie kolumny (każdy × 8 języków × 5
  renderingów) oraz `nl_title_inside_recipient` i `de_title_above_iban`:
  130 przypadków. Marka bez tytułu (przyczyna znana: wystawca pod sloganem)
  i faktury bez sygnału w pre-save poza zakresem.
- Powtarzalność: sonda (A065, `qa-ocr-image/probe-20260928-223013`) daje ten
  sam wynik co smoke `20260928-203911` w 129/130 przypadkach (obie ścieżki);
  `image_fr_two_column_title_raster_clean` w pełnym OCR zmienia wynik między
  przebiegami (smoke: brak sugestii, sonda: poprawny tytuł). Liczby poniżej
  to przypadki smoke, nie niezależne dokumenty (szablon × rendering).
- Przyczyny, każdy przypadek osobno (pełny OCR: 25 chybień na rastrze;
  pre-save: 26, bo pre-save zawsze rasteryzuje, także PDF z tekstem):

  | Przyczyna | Pełny | Pre-save | Mechanizm (z linii i pól) |
  |---|---|---|---|
  | A. Błąd odczytu znaku | 8 | 4 | `REZERVWACJA`, `APARCAMIENT0` (cyfra blokuje dopełnienie), `obsiugi`, `duso`, `FONCIÊRE`, `ONROERENDEZAAKBELASTIN G`, `DECIS` — słowo rodziny, dopełnienie albo kwalifikator krótkiej formy nie pasuje do zamkniętej tabeli |
  | D. Słowo rozbite spacją | 8 | 8 | rozstrzelone litery sklejone częściowo (`DECIS ION`, `DÉCIS ION`, `PROV VEDIMENTO`, `DECIS ÃO`) — `closeLetterSpacing` wymaga ≥ 4 pojedynczych liter, więc brak słowa rodziny; `Bedienungs anleitung` — brak krótkiej formy, pełny tytuł 55 znaków ponad limit |
  | C. Odstęp ponad 1,25 wysokości | 3 | 6 | tytuł i linia przedmiotu wyrównane i podobnej wysokości, odstęp 1,18–1,3 w pełnym OCR i 1,30–1,40 w pre-save (niższa rozdzielczość wycinka zmniejsza pole cienkiej linii); samo słowo rodziny albo wystawca |
  | F. Stosunek wysokości < 0,6 | 3 | 3 | tylko ES: `RESOLUCIÓN` 0,018–0,021 wobec linii przedmiotu 0,010–0,012 (0,50–0,60) — akcent nad wersalikiem podnosi pole; `DECYZJA`, `BESCHEID`, `BESCHIKKING` 0,014 |
  | I. Fałszywy wyciek | 0 | 3 | FR dwie kolumny: `RÉSERVATION` wybrane jako wystawca; przy pewności 0,612 odrzucone (`suppressedForLowValidity`), a nazwa `RÉSERVATION DE PARKING` zawiera tę wartość, więc `renderedSuppressed` daje LOW bez kodu powodu (odtworzone na JVM; przy 0,694 w pełnym OCR — HIGH) |
  | B. Rozbite nazwisko | 1 | 1 | `Sanne Vel dkamp` nie ma kształtu osoby, więc tytuł w bloku odbiorcy przechodzi zamiast wystawcy; przy `Sanne Veldkamp` ta sama strona daje wystawcę |
  | E. Etykieta bez dwukropka | 1 | 1 | `Rechnungsempfänger.` (kropka zamiast dwukropka) blokuje tytuł z drugiej kolumny; na JVM: z dwukropkiem, samo nazwisko albo neutralna etykieta z kropką (`Zahlungsart.`) — tytuł jest; sama etykieta z kropką — brak |
  | G. Niepowtarzalny | 1 | 0 | FR dwie kolumny, czysty raster (wyżej) |

- Obok przyczyn zapisu: w decyzji IT i EN linia przedmiotu wersalikami
  (`IN MATERIA DI …`, `ON THE ASSESSMENT …`) wygrywa wybór wystawcy albo
  tytułu, gdy słowo rodziny przepadło (D, C) — to skutek, nie osobna
  przyczyna, ale pokazuje nazwę przedmiotu zamiast braku sugestii.
- Wnioski do decyzji (bez implementacji): C i F to progi geometrii S4.1
  (1,25 / 0,6) zmierzone na krojach bez akcentów i na pełnej rozdzielczości;
  D to reguła rozstrzelonych liter; I to reguła podciągu w
  `renderedSuppressed` z wystawcą-słowem rodziny; E to kandydat tytułu z
  etykiety pola. A i G to granica odczytu — tabela zamknięta ich nie naprawi.

### Slice D: słowo rodziny rozbite spacją (2026-09-29)

- Decyzja Rafaela: w wierszu wersalikami 2–3 kawałki złożone wyłącznie z
  liter sklejają się tylko wtedy, gdy razem dają słowo rodziny tytułu, a żaden
  kawałek nie jest nim sam (`DECIS ION`, `PROV VEDIMENTO`, `DECIS Ã O`).
  Słowo potwierdza sklejenie (polityka A); kawałek z cyfrą (`PROV VEDIMENT0`)
  i tekst mieszaną wielkością liter zostają bez zmian. Jedno miejsce:
  `TitleBlockReconstructor.closeUp`, tylko tekst kandydata. Testy:
  `SplitFamilyWordTest` (linie z sondy, nazwiska nad i pod tytułem, formy
  osób z `HeaderPersonNames`).
- Poza zakresem: `Bedienungs anleitung` (wielkość mieszana) oraz progi
  geometrii C/F.
- Smoke A065 `20260929-152444` wobec `20260928-203911` (480 przypadków;
  zmieniły się tylko wiersze `spaced_caps_decision`, wycieki 0 w obu
  ścieżkach): pełny OCR poprawne 361 → 365 (FR czysty i niski kontrast,
  IT czysty i rozmyty); pre-save poprawne 329 → 332 (IT niski kontrast,
  PT tekst PDF i niski kontrast), pre-save błędne 11 → 12.
- Pozostałe chybienia D i ich przyczyna: EN niski kontrast — stosunek
  wysokości 0,576 (F), więc tytuł i linia przedmiotu konkurują; pełny OCR
  pokazuje teraz wystawcę zamiast linii przedmiotu, pre-save nic zamiast
  błędnej nazwy. IT czysty (pre-save) i PT czysty (obie ścieżki) — samo słowo
  rodziny bez kwalifikatora (`PROVVEDIMENTO`, `DECISÃO`; w pełnym OCR PT
  odczyt `DECISẤO`, przyczyna A), bo linia przedmiotu nie dołącza (F:
  stosunek wysokości 0,54–0,59); smoke liczy to jako błędny tytuł, tak samo jak niesklejone
  słowo w tej sytuacji. Te przypadki zamyka dopiero decyzja o progach C/F.

### Pomiar progów C/F (2026-09-29, bez zmian kodu produkcyjnego)

- Dane: sonda na wszystkich 480 przypadkach smoke (A065, cztery partie po
  dwa języki, `qa-ocr-image/probe-20260929-all`, po slice D), obie ścieżki.
  Stosunek wysokości i odstęp z linii `P` sondy (liczone na urządzeniu z
  pełnej precyzji; ramki zaokrąglone do trzech miejsc potrafią przekłamać
  wynik przy progu). Wzięte są tylko pary, które geometria może w ogóle
  nominować: sąsiednie, obie wersalikami, dolna bez cyfry i dwukropka,
  zachodzące na siebie w poziomie, wspólny środek albo lewa krawędź
  (tolerancja 0,03) — 358 par.
- Werdykt słów dla każdej pary: produkcyjne `TitleBlockReconstructor.block`
  i `isSubjectLine` na tych samych tekstach przy idealnej geometrii
  (tymczasowy test JVM, nie w repozytorium). Słowa potwierdzają 140 par
  (62 pełny OCR, 78 pre-save), wszystkie z dwóch szablonów z tytułem na
  dwóch liniach (`spaced_caps_decision`, `two_column_title`) i wszystkie są
  prawdziwym tytułem. Słowa odrzucają 218 par (okładka instrukcji, marka bez
  tytułu, dwie pary z błędem odczytu).
- Pary potwierdzone słowami: stosunek wysokości 0,514–1,0, odstęp
  −0,06–1,357. Dziś 20 z nich odpada na progu: odstęp 1,26–1,36 (EN, NL,
  IT, ES — pre-save także przy tekście PDF, więc to nie tylko raster) albo
  stosunek 0,51–0,59 (ES `RESOLUCIÓN`, EN/IT/PT rozbite słowo po slice D).
- Warianty (pary potwierdzone słowami w progu / pary odrzucone przez słowa,
  które geometria nominuje):

  | Progi | Potwierdzone | Odrzucone nominowane |
  |---|---|---|
  | stosunek ≥ 0,6, odstęp ≤ 1,25 (dziś) | 120/140 | 94/218 |
  | ≥ 0,5, ≤ 1,25 | 129/140 | 94/218 |
  | ≥ 0,6, ≤ 1,4 | 130/140 | 162/218 |
  | ≥ 0,5, ≤ 1,4 | 140/140 | 162/218 |

- Geometria już dziś nie oddziela sloganu od nazwy produktu: w pre-save
  obróconego skanu marki (`HECHO PARA TU CASA` / `ARVO TOUCH`) odstęp
  schodzi do 1,19, a parę odrzucają wyłącznie słowa. Komentarz przy
  `MAX_GAP` (slogan 1,33) opisuje pełny OCR z S4.0, nie pre-save.
- Granica pomiaru: w syntetycznym korpusie nie ma pary, którą słowa
  potwierdzają, a która nie jest tytułem, więc korpus nie zmierzy fałszywego
  sklejenia. Ochroną pozostają reguły słów (słowo rodziny, zamknięta fraza
  przedmiotu albo dopełnienie, brak kształtu osoby) i testy negatywne na
  nazwiska; margines nowych progów jest wąski (0,514 wobec 0,5; 1,357
  wobec 1,4).
- Osobna przyczyna (nie C/F): `DÉCISION` / `RELATIVE À LA TAXE FONCIÈRE` i
  `BESCHIKKING` / `OVER DE …` nie sklejają się w pełny tytuł, bo linia
  przedmiotu ma kształt osoby (partykuła `LA`, `DE`); forma krótka i tak
  powstaje z `isSubjectLine`. Porzucone, zob. §Linia przedmiotu z kształtem
  osoby.

### Slice C/F: progi bloku tytułu (2026-09-29)

- Decyzja Rafaela: `MIN_HEIGHT_RATIO` 0,6 → 0,5, `MAX_GAP` 1,25 → 1,4
  (`TitleBlockReconstructor`); reguły słów bez zmian. Testy:
  `TitleBlockGeometryEdgeTest` — zmierzone pary tuż przy nowych progach,
  pary poza progami rozdzielone, nazwiska z `HeaderPersonNames` nad i pod
  czterema tytułami tuż wewnątrz obu progów, slogan nad nazwą produktu przy
  odstępie 1,39.
- Smoke A065 `20260929-165056` wobec `20260929-152444` (po slice D; 480
  przypadków, zmieniły się tylko wiersze `spaced_caps_decision`, każda
  zmiana na poprawną, wycieki 0 w obu ścieżkach): pełny OCR poprawne
  365 → 373, pre-save poprawne 332 → 344, pre-save błędne 12 → 3.
- Pozostaje: pełny OCR PDF z warstwą tekstu (`native_text`) w EN, ES, IT,
  NL — linie bez pól, więc blok z układu nie powstaje (świadomie, S4.1);
  pre-save tych samych plików rasteryzuje i jest już poprawny.

### Linia przedmiotu z kształtem osoby: porzucone (2026-09-29)

- Decyzja Rafaela: nie luzujemy odmowy kształtu osoby dla linii przedmiotu
  (`RELATIVE À LA TAXE FONCIÈRE`, `OVER DE ONROERENDEZAAKBELASTING`).
- Przyczyna nie leży w partykule: `PersonNameShape` pomija słowa ≤ 2 znaków,
  więc zostają 2–3 słowa wersalikami, czyli słaby kształt osoby. Wyjątku
  „linia otwiera się frazą przedmiotu” nie da się zawęzić bezpiecznie, bo
  nazwiska też zaczynają się od fraz z listy (`ZUR MÜHLEN`, `O BRIEN`).
- Pomiar (sonda A065 PL/DE/FR/NL, smoke `20260929-165056`, rodzina
  `spaced_caps_decision`, 40 przypadków): poprawka nie zmieniłaby żadnej
  pokazanej nazwy. FR/NL raster już dają krótką formę przez
  `isSubjectLine`; oba `native_text` nie mają pól linii; FR rozmyty
  pre-save to błąd odczytu (`ÀLA`); NL obrócony pełny OCR to rozbite słowo
  (`ONROERENDEZAAKBELASTIN G`).
- Realna strata tej rodziny to folder: `tax` brakuje w 40/40 (PL typ
  `OTHER`; DE/FR/NL typ `TAX`, ale pewność ogólna 0,46 bez mocnej
  propozycji). Poza nią: `context_title_above_iban` 35/40 i
  `contract_invoice` 30/40 bez folderu.

### Pomiar brakujących folderów (2026-09-29)

- Smoke `20260929-165056`: 183 przypadki z oczekiwanym nowym folderem bez
  propozycji. 180 z nich ginie przy każdym z 5 renderów danego języka, także
  przy PDF z tekstem, więc przyczyna leży w tekście, nie w OCR. Tymczasowy
  test JVM (nie w repozytorium) na tekście szablonów odtwarza każdy z tych
  180; pozostałe 3 to pojedyncze rendery (NL, EN), błąd odczytu.
- Mechanizm: nowy folder wymaga typu użytkowego i pewności ogólnej ≥ 0,7.
  Pewność typu to wynik słów kluczowych / 12; poniżej 0,4 pewność ogólna ma
  sufit 0,55, poniżej 0,7 sufit 0,69. Jedno słowo typu daje 3 pkt (4,5 w
  górnej ćwiartce linii), więc dokument rozpoznany tylko po jednym słowie
  nigdy nie dostaje folderu. Potrzeba ≥ 8,4 pkt.
- Luki słownika `DocumentTypeClassifier` (przypadki = szablony × 5 renderów):

  | Grupa | Brak | Przypadki |
  |---|---|---|
  | Wyciąg bankowy | PL `wyciąg z rachunku`, ES `extracto de cuenta`, PT `extrato de conta` (EN/DE/FR/IT/NL mają frazę) | 75 |
  | Potwierdzenie przelewu | EN, PL, ES, FR, IT, PT, NL (DE ma `überweisung`) | 35 |
  | Faktura | DE/ES/FR/IT/PT/NL: jedno słowo, brak odpowiednika EN `invoice no` | 30 |
  | Decyzja podatkowa | PL: `podatku` nie trafia w `podatek` (typ OTHER); pozostałe: jedno słowo podatku (3 pkt) | 40 |

- Rachunek dla frazy z istniejącymi wagami: wyciąg ES/PL/PT i przelew
  osiągają 11–13,5 pkt (jak FR/IT/NL/DE dziś), faktura z frazą numeru 9 pkt
  (pewność ogólna ~0,74). Decyzja podatkowa z jedną frazą podatku ma ~8 pkt
  (0,67), bo tytuł leży poniżej górnej ćwiartki — wymaga osobnej decyzji.
- Zakres: słownik klasyfikatora i progi folderów to reguły Smart
  Organization (obszar chroniony); zmiana tylko po zatwierdzeniu Rafaela.

### Slice: frazy tytułów bank/przelew/faktura (2026-09-29)

- Decyzje Rafaela: frazy w `DocumentTypeClassifier` z wagami istniejących
  odpowiedników (wyciąg PL/ES/PT 5,0; potwierdzenie przelewu w 7 językach
  4,0, tylko pełna fraza, nigdy samo `przelew`/`virement`; numer faktury
  DE/FR/ES/IT/PT/NL 3,0 jak `invoice no`), a potem te same frazy bankowe w
  `BANK_ANCHORS` (`DocumentTypeEvidencePolicy`).
- Pomiar przed zmianą pominął dwie bramki za pewnością ogólną: paczkę
  dowodów (`DocumentTypeEvidencePolicy`) i siłę sugestii
  (`FinalDocumentTypeResolver`: brak paczki → LOW → brak typu i folderu).
  Sama zmiana klasyfikatora dała tylko 6 folderów faktur z tekstu PDF.
- Smoke A065 `20260929-205435` wobec `20260929-165056` (480, wycieki 0):
  nowy folder pełny OCR 297 → 401, pre-save 288 → 384, precyzja folderów
  100 %; pre-save poprawne nazwy 344 → 358 (0 nowych błędnych); nazwy pełnej
  ścieżki bez zmian. Korpus strojenia nazw: 6 faktur z samym numerem
  pominięte → poprawne; kontrakt bez zmian.
- Pozostaje (osobno): faktury rastrowe DE/ES/FR/IT/PT/NL — paczka faktury
  wymaga drugiej grupy, a czytnik encji nie widzi kwoty w `Total a pagar`,
  `Montant à payer`, `Gesamtbetrag` itd. (tekst PDF przechodzi przez
  przypadkowy segment `TABLE_LIKE`); PL `issuer_address_above_title` i
  `title_inside_recipient` (pewność 0,67, tytuł poniżej górnej ćwiartki);
  decyzja podatkowa.

### Slice: kwota z kodem waluty przed liczbą (2026-09-29)

- Przyczyna (replay JVM szablonów faktur): suma ma postać
  `Gesamtbetrag: EUR 1.284,50`, a `AMOUNT_REGEX` w `OcrTextEntityDetector`
  dopuszczał kody ISO tylko po kwocie (przed kwotą tylko `€`/`zł`). Bez encji
  `AMOUNT` faktura bez numeru podatkowego ma jedną grupę sygnałów → brak
  paczki → siła LOW → brak typu i folderu. EN/PL przechodzą przez `vat` i
  `REFERENCE`.
- Decyzja Rafaela („zatwierdzam”): kody `EUR|PLN|USD|GBP|CHF` także przed
  kwotą; przed walutą te same kształty kwoty co po niej (także bez separatora
  tysięcy, np. `EUR 1284,50`). Kwota nadal wymaga dwóch miejsc po przecinku.
- Smoke A065 `20260929-212327` wobec `20260929-205435` (480, wycieki 0):
  nowy folder pełny OCR 401 → 420, pre-save 384 → 412, precyzja folderów
  100 %; pre-save poprawne nazwy 358 → 386 (0 nowych błędnych); nazwy pełnej
  ścieżki bez zmian. Wszystkie zmiany w rodzinie `contract_invoice`.
- Pozostaje: 5 faktur rastrowych bez folderu na pełnej ścieżce (ES/FR
  obrócone, ES/NL rozmyte, IT niski kontrast) i 2 w pre-save (DE/NL
  rozmyte) — odczyt, nie reguła; separator tysięcy przecinkiem (`1,284.50`)
  nie jest kwotą po żadnej stronie waluty; DE `Rechnung Nr.` bez drugiej
  linii `Rechnung…` ma 0,68 (waga `rechnung` 2,0).

### Slice: podatek od nieruchomości z nazwy (2026-09-30)

- Przyczyna (replay JVM 8 szablonów `spaced_caps_decision`): tytuł decyzji ma
  jedno ogólne słowo podatku (3 pkt) w linii przedmiotu, piątej z siedmiu, więc
  bez premii górnej ćwiartki; ogólne słowa podatku nie są kotwicami `TAX`,
  więc paczki dowodów nie było przy żadnym wyniku (siła LOW). PL: `podatku`
  nie trafia w `podatek` (typ `OTHER`).
- Decyzja Rafaela („zatwierdzam”): nazwa podatku od nieruchomości w 8
  językach jako fraza `TAX` o wadze 6,0 w `DocumentTypeClassifier` i kotwica w
  `TAX_ANCHORS`; PL `wymiaru podatku` 3,0 (tyle, ile inne języki dostają za
  ogólne słowo podatku), bez kotwicy. Samo `podatku` zostaje poza słownikiem:
  jest na każdej fakturze PL. Waga 6,0 daje 9 pkt i pewność ogólną 0,71 przy
  progu 0,7 (EN 0,745); przy 5,0 wychodzi 0,668.
- Smoke A065 `20260930-085807` wobec `20260929-212327` (480, wycieki 0):
  nowy folder pełny OCR 420 → 455, pre-save 412 → 452, precyzja folderów
  100 %. Wszystkie zmiany w rodzinie `spaced_caps_decision` (pełny 35/40,
  pre-save 40/40).
- Nazwy: poprawne bez zmian (pełna ścieżka 413, pre-save 386 pokazanych
  poprawnych). Trzy przypadki przeszły z braku propozycji do błędnego tytułu:
  PL tekst PDF na pełnej ścieżce (pokazuje samo słowo rodziny `DECYZJA`, jak
  pozostałe 7 języków już wcześniej — tekst PDF nie ma pól linii, więc blok
  tytułu się nie składa) oraz IT i PT obrócone w pre-save. Pre-save błędne
  3 → 5.
- Sonda A065 dla IT/PT obróconych: w obu tytuł jest źle odczytany
  (`PROVVEDIMENT 0`, `DECIS` + `ÃO` w osobnych blokach), więc tytułu nie ma
  i nazwa pochodzi z nadawcy. PT pokazuje organ (`PRESIDENTE DA CÂMARA
  MUNICIPAL DE KORVANO`, w pre-save z błędem `CẢMARA`), IT pokazuje linię
  przedmiotu wybraną jako nadawca (`IN MATERIA DI IMPOSTA MUNICIPALE SUGLI
  IMMOBILI`). Pełna ścieżka pokazywała te same nazwy już wcześniej; pre-save
  zaczął je pokazywać, bo pewność ogólna wzrosła z 0,46 do 0,71. Przyczyna to
  odczyt i wybór nadawcy, nie nowa reguła.
- Pozostaje: 5 decyzji bez folderu na pełnej ścieżce (PL/DE/FR/IT rozmyte,
  NL obrócone) — odczyt linii przedmiotu, nie reguła; inne podatki z nazwy
  (dochodowy itd.) nie są mierzone przez korpus; PL `issuer_address_above_title`
  i `title_inside_recipient` (0,668) bez zmian.

## Decyzje

1. **Zakres kategorii folderów — rozstrzygnięte 2026-09-26 (Rafael).**
   Project Memory wymieniało 7 kategorii, a `FolderSuggestionPolicy` dopuszcza
   11 (dodatkowo `insurance`, `official_letter`, `car`, `work`, z aliasami).
   Decyzja: istniejące foldery dla 11 kategorii, nowe foldery tylko dla 7
   (szczegóły w slice'ie 5). Zapisane w Project Memory jako świadome zawężenie
   produktu. Do slice'u 5 kod zachowuje obecne zachowanie dla 11 kategorii.
