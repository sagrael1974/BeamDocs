# BeamDocs - plan funkcji Smart Archive, Pro i Security

## Jak czytać ten dokument

Ten plik jest master planem dla rozwoju funkcji Pro w BeamDocs.

- **Część 1** opisuje roadmapę produktową: Free vs Pro, Smart Archive, Private Vault i kolejność wdrożenia.
- **Część 2** opisuje techniczną architekturę bezpieczeństwa dla etapu `v3 Pro - Vault + Szyfrowanie + Recovery`.

Najważniejsza decyzja: nie wdrażać wszystkiego naraz. BeamDocs powinno rosnąć etapami, a każda wersja Pro powinna dawać użytkownikowi konkretną, zrozumiałą wartość.

## Cel kierunku

BeamDocs ma pozostać aplikacją privacy-first: bez konta, bez chmury i z lokalnym przetwarzaniem dokumentów. Nowe funkcje powinny wzmacniać dwie wartości:

- wygodę porządkowania dokumentów,
- poczucie bezpieczeństwa przy przechowywaniu prywatnych plików.

Najlepszy kierunek produktu to połączenie:

- **Smart Archive** - automatyczne nazwy, kategorie, sortowanie i późniejsze tagi na podstawie OCR,
- **Private Vault** - blokada aplikacji, PIN, biometria, kod odzyskiwania i szyfrowanie dokumentów.

## Podział Free i Pro

### Free

Free powinno dawać pełny podstawowy sens aplikacji, czyli szybkie skanowanie i lokalne archiwum.

Proponowane funkcje Free:

- skanowanie dokumentów do PDF,
- lokalny zapis dokumentów,
- lista dokumentów,
- podgląd dokumentu,
- ręczna zmiana nazwy,
- usuwanie dokumentów,
- udostępnianie PDF przez Android Sharesheet,
- foldery ręczne,
- podstawowe wyszukiwanie,
- lokalne OCR jako fundament wyszukiwania,
- podstawowe ustawienia prywatności,
- informacja, że dokumenty są przechowywane lokalnie i bez chmury.

Opcjonalnie Free może mieć ograniczony teaser funkcji smart:

- sugestia nazwy po OCR dla kilku dokumentów,
- podstawowe wykrycie typu dokumentu bez pełnej automatyzacji.

Celem Free jest pokazanie wartości aplikacji bez blokowania podstawowego workflow.

### Pro

Pro powinno sprzedawać wygodę, automatyzację i bezpieczeństwo.

Proponowane funkcje Pro:

- automatyczne nazewnictwo dokumentów na podstawie OCR,
- inteligentne kategoryzowanie dokumentów,
- inteligentne sortowanie dokumentów,
- filtry po kategoriach, a później także po tagach,
- blokada aplikacji PIN-em,
- odblokowanie biometrią,
- sejf dokumentów,
- szyfrowanie pojedynczego dokumentu na żądanie,
- automatyczne szyfrowanie nowych dokumentów,
- szyfrowanie całego sejfu,
- kod odzyskiwania PIN-u,
- alternatywne odzyskiwanie przez biometrię, jeśli była wcześniej włączona.

Tagi są wartościowe, ale nie powinny być częścią pierwszej wersji Pro. Dla zwykłego użytkownika bardziej zrozumiałe są automatyczne nazwy i kategorie. Tagi warto potraktować jako późniejsze rozszerzenie Pro dla osób, które mają większe archiwum i chcą bardziej zaawansowanej organizacji.

Propozycja pozycjonowania Pro:

**Smart Archive + Private Vault**

Komunikat sprzedażowy:

**BeamDocs Pro automatycznie porządkuje dokumenty i chroni je lokalnie. Bez konta. Bez chmury.**

## Aktualny stan w aplikacji

Status na podstawie obecnego kodu aplikacji.

### Już gotowe w Free

- skanowanie dokumentu przez ML Kit Document Scanner,
- zapis wyniku jako PDF,
- limit 1 strony dla użytkownika Free,
- lokalny zapis plików w app-specific storage,
- lista dokumentów,
- miniatury pierwszej strony,
- ekran szczegółów dokumentu,
- ręczna zmiana nazwy po zapisaniu,
- usuwanie dokumentów,
- udostępnianie PDF przez Android Sharesheet,
- podgląd PDF przez aplikacje systemowe,
- ręczne foldery,
- filtrowanie po folderach,
- przenoszenie wielu dokumentów do folderu,
- tworzenie folderu podczas przenoszenia,
- zmiana nazwy folderu,
- usuwanie folderu z zachowaniem dokumentów,
- podstawowe wyszukiwanie po nazwie pliku,
- OCR w tle po zapisaniu dokumentu,
- statusy OCR na liście i w szczegółach,
- ponowienie OCR po błędzie,
- ustawienia motywu,
- ustawienia języka,
- privacy policy w ustawieniach,
- opt-in / opt-out dla analytics,
- ekran paywall / upgrade.

