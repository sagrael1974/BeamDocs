# 📄 BeamDocs - Projektstatus & Roadmap

## 🎯 Projekt-Mission
**BeamDocs** ist ein "Privacy-First" PDF-Scanner für Android. 
USP: Keine Cloud, kein Konto, keine Abonnements. 100% lokal und privat.

---

## ✅ Erledigte Aufgaben (MVP Status)

### 🏗️ Architektur & Core
- **Clean Architecture:** MVVM-Muster mit Dagger Hilt (DI) und Room Database.
- **Scanner-Engine:** Integration von Google ML Kit Document Scanner (Auto-Crop, Filter).
- **PDF-Handling:** Generierung und Speicherung von PDF-Dateien direkt auf dem Gerät.
- **File Management:** Robustes System zum Löschen und Aufräumen von Dateien.

### 🎨 Design & UX
- **Material Design 3:** Modernes Interface mit dynamischen Farben.
- **Theming:** Vollständiger Support für Light/Dark Mode (manuell und System-Default).
- **Branding:** Adaptive Icons (Vektorgrafiken) inkl. Monochrome-Support.
- **Navigation:** Jetpack Compose Navigation mit Type-Safe Routes.

### 🌍 Lokalisierung & Rechtliches
- **Sprachen:** Deutsch, Polnisch und Englisch vollständig implementiert.
- **Privacy Policy:** Rechtssichere Erklärung erstellt und via GitHub Pages gehostet.
- **Play Store Vorbereitung:** App-Link zur Privacy Policy im Settings-Screen integriert.

### 🛠️ Qualität & Sicherheit
- **Security:** HTTPS-Zwang via Android Manifest aktiviert.
- **Firebase:** Analytics und Crashlytics integriert iund erfolgreich getestet.
- **Firebase Test Lab:** Robo-Test erfolgreich bestanden (0 Fehler, 100% stabil).
- **Git:** Repository initialisiert und auf GitHub gesichert.

---

## 🚀 Kommende Schritte (Monetarisierungs-Sprint)

### 💰 Monetarisierung (FREE + PRO Model)
- **Modell:** Einmalzahlung (Life-time) statt Abo (geplant: 2,99€).
- **PurchaseManager:** Integration von Google Play Billing Library.
- **Paywall:** Erstellung eines Verkaufs-Screens (USP: "No Cloud, No Account").

### 🔒 PRO Features (V1.1)
- **Multi-page PDF:** Aufhebung des Seitenlimits (aktuell auf 1 Seite begrenzt).
- **Rename-Dialog:** Möglichkeit, den Dateinamen direkt nach dem Scan zu ändern.
- **Sortierung:** Dokumentenliste sortierbar nach Name/Datum.
- **Filename Templates:** Anpassbare Dateinamen-Muster in den Einstellungen.

### 🧠 Zukunftsvision (V2.0+)
- **OCR:** Texterkennung direkt auf dem Gerät.
- **Signaturen:** Dokumente direkt in der App unterschreiben.
- **Organisation:** Ordnerstruktur und Kategorien.

---

## 📅 PLAN ULEPSZEŃ – ETAPY (REALNY, DO ZROBIENIA)

**Cel:**
- 👉 szybki skok jakościowy
- 👉 bez rozwalenia scope’u

### 🥇 ETAP 1 – CORE UX (największy efekt, mało roboty)
- [ ] **1. Animacje (minimalne, ale konkretne)**
  - `animateItemPlacement()` → lista dokumentów
  - `Crossfade` → Loading / Empty / Success
  - `fade-in` nowego dokumentu
  - *Efekt: appka przestaje być „statyczna”*
- [ ] **2. Haptic feedback**
  - Scan → lekki
  - Save → lekki
  - Delete → mocny
  - Error → wyraźny
  - *Efekt: daje „premium feeling”*
- [ ] **3. Feedback UI**
  - Snackbar „PDF saved”
  - Snackbar „Deleted” (+ opcjonalnie Undo)
- [ ] **4. Empty state**
  - ikonka / ilustracja
  - tekst: „No documents yet”
  - CTA: „Scan your first document”

### 🥈 ETAP 2 – SCAN EXPERIENCE (NAJWAŻNIEJSZE)
*👉 To jest serce appki*
- [ ] **5. Preview po skanie (must-have)**
  - podgląd PDF / strony
  - akcje: Save / Retake
  - *Efekt: bez tego appka jest „techniczna”, nie „userowa”*
