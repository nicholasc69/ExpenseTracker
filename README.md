# SpentFlow 💳✈️

**SpentFlow** is a modern, privacy-focused Android application designed for corporate expense tracking, business travel management, and multi-currency receipt management.

Built with **Jetpack Compose**, **Material 3**, **SQLCipher-encrypted Room Database**, and **On-Device ML Kit OCR** (with optional Gemini AI extraction), SpentFlow delivers fast, offline-first receipt scanning, end-to-end local encryption, foldable-adaptive layouts, live currency conversions, and PDF/CSV report generation.

---

## 📸 Screenshots

*Captured on Samsung Galaxy Z Fold 8 (7.6" unfolded portrait, adaptive `NavigationRail` layout):*

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/dashboard.png" alt="SpentFlow Dashboard" width="380" /><br />
      <b>Dashboard &amp; Category Breakdown</b>
    </td>
    <td align="center">
      <img src="docs/screenshots/expenses.png" alt="SpentFlow All Expenses" width="380" /><br />
      <b>Expenses &amp; Multi-Currency Conversion</b>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/analytics.png" alt="SpentFlow Analytics" width="380" /><br />
      <b>Analytics &amp; Monthly Spending Trends</b>
    </td>
    <td align="center">
      <img src="docs/screenshots/smartscan.png" alt="SpentFlow SmartScan OCR" width="380" /><br />
      <b>SmartScan (On-Device ML Kit / Gemini OCR)</b>
    </td>
  </tr>
</table>

---

## ✨ Key Features

### 📸 On-Device Receipt SmartScan (ML Kit OCR + Optional Gemini AI)
- **Instant Offline OCR**: Powered by Google ML Kit (`com.google.mlkit:text-recognition`) with multi-orientation and thermal-paper contrast enhancement for fast local text extraction.
- **Optional Cloud Extraction**: Supports an optional user-supplied Gemini API key kept strictly in volatile memory (`OutlinedSecureTextField` + `TextFieldState`, never persisted to `savedInstanceState`).
- **Multi-Photo Capture & Auto-Parsing**: Supports front/back or multi-page receipt photos and extracts merchant name, grand total, currency, date, category, and payment method.
- **Automatic Uncommitted Cleanup**: Discarded scanner sessions or cancelled expense edits automatically clean up uncommitted receipt files.
- **Full-Screen Photo Viewer**: Swipeable multi-photo viewer with pinch-to-zoom, double-tap zoom, and thumbnail navigation.

### 🔒 End-to-End Local Encryption & Security
- **Encrypted SQLite Database**: Room database encrypted at rest with **SQLCipher** (`net.zetetic:sqlcipher-android`) using an Android Keystore-wrapped 256-bit key (`DatabaseKeyManager`), including automatic in-place migration of legacy plaintext databases.
- **Encrypted Receipt Photos**: Receipt images are EXIF-stripped (removing GPS/device metadata) and encrypted at rest with hardware-backed Android Keystore `AES-256-GCM` (`"SFE1"` envelope in `filesDir/receipts/`). Images decrypt strictly in memory via a custom Coil `EncryptedReceiptFetcher` (`FileFactory` + `UriFactory`), OCR decoders, and PDF export.
- **Mandatory Encrypted Backups**: Exporting JSON backups requires a user passphrase (minimum 8 characters with confirmation) encrypted with `AES-256-GCM` + `PBKDF2WithHmacSHA256` (`BackupCrypto`), while preserving backward-compatible restore for legacy backups.

### ✈️ Business Trips & Multi-Currency Conversion
- **Offline Destination Autocomplete**: Built-in database of 48 global business destinations that automatically sets trip destination and local currency (e.g. *Tokyo → JPY*, *Paris → EUR*, *London → GBP*).
- **Custom Trip Exchange Rates**: Set fixed exchange rate overrides per trip (e.g. *1 EUR = 1.08 USD*) that propagate consistently across Trip Details, Expense Cards, Reports, PDF exports, and CSV exports.
- **Live Exchange Rates**: Integrates with [ExchangeRate-API](https://open.er-api.com/v6/latest/USD) with `SharedPreferences` caching and app-wide reactive recalculation across Dashboard, Reports, Trips, and Analytics.

### 📊 Expense Management, Policy Checks & Reports
- **Smart Filtering**: Search expenses by merchant or notes and filter by **Reimbursable** status and expense category.
- **USD-Normalized Policy Warnings**: Automatically flags expenses exceeding `$150.00 USD` equivalent that are missing an attached receipt.
- **Direct Local Reports & Exports**: Save reports directly in Room and export customizable **PDF** reports (configurable color theme, paper size, orientation, grouping, and receipt appendix layouts) and **CSV** spreadsheets.

### 📈 Analytics & Insights
- **Category Breakdown**: Responsive slim-ring (`16.dp`) donut chart showing category spend distribution, centered cleanly on wide displays and stacking automatically on narrow containers.
- **Monthly Spend Trends**: Visual vertical bar charts tracking spending over time.
- **Top Merchants**: Automatic identification of top vendor spending in a responsive grid.

### 📱 Samsung Galaxy Z Fold 8 & Foldable Adaptive UI
- **Cover Screen (`5.5" 16:10`, Compact)**: 5-tab bottom `NavigationBar` with header Settings shortcut and single-column layouts.
- **Unfolded Portrait (`7.6" 4:3`, Medium, Flat)**:
  - Vertically centered 6-destination `NavigationRail` positioned for thumb reach, with a top **SmartScan FAB** accessible from any screen.
  - **2-column adaptive grids** (`GridCells.Adaptive(300.dp)`) for **Expenses**, **Business Trips**, and **Expense Reports**.
  - Full-width **Dashboard** KPI cards, quick actions, centered Category Breakdown donut, and full-width **Recent Expenses** cards; full-width stacked **Analytics** charts with a 2-column Top Merchants grid; and centered single-column **Settings**, forms, and standalone detail views.
- **Unfolded Landscape (`Expanded`) & Half-Opened `Book` Posture**: Side-by-side `HingeAwareTwoPaneLayout` master-detail for **Expenses**, **Trips**, and **Reports**, plus 2-column splits for **Dashboard**, **Analytics**, and **Settings** aligned around physical vertical fold bounds (`FoldingFeature`).
- **Flex / Tabletop Mode**: Half-opened horizontal posture places receipt viewfinders, full-screen receipt photos, and rendered PDF pages above the hinge crease while keeping OCR results, page steppers, and controls on the flat bottom half.
- **Fold Continuity**: Preserves navigation composition via `movableContentOf` and preserves OCR results across fold/unfold transitions via `OcrScanResultSaver`.

### 🎨 High-Contrast Theme & Lightweight Icons
- **High-Contrast Material 3 Emerald Theme**: Deep slate typography (`#0F172A` / `#334155`) paired with WCAG-AA deep emerald (`#047857`) accents on crisp light surfaces (`dynamicColor = false`), plus full dark theme support.
- **Zero-Bloat Icon Catalog**: Replaced `material-icons-extended` with `material-icons-core` (`1.7.8`) plus a lazily cached 41-icon Compose `ImageVector` catalog (`AppIcons.kt`) for faster builds and a leaner APK.

---

## 🛠️ Tech Stack & Architecture

- **UI Framework**: Jetpack Compose (Compose BOM `2026.12.00`, Kotlin `2.5.0`) with Material 3, `material3-window-size-class`, and Jetpack WindowManager (`androidx.window:window:1.5.1`)
- **Architecture**: MVVM (Model-View-ViewModel) + Repository Pattern with Kotlin Coroutines, `StateFlow`, and `combine` reactive streams
- **Database & Encryption**: Room `2.8.5` (KSP) + SQLCipher `4.12.0` (`androidx.sqlite:sqlite:2.6.2`), Android Keystore `AES-256-GCM`, and `PBKDF2WithHmacSHA256` encrypted backups
- **Image Loading**: Coil `2.7.0` (`coil-compose`) with custom in-memory `EncryptedReceiptFetcher`
- **Machine Learning**: Google ML Kit Text Recognition (`16.0.1`) + optional Gemini REST API fallback
- **Export Engines**: Android `PdfDocument` API + RFC-safe CSV Exporter
- **Build Tooling**: AGP `9.5.3`, Gradle `9.9.2` with Configuration Cache, Build Cache, parallel execution, VFS watching, and parallel IDE sync
- **SDK Targets**: Target SDK `37` (Android 17) | Compile SDK `37.1` | Min SDK `26`

---

## 📂 Project Structure

```text
app/src/
├── main/java/com/spentflow/tracker/
│   ├── ExpenseTrackerApp.kt             # App DI container & Coil ImageLoaderFactory
│   ├── MainActivity.kt                  # Edge-to-edge host & WindowManager posture observer
│   ├── data/
│   │   ├── local/
│   │   │   ├── AppDatabase.kt           # SQLCipher-encrypted Room DB & in-place migration
│   │   │   ├── DatabaseKeyManager.kt    # Keystore-wrapped 256-bit SQLCipher passphrase
│   │   │   ├── dao/                     # ExpenseDao, TripDao, ReportDao
│   │   │   └── entity/                  # ExpenseEntity, TripEntity, ReportEntity
│   │   ├── model/                       # Expense, Trip, Report, CurrencyData, ReportLayoutSettings
│   │   └── repository/                  # ExpenseRepository, TripRepository, ReportRepository
│   ├── ui/
│   │   ├── adaptive/                    # AdaptiveLayoutState, HingeAwareTwoPaneLayout, TabletopSplitLayout
│   │   ├── components/                  # ReceiptScannerModal, ReceiptViewerDialog, PdfPreviewModal,
│   │   │                                # SpendingChart, ExpenseCard, TripCard, ReportCard, Selectors
│   │   ├── navigation/                  # AppNavigation (movableContentOf + Rail/BottomBar) & Screen
│   │   ├── screens/
│   │   │   ├── dashboard/               # DashboardScreen & DashboardViewModel
│   │   │   ├── expenses/                # ExpenseListScreen, AddEditExpenseScreen, ExpenseViewModel
│   │   │   ├── reports/                 # ReportListScreen, ReportDetailScreen, CreateReportScreen
│   │   │   ├── trips/                   # TripListScreen, TripDetailScreen, CreateTripDialog
│   │   │   ├── analytics/               # AnalyticsScreen & AnalyticsViewModel
│   │   │   └── settings/                # SettingsScreen & SettingsViewModel
│   │   └── theme/                       # Color, Theme, Type & lightweight AppIcons catalog
│   └── utils/
│       ├── BackupCrypto.kt              # Mandatory AES-256-GCM + PBKDF2 backup encryption
│       ├── BackupManager.kt             # Encrypted JSON export/restore with path validation
│       ├── CameraCaptureHelper.kt       # SafeTakePictureContract & OOM-safe EXIF/decrypted decoding
│       ├── CityAutocomplete.kt          # Offline destination & currency lookup
│       ├── CoroutineUtils.kt            # Cancellation-safe runSuspendCatching helper
│       ├── CsvExporter.kt               # CSV report exporter
│       ├── CurrencyUtils.kt             # Multi-currency & custom trip FX conversion engine
│       ├── EncryptedReceiptFetcher.kt   # Coil FileFactory & UriFactory in-memory decryption
│       ├── ExchangeRateApi.kt           # Live FX fetcher & SharedPreferences cache
│       ├── GeminiReceiptScanner.kt      # Optional Gemini REST OCR with ML Kit fallback
│       ├── MlKitReceiptScanner.kt       # On-device ML Kit multi-pass OCR engine
│       ├── PdfExporter.kt               # PDF generator with receipt photo appendices
│       ├── ReceiptCrypto.kt             # Keystore AES-256-GCM ("SFE1") receipt file encryption
│       └── ReceiptImageStorage.kt       # Internal receipt storage, migration & temp cleanup
└── test/java/com/spentflow/tracker/     # JVM unit tests (adaptive layouts, encryption, Coil fetcher,
                                         # backups, OCR, FX math, CSV, icons & URI serialization)
```

---

## 🚀 Building & Running

### Prerequisites
- Android Studio (with AGP 9.5+ / Gradle 9.9+ support)
- JDK 17+
- Android SDK 37 (`37.1`)

### Commands
```bash
# Clone repository
git clone https://github.com/user/SpentFlow.git
cd SpentFlow

# Compile Kotlin debug build (use .\gradlew.bat on Windows PowerShell)
./gradlew :app:compileDebugKotlin

# Run all JVM unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Install on connected device or emulator
./gradlew :app:installDebug
```

---

## 📄 License
This project is licensed under the MIT License.