### Już gotowe w Pro

- status Pro w aplikacji przez `PurchaseManager` / `FeatureManager`,
- badge `PRO` w UI,
- skan wielostronicowy do 30 stron,
- blokada wielostronicowego PDF dla Free,
- dialog zmiany nazwy przed zapisem,
- inny domyślny format nazwy dla Pro,
- zaawansowane sortowanie na liście dokumentów,
- paywall przy próbie użycia zaawansowanego sortowania przez Free,
- pełnotekstowe wyszukiwanie po OCR tylko dla Pro.

### Częściowo gotowe

- Pro gating istnieje, ale billing jest jeszcze fake/testowy, nie pełna integracja Google Play Billing.
- OCR jest gotowe jako fundament Smart Archive, ale nie ma jeszcze Smart Naming z treści OCR.
- Sortowanie Pro istnieje, ale nie ma jeszcze sortowania po dacie wykrytej w dokumencie, kategorii lub statusie szyfrowania.
- Foldery istnieją jako ręczna organizacja, ale nie są jeszcze kategoriami dokumentów.
- Privacy & Transparency istnieje w ustawieniach, ale nie ma jeszcze sekcji PIN / biometria / sejf.
- Zapis plików jest lokalny i app-specific, ale docelowy Vault powinien dostać osobną warstwę storage/crypto zgodną z addendum.

### Jeszcze planowane

- Smart Naming na podstawie OCR,
- automatyczne kategorie dokumentów,
- tagi,
- PIN,
- biometria,
- blokada aplikacji,
- sejf dokumentów,
- szyfrowanie pojedynczego dokumentu,
- automatyczne szyfrowanie nowych dokumentów,
- kod odzyskiwania,
- architektura `DocumentCryptoManager` / `VaultSessionManager`.

## Funkcje Smart Archive

### Automatyczne nazewnictwo plików na podstawie OCR

#### Cel

Aplikacja po zeskanowaniu dokumentu analizuje tekst z OCR i proponuje lepszą nazwę pliku niż ogólny format typu `Scan_2026-05-05.pdf`.

#### Przykłady nazw

- `Faktura_Vodafone_2026-05-03.pdf`
- `Umowa_Najmu_2026.pdf`
- `Rachunek_Lidl_2026-05-04.pdf`
- `Dokument_Podatkowy_2026.pdf`

#### UX

Nazwa powinna być sugestią, a nie decyzją narzuconą użytkownikowi.

Możliwe miejsca w aplikacji:

- dialog po zapisaniu skanu,
- ekran szczegółów dokumentu,
- akcja `Zastosuj sugestię nazwy`,
- automatyczne nazwanie w tle dla użytkowników Pro.

#### Zasada działania

Na start wystarczy lokalna analiza tekstu OCR:

- wykrycie typu dokumentu,
- wykrycie nazwy firmy lub instytucji,
- wykrycie daty,
- wygenerowanie bezpiecznej nazwy pliku,
- usunięcie znaków niedozwolonych w nazwach plików.

Nie trzeba od razu używać zewnętrznego AI ani chmury.

### Inteligentne kategoryzowanie dokumentów

#### Cel

Aplikacja automatycznie przypisuje dokument do kategorii na podstawie treści OCR.

#### Kategorie startowe

- Faktura,
- Umowa,
- Rachunek,
- Paragon,
- Dokument urzędowy,
- Dokument podatkowy,
- Notatka,
- Inne.

#### UX

Kategoria powinna być widoczna:

- na karcie dokumentu,
- w szczegółach dokumentu,
- jako filtr na ekranie listy dokumentów,
- jako opcja ręcznej zmiany.

#### Zasada działania

Pierwsza wersja może działać regułowo, np. przez słowa kluczowe:

- `faktura`, `invoice`, `rechnung`, `vat`, `nip`, `tax id`,
- `umowa`, `contract`, `agreement`,
- `rachunek`, `receipt`, `total`, `summe`,
- `urząd`, `tax office`, `finanzamt`.

Model regułowy jest dobry na start, bo działa lokalnie, jest przewidywalny i pasuje do privacy-first.

### Tagi

#### Cel

Tagi dają użytkownikowi elastyczne porządkowanie dokumentów niezależnie od folderów i kategorii.

To jest funkcja późniejsza. Nie musi wejść szybko, bo wymaga od użytkownika większej świadomości organizacji dokumentów niż kategorie. Kategorie odpowiadają na proste pytanie: "co to za dokument?", a tagi są dodatkową warstwą dla bardziej zaawansowanego porządku.

#### Przykłady tagów

- `firma`,
- `podatki`,
- `auto`,
- `dom`,
- `zdrowie`,
- `wynajem`,
- `gwarancja`.

#### UX

Tagi powinny być dostępne:

