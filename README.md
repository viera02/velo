<div align="center">
  <img src="docs/images/velo-icon.svg" width="84" height="84" alt="Velo app icon" />
  <h1>Velo</h1>
  <p>Local-first personal finance and cashflow tracker for Android, built with Jetpack Compose.</p>
  <p>
    <a href="https://github.com/viera02/velo/releases/latest"><img src="https://img.shields.io/github/v/release/viera02/velo?style=flat&label=Download%20APK&color=2BB67D" alt="Download APK" /></a>
    <a href="https://github.com/viera02/velo/actions/workflows/ci.yml"><img src="https://github.com/viera02/velo/actions/workflows/ci.yml/badge.svg?branch=main" alt="Android CI" /></a>
    <a href="#privacy--security"><img src="https://img.shields.io/badge/Data-On--Device-1F2937?style=flat" alt="Data On-Device" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-F59E0B?style=flat" alt="MIT License" /></a>
    <br />
    <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat&logo=kotlin&logoColor=white" alt="Kotlin" /></a>
    <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-2024.10.01-4285F4?style=flat&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
    <a href="https://developer.android.com/about/versions/oreo"><img src="https://img.shields.io/badge/Min%20SDK-26%20%28Android%208.0%29-34A853?style=flat" alt="Min SDK 26" /></a>
  </p>
</div>

## Why Velo

Velo is a local-first Android expense and cashflow tracker where your balances, transaction history, and parsed bank alerts stay on your phone. Most finance apps lump every account into one total and tie budgets to calendar months. Velo separates day-to-day spending cash from reserves and term savings, runs budgets on payday-to-payday cycles, and reads incoming bank notifications on device to cut down manual entry.

## Preview

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <img src="docs/images/screen-home.png" alt="Home screen showing spendable cash, spending pace, and account roles" /><br />
      <sub>Home and spending pace</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/images/screen-entry.png" alt="One-thumb transaction entry sheet with habits and calculator numpad" /><br />
      <sub>One-thumb logging</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/images/screen-analytics.png" alt="Reports screen with category donut chart, cycle movers, and daily heatmap" /><br />
      <sub>Cycle reports</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/images/screen-themes.png" alt="Preferences screen in Noir Champagne theme showing themes, app icons, and payday cycle" /><br />
      <sub>Themes and icons</sub>
    </td>
  </tr>
</table>

*Preview screens use sample VND data. Fresh installs open a first-run setup for language, base currency, theme, and budget cycle, then start empty with default categories and `0` Main Bank and Cash wallets.*

## Download

