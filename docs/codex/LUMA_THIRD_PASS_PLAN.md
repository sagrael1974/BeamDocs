# BeamDocs — trzecie porównanie z Luma: tytuły, statusy, nagłówek dnia, miniatury

**Closed — not part of the default read path.** Closed 2026-10-01 (#155, #156). Current rules live in the owner documents (`docs/README.md`).

Data: 2026-09-30. Status: zamknięty - S1-S5 scalone 2026-10-01 (#155, #156).
Podstawa: screenshoty Luma i BeamDocs (dark, DE) od Rafaela z 2026-09-30.
Rafael wybrał cztery punkty. Dla tytułów wybrał wariant A (reguła działa też przy wyświetlaniu).

## Materiały referencyjne

Screeny z 2026-09-30 nie są w repo. Plan jest źródłem prawdy, screen tylko ilustracją.

- **S1:** screeny niepotrzebne.
- **S2–S5:** przed probe poproś Rafaela o screen **Lumy** (Start, dark, DE). Pokazuje nagłówek
  `Morgen / Donnerstag`, status jako ikona i kolorowy tekst oraz proporcje pisma.
- **Screena BeamDocs nie proś.** Pokazuje prywatne dokumenty Rafaela. Baseline BeamDocs powstaje
  w S2 na syntetycznej bibliotece.
- Otrzymanych screenów nie zapisuj w repo ani w `qa/` i nie wysyłaj do zewnętrznych usług.

## Cel

1. Każdy tytuł dokumentu zaczyna się od wielkiej litery, tak jak w Lumie. Dotyczy to też nazw
   wpisanych przez użytkownika i nazw importowanych PDF.
2. Wiersz statusu karty bez pigułek: ikona i kolor tekstu, jak zegar i bursztynowa godzina w Lumie.
3. Nagłówek dnia z dwóch części: `Heute / Mittwoch`.
4. Miniatury (białe kartki) przygaszone w trybie ciemnym, żeby nie były najjaśniejszym
   elementem ekranu.
5. Hierarchia rozmiarów pisma jak w Lumie: nagłówek dnia większy od tytułu dokumentu, status
   w rozmiarze meta.

## Stan w kodzie (sprawdzony 2026-09-30 na 5c97e875)

- `DocumentDisplayNameResolver.normalizeGeneratedTitleCasing` podnosi pierwszą literę tylko dla
  `GENERATED`, i tylko gdy wszystkie litery mają jedną wielkość. `USER`/`SMART_APPLIED` są
  pokazywane tak, jak je zapisano.
- Import przechodzi przez PostScan: `PostScanNamingPolicy.allowsNameSuggestion` wyłącza sugestię
  dla importu, a `SavePostScanReviewUseCase` zapisuje nazwę jako `USER`. Dlatego nazwa pliku
  importowanego zostaje małymi literami.
- Resolvera używają tylko lista (`DocumentUiModel.kt:90`) i udostępnianie
  (`DocumentShareMapping.kt:25`). Szczegóły (`DocumentDetailUiModel.kt:127`), viewer
  (`PdfViewerViewModel.kt:198`) i dialog zmiany nazwy (`DocumentDetailEnrichmentLoader.kt:141`)
  biorą `DisplayNameFormatter` bezpośrednio. Już dziś ten sam dokument może więc mieć inną nazwę
  na liście i w szczegółach.
- Żadne pole tekstowe nie ustawia `KeyboardCapitalization` (`PostScanNameField`,
  `DetailRenameDialog`).
- Status karty: `DocumentCardStatuses.kt`, gdzie `DocumentStatusChip` = `Surface` pill. Termin ma
  kolory `badgeDeadlineContainer/Content`, zaległość `overdueContainer/Content`, podpisana kopia
  `surfaceRaised` + `textSub`. Gwiazdka jest już bez tła (#153).
- Nagłówek dnia: `DocumentListGroupHeader.kt`, jeden renderer dla wszystkich list. Today/Yesterday
  mają `textPrimary` (etap 4 z `LUMA_VISUAL_POLISH_PLAN.md`, bez zmiany rozmiaru).
- Miniatura: `BeamThumbnail` w `:core:ui` (`core/ui/.../components/BeamThumbnail.kt`), wołana przez
  `DocumentCardThumbnail`.
- Rozmiary pisma (`BeamDocumentListType` w `Type.kt`) wobec Lumy (szacunek z pikseli tego samego
  telefonu):

  | Rola | Luma | BeamDocs |
  |---|---|---|
  | Tytuł sekcji | ~22 sp bold | 22 sp SemiBold (`titleLarge`) |
  | Tytuł karty | ~17 sp | 16 sp Medium (`cardTitle`) |
  | Meta | ~15 sp | 14 sp (`cardMeta`) |
  | Nagłówek dnia | ~20 sp | 14 sp Medium (`dayHeading`) |
  | Status | = meta | 13 sp Medium (`cardStatus`) |

  U nas nagłówek dnia jest najmniejszym tekstem listy i przegrywa z tytułem dokumentu. Jedynymi
  konsumentami są `DocumentListGroupHeader` (`dayHeading`) i `DocumentCardStatuses` (`cardStatus`).

## Granice

- Bez zmian tras, danych Room, migracji, kluczy lokalizacji, OCR, reguł Smart, harmonogramu
  przypomnień, semantyki sortowania i grupowania.
- Tytuły: zmienia się to, co zapisuje PostScan, zmiana nazwy i zatwierdzenie sugestii
  (obszar chroniony scan/import/save). Zakres zatwierdzony przez Rafaela 2026-09-30.
  Istniejące rekordy **nie** są migrowane: wariant A obejmuje je przy wyświetlaniu.
- Reguła wielkiej litery ma jedno miejsce implementacji. Zapis i wyświetlanie ją wołają, nie
  kopiują.
- Statusy: teksty, kolejność, opisy TalkBack i słowa (`ReminderDueWording`) bez zmian. Zmienia się
  tylko ich forma. Wybór chipów B z #152 zostaje zastąpiony (supersede w `BeamDocs_UI_System.md`).
- Nagłówek dnia: bez nowych kluczy stringów. Nazwa dnia tygodnia pochodzi z `java.time` w locale
  konfiguracji, a separator ` / ` jest znakiem, nie tłumaczeniem. Waga bez zmian.
  Rozmiar rośnie (S3). To zastępuje decyzję z etapu 4 `LUMA_VISUAL_POLISH_PLAN.md` („bez zmiany
  rozmiaru”), zatwierdzone przez Rafaela 2026-09-30. Supersede trafi do `BeamDocs_UI_System.md`.
- Pozostałe rozmiary (tytuł sekcji, tytuł karty, meta) bez zmian. Tytuł karty 16 → 17 sp jest na
  granicy widoczności, a przy 200 % kosztuje miejsce.
- QA wyłącznie na syntetycznej bibliotece (probe). Nigdy na prywatnych dokumentach Rafaela.

## Slice'y

### S1. Wielka pierwsza litera tytułu (osobny PR)

Reguła `TitleFirstLetter.apply(title, locale)` w `domain/documents/.../naming/`. Jeśli pierwsze
słowo zawierające litery ma wszystkie litery małe, jego pierwsza litera przechodzi na `titlecase`.
Reszta nazwy się nie zmienia.

| Wejście | Wynik |
|---|---|
| `bilet` | `Bilet` |
| `faktura ABC` | `Faktura ABC` |
| `iPhone rachunek` | bez zmian |
| `eBay zamówienie` | bez zmian |
| `2024 umowa` | `2024 Umowa` |
| `ćwiczenia` | `Ćwiczenia` |
| `FAKTURA` (`GENERATED`) | jak dziś: `Faktura`, bo obecna normalizacja resolvera zostaje |

Zapis:
- `SavePostScanReviewUseCase`: nazwa po skanie i imporcie.
- Zmiana nazwy w szczegółach (`renameDocument`).
- Zatwierdzenie sugestii (`DocumentSmartOrganizationCommands`, `SMART_APPLIED`).
- Pole po imporcie od razu pokazuje nazwę z wielką literą.
- `KeyboardCapitalization.Sentences` w `PostScanNameField` i `DetailRenameDialog`.

Wyświetlanie (wariant A):
- Resolver stosuje regułę dla każdego `nameSource`.
- Szczegóły, viewer i prefill dialogu zmiany nazwy przechodzą przez tę samą funkcję. Przy okazji
  znika rozjazd lista/szczegóły.

Do sprawdzenia w S1:
- Czy wyszukiwanie i sortowanie po nazwie porównują bez rozróżniania wielkości liter. Jeśli nie,
  zapisać jako ryzyko i nie ruszać w tym slice'ie.

Testy:
- Tabela reguły.
- Resolver dla trzech `nameSource`.
- PostScan save z importu (`bilet` → `Bilet`).
- Zmiana nazwy.
- Nazwa udostępnianej kopii.

### S2. Probe: warianty wizualne S3–S5 w jednym arkuszu

Gałąź `probe/luma-baseline` (istnieje lokalnie). Syntetyczne dokumenty, A065, dark/light,
PL/DE, 100/200%. Warianty do wyboru przez Rafaela:

- Nagłówek: druga część to **dzień tygodnia** (`Heute / Mittwoch`) albo **data**
  (`Heute / 30. Sep`). Tylko Heute/Gestern albo też dni z bieżącego tygodnia
  (`Montag / 28. Sep`).
- Rozmiar nagłówka dnia: 16 / 18 / 20 sp (rekomendacja 18), także przy 200 % w DE.
- Status: odstęp 12 dp między pozycjami albo separator ` · `.
- Miniatura: jasność 100 % / 90 % / 85 % w dark.

Wynik: litery wyborów zapisane w tym planie. Probe usunięty przed commitem.

**Wybór Rafaela (2026-10-01, rendery z A065 na syntetycznej bibliotece):**

- Nagłówek: **A18**. Dzień tygodnia tylko przy Heute/Gestern (`Heute / Donnerstag`); starsze dni
  bez zmian (`28. Sept.`). Rozmiar 18 sp. Odrzucone: 16 i 20 sp, data jako druga część (B),
  dni bieżącego tygodnia jako `Montag / 28. Sept.` (C).
- Status: **1**, odstęp 12 dp bez separatora. Separator ` · ` (2) przy 200 % zostawiał kropkę
  samą na końcu linii.
- Miniatura: **90 %** (Rafael, 2026-10-01, po S3/S4). Probe `probe/luma-third-pass` usunięty
  po S5.

### S3. Nagłówek dnia z dwóch części

- `DocumentListGroupHeader`: `AnnotatedString`, pierwsza część w obecnym kolorze, ` / ` i druga
  część w `textSub`.
- `contentDescription` = `Heute, Mittwoch`, żeby TalkBack nie czytał „slash”.
- `BeamDocumentListType.dayHeading`: 14 sp → wartość z S2 (rekomendacja 18 sp), `lineHeight`
  proporcjonalnie, waga Medium bez zmian. Odstępy `HeaderToCard`/`BeforeGroup` sprawdzone
  w renderze i ruszane tylko przez tokeny `BeamUi`.
- Zawijanie przy 200 % dalej zamiast ucięcia.
- Testy: etykieta dla PL/DE/EN, opis semantyczny, stara reguła koloru `isCurrentDay`, kontrakt
  hierarchii: `dayHeading.fontSize > cardTitle.fontSize`.

### S4. Status bez pigułek

`DocumentStatusChip` → `DocumentStatusMark`: `Row` bez `Surface`, ikona 16 dp (`documentChipIcon`)
i tekst.

| Status | Wygląd |
|---|---|
| Termin | ikona dzwonka + tekst w kolorze bursztynowym |
| Zaległy termin | ikona + tekst w kolorze overdue |
| Podpisana kopia | `BeamIcons.Signature` + `textSub` |

- Kolory treści sprawdzone na tle strony i karty w obu motywach: tekst ≥ 4.5:1, ikona ≥ 3:1. Jeśli
  obecne `badgeDeadlineContent` nie spełnia tego na tle strony, powstają nowe tokeny
  `statusDeadlineText`/`statusOverdueText` w `BeamColors`, a `*Container` zostają dla pozostałych
  konsumentów. Przed usunięciem tokena trzeba zrobić grep po wszystkich modułach.
- `DocumentListStatusContractTest` przechodzi z kontrastu na kontenerze na kontrast na tle.
- `BeamDocumentListType.cardStatus`: 13 sp → 14 sp (`lineHeight` 20 sp, jak `cardMeta`), waga
  Medium bez zmian. Kontrakt: `cardStatus.fontSize == cardMeta.fontSize`.
- `StatusLabelAndValue` (zawijanie `Po terminie · 31.08`) zostaje.
- Minimalna wysokość wiersza zostaje, żeby karta nie skakała.

### S5. Przygaszone miniatury w dark

- Token `thumbnailBrightness` w palecie: light `1.0`, dark = wartość z S2.
- `BeamThumbnail` nakłada `ColorFilter.colorMatrix` (skala RGB) tylko przy wartości < 1.
- Placeholder i odznaki OCR/zaznaczenia bez zmian, bo leżą poza obrazem.
- Test kontraktu tokena: light = 1.0, dark w zakresie 0.8–0.95.

## Kolejność i PR

1. S1: gałąź `codex/title-first-letter`, własny PR (zmiana zachowania, osobna recenzja).
2. S2 → S3 → S4 → S5 na `codex/luma-third-pass`, commit na slice, jeden PR.
3. Device QA na A065 po każdym PR, tag `device-ok/<data>-<temat>`.

## Weryfikacja

- Każdy slice: `:app:compileDebugKotlin`, `git diff --check`, testy jednostkowe dotkniętych
  modułów.
- Przed PR: `codex_check.ps1 -Mode kotlin` oraz `-Mode ui` (kotlin nie odpala lint).
  Gate na zasilaniu sieciowym (testy p95).
- Raw-`.dp` ratchet: nowe odstępy tylko z tokenów `BeamUi`.

## Ryzyka

- S1: nazwa udostępnianej kopii zmieni się z `bilet.pdf` na `Bilet.pdf`. To zamierzone, bo jest
  spójne z listą. Sortowanie po nazwie może rozjechać się z wyświetlaniem, jeśli porównuje
  z rozróżnianiem wielkości liter (sprawdzane w S1).
- S1: `titlecase` zależy od locale (tureckie `i`). Używamy locale konfiguracji, tak jak obecny
  resolver.
- S4: bez tła bursztynowy tekst na jasnym tle może nie mieć 4.5:1. Stąd ewentualne osobne tokeny.
- S5: filtr na obrazie może kolidować z cache Coil. Filtr jest w `Image`, nie w żądaniu, więc
  klucz cache się nie zmienia.
