# Przebudowa paska zaznaczania — plan w slice'ach

**Closed — not part of the default read path.** Closed with slices 0-3 (#104 and the accessibility slice). Current rules live in the owner documents (`docs/README.md`).

Status: slice 0 (kontrakt w dokumentach) i slice 1 (powierzchnia paska) wdrożone
2026-09-19 na `codex/selection-action-bar`; QA urządzeniowe slice'a 1 zaliczone.
Slice 2 wdrożony, testy biblioteki 4/4 na A065, QA urządzeniowe zaliczone; slice'y 0–2
scalone w PR #104 (`be0bd21d`). Slice 3 (testy dostępności) wdrożony na
`codex/selection-action-bar-a11y`; QA urządzeniowe slice'a 3 zaliczone. Plan zamknięty. Właściciel: `:ui:document-contract`
(`BulkActionBar`), `:app` (`BottomShellSlot`). CI na GitHubie wstrzymane do ok.
2026-09-27, więc lokalne bramki `codex_check` są obowiązkowe przed każdym commitem z
Kotlinem.

## Cel i ustalone decyzje

Wdrażamy spokojniejszy pasek **Udostępnij · Przenieś · Więcej**. Łączenie PDF pozostaje
osobnym przyszłym zadaniem.

- Tło `surfaceFloating`, bez zielonego wypełnienia, obrysu zaznaczenia i nagłówka
  „Działania na zaznaczonych”.
- Trzy równe, podpisane akcje z ikonami. Bez wyróżniania jednej z nich kolorem głównym
  na tym etapie.
- „Więcej” otwiera panel zawierający „Usuń” w kolorze destrukcyjnym.
- Licznik i wyjście z zaznaczania pozostają u góry.
- Docelowo: **Udostępnij · Połącz PDF · Więcej**, a „Przenieś do folderu” przechodzi do
  panelu „Więcej”. Nie dodajemy teraz atrapy ani nieaktywnego przycisku łączenia.

Kontrakt jest zapisany w właścicielach: `BeamDocs_UI_System.md` (sekcja bottom shell,
jawne „Supersedes (2026-09-19)”), `BeamDocs_App_Flow.md` (Selection mode) i
`BeamDocs_Project_Memory.md` (wpis 2026-09-19). Ten plan nie jest źródłem prawdy dla
zachowania produkcyjnego po wdrożeniu.

## Stan wyjściowy w kodzie (sprawdzony 2026-09-19, `main` bfadd7ce)

- `BulkActionBar` (`ui/document-contract/.../contract/BulkActionBar.kt`): kolejność
  **Przenieś do folderu · Udostępnij · Usuń**, tło `stateLayer.selectedContainer`,
  obrys `stateLayer.selectedBorder`, podpis `R.string.bulk_selection_caption`, cień
  `BeamElevation.raised`, promień `bottomNavShellRadius`, min. wysokość
  `bottomNavSlotHeight` / `bottomNavLargeTextSlotHeight` przy skali ≥ 1,7.
- Pomiar etykiet: `bulkActionLayoutFor` (trzy kolumny albo trzy wiersze) — zostaje.
- Ikony akcji mają dziś własny `contentDescription`, a `clickable` z `Role.Button` leży
  na powierzchni obok. To nie jest jeden węzeł dostępności z dekoracyjną ikoną —
  do naprawy w slice 2/3, nie w slice 1.
- `BottomShellSlot` komponuje `BulkActionBar` **zawsze**, także poza trybem
  zaznaczania (warstwa jest mierzona, ale nie umieszczana). Stan otwarcia panelu
  „Więcej” trzymany zwykłym `remember` przetrwałby więc wyjście z zaznaczania. Slice 2
  musi go zerować przy `enabled == false` (np. klucz `remember(enabled)`), a test musi
  to potwierdzić.
- `DocumentSelectionChrome` ma `onClear`, `onMove`, `onShare`, `onDelete` — kontrakt
  zostaje bez zmian. Potwierdzenie usuwania należy do trasy (`DocumentsRouteEffects`).
- Zasoby: `bulk_action_move` = „Przenieś do folderu” (użycia: tylko `BulkActionBar` i
  `BottomShellSlotInstrumentedTest`), `cd_move_to_folder` = „Przenieś do folderu lub
  utwórz folder”. Krótka etykieta „Przenieś” i „Więcej” to nowe klucze w `core:ui` we
  wszystkich 8 lokalizacjach (values, de, es, fr, it, nl, pl, pt). Tytuł panelu używa
  istniejącego `bulk_selection_caption`.
- `BeamBottomSheet` (`core:ui`) jest jedynym dozwolonym `ModalBottomSheet`; guard test
  to pilnuje.
- Poza zakresem: `FolderHubSelectionBar` (zaznaczanie folderów w korzeniu Foldery)
  też używa `selectedContainer`. Plan go nie obejmuje; ewentualne ujednolicenie to
  osobna decyzja Rafaela.

## Slice 0 — punkt odniesienia i aktualizacja kontraktu UI — WDROŻONY

- Gałąź `codex/selection-action-bar` od `main` bfadd7ce, drzewo czyste (zmiany UI
  System i wygaszania były już zatwierdzone).
- Plan w tym pliku, wpis w `docs/README.md`.
- UI System: jawne zastąpienie decyzji 2026-09-06 (zielony kontener, podpis trybu,
  widoczny „Usuń”) oraz granica przyszłego łączenia PDF.
- Memory i App Flow: nowa hierarchia i dostęp do usuwania przez „Więcej”.
- Screenshot odniesienia: agent go nie wykonywał — zrzut listy zawiera prywatne
  dokumenty Rafaela i zostaje poza repozytorium u Rafaela.

## Slice 1 — spokojniejsza powierzchnia paska — WDROŻONY, QA zaliczone

Wynik: `BulkActionBar` rysuje `BeamSurface.surfaceFloating` z tym samym promieniem,
cieniem `BeamElevation.raised`, odstępami i minimalną wysokością; obrys i podpis
zniknęły, akcje są wyśrodkowane w pionie. Akcje, kolejność i `onDelete` bez zmian.
Strażnik: `SharedSurfaceOwnershipTest` wymaga `surfaceFloating` i zabrania
`selectedContainer`, `selectedBorder` oraz `bulk_selection_caption` w pasku (czerwony
na wersji z `main`). Zasób `bulk_selection_caption` zostaje — slice 2 użyje go jako
tytułu panelu. Porównania renderów agent nie wykonał (zrzut listy pokazuje prywatne
dokumenty); ocenę wyglądu robi QA urządzeniowe Rafaela.
QA urządzeniowe: Rafael zainstalował `f3c89210` i potwierdził wygląd 2026-09-19.

**Zakres:** wygląd wspólnego `BulkActionBar`, bez zmiany dostępności akcji.

- Zastąpić `selectedContainer` przez `surfaceFloating`; usunąć obrys zaznaczenia i
  widoczny nagłówek.
- Zachować istniejące tokeny promienia, odstępów, ikon, typografii i wysokości
  minimalnej.
- Zachować mechanizm pomiaru obu warstw w `BottomShellSlot`, obsługę insetów i animację
  przełączenia.
- Nadal pokazywać dotychczasowe działania do czasu kompletnego wdrożenia slice'a 2.
- Nie zmieniać kart dokumentów, górnego nagłówka ani dolnego wygaszania listy.

**Gotowe, gdy:** panel jest wizualnie spokojniejszy w jasnym i ciemnym motywie;
przełączanie zaznaczania nie przesuwa listy, a ukryta warstwa nie przechwytuje dotyku.

**Weryfikacja:** testy układu paska i istniejące testy `BottomShellSlot`, pełny gate
Kotlin oraz porównanie renderów.

## Slice 2 — nowa hierarchia i panel „Więcej” — WDROŻONY, QA zaliczone

Wynik: pasek pokazuje **Udostępnij · Przenieś · Więcej** w jednym kolorze tekstu.
`BulkSelectionMoreSheet` (osobny plik w `:ui:document-contract`) na `BeamBottomSheet`
z tytułem `bulk_selection_caption` i `BeamMenuRow` „Usuń” (`isDestructive`). Stan
`BulkSelectionMoreSheetState` jest trzymany przez `remember(enabled)`, a panel
rysuje się tylko przy `enabled`, więc wyjście z zaznaczania go zamyka. `choose`
zamyka panel, potem wywołuje `onDelete` — drugie dotknięcie nic nie robi.
Każda akcja paska to jeden węzeł z rolą przycisku: ikona dekoracyjna, nazwa
dostępności na powierzchni (`Przenieś` → `bulk_action_move`). Nowe klucze w 8
lokalizacjach: `bulk_action_move_short`, `bulk_action_more`, `cd_bulk_more`.
Publiczny interfejs `BulkActionBar` i `DocumentSelectionChrome` bez zmian.
Testy: `BulkSelectionMoreSheetStateTest` (JVM, 5) i
`BulkActionBarMoreSheetInstrumentedTest` (biblioteka, 4: akcje bezpośrednie, Usuń raz
i zamknięcie, Back zamyka tylko panel, ponowne zaznaczanie zaczyna zamknięte).
`BottomShellSlotInstrumentedTest` szuka „Przenieś” po nazwie dostępności.
Wynik na urządzeniu (A065, Android 16, 2026-09-19): testy biblioteki 4/4. Pierwsze
uruchomienie trafiło na zablokowany telefon (brak hierarchii Compose), więc nic nie
mówiło o kodzie. Mutacja `remember(enabled)` → `remember` czerwieni wyłącznie
`leavingSelectionDropsTheSheetAndANewSelectionStartsClosed`. Zmieniony test
`BottomShellSlotInstrumentedTest` w `:app` jest skompilowany przez gate, ale nie
uruchomiony — `:app` androidTest wymaga zgody Rafaela. Po zgodzie (2026-09-19) 2/2 na
A065 przez `installDebugAndroidTest` + `am instrument`, bez reinstalacji aplikacji.
QA urządzeniowe: Rafael potwierdził kroki 1–7 (hasło `WIĘCEJ`) 2026-09-19.

**Zakres:** prezentacja akcji w `ui:document-contract`; istniejące operacje pozostają
właścicielami zachowania.

- Ustawić kolejność **Udostępnij · Przenieś · Więcej**.
- Krótka etykieta „Przenieś” ma pełną nazwę dostępności „Przenieś do folderu”.
- „Więcej” otwiera osobny, mały komponent oparty na `BeamBottomSheet`, z tytułem
  „Działania na zaznaczonych” i podpisaną akcją „Usuń”.
- Wybranie „Usuń” zamyka panel, po czym wywołuje dotychczasowy `onDelete` dokładnie
  raz. Zachować istniejące potwierdzenie oraz zachowanie przy anulowaniu i błędzie.
- Back, gest zamknięcia i dotknięcie poza panelem zamykają wyłącznie panel, zachowując
  zaznaczenie.
- Wyjście z trybu zaznaczania usuwa stan otwartego panelu. Ponowne zaznaczanie zawsze
  zaczyna z zamkniętym panelem (patrz: pasek jest komponowany stale).
- Stan otwarcia pozostaje lokalnym stanem UI; nie dodawać trasy nawigacji, ViewModelu
  ani drugiego właściciela zaznaczenia.
- Zachować kontrakt callbacków `DocumentSelectionChrome` i publiczny interfejs
  `BulkActionBar`. Nie dodawać callbacku łączenia na zapas.
- Nowe etykiety umieścić w zasobach `core:ui` ze wszystkimi obsługiwanymi
  tłumaczeniami. Istniejących współdzielonych kluczy nie zmieniać globalnie tylko dla
  skrócenia tej etykiety.
- Panel otwiera własne okno: sprawdzić zachowanie przy App Lock / `FLAG_SECURE` tak
  jak dla innych arkuszy.

**Gotowe, gdy:** udostępnianie i przenoszenie działają bezpośrednio, usuwanie działa
przez „Więcej”, a anulowanie żadnego etapu nie gubi zaznaczenia.

**Weryfikacja:** testy otwierania i zamykania panelu, pojedynczego wywołania callbacku,
anulowania usuwania i ponownego wejścia w zaznaczanie; pełny gate Kotlin.

## Slice 3 — dostępność i weryfikacja wszystkich powierzchni — WDROŻONY, QA zaliczone

Wynik (2026-09-19):

- Powierzchnie: Start (`DOCUMENTS`), foldery, filtry i listy zagnieżdżone
  (`DOCUMENT_LIST`), korzeń Foldery (`FOLDERS`) i Ulubione (`FAVORITES`) renderują
  `DocumentsRoute`; jego `DocumentsRouteSelectionChromeEffect` jest jedynym wydawcą
  `DocumentSelectionChrome`, a `BottomShellSlot` jedynym miejscem paska. Wyszukiwanie
  to nakładka w tej samej trasie. Jeden zestaw testów paska obejmuje więc wszystkie
  powierzchnie; nie ma drugiej kopii paska do sprawdzenia.
- `BulkActionBarAccessibilityInstrumentedTest` (biblioteka, 3 testy, 9 scenariuszy:
  PL/DE/EN × 100/150/200 % × 320/360/640 dp, lokalizacja i skala podane kompozycji,
  więc niezależne od limitu 1,15 na A065): każda akcja to jeden węzeł z rolą
  przycisku, akcją kliknięcia i celem ≥ 48 dp, ikona nie powiela nazwy; etykieta
  nie jest ucięta, bez wielokropka i nie łamie się w środku słowa; PL 100 % 360 dp
  daje kolumny, DE 200 % 320 dp — wiersze. 7/7 testów biblioteki na A065.
- Dowód czerwieni: ikona z własnym `contentDescription` i wymuszone kolumny
  czerwienią wszystkie trzy testy (m.in. „Verschieben” złamane po 8 znakach przy DE
  150 % 320 dp).
- Back zamyka panel i zachowuje zaznaczenie: `BulkActionBarMoreSheetInstrumentedTest`
  (slice 2). Nieaktywna warstwa nie przechwytuje dotyku:
  `BottomShellSlotInstrumentedTest` 2/2. Wiersz „Usuń” w panelu to `BeamMenuRow`
  z `heightIn(min = minTouchTarget)` — gwarancja z kodu, bez osobnego testu.
- Bez zmian w kodzie produkcyjnym: slice 2 spełnił wymagania, testy tylko to
  potwierdzają.
- Niedostępne dla agenta: TalkBack, ciemny motyw i orientacja pozioma na
  prawdziwej liście, przewijanie do ostatniego dokumentu — QA urządzeniowe Rafaela
  (lista pokazuje prywatne dokumenty). Rafael potwierdził kroki 1–6 (hasło
  `DOSTĘPNY`: TalkBack, Back w panelu, ciemny motyw, poziomo, ostatni dokument,
  wyszukiwanie i folder zagnieżdżony) 2026-09-19.

**Zakres:** testy integracyjne i niezbędne poprawki nowego paska.

- Zachować pomiar etykiet: trzy kolumny, gdy mieszczą słowa i cele dotykowe; w
  przeciwnym przypadku pełne wiersze z ikoną obok tekstu.
- Bez zmniejszania czcionki, wielokropków i zastępowania podpisów samymi ikonami.
- Każda akcja ma jeden węzeł dostępności z rolą przycisku; ikona jest dekoracyjna.
  Minimum dotyku: 48 dp.
- Sprawdzić Start, Ulubione, listy folderów, listy zagnieżdżone i zaznaczanie w
  wynikach wyszukiwania.
- Wykonać QA PL/DE/EN, skale 100/150/200%, jasny i ciemny motyw, wąski ekran i
  orientację poziomą.
- Sprawdzić TalkBack, zamykanie panelu przez Back, przewijanie do ostatniego dokumentu
  oraz brak przechwytywania dotyku przez nieaktywną warstwę.
- Uzupełnić dokument planu o wyniki i jawnie wskazać niedostępne kontrole.

**Gotowe, gdy:** podpisy i akcje pozostają dostępne, lista nie skacze, a wszystkie
dotychczasowe operacje działają na bieżącym zaznaczeniu.

## Zasady dostarczenia i granica przyszłej funkcji

Każdy slice z kodem kończy się przeglądem zakresu, sprawdzeniem limitów rozmiaru i
granic modułów, `git diff --check` oraz pełnym:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Każdy zweryfikowany slice otrzymuje osobny commit z jawną listą plików. Niedostępne QA
urządzenia należy zgłosić; kompilacja nie zastępuje oceny wyglądu. Na końcu
przygotować zakres do przeglądu w PR, bez samodzielnego scalania do `main`.

**Poza obecnym wdrożeniem:** przetwarzanie i zapis PDF, nowe trasy, zmiany OCR, limitów
Free/Pro oraz mechanizmu usuwania danych.

Przyszłe łączenie zajmie środkowe miejsce paska i będzie dostępne od dwóch dokumentów.
Osobny plan obejmie ustalenie kolejności, zapis nowego PDF z zachowaniem oryginałów oraz
obsługę błędów. Obecna zmiana nie wprowadza infrastruktury ani niedziałających
elementów tej funkcji.