Grab the latest signed Android APK from the [Releases](https://github.com/viera02/velo/releases/latest) page (Android 8.0 or newer). Each release includes a SHA-256 checksum for verification.

Starting with `v1.2.2`, Velo includes a built-in GitHub Releases updater in Preferences (with optional background checks on launch) that downloads, verifies the SHA-256 checksum, and installs new APKs in place while keeping your local data intact.

If you prefer a strictly offline build with no `INTERNET` permission at all, [v1.2.1](https://github.com/viera02/velo/releases/tag/v1.2.1) remains available on the Releases page.

## Features

### Accounts and liquidity

- Assign each wallet a role (`Spending`, `Bills`, `Reserve`, or `Savings`) so day-to-day cash stays separate from dedicated bill envelopes, emergency funds, and long-term savings. Bills tied to a `Bills` envelope are not double-deducted from daily spendable cash.
- Switch the home summary between immediately spendable cash and total net worth across all wallets.
- Track term deposits with maturity dates, countdown badges, and annual percentage yield (APY).
- Hold balances across 19 supported currencies (`VND`, `USD`, `EUR`, `GBP`, `JPY`, `KRW`, `SGD`, `AUD`, `CAD`, `THB`, `CNY`, `IDR`, `MYR`, `PHP`, `INR`, `CHF`, `NZD`, `HKD`, and `TWD`), choose any base display currency, and customize per-account exchange rates offline.
- Use integer minor-unit storage so zero-decimal currencies (`VND`, `JPY`, `KRW`, `IDR`, `TWD`) get a `+000` shortcut while decimal currencies (`USD`, `EUR`, `GBP`, and others) support exact cents.

### Payday-to-payday cycle

- Set your cycle start date to your actual salary day instead of the 1st of the month.
- Shift payday backward automatically when it lands on a weekend or public holiday, with selectable calendars for Vietnam, US, UK, Singapore, Japan, or weekends only.

### Fast one-thumb logging

- Categories sort by frequency so your most-used options stay near the bottom of the screen.
- Recurring entry combinations are suggested as habit templates based on past transactions.
- The amount pad includes inline arithmetic, switching between a `000` key for zero-decimal currencies and `.` for decimal currencies.
- Money inputs across budgets, bills, debts, goals, and account balances format thousands separators live as you type.
- Account-to-account transfers support bank fees in the same entry without counting the transfer itself as an expense.

### Bank notification capture

- An on-device `NotificationListenerService` parses transaction alerts across 19 currencies (supporting both period-decimal and comma-decimal formats) from 39 built-in banks and e-wallets, including 14 Vietnamese apps (Vietcombank, Techcombank, MB Bank, BIDV, ACB, TPBank, VPBank, VietinBank, MoMo, ZaloPay, ShopeePay, Timo, Cake, Sacombank) and 25 global banks and wallets (Google Wallet, Samsung Wallet, Revolut, Wise, Monzo, Starling Bank, N26, Chase, Bank of America, Wells Fargo, Citi, Capital One, Amex, PayPal, Venmo, Cash App, DBS, OCBC, UOB, GrabPay, Touch 'n Go, GCash, PayPay, KakaoPay, GoPay). You can also add any installed bank app from Preferences, pause individual apps, and inspect the last 25 captured or skipped notifications in an on-device activity log.
- Tiered keyword and settled-transaction checks drop marketing pushes, voucher promos, and pending holds.
- Duplicate alerts for the same transaction (including Google Wallet and Samsung Wallet taps paired with bank alerts) merge within a 90-second to 2-minute window, and opposite-direction bank alerts for the same amount can be linked as a single transfer.
- Merchant memory learns categories from your past transactions for both Bank Inbox and Quick Entry, and manual bank-to-wallet choices stick for future alerts.
- Bank Inbox cards let you edit notes inline, switch between Expense and Transfer, approve matching alerts directly as debt or bill payments, undo accidental dismissals, and reconcile reported bank balances with culprit detection for misplaced entries.

### Budgets, bills, and spending pace

- Exclude fixed obligations or recurring transfers (such as `Family`) from overall budgets so planned outflows do not distort daily spending limits.
- A time-adjusted pace bar and weekly checkpoints compare budget usage against where today sits in the cycle so you can spot early-cycle overspending before the final week.
- Track fixed or variable/estimated recurring bills (with a confirm-amount dialog on log and automatic estimate updates), personal IOUs and debts, and savings goals that can auto-sync from linked accounts.
- Use the Payday Split planner to preview remaining daily and weekly runway after upcoming bills before moving money into reserves or savings.
- Schedule local notifications for upcoming bills and daily check-ins, with automatic rescheduling after a reboot.

### Reports and insights

- Compare category totals against the previous cycle to see which categories rose or fell the most.
- Inspect spending intensity day by day on an interactive cycle heatmap.
- View category breakdowns in a donut chart, 6-cycle income vs. expense cashflow bars, and a historical net worth line with cycle windows and cycle-over-cycle deltas.
- Read a short plain-language takeaway under each report (for example, how this cycle compares with the last one, or which weekday you spend the most), plus weekly pace bars (`W1–W4`) and an automatic end-of-cycle recap on payday summarizing savings rate, front-loading, budget breach day, and large-purchase outliers. All insights run on-device and respect hidden balances.

### Languages and first-run setup

- Full localization in six languages: English (`values`), Vietnamese (`values-vi`), Spanish (`values-es`), Japanese (`values-ja`), Korean (`values-ko`), and Simplified Chinese (`values-zh-rCN`), with an in-app language picker synced with Android per-app language settings.
- Built-in categories localize automatically in the UI while keeping stable canonical keys in SQLite so switching languages never breaks existing transactions or budgets.
- Fresh installs walk through a 4-step setup: language and theme, locale-suggested base currency and starting balances, budget cycle with a live preview of the current window and regional holiday calendar, and optional bank notification capture.
- A First steps card on Home, one-time tips on each tab, and a `?` button on every screen open a short guide to logging, reading reports, and planning.
- Adding another language only requires adding a new `app/src/main/res/values-<lang>/strings.xml` file and registering its tag in `locales_config.xml` and `LocaleHelper.kt`.

### Themes, icons, and backups

- Choose from six built-in themes (Noir Champagne, Monochrome Stealth, Midnight Slate, Obsidian Jade, Rosewood Noir, and Ivory Editorial), paired with locally bundled Plus Jakarta Sans.
- Switch between five adaptive launcher icons from Settings via `<activity-alias>`: Dark Wallet, Ivory Wallet, Sculpted V, Ivory V, and 2D Kinetic.
- Lock the app with Android Biometric authentication or a local PIN.
- Add a home-screen summary widget with a direct shortcut into the app.
- Export and restore full JSON database snapshots (including custom tracked bank apps and holiday preferences), export transaction history as CSV, or import CSV files from Velo, YNAB, Spendee, Wallet by BudgetBakers, and generic bank statements with an interactive preview before saving.

## Architecture and tech stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | `2.0.21` |
| UI toolkit | Jetpack Compose (BOM) & Material 3 | `2024.10.01` |
| Build tooling | Android Gradle Plugin / KSP | `8.7.3` / `2.0.21-1.0.27` |
| Local database | Room (`velo_spend.db`, schema v3, explicit migrations `1→2→3`) | `2.6.1` |
| Preferences | Jetpack DataStore (Preferences) | `1.1.1` |
| Async & state | Kotlinx Coroutines & Lifecycle (`StateFlow`, `Dispatchers.Default`) | `1.9.0` / `2.8.7` |
| Security | AndroidX Biometric | `1.1.0` |
| Platform | Compile / Target SDK 35, Min SDK 26 | Android 8.0 to 15 |

```mermaid
flowchart LR
    UI["Compose UI - Screens & Components"] --> VM["VeloViewModel (StateFlow, Dispatchers.Default)"]
    VM --> Repo["VeloRepository"]
    Repo --> Room["Room v3 (8 Entities, SQLite)"]
    Repo --> Prefs["DataStore Preferences"]
    Services["Android Services (NotificationListener, Reminders, Widget)"] --> Repo
    Services -.-> UI
```

## Project structure

```text
app/src/main/java/com/velo/spend/
├── MainActivity.kt                  # Single-activity host, lock gate, navigation shell
├── VeloApp.kt                       # Application entry point & dependency container
├── data/
│   ├── db/
│   │   ├── VeloDao.kt               # Reactive Flow queries & transactional mutations
│   │   └── VeloDatabase.kt          # Room v3 schema & MIGRATION_1_2 / MIGRATION_2_3
│   ├── model/
│   │   └── Entities.kt              # Wallet, Category, Transaction, Budget, Recurring, Debt, Goal, PendingAlert
│   ├── prefs/
│   │   └── VeloPrefs.kt             # DataStore-backed user preferences
│   ├── repo/
│   │   └── VeloRepository.kt        # Data access, backup/restore, CSV export, aggregation helpers
│   └── util/
│       ├── AlertPlanMatcher.kt      # Matches bank alerts to active debts and recurring bills
│       ├── AppIconManager.kt        # Dynamic launcher icon switching via PackageManager
│       ├── AppUpdateChecker.kt      # Semver comparison, GitHub parser & release notes formatter
│       ├── AppUpdateManager.kt      # In-app APK download, SHA-256 check & installer launch
│       ├── BalanceSyncHelper.kt     # Culprit detection & stale adjustment cleanup for balance sync
│       ├── BankCaptureLog.kt        # On-device ring buffer of the last 25 bank notifications
│       ├── BankNotificationParser.kt # On-device parser for 39 built-in + custom bank packages (19 currencies)
│       ├── CategoryLocalization.kt  # Canonical DB category names to localized labels
│       ├── CurrencyRegistry.kt      # 19 currencies, minor-unit math, FX conversion, locale defaults
│       ├── InsightEngine.kt         # Deterministic plain-language financial takeaways
│       ├── InstalledAppsHelper.kt   # Zero-permission installed launcher app lookup for custom bank capture
│       ├── LocaleHelper.kt          # Per-app locale switching for 6 languages (API 26 to 35)
│       ├── MerchantMemory.kt        # On-device category & wallet suggestions from tx history
│       ├── PaydayCycle.kt           # Payday cycle boundaries & regional holiday shifting (VN/US/UK/SG/JP)
│       └── UniversalCsvImporter.kt  # Delimiter/date/currency auto-detecting CSV importer with preview
├── service/
│   ├── BankNotificationListener.kt  # Self-healing NotificationListenerService + catch-up sweep
│   └── VeloReminderManager.kt       # Local AlarmManager / boot-safe reminder scheduling
├── ui/
│   ├── components/
│   │   ├── FeatureGuideSheet.kt     # Tabbed in-app guide triggered by ? on every screen
│   │   ├── InsightComponents.kt     # Insight strips and one-time dismissible tips
│   │   ├── UpdateDialog.kt          # Release notes, download progress & installer modal
│   │   └── VeloComponents.kt        # Shared cards, charts, pace bars, numpad controls
│   ├── screens/
│   │   ├── DashboardScreen.kt       # Liquidity hero, accounts, pace overview, quick actions
│   │   ├── TransactionsScreen.kt    # Ledger, search, filtering, grouped history
│   │   ├── AddTransactionSheet.kt   # 1-thumb entry sheet, habit chips, calculator pad
│   │   ├── PendingAlertsSheet.kt    # Review & approve captured bank notifications
│   │   ├── PlanningScreen.kt        # Budgets, recurring bills, debts, savings goals
│   │   ├── AnalyticsScreen.kt       # Movers, daily heatmap, donut, cashflow, net worth
│   │   ├── SettingsScreen.kt        # Currency, language, themes, icons, cycle, security, JSON/CSV I/O
│   │   ├── OnboardingScreen.kt      # First-run language, currency, theme & budget cycle setup
│   │   └── LockScreen.kt            # Biometric & PIN unlock screen
│   ├── theme/
│   │   └── VeloTheme.kt             # 6 color palettes & Plus Jakarta Sans typography
│   └── viewmodel/
│       └── VeloViewModel.kt         # Reactive UI state computed on Dispatchers.Default
└── widget/
    └── VeloWidgetProvider.kt        # Home-screen AppWidget provider
```

## Building and running

### Prerequisites

- Android Studio Hedgehog (2023.1.1) or newer (Ladybug+ recommended for AGP 8.7)
- Java 17
- Android SDK API 35 (compile and target), running on Android 8.0+ (API 26+)

### Clone and build

```bash
git clone https://github.com/viera02/velo.git
cd velo

# Build debug APK
./gradlew assembleDebug

# Run local unit tests
./gradlew testDebugUnitTest

# Build minified & resource-shrunk release APK
./gradlew assembleRelease
```

### Release signing (optional)

To sign release builds with your own key, add a `keystore.properties` file in the project root (ignored by git):

```properties
storeFile=path/to/your-release.keystore
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

Without `keystore.properties`, release builds fall back to the debug signing config for local testing.

### Enabling bank notification capture

1. Install and open Velo, then open Settings and tap Bank Notification Capture (or go to Android Settings > Notifications > Notification access).
2. Grant notification access to Velo.
3. On Android 13+ sideloaded APKs, if the toggle is disabled, open App info, tap the top-right menu, select Allow restricted settings, then return to Notification access and enable Velo.

## Privacy & security

- All financial data stays on the phone in the private Room database (`velo_spend.db`) and DataStore preferences until you export a JSON snapshot or CSV file yourself. Velo sends no telemetry, analytics, or crash logs.
- Starting in `v1.2.2`, Velo requests `INTERNET` and `REQUEST_INSTALL_PACKAGES` strictly for the built-in GitHub Releases updater (`api.github.com/repos/viera02/velo/releases/latest` and GitHub release APK downloads, verified against SHA-256 before installing). You can disable background update checks in Preferences.
- Need a strictly offline build with no `INTERNET` permission? Use [v1.2.1](https://github.com/viera02/velo/releases/tag/v1.2.1), the last release shipped without network access.
- `android:allowBackup="false"` keeps Android Auto Backup from uploading the SQLite database or preferences to cloud storage.
- Declared permissions are `INTERNET` and `REQUEST_INSTALL_PACKAGES` (in-app GitHub Releases updater), `USE_BIOMETRIC` (optional app lock), `POST_NOTIFICATIONS` (local reminders), `RECEIVE_BOOT_COMPLETED` (rescheduling reminders and listener recovery after reboot), and the user-granted `BIND_NOTIFICATION_LISTENER_SERVICE` (optional bank alert capture).

## License

Licensed under the [MIT License](LICENSE).
