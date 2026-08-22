# BeamDocs: Terminy - Jeden Plik Planu I Slice’y

## Summary

Status: implemented in code on 2026-06-07. This file remains the compact plan
and acceptance reference for the due-date feature.

The implemented flow covers Home upcoming due dates, the saved due dates list,
the calmer OCR due-date suggestion card, and the Home scan quick-actions menu.

## Key Changes

- Home shows max 3 overdue/upcoming due dates and opens the linked document.
- A dedicated saved due dates list groups all committed due dates by status and
  supports deletion with best-effort WorkManager cancellation.
- PostScanReview shows one strong OCR due-date suggestion with source context
  and `Add due date` / `Ignore` actions.
- Home keeps normal scan as a one-tap primary CTA and adds a compact menu for
  `Scan document` / `Import PDF`.
- No Room migration was required; existing reminder fields and indexes covered
  the implemented slices.

## File Content

### Current Baseline

- `Dodaj termin` działa w `PostScanReview`.
- Termin jest lokalny i user-confirmed.
- Data jest wybierana przez DatePicker.
- Przypomnienie ma opcje: none/same day/1/3/7 days.
- OCR może zasugerować mocny termin, ale nigdy nie tworzy go automatycznie.
- Przeszłe daty nie są wybieralne.
- Scheduling działa lokalnie przez WorkManager bez exact alarms.
- Termin może istnieć lokalnie bez aktywnego systemowego przypomnienia.

### Product Direction

- Obietnica: użytkownik skanuje dokument i może od razu dopilnować terminu.
- Najpierw pokazujemy zapisane terminy w istniejącym flow.
- Nie dodajemy jeszcze bottom navigation ani osobnej zakładki `Terminy`.
- Najbliższy rekomendowany implementation slice: Home sekcja `Nadchodzące terminy`.

### Status Semantics

- `today` oznacza lokalną datę kalendarzową według device timezone, liczona na poziomie dnia, bez godzin i minut.
- `Po terminie`: `dueDate < today`.
- `Dziś`: `dueDate == today`.
- `Jutro`: `dueDate == today + 1 day`.
- `Nadchodzące`: `today <= dueDate <= today + 7 days`.
- `Później`: `dueDate > today + 7 days`.
- `Dziś` i `Jutro` są podstatusami prezentacyjnymi w obrębie grupy `Nadchodzące`; nie tworzą osobnych sekcji grupowania na liście.
- Dla grupowania w Slice 02:
  - `Po terminie` zawiera tylko `dueDate < today`.
  - `Nadchodzące` zawiera `today <= dueDate <= today + 7 days`.
  - `Później` zawiera `dueDate > today + 7 days`.
- Status jest wyliczany względem lokalnej daty urządzenia.
- Status nie zależy od WorkManager, permission state ani tego, czy aktywne przypomnienie jest zaplanowane.

## Slice 01: Home Nadchodzące Terminy

**Goal**

Użytkownik po wejściu do aplikacji widzi najbliższe ważne terminy bez szukania ich w dokumentach.

**Behavior**

- Home pokazuje maks. 3 najbliższe terminy z grup `Po terminie` i `Nadchodzące`.
- Sortowanie: najpierw `Po terminie` rosnąco po `dueDate`, potem `Nadchodzące` rosnąco po `dueDate`.
- Item pokazuje tytuł terminu, nazwę dokumentu, datę i status.
- Tap w item otwiera powiązany `Document Detail`.
- Jeśli brak terminów z grup `Po terminie` i `Nadchodzące`, sekcja jest ukryta.
- Status jest tekstowy; kolor jest opcjonalnym wsparciem wizualnym.

**Acceptance Criteria**

- Home pokazuje maks. 3 terminy.
- Home nie pokazuje terminów z grupy `Później`.
- Każdy item pokazuje: tytuł terminu, nazwę dokumentu, datę i status.
- Terminy są posortowane według reguł z `Behavior`.
- Tap w item otwiera powiązany dokument.
- Przy braku terminów z grup `Po terminie` i `Nadchodzące` sekcja nie zajmuje miejsca na Home.
- Home nie pozwala edytować ani usuwać terminu.

**Out Of Scope**

- Osobny ekran/lista wszystkich terminów.
- Edycja i usuwanie terminów z Home.
- Bottom navigation.
- Osobna zakładka `Terminy`.
- Zmiany w OCR suggestion card.

## Slice 02: Lista Zapisanych Terminów

**Goal**

Użytkownik może zobaczyć wszystkie zapisane terminy w jednym miejscu, gdy sekcja Home nie wystarcza.

**Behavior**

- Wejście z Home przez `Zobacz wszystkie`.
- Link `Zobacz wszystkie` pojawia się tylko, gdy istnieje więcej zapisanych terminów niż Home aktualnie pokazuje.
- Lista pokazuje wszystkie zapisane terminy.
- Grupy: `Po terminie`, `Nadchodzące`, `Później`.
- Status wynika z `dueDate`, zgodnie z `Status Semantics`.
- W każdej grupie sortowanie jest rosnące po `dueDate`.
- Tap w item otwiera powiązany `Document Detail`.
- Użytkownik może usunąć termin z listy.

**Acceptance Criteria**

- Home ma wejście `Zobacz wszystkie`, jeśli istnieje więcej zapisanych terminów niż pokazane na Home.
- Lista pokazuje wszystkie terminy.
- Terminy są pogrupowane według `Status Semantics`.
- W każdej grupie sortowanie jest rosnące po `dueDate`.
- Tap w item otwiera powiązany dokument.
- Użytkownik może usunąć termin z listy.
- Usunięcie terminu usuwa lokalny rekord terminu i wykonuje best-effort cleanup powiązanego scheduling work; źródłem prawdy pozostaje lokalny stan terminu, nie WorkManager.