- w szczegółach dokumentu,
- w menu edycji dokumentu,
- jako filtry na liście dokumentów.

#### Free czy Pro

Najlepsza opcja:

- ręczne foldery w Free,
- tagi i automatyczne sugestie tagów jako późniejsze Pro, najlepiej po wdrożeniu kategorii, filtrów i podstawowego bezpieczeństwa.

### Inteligentne sortowanie dokumentów

#### Cel

Użytkownik szybciej znajduje dokumenty, bo aplikacja potrafi sortować i filtrować je według bardziej praktycznych kryteriów.

#### Możliwe sortowania

- ostatnio dodane,
- data dokumentu wykryta z OCR,
- typ dokumentu,
- firma lub instytucja,
- status szyfrowania,
- dokumenty bez kategorii,
- dokumenty wymagające uwagi.

#### UX

Sortowanie i filtry powinny być na ekranie listy dokumentów:

- chipy kategorii,
- filtr tagów w późniejszej wersji Pro,
- menu sortowania,
- wyszukiwarka.

## Funkcje bezpieczeństwa

### Blokada aplikacji

#### Cel

Chroni dostęp do aplikacji przed osobą, która ma fizyczny dostęp do telefonu.

#### Miejsce w aplikacji

Ustawienia:

**Ustawienia -> Prywatność i bezpieczeństwo -> Blokada aplikacji**

#### Opcje

- `Wymagaj PIN-u przy otwarciu aplikacji`,
- `Odblokuj biometrią`,
- `Zablokuj po wyjściu z aplikacji`,
- `Zablokuj po 1 / 5 / 15 minutach`,
- `Zmień PIN`.

#### Free czy Pro

Rekomendacja:

- blokada aplikacji jako funkcja Pro,
- ewentualnie prosty ekran informacyjny w Free pokazujący korzyści Pro.

### PIN

#### Cel

PIN jest podstawową metodą dostępu do blokady aplikacji i sejfu.

#### Zasady

- PIN jest tworzony przy włączaniu blokady lub sejfu,
- aplikacja nie powinna przechowywać PIN-u wprost,
- PIN powinien służyć do odblokowania klucza lub dostępu, nie jako zwykła wartość tekstowa,
- użytkownik może zmienić PIN po poprawnym odblokowaniu.

### Biometria

#### Cel

Biometria zwiększa wygodę i może być alternatywną metodą odzyskania dostępu, ale tylko jeśli została wcześniej włączona.

#### Zasady

- biometria jest opcjonalna,
- użytkownik musi świadomie ją włączyć,
- biometria może odblokowywać aplikację,
- biometria może pozwolić na ustawienie nowego PIN-u, jeśli była aktywna przed zapomnieniem PIN-u,
- biometria nie powinna być dostępna jako odzyskiwanie, jeśli użytkownik jej wcześniej nie skonfigurował.

### Kod odzyskiwania

#### Cel

Kod odzyskiwania pozwala odzyskać dostęp po zapomnieniu PIN-u bez używania konta, maila ani chmury.

#### Model

Przy pierwszym włączeniu sejfu aplikacja generuje kod odzyskiwania, np.:

`BD-7K4P-92LM-Q8TX`

Użytkownik musi go zapisać poza aplikacją.

#### UX konfiguracji

Flow:

1. Użytkownik włącza sejf.
2. Tworzy PIN.
3. Aplikacja pyta, czy włączyć biometrię.
4. Aplikacja generuje kod odzyskiwania.
5. Użytkownik potwierdza zapisanie kodu, np. wpisując ostatnie 4 znaki.
6. Sejf zostaje aktywowany.

#### UX odzyskiwania

Flow:

1. Użytkownik wybiera `Nie pamiętam PIN-u`.
2. Widzi ekran `Odzyskaj dostęp`.
3. Może wybrać:
   - `Użyj kodu odzyskiwania`,
   - `Użyj biometrii`, jeśli była wcześniej włączona.
4. Po udanym odzyskaniu ustawia nowy PIN.
5. Aplikacja generuje nowy kod odzyskiwania i unieważnia stary.

#### Komunikat bezpieczeństwa

Proponowany tekst:

**BeamDocs nie przechowuje Twojego PIN-u w chmurze. Zapisz kod odzyskiwania. Bez PIN-u, biometrii lub kodu odzyskiwania nie da się odzyskać zaszyfrowanych dokumentów.**

### Reset bez odzyskania danych

#### Cel

Użytkownik musi mieć możliwość ponownego używania aplikacji, nawet jeśli straci PIN, biometrię i kod odzyskiwania.

#### Zasada

Jeśli użytkownik nie ma żadnej metody odzyskania:

- może wyłączyć sejf,
- ale zaszyfrowane dokumenty pozostają nieczytelne albo zostają usunięte,
- aplikacja musi jasno ostrzec, że danych nie da się odzyskać.

