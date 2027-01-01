# SpentFlow 💳✈️

**SpentFlow** is a modern, privacy-focused Android application designed for corporate expense tracking, business travel management, and multi-currency receipt management.

Built with **Jetpack Compose**, **Material 3**, **Room Database**, and **On-Device ML Kit OCR**, SpentFlow delivers fast, offline-first receipt scanning, dynamic live currency conversions, and PDF report generation.

---

## ✨ Key Features

### 📸 On-Device Receipt SmartScan (ML Kit OCR)
- **Instant Offline OCR**: Powered by Google ML Kit (`com.google.mlkit:text-recognition`) for ~30ms local text extraction.
- **Auto-Parsing**: Automatically detects merchant name, total amount, currency symbol, and payment method from receipt photos.
- **Encrypted Local Storage**: Receipt images are EXIF-stripped and encrypted at rest using hardware-backed Android Keystore `AES-256-GCM` in `filesDir/receipts/`, decrypting strictly in memory for display, OCR, and PDF export.
- **Full-Screen Photo Viewer**: Interactive modal dialog for viewing, zooming, and reviewing attached receipt photos.

### ✈️ Business Trips & Destination Autocomplete
- **Offline City & Currency Lookup**: Built-in database of 48 popular global business destinations that automatically sets trip destination and local currency (e.g. *Tokyo → JPY*, *Paris → EUR*, *London → GBP*).
- **Custom Trip Exchange Rates**: Option to set fixed exchange rate overrides per trip (e.g. *1 EUR = 1.08 USD*), instantly updating trip total costs and linked expense conversions in real time.

### 📊 Expense Reports & Direct Room Persistence
- **Direct Local Saving**: Reports save directly to Room SQLite without complex approval or submission workflow delays.
- **Interactive PDF & CSV Export**: Export comprehensive PDF expense reports complete with itemized summaries, totals in home currency, and embedded high-resolution receipt photo appendix pages.

### 🌐 Live Multi-Currency Conversion Engine
- **Live Exchange Rates**: Integrates with [ExchangeRate-API](https://open.er-api.com/v6/latest/USD) with automatic `SharedPreferences` caching.
- **App-Wide Reactive Sync**: Updating FX rates in Settings instantly re-calculates metrics across Dashboard, Reports, Trips, and Analytics screens.

### 📈 Analytics & Insights
- **Monthly Spend Trends**: Visual bar charts tracking spending over time.
- **Category Breakdown**: Donut charts showing distribution across Travel, Lodging, Meals, Software, and Office Supplies.
- **Top Merchants**: Automatic identification of top vendor spending.

### 📱 Samsung Galaxy Z Fold 8 & Foldable Adaptive UI
- **Cover & Inner Display Continuity**: Adapts automatically between a crisp **5-tab bottom `NavigationBar`** on the 5.5" (16:10) cover screen and a **6-item left `NavigationRail`** on the 7.6" (4:3) QXGA+ unfolded display and Samsung DeX.
- **Hinge-Aware Master-Detail**: Side-by-side two-pane flows for **Expenses**, **Business Trips**, and **Expense Reports**, plus 2-column grids for **Dashboard**, **Analytics**, and **Settings** that align cleanly around physical vertical fold bounds (`FoldingFeature`).
- **Flex / Tabletop Mode**: Half-opened horizontal posture places receipt viewfinders, full-screen receipt photos, and rendered PDF pages above the hinge crease while keeping OCR results, page steppers, and controls on the flat bottom half.

---

## 🛠️ Tech Stack & Architecture

- **UI Framework**: Jetpack Compose (100% Kotlin UI) with Material 3 (Emerald Design System), `material3-window-size-class` & Jetpack WindowManager (`androidx.window:window:1.5.1`)
- **Architecture**: MVVM (Model-View-ViewModel) + Repository Pattern with Kotlin `StateFlow` and `combine` reactive streams
- **Database**: Room v4 + SQLCipher (`net.zetetic:sqlcipher-android`) with Android Keystore-wrapped 256-bit key & KSP
- **Encryption**: SQLCipher DB encryption at rest, Android Keystore AES-256-GCM receipt encryption, and mandatory AES-256-GCM + PBKDF2 encrypted backups
- **Machine Learning**: Google ML Kit Text Recognition
- **Networking**: `HttpURLConnection` for lightweight ExchangeRate-API & optional Gemini OCR queries
- **Export Engines**: Android `PdfDocument` API + CSV Exporter
- **Target SDK**: Android 17 (SDK 37) | **Compile SDK**: SDK 37.1 | **Min SDK**: SDK 26

---

## 📂 Project Structure

```
com.spentflow.tracker/
├── data/
│   ├── local/               # Room Database, DAOs & Entities
│   │   ├── AppDatabase.kt
│   │   ├── dao/             # ExpenseDao, TripDao, ReportDao
│   │   └── entity/          # ExpenseEntity, TripEntity, ReportEntity
│   ├── model/               # Domain Models (Expense, Trip, Report, CurrencyData)
│   └── repository/          # ExpenseRepository, TripRepository, ReportRepository
├── ui/
│   ├── components/          # Reusable UI Composables
│   │   ├── ReceiptViewerDialog.kt
│   │   ├── ReceiptScannerModal.kt
│   │   ├── PdfPreviewModal.kt
│   │   ├── ReportSelector.kt
│   │   ├── TripSelector.kt
│   │   ├── CurrencyDropdown.kt
│   │   └── TripCard.kt / ReportCard.kt / ExpenseCard.kt
│   ├── navigation/          # AppNavigation & Screen Routing
│   ├── screens/             # Main App Screens
│   │   ├── dashboard/       # DashboardScreen & DashboardViewModel
│   │   ├── expenses/        # ExpenseListScreen & AddEditExpenseScreen
│   │   ├── reports/         # ReportListScreen, ReportDetailScreen, CreateReportScreen
│   │   ├── trips/           # TripListScreen, TripDetailScreen, EditTripExchangeRateDialog
│   │   ├── analytics/       # AnalyticsScreen & AnalyticsViewModel
│   │   └── settings/        # SettingsScreen & SettingsViewModel
│   └── theme/               # Material 3 Emerald Color Palette & Typography
└── utils/                   # Utilities & Helper Engines
    ├── CurrencyUtils.kt      # Dynamic Currency Conversion Engine
    ├── ExchangeRateApi.kt    # Live Rates Fetcher & Cache
    ├── MlKitReceiptScanner.kt# On-Device ML Kit Text Recognition
    ├── PdfExporter.kt        # PDF Generator with Receipt Appendices
    ├── CsvExporter.kt        # CSV Report Exporter
    ├── CityAutocomplete.kt   # Destination Search & Currency Mapping
    └── ReceiptImageStorage.kt# Permanent Receipt Photo Storage Utility
```

---

## 🚀 Building & Running

### Prerequisites
- Android Studio Ladybug (or newer)
- JDK 17+
- Android SDK 37

### Commands
```bash
# Clone repository
git clone https://github.com/user/SpentFlow.git
cd SpentFlow

# Compile Kotlin debug build
./gradlew compileDebugKotlin

# Build APK
./gradlew assembleDebug

# Install on connected device or emulator
./gradlew installDebug
```

---

## 📄 License
This project is licensed under the MIT License.
