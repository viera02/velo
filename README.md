# Velo

**Offline-first personal finance & cashflow tracker for Android (Jetpack Compose).**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-2024.10.01-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Material 3](https://img.shields.io/badge/Material%203-Compose-6750A4?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Room](https://img.shields.io/badge/Room-2.6.1%20%28v3%29-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-26%20%28Android%208.0%29-34A853?style=flat-square)](https://developer.android.com/about/versions/oreo)
[![Offline-First](https://img.shields.io/badge/Network-Offline--First-1F2937?style=flat-square)](#privacy--security)
[![License: MIT](https://img.shields.io/badge/License-MIT-F59E0B?style=flat-square)](LICENSE)

---

## Why Velo

Velo is a 100% local Android expense and cashflow tracker built without the `INTERNET` permission—your balances, transaction history, and bank alerts never leave the device. Most finance apps lump every balance into one number and force calendar-month budgets; Velo separates liquid spending accounts from reserves and term savings, tracks budgets on payday-to-payday cycles, and captures incoming bank notifications locally so daily logging takes seconds.

---

## Features

### Accounts & Liquidity
- **Account Roles (`Spending`, `Reserve`, `Savings`)**: Keep day-to-day cash separate from emergency funds and long-term savings so your spendable balance reflects what you can actually spend today.
- **Spendable Now vs. Total Net Worth**: Toggle the hero summary between immediately liquid cash and full net worth across all wallets.
- **Term Deposits**: Track maturity dates, countdown badges, and annual percentage yield (APY) on savings accounts.
- **Multi-Currency FX**: Store balances across multiple currencies with normalized VND conversion for consolidated totals and reports.

### Payday-to-Payday Cycle
- **Custom Cycle Start Day**: Align budgets, spending pace, and analytics to your actual salary day instead of the 1st of the month.
- **Business-Day Shifting**: Automatically adjusts cycle start dates backward when a payday falls on a weekend or Vietnam public holiday.

### Fast 1-Thumb Logging
- **Frequency-Sorted Categories**: Surfaces the categories you use most right under your thumb.
- **Learned Habit Templates**: Suggests recurring transaction combinations based on your past entries.
- **Built-In Calculator Numpad**: Evaluate inline arithmetic directly in the amount pad, with a dedicated `000` shortcut for quick VND entry.
- **Transfers with Fees**: Record account-to-account transfers and associated bank fees in one step without inflating expense totals.

### Smart Bank Notification Capture
- **Offline `NotificationListenerService`**: Parses incoming transaction alerts from 15 Vietnamese banks and e-wallets (*Vietcombank, Techcombank, MB Bank, BIDV, ACB, TPBank, VPBank, VietinBank, MoMo, ZaloPay, ShopeePay, Timo, Cake, Sacombank, and Google Wallet*) strictly on-device.
- **Promo & Spam Filtering**: Drops marketing pushes, voucher promos, and non-transaction notifications using tiered keyword and settled-transaction checks.
- **2-Minute Duplicate Merging**: Consolidates back-to-back alerts from the same transaction (such as paired bank and card/wallet notifications) within a 2-minute window.
- **Smart Account Matching**: Routes pending alerts to the corresponding local wallet for quick review and confirmation.

### Budgets, Bills & Spending Pace
- **Fixed-Category Exclusions**: Exclude fixed obligations or recurring transfers (such as `Family`) from discretionary budgets so large planned outflows do not skew daily spending metrics.
- **Time-Adjusted Pace Bar**: Compares budget usage against a live cycle-progress marker to show whether your burn rate is ahead of or behind schedule.
- **Bills, Debts & Savings Goals**: Track recurring bills, personal IOUs/debts, and progress toward savings targets.
- **Offline Reminders**: Local scheduled notifications for upcoming bills and daily check-ins, restored automatically after device reboot.

### Reports & Insights
- **Month-over-Month Movers**: Highlights the categories with the largest increase or decrease compared to the previous cycle.
- **Interactive Daily Spending Heatmap**: Inspect spending intensity across each day of the cycle.
- **Category Breakdown & Trends**: Category donut chart, 6-cycle income vs. expense cashflow bars, and a historical net worth curve.

### Customization & Privacy
- **6 Curated Themes**: *Noir Champagne*, *Monochrome Stealth*, *Midnight Slate*, *Obsidian Jade*, *Rosewood Noir*, and *Ivory Editorial* (paired with locally bundled *Plus Jakarta Sans*).
- **5 Dynamic Launcher Icons**: Switch between *Dark Wallet*, *Ivory Wallet*, *Sculpted V*, *Ivory V*, and *2D Kinetic* directly from Settings via `<activity-alias>`.
- **App Lock**: Protect the app with Android Biometric authentication or a local PIN.
- **Home-Screen Widget**: Glanceable summary widget with quick entry into the app.
- **Portable Backups**: Export and restore full JSON database snapshots, or export transaction history as CSV.

---

## Architecture & Tech Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | `2.0.21` |
| UI Toolkit | Jetpack Compose (BOM) & Material 3 | `2024.10.01` |
| Build Tooling | Android Gradle Plugin / KSP | `8.7.3` / `2.0.21-1.0.27` |
| Local Database | Room (`velo_spend.db`, schema v3, explicit migrations `1→2→3`) | `2.6.1` |
| Preferences | Jetpack DataStore (Preferences) | `1.1.1` |
| Async & State | Kotlinx Coroutines & Lifecycle (`StateFlow`, `Dispatchers.Default`) | `1.9.0` / `2.8.7` |
| Security | AndroidX Biometric | `1.1.0` |
| Platform | Compile / Target SDK 35, Min SDK 26 | Android 8.0–15 |

```mermaid
flowchart LR
    UI["Compose UI - Screens & Components"] --> VM["VeloViewModel (StateFlow, Dispatchers.Default)"]
    VM --> Repo["VeloRepository"]
    Repo --> Room["Room v3 (8 Entities, SQLite)"]
    Repo --> Prefs["DataStore Preferences"]
    Services["Android Services (NotificationListener, Reminders, Widget)"] --> Repo
    Services -.-> UI
```

---

## Project Structure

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
│       ├── AppIconManager.kt        # Dynamic launcher icon switching via PackageManager
│       └── PaydayCycle.kt           # Payday cycle boundaries & Vietnam holiday shifting
├── service/
│   ├── BankNotificationListener.kt  # On-device parser for 15 bank & e-wallet packages
│   └── VeloReminderManager.kt       # Offline AlarmManager / boot-safe reminder scheduling
├── ui/
│   ├── components/
│   │   └── VeloComponents.kt        # Shared cards, charts, pace bars, numpad controls
│   ├── screens/
│   │   ├── DashboardScreen.kt       # Liquidity hero, accounts, pace overview, quick actions
│   │   ├── TransactionsScreen.kt    # Ledger, search, filtering, grouped history
│   │   ├── AddTransactionSheet.kt   # 1-thumb entry sheet, habit chips, calculator pad
│   │   ├── PendingAlertsSheet.kt    # Review & approve captured bank notifications
│   │   ├── PlanningScreen.kt        # Budgets, recurring bills, debts, savings goals
│   │   ├── AnalyticsScreen.kt       # Movers, daily heatmap, donut, cashflow, net worth
│   │   ├── SettingsScreen.kt        # Themes, icons, cycle config, security, JSON/CSV I/O
│   │   └── LockScreen.kt            # Biometric & PIN unlock screen
│   ├── theme/
│   │   └── VeloTheme.kt             # 6 color palettes & Plus Jakarta Sans typography
│   └── viewmodel/
│       └── VeloViewModel.kt         # Reactive UI state computed on Dispatchers.Default
└── widget/
    └── VeloWidgetProvider.kt        # Home-screen AppWidget provider
```

---

## Building & Running

### Prerequisites
- **Android Studio**: Hedgehog (2023.1.1) or newer (Ladybug+ recommended for AGP 8.7)
- **JDK**: Java 17
- **Android SDK**: API 35 (compile/target), running on Android 8.0+ (API 26+)

### Clone & Build

```bash
git clone https://github.com/vytr09/velo.git
cd velo

# Build debug APK
./gradlew assembleDebug

# Run local unit tests
./gradlew testDebugUnitTest

# Build minified & resource-shrunk release APK
./gradlew assembleRelease
```

### Release Signing (Optional)
If you want to sign release builds with your own key, add a `keystore.properties` file in the project root (excluded from version control):

```properties
storeFile=path/to/your-release.keystore
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

When `keystore.properties` is not present, release builds fall back to the debug signing configuration for local testing.

### Enabling Bank Notification Capture
1. Install and open Velo, then navigate to **Settings → Bank Notification Capture** (or open Android **Settings → Notifications → Notification read, reply & control / Notification access**).
2. Grant notification access to **Velo**.
3. On Android 13+ sideloaded APKs, if the toggle is restricted, open **App info → ⋮ (top-right menu) → Allow restricted settings** first, then return to Notification Access and enable Velo.

---

## Privacy & Security

- **Zero Network Access**: `AndroidManifest.xml` does not request `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`. The app cannot send telemetry, analytics, crash logs, or financial records off-device.
- **No Cloud Auto-Backup**: `android:allowBackup="false"` prevents Android Auto Backup from uploading your SQLite database or preferences to external cloud storage.
- **100% Local Persistence**: All financial records live exclusively inside the app's private Room database (`velo_spend.db`) and DataStore preferences. Backups only leave the device when you explicitly export a JSON snapshot or CSV file.
- **Minimal Permissions**: Only `USE_BIOMETRIC` (optional app lock), `POST_NOTIFICATIONS` (local reminders), `RECEIVE_BOOT_COMPLETED` (rescheduling local reminders after reboot), and the user-granted `BIND_NOTIFICATION_LISTENER_SERVICE` (optional bank alert capture) are declared.

---

## License

Licensed under the [MIT License](LICENSE).
