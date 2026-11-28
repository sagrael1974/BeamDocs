# BeamDocs — kolejność prac (plan nadrzędny)

**Data:** 26.11.2026 · **Status:** kolejność przyjęta przez Rafaela 26.11.2026 („tego będziemy się trzymali”).
**Baza:** `origin/main` `c6b5d22c` (#345, SEC2p).
**Rola pliku:** mówi tylko **co i w jakiej kolejności**. Szczegóły każdego punktu żyją w jego własnym planie, a decyzje produktowe w dokumentach właścicielskich (`docs/README.md` → Authority And Maintenance). Ten plik niczego nie rozstrzyga w obszarach chronionych z `AGENTS.md`: każdy punkt, który ich dotyka, najpierw dostaje własny plan i zgodę Rafaela na zakres.

**Zasada kolejności:** najpierw fundament wyglądu, potem nowe ekrany. Każdy nowy ekran budujemy raz, od razu w nowym stylu, zamiast przerabiać go po redesignie. Billing na końcu, bo dopiero wtedy wiadomo, co w ogóle trafia do Pro.

**Jak prowadzić ten plik:** po zamknięciu punktu wpisz datę i PR w kolumnie „Stan”. Zmiana kolejności tylko na decyzję Rafaela, z datą w sekcji 6.

## 1. Kolejność

| # | Krok | Stan |
|---|---|---|
| 0 | Rozgrzewka: liczba mnoga w komunikatach + zaległe sprawdzenia na telefonie | w toku: 0a zrobione 26.11 (#346); 0b w PR (`codex/plurals-backup-signature`); zaległe sprawdzenia na telefonie otwarte |
| 1 | Redesign B — domknięcie tablic i fundament w kodzie; równolegle obrót stron R0–R4 | do zrobienia |
| 2 | Redesign B — ekrany | do zrobienia |
| 3 | Narzędzia stron — interfejs: obrót (R5) i zmiana kolejności stron | do zrobienia |
| 4 | Skan dowodu / paszportu | do zrobienia |
| 5 | Łączenie PDF | do zrobienia |
| 6 | Free/Pro i billing | do zrobienia |
| 7 | Przygotowanie wydania | do zrobienia |

Terminy obok kolejności (wchodzą między slice'y, nie przerywają otwartego slice'a):

- **01.12.2026** — przywrócić wymagany check CI i włączyć alerty Dependabot z dependency submission (SEC4 / DQ9).
- **Styczeń 2027** — dzień zależności T8 (Kotlin, AGP, compileSdk; TK1 jest warunkiem). Najlepiej, gdy żaden duży slice z UI nie jest otwarty: między krokiem 2 a 3 albo 3 a 4.

## 2. Kroki

### Krok 0 — rozgrzewka

1. **Liczba mnoga w komunikatach** (lokalizacja, niezależna od Free/Pro; klucze lokalizacji to obszar chroniony). Analiza 26.11 znalazła 8 miejsc; Rafael wybrał podział na dwa slice'y (wariant B):
   - **0a — lista dokumentów i folderów** (zrobione 26.11, #346): snackbar przeniesienia („1 dokumenty przeniesione”, znalezisko testera screen-0019), potwierdzenie usuwania wielu dokumentów („ten dokument”, uwaga z płótna 25.11), snackbar po usunięciu folderu („1 dokumenty zachowane”), dialog usuwania folderu („1 Dokumenty nie zostaną…”). 5 nowych `<plurals>` w 8 językach, 3 klucze usunięte.
   - **0b — kopia zapasowa, przywracanie i podpis** (osobny slice z własnymi scenariuszami QA): `restore_auto_preview_counts` (PL „1 PDF-ów”; może wystarczą neutralne etykiety liczników), `encrypted_backup_last_completed` i `_with_issues` (EN/DE „1 documents”), `signature_unavailable_too_many_pages_body` (PL „ma 32 stron”; osiągalne przy limicie 30), `backup_last_completed` (EN/DE „PDF(s)”). Zakres zatwierdzony 26.11 (`codex/plurals-backup-signature`): 4 klucze stają się `<plurals>` o tej samej nazwie, `restore_auto_preview_counts` zostaje stringiem z neutralnymi etykietami liczników; do tego `backup_last_completed_with_issues` i `restore_auto_result_summary` dostają etykiety w es/fr/it/pt („1 copiados”, „1 restaurés”).
   - Poza obydwoma: dialog folderu sklejany z trzech kawałków („Folder” + nazwa + „zostanie usunięty”) i uszkodzony apostrof w `values-it` `delete_confirm_message` („L?azione”) — osobne uwagi.
2. **Zaległe sprawdzenia na telefonie** (zamknąć, zanim redesign zmieni te ekrany, żeby stary błąd nie mieszał się z nowym):
   - Fill and Sign: TalkBack w edytorze i sprawdzenie LIMIT;
   - tekst przy zmianie arkusza podpisu;
   - błąd zapisu przy powiększeniu w edytorze.

### Krok 1 — Redesign B: domknięcie i fundament

Źródło: płótno „BeamDocs – 3 kierunki”, strona „B · Ekspresja” (prywatny artefakt Rafaela). Stan na 26.11:

- przyjęte: paleta **F1 Szafir i słonecznik** (18.11), korekta kolorów (24.11), tryb ciemny F1 dla 10 głównych ekranów (19.11); wariant „Stonowany” odrzucony;
- gotowe tylko w jasnym: puste stany, onboarding (propozycja, 3 ekrany), grupa 1 (przeglądarka PDF, „Więcej”, Przenieś, Dodaj przypomnienie, Usuń, Zaznaczanie, tekst OCR i stany przycisku);
- propozycje: kolory logo, warianty ikon folderów.

Do zrobienia w tym kroku:

1. Ciemne wersje pustych stanów i grupy 1.
2. Decyzje Rafaela, które jeszcze są otwarte: onboarding (przyjąć czy nie), ikony folderów, logo, decyzja 6 (fragment rozpoznanego tekstu w wynikach wyszukiwania).
3. Zapis decyzji w `BeamDocs_UI_System.md` / `docs/design.md`, w tym że F1 zastępuje „Quiet Professional” (wyraźne `supersedes`).
4. **Fundament w kodzie:** kolory, typografia, kształty i wspólne komponenty w `:core:ui`. Ekrany jeszcze bez zmian. Kontrasty policzone, 150% i 200% czcionki, PL/DE.

**Równolegle (bez UI): obrót stron, etapy R0–R4** z `docs/codex/PAGE_TOOLS_PLAN.md`. P1–P7 rozstrzygnięte 26.11.2026 (sekcja 4.1 planu); R0 scalone 26.11.2026 (#348, `f05345d6`); R1 (#349, `837154b0`: model układu stron, kodek payloadu v3, zachowane archiwum `v4-f05345d6.bdbak`) i R2 (#350, `9aec0e50`: zapis układu w rewizji) scalone 26.11.2026; R4 (testy kopii zapasowej układu stron, bez zmiany kodu produkcyjnego) scalone 27.11.2026 (#351, `44b6201b`); R3 podzielone na R3a (pochodna baza edycji, bez zmian widocznych dla użytkownika), R3b (mapowanie K2 w edytorze, zdjęcie blokady R1) i R3c (komunikat o stronach bez OCR); R3a scalone 27.11.2026 (#352, `827bcd03`); R3b scalone 27.11.2026 (#355, `d8d7ee57`); R3c (numery wyświetlane w komunikacie o stronach bez OCR, zakres zatwierdzony 28.11.2026, wariant B) na `codex/page-tools-r3c`, czeka na PR i „scal”. Dotyka danych, zapisu rewizji i kopii zapasowej (obszary chronione), nie wyglądu.

### Krok 2 — Redesign B: ekrany

Start, Foldery, Ulubione, Folder, PostScan, Podgląd (Detail), Szukaj, Ustawienia, Przypomnienia, Wypełnij i podpisz, potem grupa 1 i puste stany. Każdy ekran lub mała grupa to osobny slice z QA na urządzeniu (jasny/ciemny, PL/DE, 150%/200%).

Uwaga z płótna: kafle bento łamią obecną regułę Startu „bez modułu szybkich akcji”, a chipy filtrów w Ulubionych to nowa funkcja — obie wymagają decyzji zapisanej w dokumencie właścicielskim przed slice'em.

### Krok 3 — narzędzia stron: interfejs

Jeden ekran „Edytuj strony” z siatką miniatur (P4-b, R5 w `PAGE_TOOLS_PLAN.md`), z jedną sesją „Zapisz” / „Anuluj”:

1. **Obrót** stron.
2. **Zmiana kolejności stron** — Free. W zakresie `PAGE_TOOLS_PLAN.md` od 26.11.2026: układ stron rewizji to permutacja stron źródła plus obroty (K1). Elementy Fill and Sign podróżują ze stroną (K2), a OCR zostaje przy źródle z przeliczaniem numerów stron (K3, inwentarz w sekcji 4.3 planu).

### Krok 4 — skan dowodu / paszportu

Free. Plan do napisania. Decyzje już podjęte (26.11):

- dla dowodu osobistego, paszportu i podobnych dokumentów;
- **bez OCR** (i przez to bez Smart Organization); domyślna nazwa typu „Dowód osobisty” / „Paszport” + data, folder wybiera użytkownik.

Kierunek techniczny do potwierdzenia w planie:

- skan ML Kit z limitem stron (karta: 2, paszport: 1), tryb FULL; ML Kit nie ma trybu dowodu;
- złożenie na jednej stronie A4 **w skali 1:1**: karta ID-1 85,60 × 53,98 mm (dowód, prawo jazdy, karta pobytu), paszport ID-3 125 × 88 mm; inne formaty: dopasuj do strony;
- użyć istniejącej ścieżki `PdfDocument` / `PdfRenderer` (`PdfA4Normalizer`, `AndroidScanPdfOptimizer`), bez drugiej równoległej;
- opcjonalny napis „KOPIA” / „KOPIE” (DE: §20 PAuswG wymaga kopii rozpoznawalnej jako kopia);
- **„bez OCR” wymaga trwałego znacznika na dokumencie**: `OcrStatus.NONE` znaczy dziś „jeszcze nie próbowano” i wraca do kolejki (np. po przywróceniu kopii, w `DeleteDocumentUseCase`). Znacznik musi przetrwać backup/restore i ukryć ręczne uruchomienie OCR → model danych, migracja i format kopii (obszary chronione).

### Krok 5 — łączenie PDF

Kandydat do Pro (Adobe Scan ma łączenie tylko w Premium). Plan do napisania. Warunki znane już teraz:

- wynik to nowy dokument, oryginały zostają; usunięcie oryginałów tylko jako osobny, potwierdzony krok;
- do rozstrzygnięcia: OCR nowego dokumentu, dokumenty z podpisem (łączymy aktualny wynik), dokumenty zaszyfrowane, limity stron;
- dopóki billing nie istnieje, funkcja działa dla wszystkich; blokada Pro dochodzi w kroku 6.

### Krok 6 — Free/Pro i billing

Punkt wyjścia: `docs/design/MONETIZATION_REDESIGN_PLAN.md` (08.2026) — według Rafaela tylko zarys. Plan przepisać dopiero teraz, gdy znamy wszystkie funkcje.

Kierunek z rozmowy 26.11 (propozycja, **nie decyzja**):

- **zawsze za darmo:** skan i import bez limitu dokumentów, bez znaku wodnego i reklam, foldery, udostępnianie, App Lock, ręczna szyfrowana kopia i przywracanie, zmiana kolejności stron, skan dowodu;
- **Pro:** wyszukiwanie po treści, Smart Organization (nazwy, foldery), podpis, terminy i przypomnienia, automatyczna kopia, łączenie PDF;
- OCR działa u wszystkich, Pro odblokowuje to, co z niego korzysta (zamiast wstrzymywać OCR w tle);
- darmowa próbka liczona w dokumentach, nie w dniach;
- jeden jednorazowy zakup, bez subskrypcji; weryfikacja zakupu na telefonie, bez serwera (ryzyko piractwa przyjęte świadomie).

Otwarte decyzje: kierunek modelu, cena, wielkość próbki, weryfikacja bez serwera.

Do zrobienia przy wdrożeniu:

- przegląd planu z sierpnia względem kodu (26.11): Fill and Sign zlikwidował podpisane kopie (próg „3 podpisane kopie” nie ma celu), OCR ma jednego właściciela `EnqueueDocumentOcrUseCase`, lista do usunięcia limitu 60 jest niepełna (`DocumentsDao`, `A4CopyRegistrar`, `SavePostScanReviewUseCase`, `DocumentDetailPostScanActions`), flaga `is_pro_unlocked` nie ma dziś żadnego zapisu;
- paywall w nowym stylu, osobna treść na każde wejście; **wejście z Ustawień bez chipa „Osiągnięto limit dokumentów”** (znalezisko testera, screen-0032; przyczyna: `PaywallContent.kt:48-51` mapuje każde źródło na treść limitu);
- liczba mnoga w komunikatach próbki od pierwszego dnia;
- integracja Google Play Billing (jeden produkt jednorazowy, potwierdzenie w 3 dni, zakupy oczekujące bez odblokowania);
- aktualizacja §Free vs Pro i §Billing w `BeamDocs_Project_Memory.md` oraz wierszy 41–43 i 85 w `PROTECTED_DECISION_REGISTRY.md`;
- onboarding: „Porównaj Free i Pro” czeka na ten krok.

### Krok 7 — przygotowanie wydania

1. **Debug Pro override poza buildem release** + test (K1, decyzja 22.11; wiersz 85 rejestru).
2. **Testy wydania Q3** — `docs/qa/release-qa-matrix.md` na gałęzi `codex/release-rollout-plan` (`e19d2219`); lista zestawów sprzed schematu 35, sprawdzić przed zakresem.
3. **Formater Q6** na sam koniec, tylko gdy nie ma otwartej gałęzi z kodem.

## 3. Poza kolejnością (na decyzję Rafaela)

- **Kopia A4 bez wejścia w interfejsie** — odłożona przy SEC2 (pozycja 1 ustaleń SEC2).
- **Otwarty PR #227** (izolowany tester pierwszego użytkownika).
- **Porządki:** zablokowane foldery worktree `BeamDocs-wt-d2` i `BeamDocs-wt-fill-sign-r6`, stare pliki dashboardu, lokalna gałąź `claude/gifted-hofstadter-0eef6c`.

## 4. Zasady obowiązujące w każdym kroku

- Gałąź `codex/<temat>` przed pierwszą edycją; jeden slice = jeden commit do cofnięcia jednym poleceniem.
- Obszar chroniony: najpierw analiza kodu, tabela zakresu i jedno pytanie do Rafaela.
- Przed PR pełna bramka `scripts/codex_check.ps1 -Mode kotlin`; scalanie tylko na świeże „scal”.
- Prywatność przed monetyzacją: nic z chmury, nic z danych dokumentów w logach.

## 5. Gdzie są szczegóły

| Temat | Plik |
|---|---|
| Narzędzia stron | `docs/codex/PAGE_TOOLS_PLAN.md` |
| Free/Pro (zarys) | `docs/design/MONETIZATION_REDESIGN_PLAN.md` |
| Testy wydania | `docs/qa/release-qa-matrix.md` (gałąź `codex/release-rollout-plan`) |
| Plan utrzymania | `docs/codex/MAINTAINABILITY_PLAN.md` (gałąź `codex/maintainability-plan`) |
| Redesign B | płótno „BeamDocs – 3 kierunki” (artefakt Rafaela) |

## 6. Historia zmian kolejności

- 26.11.2026 — pierwsza wersja; Redesign B wznowiony (nie jest już wstrzymany), billing odłożony na krok 6, dodane: zmiana kolejności stron, skan dowodu/paszportu, łączenie PDF.
- 26.11.2026 — zaległe sprawdzenia na telefonie z kroku 0 (punkt 2) odłożone. Rafael: „te sprawdzenia narazie pominiemy”. Przypomnieć przed krokiem 2, zanim redesign zmieni te ekrany.