To jest trudne UX-owo, ale uczciwe i zgodne z prawdziwym bezpieczeństwem.

### Szyfrowanie pojedynczego dokumentu

#### Cel

Użytkownik może zaszyfrować tylko wybrane dokumenty.

#### Miejsce w aplikacji

Menu dokumentu:

- `Zaszyfruj`,
- `Odszyfruj`,
- `Przenieś do sejfu`.

Ekran szczegółów dokumentu:

- status `Zaszyfrowany`,
- akcja `Odblokuj`,
- akcja `Odszyfruj`.

#### Free czy Pro

Rekomendacja:

- Pro.

### Sejf dokumentów

#### Cel

Sejf to chroniona przestrzeń dla prywatnych dokumentów.

#### Miejsce w aplikacji

Ustawienia:

**Ustawienia -> Prywatność i bezpieczeństwo -> Sejf dokumentów**

Lista dokumentów:

- filtr lub sekcja `Sejf`,
- oznaczenie dokumentów zaszyfrowanych.

#### Opcje

- `Włącz sejf`,
- `Zmień PIN`,
- `Odblokuj biometrią`,
- `Szyfruj nowe dokumenty automatycznie`,
- `Wyłącz sejf`.

#### Free czy Pro

Rekomendacja:

- Pro.

### Automatyczne szyfrowanie nowych dokumentów

#### Cel

Po włączeniu tej opcji każdy nowy dokument trafia automatycznie do sejfu lub zostaje zaszyfrowany po zapisie.

#### Miejsce w aplikacji

Ustawienia:

**Ustawienia -> Prywatność i bezpieczeństwo -> Automatyczne szyfrowanie**

#### Zależności

Ta opcja powinna być dostępna tylko, jeśli:

- użytkownik ma Pro,
- sejf jest włączony,
- PIN został ustawiony,
- metoda odzyskiwania została skonfigurowana.

## Gdzie funkcje powinny być w aplikacji

### Ustawienia

Ustawienia są miejscem dla funkcji globalnych:

- blokada aplikacji,
- PIN,
- biometria,
- sejf,
- automatyczne szyfrowanie,
- kod odzyskiwania,
- zmiana PIN-u,
- reset sejfu,
- informacje o prywatności.

### Menu pojedynczego dokumentu

Menu dokumentu jest miejscem dla akcji na jednym pliku:

- zaszyfruj,
- odszyfruj,
- przenieś do sejfu,
- zmień kategorię,
- dodaj tagi w późniejszej wersji Pro,
- zastosuj sugerowaną nazwę,
- zmień nazwę,
- udostępnij,
- usuń.

### Ekran listy dokumentów

Lista dokumentów powinna obsługiwać:

- wyszukiwanie,
- kategorie,
- tagi w późniejszej wersji Pro,
- sortowanie,
- status OCR,
- status szyfrowania,
- filtr `Sejf`.

### Ekran szczegółów dokumentu

Szczegóły dokumentu powinny pokazywać:

- nazwę,
- kategorię,
- tagi w późniejszej wersji Pro,
- tekst OCR,
- status szyfrowania,
- akcje bezpieczeństwa,
- akcje organizacyjne.

## Roadmapa etapami

Najważniejsza zasada: nie wdrażać całego planu naraz. BeamDocs powinno rosnąć etapami, gdzie każda wersja Pro daje użytkownikowi kompletną, zrozumiałą wartość.

Lepsze jest dowiezienie małego, dopracowanego pakietu niż równoczesne budowanie smart naming, tagów, PIN-u, sejfu, szyfrowania i recovery. Szczególnie funkcje bezpieczeństwa powinny być wdrażane ostrożnie, bo mają większe ryzyko błędów i utraty zaufania.

### v1 Pro - Smart Naming + Kategorie

Status: **częściowo gotowe**. OCR w tle, tekst OCR w bazie i pełnotekstowe wyszukiwanie Pro są już zaimplementowane. Brakuje jeszcze generowania nazw z treści OCR oraz modelu kategorii dokumentów.

Cel: szybki efekt użytkowy i łatwa do zrozumienia wartość Pro.

Zakres:

- analiza tekstu OCR - fundament gotowy przez `OcrWorker`,
- wykrywanie daty - planowane,
- wykrywanie typu dokumentu - planowane,
- wykrywanie nazwy firmy lub instytucji - planowane,
- generowanie sugestii nazwy z OCR - planowane,
- możliwość zaakceptowania lub edycji nazwy - częściowo gotowe, bo Pro ma już dialog nazwy przed zapisem,
- zapis sugestii w bazie - planowane,
- pole `category` w bazie - planowane,
- kategorie startowe - planowane,
- lokalny klasyfikator regułowy - planowane,
- UI kategorii na karcie dokumentu - planowane,
- filtr kategorii na liście - planowane,
- ręczna zmiana kategorii - planowane.

