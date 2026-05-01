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
- **Bento-Style Redesign (V1.2):** Premium-Interface mit Petrol-Designsystem, 72dp FAB und Bento-Kacheln.
- **Theming:** Vollständiger Support für Light/Dark Mode (manuell und System-Default).
- **Branding:** Adaptive Icons (Vektorgrafiken) inkl. Monochrome-Support.
- **Navigation:** Jetpack Compose Navigation mit Type-Safe Routes.

### 🌍 Lokalisierung & Rechtliches
- **Sprachen:** DE, EN, ES, FR, IT, NL, PL, PT vollständig implementiert und synchronisiert (inkl. Folders & Privacy).
- **Privacy Policy:** Rechtssichere Erklärung erstellt und via GitHub Pages gehostet.
- **Play Store Vorbereitung:** App-Link zur Privacy Policy im Settings-Screen integriert.

### 🛠️ Qualität & Sicherheit
- **Security:** HTTPS-Zwang via Android Manifest aktiviert.
- **Firebase:** Analytics und Crashlytics integriert und erfolgreich getestet.
- **Firebase Test Lab:** Robo-Test erfolgreich bestanden (0 Fehler, 100% stabil).
- **Git:** Repository initialisiert und auf GitHub gesichert.

---

### 🎨 Premium UI & Global Design (V1.2.0) - *HEUTE*
- **Bento Home Screen:** Vollständiger Umbau auf ein modernes, helles Design ("Light-First").
- **Petrol Design System:** Reduzierte 9-Farben-Palette für maximale Konsistenz und Premium-Gefühl.
- **Live OCR Status Badges:** Dynamische Badges (Warteschlange, Läuft, Fertig, Fehler) mit Animationen direkt auf den Dokumentkarten.
- **Integrierte Suche:** Neues Suchfeld direkt im Header ("Dokumente durchsuchen").
- **Folders Preview:** Horizontale Filter-Chips für Kategorien (Alle, Rechnungen, Verträge, Steuer).
- **Optimierte Ergonomie:** 72dp Squircle FAB und 140dp Bottom-Padding für perfekte Bedienbarkeit.
- **Date Formatting:** Natürliche Lokalisierung ("1. Mai 2026") über alle Sprachen hinweg.

---

### 🧠 Intelligent OCR & Background Processing (V1.1.0)
- **Background OCR:** Integration von `WorkManager` + `ML Kit` für asynchrone Texterkennung.
- **Hilt-Work Integration:** Saubere Dependency Injection für Hintergrund-Worker.
- **Database Migration:** Upgrade auf Schema V3 mit dedizierten Spalten für `extractedText` und `ocrStatus`.
- **Smart Token-Search:** Umstellung von Phrase-Search auf robuste Wort-Token-Suche (AND-Logik).
- **Radical Normalization:** Bereinigung von Whitespace für präzise Suchergebnisse.
- **Premium Workflow:** "Rename before saving" Dialog exklusiv für PRO-Nutzer integriert.

---

### 📁 Folder Management & Stability (V1.3.0) - *STABILISIERT & POLIERT*
- **UI State Stability:** Refactoring der ViewModel-Logik; Header, Suche und Ordner-Chips bleiben jetzt auch bei leeren Listen stabil sichtbar.
- **Smart Folder Deletion:** Implementierung atomarer Room-Transaktionen (`withTransaction`); Dokumente werden beim Löschen eines Ordners sicher nach "Unsortiert" verschoben.
- **Folder Options UX:** Einführung eines modernen Bottom-Sheets für Ordner (Umbennenen & Löschen) mit haptischem Feedback.
- **Folder Renaming:** Vollständige Unterstützung für das nachträgliche Umbenennen von Ordnern inkl. Validierung.
- **Datenbank V4:** Migration auf Room Schema V4 mit Foreign-Key-Logik (SET_NULL beim Löschen).
- **Batch-Actions:** Massenweises Verschieben in Ordner oder Löschen ausgewählter Dateien.
- **Dynamischer Move-Workflow:** Erstellen von neuen Ordnern direkt während des Verschiebens ("Create & Move").
- **Folder Badges:** Sichtbare Zuordnung der Ordnernamen direkt auf den Dokumentenkarten.

---

## 🚀 Kommende Schritte (Monetarisierungs-Sprint)

### 💰 Monetarisierung (FREE + PRO Model)
- **Modell:** Einmalzahlung (Life-time) statt Abo (geplant: 2,99€).
- **PurchaseManager:** Integration von Google Play Billing Library.
- **Paywall:** Erstellung eines Verkaufs-Screens (USP: "No Cloud, No Account").

### 🔒 PRO Features (V1.4+)
- **Signaturen:** Dokumente direkt in der App unterschreiben.
- **PDF-Export Optionen:** Komprimierung und Passwortschutz.

---
- **Privacy & Transparency:** Dedizierter Bereich in den Einstellungen mit Erklärungen zur lokalen Verarbeitung.
- **Analytics Opt-out:** Reaktiver Toggle für Firebase Analytics & Crashlytics (maximaler Datenschutz-Standard).
- **Full Localization:** Alle Features (Ordner, Privatsphäre) sind nun in allen 8 Sprachen (DE, EN, ES, FR, IT, NL, PL, PT) vollständig übersetzt.
- **Tech-Debt Cleanup:** Alle Deprecation-Warnungen (Material 3) behoben und Code-Stabilität in den Settings optimiert.

---
*Status am 01.05.2026: V1.3.0 ist finalisiert. Die App ist globalisiert, datenschutzkonform (Opt-out) und technisch auf dem neuesten Stand. Bereit für Monetarisierung (V1.4).*
