# Mapa Przepływu Użytkownika (User Flow) — BeamDocs
> Dokumentacja przepływów ekranowych, nawigacji oraz procesów asynchronicznych w aplikacji.

---

## 🗺️ Graf Przepływu Aplikacji (Mermaid)

Poniższy diagram przedstawia architekturę nawigacji, bramki logiczne (np. Paywall) oraz punkty wyzwalania operacji w tle (OCR).

```mermaid
graph TD
    %% Ekran Główny
    Home[1. Ekran Główny: DocumentsScreen] -->|Kliknięcie FAB: Skanuj| MLKitScanner{2. ML Kit Document Scanner}
    Home -->|Kliknięcie Import: PDF| PDFImport{Import Pliku PDF}
    Home -->|Kliknięcie w dokument| Detail[3. Podgląd: DocumentDetailScreen]
    Home -->|Kliknięcie Ustawienia| Settings[5. Ustawienia: SettingsScreen]
    Home -->|Wybranie akcji Podpisz| SignScreen[4. Podpisz: SignDocumentScreen]

    %% ML Kit & Limit strony
    MLKitScanner -->|Anulowanie skanowania| Home
    MLKitScanner -->|Skan pomyślny: Zapis PDF| SaveDoc[Zapis pliku PDF w pamięci lokalnej]
    PDFImport -->|Wybór pliku PDF| SaveDoc

    SaveDoc -->|Uruchomienie OCR w tle| WorkManager[OCR Worker: Praca w tle]
    SaveDoc -->|Automatyczne przejście| PostScan[3a. Recenzja: PostScanReviewScreen]

    %% Recenzja po skanie
    PostScan -->|Wybranie opcji Podpisz| SignScreen
    PostScan -->|Zatwierdzenie / Powrót| Home
    PostScan -->|Przekroczenie limitu Free| Paywall[6. Paywall: PaywallScreen]

    %% Podgląd szczegółów
    Detail -->|Kliknięcie Podpisz| SignScreen
    Detail -->|Wymóg funkcji Premium| Paywall
    Detail -->|Powrót| Home

    %% Podpisywanie dokumentu
    SignScreen -->|Narysowanie podpisu i nałożenie| SaveSigned[Zapis kopii jako '_signed.pdf']
    SaveSigned -->|Zatwierdzenie podpisu| Detail
    SignScreen -->|Powrót| Home

    %% Ustawienia
    Settings -->|Kliknięcie Polityka Prywatności| Privacy[5a. Polityka Prywatności]
    Settings -->|Zarządzanie podpisami / Profil| Settings
    Settings -->|Ulepsz do Pro| Paywall
    Settings -->|Powrót| Home
    Privacy -->|Powrót| Settings

    %% Style dla wizualnego porządku
    classDef main fill:#0D9488,stroke:#0F766E,stroke-width:2px,color:#fff;
    classDef process fill:#1E293B,stroke:#475569,stroke-width:1px,color:#cbd5e1;
    classDef gate fill:#B45309,stroke:#78350F,stroke-width:2px,color:#fff;
    classDef system fill:#0369A1,stroke:#0369A1,stroke-width:1px,color:#fff;

    class Home,Detail,SignScreen,Settings,PostScan main;
    class MLKitScanner,PDFImport,SaveDoc,SaveSigned process;
    class Paywall gate;
    class WorkManager system;
```

---

## 1. Szczegółowy Opis Ekranów i Przejść (Routes)