Dlaczego to pierwsze:

- zwykły użytkownik od razu rozumie automatyczną nazwę i kategorię,
- funkcja daje szybki efekt po każdym skanie,
- dobrze wykorzystuje istniejący OCR,
- jest mniej ryzykowna niż sejf i szyfrowanie,
- tworzy mocny pierwszy powód do zakupu Pro.

Efekt:

BeamDocs przestaje być tylko skanerem, a zaczyna być inteligentnym lokalnym archiwum. Użytkownik widzi wartość Pro natychmiast: dokumenty same dostają sensowne nazwy i typy.

### v2 Pro - Sortowanie + Filtry + PIN/Biometria

Status: **częściowo gotowe**. Zaawansowane sortowanie, paywall dla sortowania i pełnotekstowe wyszukiwanie Pro już istnieją. PIN, biometria i blokada aplikacji są nadal planowane.

Cel: rozbudować organizację dokumentów i dodać pierwszą, prostą warstwę bezpieczeństwa.

Zakres:

- sortowanie po typie dokumentu - planowane po dodaniu kategorii,
- sortowanie po dacie dodania - gotowe,
- sortowanie po dacie wykrytej w dokumencie - planowane,
- filtrowanie po kategoriach - planowane po dodaniu kategorii,
- filtr dokumentów bez kategorii - planowane,
- lepsze wyszukiwanie po OCR i metadanych - częściowo gotowe, OCR search jest dostępny dla Pro,
- ekran konfiguracji PIN-u - planowane,
- blokada przy starcie aplikacji - planowane,
- opcjonalna blokada po czasie - planowane,
- integracja z biometrią - planowane,
- ustawienia prywatności i bezpieczeństwa - częściowo gotowe jako Privacy & Transparency,
- paywall dla Pro - gotowe.

Dlaczego to drugie:

- sortowanie i filtry stają się ważniejsze dopiero, gdy użytkownik ma więcej dokumentów,
- PIN i biometria są proste do zrozumienia,
- blokada aplikacji daje poczucie bezpieczeństwa bez komplikacji pełnego szyfrowania,
- to dobry etap po Smart Naming i kategoriach, bo wzmacnia codzienne użycie aplikacji.

Efekt:

Pro ma dwa czytelne filary: lepszy porządek i podstawową ochronę dostępu do aplikacji.

### v3 Pro - Vault + Szyfrowanie + Recovery

Status: **planowane**. W obecnym kodzie nie ma jeszcze pól `isEncrypted` / `isInVault`, PIN-u, biometrii, Keystore, sejfu ani szyfrowania dokumentów.

Cel: pełna warstwa bezpieczeństwa dla najbardziej prywatnych dokumentów.

Zakres:

- sejf dokumentów,
- szyfrowanie pojedynczego dokumentu,
- akcja `Zaszyfruj`,
- akcja `Odszyfruj`,
- akcja `Przenieś do sejfu`,
- automatyczne szyfrowanie nowych dokumentów,
- status szyfrowania w bazie,
- odblokowanie przed podglądem lub udostępnieniem,
- generowanie kodu odzyskiwania,
- ekran potwierdzenia zapisania kodu,
- flow `Nie pamiętam PIN-u`,
- odzyskiwanie przez kod,
- odzyskiwanie przez biometrię, jeśli była włączona,
- generowanie nowego kodu po odzyskaniu,
- reset sejfu bez odzyskania danych,
- obsługa błędów i utraty dostępu,
- jasne komunikaty UX.

Dlaczego to trzecie:

- szyfrowanie jest najtrudniejszą i najbardziej wrażliwą częścią planu,
- błędy w tej warstwie mogą wpływać na dostęp do dokumentów,
- recovery musi być zaprojektowane i przetestowane bardzo ostrożnie,
- funkcja ma największą wartość, gdy użytkownik ma już archiwum i ufa aplikacji.

Efekt:

BeamDocs Pro ma pełny pakiet bezpieczeństwa: blokadę, sejf, szyfrowanie, kod odzyskiwania i opcjonalną biometrię.

### vNext Pro - Tagi i zaawansowana organizacja

Cel: dodać elastyczną organizację dla użytkowników z większym archiwum.

Zakres:

- ręczne tagi,
- sugestie tagów z OCR,
- filtrowanie po tagach,
- łączenie filtrów kategorii i tagów,
- widok dokumentów wymagających uporządkowania.

Dlaczego później:

- tagi są fajne, ale mniej oczywiste niż kategorie,
- część użytkowników nigdy ich nie użyje,
- mają sens dopiero przy większej liczbie dokumentów,
- nie powinny opóźniać Smart Naming, kategorii ani bezpieczeństwa.

Efekt:

BeamDocs dostaje bardziej zaawansowaną organizację, ale dopiero wtedy, gdy podstawowe funkcje Pro są już stabilne.

### Stały etap - Polishing i komunikacja Pro