**Out Of Scope**

- Bottom navigation.
- Zaawansowane filtry.
- Kalendarz miesięczny.
- Wiele widoków listy.
- Edycja terminu.

**Deferred Note**

- Edycja terminu może użyć istniejącego bottom sheetu w osobnym późniejszym slice, po potwierdzeniu, że reuse nie komplikuje PostScanReview draft lifecycle.

## Slice 03: Lepsza Karta Sugestii OCR

**Goal**

Sugestia OCR w `PostScanReview` ma wyglądać bardziej wiarygodnie i spokojnie oraz jasno pokazywać, dlaczego aplikacja proponuje termin.

**Behavior**

- Karta pokazuje spokojną sugestię, np. `Możliwy termin płatności: 15.06.2026`.
- Karta pokazuje krótki kontekst źródła, np. `Wykryto z tekstu: zahlbar innerhalb 7 Tagen`.
- Akcje: `Dodaj termin`, `Ignoruj`.
- `Dodaj termin` otwiera istniejący bottom sheet z prefilled date.
- OCR nadal tylko prefilluje datę; użytkownik musi potwierdzić zapis.

**Acceptance Criteria**

- Karta pojawia się tylko dla jednego mocnego kandydata.
- Karta nie pojawia się przy kilku konkurujących datach.
- Karta nie pojawia się przy słabym OCR.
- `Dodaj termin` otwiera bottom sheet z datą z OCR.
- `Ignoruj` usuwa sugestię z bieżącego review flow.
- `Save document` pozostaje jedyną sticky primary CTA.

**Out Of Scope**

- Automatyczne tworzenie terminu.
- Zmiana progu OCR bez testów regresji.
- Nowy ekran terminów.
- Zmiany w scheduling.

## Slice 04: Quick Actions W Menu Skanu

**Goal**

Użytkownik ma szybszy dostęp do wariantów wejścia bez osłabiania głównej akcji `Skanuj`.

**Behavior**

- Główna akcja `Skanuj` nadal uruchamia zwykły scan.
- Quick actions są późniejszym dodatkiem ergonomicznym.
- Opcje startowe: `Skanuj dokument`, `Importuj PDF`.
- `Importuj zdjęcie` zostaje opcją późniejszą, jeśli pasuje do flow.

**Acceptance Criteria**

- Primary scan action nadal działa jednym tapnięciem.
- Quick actions nie blokują ani nie zastępują głównego skanu.
- Opcje są lokalizowane.
- Menu jest czytelne w PL/DE i przy 150%/200% font scale.
- Nie zmienia się save/discard flow w `PostScanReview`.

**Out Of Scope**

- Terminy.
- OCR suggestion card.
- Nowa bottom navigation.
- Import zdjęć, jeśli wymaga osobnego pipeline’u OCR/import.

## Decisions

### Locked UX Decisions

- Home empty state dla terminów: ukryty, bez mini-sekcji.
- Status terminu: wyliczany z `dueDate`, nie z reminder state.
- `Dziś` i `Jutro`: podstatusy prezentacyjne, nie osobne grupy.
- Tap w termin: otwiera `Document Detail`, nie konkretne miejsce w PDF.
- Home: tylko podgląd, bez edycji/usuwania.
- Slice 02 edycja: deferred.
- Wiele terminów dla jednego dokumentu: UI traktuje każdy termin jako osobny item.

### Deferred Architecture/Product Decisions

- Czy dodać widoczny folder/kategorię `Terminy`.
- Czy dodać osobną zakładkę `Terminy` w bottom navigation.
- Czy status ma dostać mocniejsze kolory/ikony.
- Czy obsługiwać wiele reminderów dla jednego terminu.
- Czy quick actions mają być long-press, overflow menu, czy sheet.
- Czy późniejsze `Violation Notice Intelligence` powinno tworzyć osobną kategorię/folder `Mandaty i opłaty`.

## Test Plan

- Ten krok dokumentacyjny:
  - `git diff --check`.

- Przy implementacji Slice 01:
  - repository/UI-state tests dla maks. 3 terminów, sortowania i ukrytego empty state,
  - tests dla statusów: `Po terminie`, `Dziś`, `Jutro`, `Nadchodzące`, `Później`,
  - smoke Home PL/DE, light/dark, 150%/200% font scale,
  - `:app:compileDebugKotlin --console=plain`.

- Przy implementacji Slice 02:
  - tests dla grupowania `Po terminie` / `Nadchodzące` / `Później`,
  - tests dla usuwania terminu i best-effort anulowania scheduling work,
  - smoke listy PL/DE i dużych fontów.

- Przy implementacji Slice 03:
  - OCR candidate tests dla mocnego, słabego i wieloznacznego kandydata,
  - UI smoke `PostScanReview`,
  - sprawdzenie, że `Save document` zostaje jedyną sticky primary CTA.

- Przy implementacji Slice 04:
  - UI smoke menu skanu,
  - sprawdzenie, że primary scan action nadal działa bez dodatkowego wyboru.

## Assumptions

- Tworzymy jeden nowy plik: `BeamDocs_Terminy_Plan.md`.
- Nie aktualizujemy w tym kroku `BeamDocs_App_Flow.md`, bo nie zmieniamy jeszcze realnego flow.
- `BeamDocs_Roadmap.md` może dostać później tylko krótki link do tego pliku, jeśli Rafael chce trzymać roadmapę jako indeks.
- Zakres planu dotyczy terminów; `Violation Notice Intelligence` zostaje osobnym późniejszym kandydatem.