Wszystkie trasy są centralnie zdefiniowane w [Routes.kt](file:///c:/Users/rafae/Desktop/BeamDocs/app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/Routes.kt) i obsłużone w [NavGraph.kt](file:///c:/Users/rafae/Desktop/BeamDocs/app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt).

### 🏠 Ekran Główny (`DOCUMENTS`)
* **Nazwa trasy**: `Routes.DOCUMENTS` ("documents")
* **Cel**: Centrum dowodzenia dokumentami. Wyświetlanie statystyk, wyszukiwarka lokalna, podgląd folderów oraz listy wszystkich zeskanowanych plików.
* **Możliwe przejścia (Wychodzące)**:
  * -> `DOCUMENT_DETAIL` (Po kliknięciu dokumentu)
  * -> `POST_SCAN_REVIEW` (Po zakończeniu nowego skanowania)
  * -> `SETTINGS` (Kliknięcie ikony zębatki)
  * -> `SIGN_DOCUMENT` (Szybkie podpisanie dokumentu z menu akcji)
  * -> `PAYWALL` (Próba skorzystania z funkcji Pro, np. filtruj po typie premium)

---

### 📷 Natywny Skaner Google ML Kit (`SCAN` / Logika natywna)
* **Wyzwalacz**: FAB na ekranie głównym.
* **Zachowanie**: Aplikacja nie renderuje własnego podglądu aparatu, lecz deleguje zadanie do Google Play Services (`ScannerClient.kt`). 
* **Mechanizm**:
  1. Sprawdzenie limitu stron użytkownika Free (`ScanPageQuota`).
  2. Jeśli limit wyczerpany -> Otwarcie `PAYWALL` z parametrem `source = "scan_limit"`.
  3. Jeśli limit pozwala -> Uruchomienie `GmsDocumentScanning` z limitem stron odpowiednim dla pakietu (Pro = brak limitu, Free = limit pakietu).
  4. Po powrocie z ML Kit, plik PDF jest zapisywany w pamięci lokalnej (`PdfFileManager`), a metadane trafiają do bazy danych Room.
  5. Automatyczna nawigacja do `POST_SCAN_REVIEW`.

---

### 📝 Recenzja Po Skanowaniu (`POST_SCAN_REVIEW`)
* **Nazwa trasy**: `Routes.POST_SCAN_REVIEW` ("postScanReview/{id}")
* **Cel**: Szybkie uporządkowanie nowo zapisanego dokumentu zanim trafi na listę główną.
* **Kluczowe funkcjonalności**:
  * Inteligentne sugestie folderu (`SmartHintRow.kt`) bazujące na analizie wcześniejszych korekt użytkownika (`CorrectionMemory`).
  * Podgląd statusu OCR (`OcrStatusPill.kt`).
  * Możliwość zmiany nazwy pliku i wyboru folderu.
  * Przejście bezpośrednio do podpisywania (`onNavigateToSignDocument`).

---

### 🔍 Szczegóły Dokumentu (`DOCUMENT_DETAIL`)
* **Nazwa trasy**: `Routes.DOCUMENT_DETAIL` ("documentDetail/{id}?review={review}")
* **Cel**: Zaawansowany podgląd dokumentu z wyekstrahowanymi danymi OCR.
* **Kluczowe funkcjonalności**:
  * Renderowanie zawartości PDF (`PdfPreviewPane.kt`).
  * Sekcja OCR z wykrytymi informacjami: Typ dokumentu (faktura, paragon, umowa itp.), data, kwota całkowita.
  * Opcje: Udostępnianie, edycja danych, przenoszenie do folderu oraz wyczyszczenie.
  * Przycisk akcji głównej: **Podpisz dokument**.

---

### ✍️ Podpisywanie Dokumentu (`SIGN_DOCUMENT`)
* **Nazwa trasy**: `Routes.SIGN_DOCUMENT` ("signDocument/{id}")
* **Cel**: Nakładanie podpisu odręcznego bezpośrednio na wygenerowany dokument PDF.
* **Przebieg procesu**:
  1. Pobranie i renderowanie PDF w tle jako płótna do przeciągania elementów.
  2. Uruchomienie okna rysowania podpisu (`SignaturePadDialog.kt`) lub pobranie wcześniej zapisanego podpisu użytkownika z bazy danych.
  3. Nałożenie podpisu jako widgetu na podgląd PDF. Możliwość skalowania i dopasowania pozycji.
  4. Zapis zmian: Oryginalny plik nie jest nadpisywany! Aplikacja tworzy kopię o nazwie `[Nazwa]_signed.pdf` dla bezpieczeństwa danych.
  5. Automatyczne przekierowanie do `DOCUMENT_DETAIL` dla nowo utworzonego podpisanego pliku.

---

### ⚙️ Ustawienia (`SETTINGS`)
* **Nazwa trasy**: `Routes.SETTINGS` ("settings")
* **Cel**: Konfiguracja zachowania aplikacji i zarządzanie podpisami.
* **Dostępne akcje**:
  * Zmiana motywu (Jasny / Ciemny / Systemowy).
  * Zmiana języka (Polski / Angielski / Niemiecki).
  * Zarządzanie domyślnym podpisem (Dodaj / Usuń / Zobacz podgląd).
  * Przejście do polityki prywatności (`SETTINGS_PRIVACY`).

---

### 💳 Paywall (`PAYWALL`)
* **Nazwa trasy**: `Routes.PAYWALL` ("paywall?source={source}")
* **Cel**: Konwersja użytkowników darmowych na wersję Premium (Pro).
* **Źródła wejścia (`PaywallSource`)**:
  * `"scan_limit"` — limit darmowych stron osiągnięty.
  * `"ocr_premium"` — próba analizy tekstu zastrzeżonej dla Pro.
  * `"unlimited_folders"` — przekroczenie limitu folderów darmowych.
  * `"settings"` — kliknięcie banera w ustawieniach.

---

## 🔄 Procesy Asynchroniczne w Tle

Aplikacja wykorzystuje system dynamicznej analizy w tle, dzięki czemu użytkownik nie musi czekać na zakończenie analizy dokumentu:

```mermaid
sequenceDiagram
    autonumber
    Użytkownik->>MLKitScanner: Zakończono Skanowanie
    MLKitScanner->>ScanViewModel: Zwrócenie Uri tymczasowego PDF
    ScanViewModel->>PdfFileManager: Kopiowanie do pamięci aplikacji
    PdfFileManager-->>ScanViewModel: Ścieżka lokalnego pliku PDF
    ScanViewModel->>RoomDB: Zapis rekordu dokumentu (Status OCR: PENDING)
    ScanViewModel->>WorkManager: Zakolejkowanie OcrWorker
    ScanViewModel->>PostScanReviewScreen: Nawigacja (Użytkownik widzi podgląd)
    
    rect rgb(20, 30, 40)
        note right of WorkManager: Proces w tle (OcrWorker)
        WorkManager->>RoomDB: Aktualizacja Statusu OCR: PROCESSING
        WorkManager->>DocumentAnalyzer: Wyodrębnienie tekstu z PDF
        DocumentAnalyzer->>RoomDB: Aktualizacja danych (Status OCR: COMPLETED)
        RoomDB-->>PostScanReviewScreen: Odświeżenie UI (Status OCR zaktualizowany)
    end
```

---

## 💡 Rekomendacje Udoskonalenia Przepływów (UX / Product)

1. **Poprawa przejścia po Skanowaniu**:
   * *Obecnie*: Po skanie przechodzimy od razu do `PostScanReviewScreen`.
   * *Wada*: Ekran recenzji często pokazuje "OCR w toku" (PENDING/PROCESSING), co zmusza użytkownika do bezczynnego czekania, jeśli chce od razu zweryfikować wykrytą kategorię lub kwotę.
   * *Rozwiązanie*: Dodać mikroanimację (np. dyskretny pasek postępu analizy AI na górze ekranu) zamiast statycznego tekstu "Przetwarzanie OCR...".

2. **Dwuetapowe podpisywanie w locie**:
   * *Obecnie*: Przycisk "Podpisz" od razu otwiera pełny edytor podpisu na PDF. Jeśli użytkownik nie ma zapisanego podpisu, musi go najpierw narysować w dialogu.
   * *Rozwiązanie*: Stworzyć spójniejszy kreator (Onboarding Podpisu) przy pierwszej próbie podpisania, aby użytkownik najpierw zapisał swój "profil podpisu", a potem płynnie przechodził do nakładania go na dokument.