Ten etap powinien towarzyszyć każdej wersji, nie być dopiero na końcu.

Zakres:

- ekran Pro z jasnym podziałem funkcji,
- komunikaty `Bez konta`, `Bez chmury`, `Lokalnie na urządzeniu`,
- sekcja edukacyjna w ustawieniach,
- lokalizacje tekstów,
- testy edge case dla każdej wersji,
- proste wyjaśnienie różnicy między blokadą aplikacji a szyfrowaniem.

## Najważniejsze decyzje produktowe

- Globalne funkcje bezpieczeństwa powinny być w ustawieniach.
- Akcje dotyczące jednego dokumentu powinny być w menu dokumentu i na ekranie szczegółów.
- PIN jest podstawą dostępu.
- Biometria jest wygodną alternatywą i metodą odzyskania dostępu tylko wtedy, gdy była wcześniej włączona.
- Kod odzyskiwania jest główną metodą odzyskiwania PIN-u bez konta i chmury.
- Bez PIN-u, biometrii i kodu odzyskiwania nie da się odzyskać zaszyfrowanych dokumentów.
- Szyfrowanie powinno być funkcją Pro.
- Smart Naming i kategorie powinny wejść przed pełnym sejfem, bo szybciej poprawiają codzienny UX.
- BeamDocs powinno komunikować bezpieczeństwo prostym językiem, bez przesadzonych obietnic.

## Proponowany pakiet Pro

Nazwa pakietu:

**BeamDocs Pro**

Główne filary:

- **Smart Archive** - automatyczne nazwy, kategorie, inteligentne sortowanie i późniejsze tagi,
- **Private Vault** - PIN, biometria, kod odzyskiwania, sejf i szyfrowanie.

Proponowany tekst na paywall:

**Odblokuj BeamDocs Pro**

Automatycznie porządkuj dokumenty i chroń prywatne pliki lokalnie na urządzeniu.

Funkcje:

- inteligentne nazwy z OCR,
- automatyczne kategorie,
- lepsze sortowanie i filtry,
- późniejsze tagi,
- blokada PIN-em,
- odblokowanie biometrią,
- prywatny sejf,
- szyfrowanie dokumentów,
- kod odzyskiwania.

Hasło:

**Bez konta. Bez chmury. Twoje dokumenty zostają u Ciebie.**

---

## Część 2 - techniczny addendum bezpieczeństwa

Poniższa część opisuje docelową architekturę dla funkcji bezpieczeństwa z etapu `v3 Pro - Vault + Szyfrowanie + Recovery`. Nie jest to zakres pierwszej wersji Pro.

# BeamDocs — Architecture Addendum: Encryption, Key Handling and Memory Cleanup

Ten dokument doprecyzowuje część architektury BeamDocs związaną z szyfrowaniem, przechowywaniem kluczy, sesją odblokowania oraz czyszczeniem danych wrażliwych z pamięci.

## Cel

BeamDocs ma pozostać aplikacją privacy-first i offline-first. Oznacza to, że dokumenty użytkownika powinny być przechowywane lokalnie, klucze mają być chronione przez Android Keystore, a odszyfrowane dane powinny pozostawać w pamięci tylko tak długo, jak to jest konieczne.

Dla plików lokalnych najbezpieczniejszy kierunek to połączenie prywatnej pamięci aplikacji z kluczami przechowywanymi w Android Keystore, zamiast polegania na publicznym storage lub własnym, improwizowanym systemie sekretów.

## Miejsce w roadmapie BeamDocs

To addendum opisuje docelową architekturę dla **v3 Pro – Vault + Szyfrowanie + Recovery**. Wcześniejsze etapy Pro powinny skupić się na funkcjach Smart Archive i podstawowej blokadzie aplikacji:

- **v1 Pro**: Smart Naming + Kategorie  
- **v2 Pro**: Sortowanie + Filtry + PIN/Biometria  
- **v3 Pro**: Vault + Szyfrowanie + Recovery (ten dokument)

Dzięki temu najcięższa warstwa bezpieczeństwa jest wdrażana dopiero wtedy, gdy aplikacja ma już stabilne podstawy funkcjonalne i realne archiwum dokumentów.

## Rekomendowana architektura

Architektura powinna być rozdzielona na cztery warstwy:

- `DocumentRepository` — zapis i odczyt metadanych dokumentów w Room.  
- `DocumentStorageManager` — zapis fizycznych plików PDF do internal storage.  
- `DocumentCryptoManager` — szyfrowanie i odszyfrowywanie pojedynczych dokumentów.  
- `VaultSessionManager` — krótka sesja dostępu do funkcji chronionych po PIN-ie lub biometrii.

Taki podział upraszcza testowanie i pozwala nie mieszać logiki Room, logiki plików i logiki bezpieczeństwa w jednej klasie.

## Gdzie trzymać pliki

