# Light Mode — Slice 0: Baseline i zabezpieczenie regresji

**Status (docs audit 2026-10-21):** historical (2026-07-11). The Soft Premium
Paper light mode was superseded by Quiet Professional on 2026-07-25.

Data: 2026-07-11
Właściciel: BeamDocs Android / design system

## Cel

Utworzyć punkt odniesienia dla przebudowy light mode „Soft Premium Paper”, bez
zmiany logiki produktu, nawigacji ani modelu danych.

## Status odzyskania worktree

W chwili rozpoczęcia Slice 0 katalog roboczy zawierał niezatwierdzone zmiany w
tokenach, Home, Foldery i globalnej nawigacji. Wykraczają one poza Slice 0 i
nie zostały przez ten slice cofnięte, poprawione ani włączone do jego zakresu.

Dlatego zrzuty wykonywane po tej dacie są **recovery baseline**: są punktem
odniesienia dla dalszej pracy z aktualnego worktree, ale nie są historycznym
obrazem aplikacji sprzed niezacommitowanych zmian. Historyczny baseline można
odtworzyć wyłącznie przez zbudowanie commita `15fa8631` w oddzielnym worktree.

## Artefakty wizualne

Zrzuty są wykonywane na jednym urządzeniu, w tej samej rozdzielczości i przy
font scale `1.0`:

| Id | Ekran | Motyw | Stan danych | Plik |
| --- | --- | --- | --- | --- |
| S0-B01 | Start | light | aktualny stan urządzenia | `docs/design/qa/light-mode-slice-0/home-light.png` |
| S0-B02 | Start | dark | aktualny stan urządzenia | `docs/design/qa/light-mode-slice-0/home-dark.png` |
| S0-B03 | Foldery | light | aktualny stan urządzenia | `docs/design/qa/light-mode-slice-0/folders-light.png` |
| S0-B04 | Foldery | dark | aktualny stan urządzenia | `docs/design/qa/light-mode-slice-0/folders-dark.png` |

Przy każdym późniejszym slice należy wykonać odpowiadające mu porównanie na
tym samym urządzeniu, a po dodaniu danych testowych także dla wariantów poniżej.
Zrzuty nie zawierają danych eksportowanych poza lokalne środowisko QA.

Wykonano 2026-07-11 na `A065` (Android 16), 1080 × 2412, font scale `1.0`.
Po przechwyceniu wariantów dark motyw został przywrócony do `Jasny`.

## Mapa komponentów Compose

| Obszar | Główne wejście | Współdzielone elementy / zależności | Granica Slice 0 |
| --- | --- | --- | --- |
| Start | `HomeDashboardContent.kt` | `HomeTopBar`, `HomeSearchRow`, `HomeDocumentCard`, `BeamTopLevelSearchButton` | Tylko baseline; Home przechodzi na nowy język wizualny w Slice 3. |
| Foldery | `FolderHubContent.kt` | `FolderNavigationChipSurface`, `FolderHubSortMenu`, folder rows, `BeamTopLevelHeader` | Tylko kontrola ghost komponentu; redesign Foldery należy do Slice 4. |
| Lista dokumentów | `DocumentsScreen.kt`, `HomeDocumentRow.kt` | `HomeDocumentCard`, `BeamColors`, `BeamUi` | Nie zmieniać layoutu ani zachowania w Slice 0. |
| Wyszukiwanie | `BeamRootHeader.kt`, `BeamSearchBar.kt` | `BeamTopLevelSearchButton`, `BeamSearchBar` | Wspólny kontrakt SearchIconButton jest wdrażany w Slice 2. |
| Dolna nawigacja i Scan | `AppShellComponents.kt`, `NavGraph.kt` | `BeamDocsBottomNavigation`, `BeamDocsScanFab` | Bez zmian w Slice 0; osobny zakres Slice 5. |
| Theme / tokeny | `Color.kt`, `BeamUi.kt`, `BeamDocs_Design_Tokens.json` | `BeamColors`, `MaterialTheme.colorScheme`, `BeamRadius`, `BeamElevation` | Nowe role i mapowanie light/dark są własnością Slice 1. |

## Macierz regresji

| Powierzchnia | Stan danych | Light | Dark | Font scale | Kontrola |
| --- | --- | ---: | ---: | --- | --- |
| Start | 0 dokumentów | wymagane | wymagane | 1.0, 1.3 | Empty/low-content, Search, bottom nav i Scan FAB; brak ghost layer. |
| Start | 1 dokument | wymagane | wymagane | 1.0, 1.3 | Karta, metadane, menu, touch targety. |
| Start | 2 dokumenty | wymagane | wymagane | 1.0, 1.3 | Rytm listy i przejście z low-content. |
| Start | wiele dokumentów | wymagane | wymagane | 1.0, 1.3 | Scroll, clearance dla FAB/nav, tytuły PL/DE. |
| Foldery | 0 folderów | wymagane | wymagane | 1.0, 1.3 | Empty state, nowy folder, brak niewidocznej warstwy. |
| Foldery | 1 folder | wymagane | wymagane | 1.0, 1.3 | Row, smart rail, sort i menu. |
| Foldery | wiele folderów | wymagane | wymagane | 1.0, 1.3 | Scroll, rail, swipe/options i nav/FAB. |
| Globalne | dowolny | wymagane | wymagane | 1.5, 2.0 | Finalna walidacja od Slice 7: kontrast, TalkBack i minimum 48dp. |

## S0.4 — kontrola ghost komponentu w Foldery dark

Na dark Foldery należy sprawdzić wizualnie i przez UI Automator, że pomiędzy
smart rail, listą folderów i globalną nawigacją nie istnieje pusty prostokąt,
który jest widoczny albo przechwytuje dotyk. W aktualnym kodzie podejrzane
powierzchnie są ograniczone do jawnie renderowanych `Surface`/gradientów w
`FolderHubContent.kt`; Slice 0 nie zmienia ich bez odtworzonego defektu.

Kryterium przejścia: zrzut dark Foldery nie pokazuje artefaktu, a dotknięcie
obszaru treści nadal trafia w widoczny element lub przewijanie — nigdy w pustą
warstwę.

## Weryfikacja Slice 0

- [x] Cztery recovery-baseline screenshoty zapisane zgodnie z tabelą artefaktów.
- [x] `:app:installDebug --console=plain` dla aktualnego worktree przeszedł.
- [x] Light i dark zostały przechwycone na tym samym urządzeniu przy font scale 1.0.
- [x] UI tree dark Foldery nie wykazał dodatkowego focusable/clickable komponentu
  w obszarze treści poza widocznymi smart chips, sortem, folder row i CTA.
- [x] `git diff --check` nie zgłasza błędów.

Nie reprodukowano ghost komponentu, dlatego S0.4 nie wymagało zmiany kodu.

## Poza zakresem

- Kolory, tokeny, layout i refaktoryzacje UI.
- Zmiany nawigacji, danych, uprawnień, OCR, billing, backupu lub App Lock.
- Modyfikowanie istniejących niezacommitowanych zmian należących do późniejszych slice’ów.