- [ ] **6. Filtry (duży upgrade)**
  - Auto, Color, B&W (zero sliderów na start)
- [ ] **7. Enhance toggle**
  - switch: „Enhance text” (dla faktur / dokumentów)
- [ ] **8. Loading „Scanning…”**
  - overlay, prosta animacja (alpha/pulse)

### 🥉 ETAP 3 – DOKUMENTY (LEPSZY UX)
- [ ] **9. „Ostatnie dokumenty”**
  - top 2–3 dokumenty, większe karty
- [ ] **10. Lepszy DocumentCard**
  - większy thumbnail, lepsza hierarchia tekstu
- [ ] **11. Share / Export (ważne!)**
  - duży przycisk, ikona, label: „Share PDF” (system share → nic nie budujesz sam)

### 🧠 ETAP 4 – LOGIKA PRODUKTOWA
- [ ] **12. Smart filename**
  - Zamiast: `Scan_2026-04-29_14-32` 👉 np: `Document_29_Apr`
- [ ] **13. Rename before save (PRO)**
  - Flow: scan → preview → rename → save
- [ ] **14. Sortowanie (PRO)**
  - newest, name, pages

### 📊 ETAP 5 – ANALYTICS (OBOWIĄZKOWE)
- [ ] **15. Funnel**
  - Scanner: `scan_option_selected`, `scan_started`, `scan_completed`, `pdf_saved`, `share_completed`
  - Monetyzacja: `paywall_shown`, `purchase_started`, `purchase_completed`
- [ ] **16. Dodatkowe eventy**
  - `scan_abandoned`, `pdf_opened`

### ⚠️ NIE ROBIĆ TERAZ
- ❌ foldery
- ❌ cloud
- ❌ slider brightness

**🧠 PODSUMOWANIE PLANU:**
- 👉 ETAP 1–2 = MUST
- 👉 ETAP 3–5 = polish

---
### 🛠️ Stabilität & Production Polish (V1.0.1)
- **Dependency Management:** `AppCompat` korrekt eingebunden für volle Kompatibilität auf frischen Setups.
- **Gradle Wrapper:** Vollständiger Wrapper (`gradlew`) wiederhergestellt für konsistente CI/CD und lokale Builds.
- **Robustness:** Scanner-Hänger bei Start-Fehlern behoben; Fehler werden jetzt sauber an die UI kommuniziert.
- **Performance:** Coroutine-Leaks in der Dokumentenliste (bei Retry-Aktionen) beseitigt.
- **Data Integrity:** Kollisionsschutz für Dateinamen implementiert (Sekunden-Präzision + automatisches Suffix wie `(1)`).
- **Security:** Sensible `google-services.json` aus Git entfernt und durch ein Template (`.example`) ersetzt. Keystore-Dateien sind via `.gitignore` abgesichert.
- **Cleanup:** Unnötige Altlasten (750MB Heap-Dump) aus dem Workspace entfernt.

---
### 🧠 Intelligent OCR & Background Processing (V1.1.0)
- **Background OCR:** Integration von `WorkManager` + `ML Kit` für asynchrone Texterkennung (funktioniert zuverlässig im Hintergrund).
- **Hilt-Work Integration:** Saubere Dependency Injection für Hintergrund-Worker.
- **Database Migration:** Upgrade auf Schema V3 mit dedizierten Spalten für `extractedText` und `ocrStatus`.
- **Smart Token-Search:** Umstellung von Phrase-Search auf robuste Wort-Token-Suche (AND-Logik). Findet Inhalte auch bei Zeilenumbrüchen.
- **Radical Normalization:** Bereinigung von Whitespace und Line-Breaks im OCR-Text für präzise Suchergebnisse.
- **Real-time UI:** Refactoring des `DocumentsViewModel` auf deklarative Flows (`stateIn`) für sofortige Updates der Liste nach Hintergrund-Prozessen.
- **Premium Workflow:** "Rename before saving" Dialog exklusiv für PRO-Nutzer integriert.

---
*Status am 01.05.2026: OCR-Meilenstein erreicht. App ist nun feature-complete für die erste intelligente Version.*