Zwykłe dokumenty i dokumenty zaszyfrowane powinny być przechowywane w prywatnej pamięci aplikacji (`internal storage`), a nie w publicznym katalogu typu `Downloads`.  
W Room warto trzymać wyłącznie metadane, np.:

- `id`
- `displayName`
- `filePath`
- `isEncrypted`
- `isInVault`
- `ocrText`
- `category`
- `createdAt`
- `updatedAt`

## Klucze i szyfrowanie

Podstawą powinien być **Android Keystore**, który pozwala generować i przechowywać nieeksportowalne klucze aplikacji.  
PIN nie powinien być traktowany jako zwykły tekstowy sekret do bezpośredniego szyfrowania plików; powinien raczej służyć do autoryzacji dostępu do operacji chronionych lub do odblokowania krótkiej sesji bezpieczeństwa.

### Status Jetpack Security i EncryptedFile

Historycznie najprostszym rozwiązaniem do szyfrowania plików lokalnych były klasy z biblioteki `androidx.security:security-crypto`, takie jak:

- `EncryptedFile`
- `EncryptedSharedPreferences`
- `MasterKey`

Cała biblioteka `security-crypto` została jednak oznaczona jako **deprecated**, co oznacza brak dalszego rozwoju i konieczność planowania migracji na inne rozwiązania.

Oficjalne dokumenty Androida rekomendują obecnie korzystanie z `javax.crypto.KeyGenerator` i Android Keystore bezpośrednio, zamiast polegania na wysokopoziomowych wrapperach z Jetpack Security.  
Dokumentacja `EncryptedFile` dodatkowo ostrzega, aby nie obejmować zaszyfrowanych plików automatycznym backupem, ponieważ po przywróceniu na innym urządzeniu może brakować odpowiadającego klucza i pliki staną się nieczytelne.

W praktyce oznacza to, że:

- możesz użyć `EncryptedFile` jako rozwiązania przejściowego / w MVP,  
- ale powinieneś zakładać migrację na własną warstwę kryptograficzną opartą bezpośrednio na Android Keystore,  
- katalog z zaszyfrowanymi plikami powinien być wykluczony z backupu.

## Model sesji odblokowania

Najbezpieczniej nie trzymać odszyfrowanego klucza lub plaintextu długo w pamięci.  
Lepszy model to krótka **sesja odblokowania sejfu**:

1. Użytkownik podaje PIN lub używa biometrii.  
2. Aplikacja otwiera sesję dostępu do operacji chronionych.  
3. Sesja istnieje tylko w pamięci RAM (np. flaga `isUnlocked` i ewentualny krótko żyjący klucz sesyjny).  
4. Po zejściu aplikacji do tła sesja jest zamykana.  
5. Po powrocie użytkownik autoryzuje się ponownie.

Taki model ogranicza ryzyko pozostawienia odszyfrowanych danych w pamięci procesu dłużej niż to konieczne.

## Czyszczenie danych z pamięci

Android nie gwarantuje automatycznego wyczyszczenia danych wrażliwych z pamięci przy przejściu aplikacji do tła, dlatego cleanup musi być wykonany **jawnie** w logice aplikacji.  
Nie należy polegać na `onDestroy()`, ponieważ ten callback nie jest niezawodnym miejscem cleanupu i może nie zostać wywołany w scenariuszu background/kill.

Najbezpieczniejszy wzorzec dla BeamDocs:

- zamykać sesję sejfu przy przejściu aplikacji do background,  
- czyścić bufory z danymi odszyfrowanymi,  
- zerować tablice bajtów lub znaków, jeśli są używane do przechowywania danych wrażliwych,  
- wymuszać ponowną autoryzację przy powrocie do chronionych ekranów.

## Jakich eventów użyć

Dla poziomu ekranu / Activity sensownym miejscem na większy cleanup jest `onStop()`, bo lepiej odpowiada momentowi, gdy ekran przestaje być widoczny.  
`onPause()` bywa zbyt wczesne i może uruchamiać się także przy krótkich przejściach (dialog, systemowy prompt).

Na poziomie całej aplikacji warto reagować również na sygnały związane z pamięcią, np. `onTrimMemory()` przez `ComponentCallbacks2`, aby mieć dodatkowy mechanizm ochrony przy zejściu procesu do tła albo presji pamięci.  
Dla scenariusza „app poszła kompletnie w tło” szczególnie przydatny jest poziom `TRIM_MEMORY_UI_HIDDEN`, który oznacza, że wszystkie komponenty UI są ukryte.

## Rekomendowany wzorzec w BeamDocs

Praktyczny model działania:

- `AppLifecycleObserver` nasłuchuje przejścia aplikacji do tła (np. przez `ProcessLifecycleOwner`).  
- `VaultSessionManager` trzyma tymczasowy stan `isUnlocked` tylko in-memory.  
- Przy `app -> background` wywoływane jest `vaultSessionManager.lock()`.  
- `DocumentCryptoManager` odszyfrowuje dokument tylko na czas podglądu, eksportu albo udostępnienia.  
- Po zakończeniu operacji bufor jest czyszczony, a plik tymczasowy usuwany.

To jest prostsze i bezpieczniejsze niż utrzymywanie „odblokowanego sejfu” przez długi czas.

## Dodatkowe zabezpieczenia

Na ekranach wrażliwych warto rozważyć:

- `FLAG_SECURE` – blokada screenshotów i podglądu w recent apps,  
- brak logowania PIN-u, kluczy, plaintextu, ścieżek do tymczasowo odszyfrowanych plików ani danych OCR dokumentów prywatnych.

W komunikacji z użytkownikiem trzeba jasno rozdzielić dwa poziomy bezpieczeństwa:

- **blokada aplikacji** — chroni dostęp do interfejsu,  
- **szyfrowanie dokumentów** — chroni same pliki.

To nie są te same funkcje i powinny być opisane osobno także w ustawieniach aplikacji i w materiale marketingowym.

## Ograniczenia recovery code

Kod odzyskiwania jest częścią **lokalnego** modelu bezpieczeństwa aplikacji. Może pomóc odzyskać dostęp do zaszyfrowanych dokumentów na **tym samym urządzeniu i w tej samej instalacji**, jeśli użytkownik zapomni PIN-u, ale:

- nie jest chmurowym backupem,  
- nie jest powiązany z kontem użytkownika,  
- **nie gwarantuje odzyskania danych** po utracie urządzenia, factory reset, reinstalacji aplikacji lub ręcznym wyczyszczeniu danych.

To ograniczenie trzeba jasno komunikować w UX i w polityce prywatności, aby nie obiecać użytkownikowi niemożliwego.

## Rekomendacja etapowa

Najrozsądniejszy plan wdrożenia tej architektury w ramach roadmapy Pro wygląda tak:

### v1 Pro — Smart Naming + Kategorie

- wykorzystanie istniejącego OCR,  
- analiza tekstu w celu wykrywania daty, typu dokumentu i nazwy firmy,  
- generowanie sugestii nazwy dokumentu,  
- możliwość zaakceptowania lub edycji sugestii,  
- wprowadzenie pola `category` i prostego klasyfikatora regułowego.

### v2 Pro — Sortowanie + Filtry + PIN/Biometria

- sortowanie po typie dokumentu, dacie dodania i dacie wykrytej w treści,  
- filtrowanie po kategoriach i dokumentach bez kategorii,  
- ulepszone wyszukiwanie po metadanych,  
- ekran konfiguracji PIN-u,  
- blokada aplikacji przy starcie i opcjonalnie po czasie,  
- integracja z biometrią.

### v3 Pro — Vault + Szyfrowanie + Recovery (to addendum)

- sejf dokumentów i status `isInVault`,  
- szyfrowanie pojedynczego dokumentu i automatyczne szyfrowanie nowych plików,  
- status szyfrowania w bazie,  
- odblokowywanie dokumentu przed podglądem lub udostępnieniem,  
- generowanie kodu odzyskiwania,  
- flow „Nie pamiętam PIN-u” z użyciem recovery code i biometrii (jeśli była włączona),  
- reset sejfu bez odzyskania danych,  
- pełny cleanup sesji i pamięci przy backgroundzie aplikacji.

## Najważniejsze decyzje architektoniczne

- Klucze trzymać w Android Keystore, nie w zwykłych preferencjach ani plikach.  
- Dokumenty chronione trzymać w internal storage, nie w publicznym katalogu.  
- PIN nie powinien być bezpośrednim kluczem szyfrującym; służy do autoryzacji i odblokowania sesji.  
- Odszyfrowane dane i tymczasowe klucze trzymać w RAM tylko przez krótki czas.  
- Cleanup uruchamiać przy zejściu aplikacji do tła; nie polegać na `onDestroy()`.  
- `androidx.security:security-crypto` (w tym `EncryptedFile` i `EncryptedSharedPreferences`) jest deprecated, więc warto planować migrację na Keystore + własną warstwę kryptograficzną.  
- Recovery code działa tylko w ramach lokalnego modelu bezpieczeństwa i nie zastępuje backupu w chmurze.

## Krótki wniosek

Dla BeamDocs najlepszy model to:  
**Android Keystore + internal storage + krótka sesja odblokowania sejfu + jawne czyszczenie pamięci przy backgroundzie aplikacji**, wdrażane dopiero na etapie **v3 Pro – Vault + Szyfrowanie + Recovery**.

Taka architektura jest zgodna z privacy-first, skaluje się lepiej niż proste „trzymanie klucza w pamięci bez kontroli” i daje dobrą bazę pod bezpieczny recovery flow bez fałszywych obietnic względem użytkownika.
