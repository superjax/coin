# Coin (BalanceBuddy)

An Android app for parents to track children's allowances and finances, backed by Google Sheets.

## Features

- **Per-child balances** — track income, expenses, and donations for each child
- **Allowance scheduling** — configure weekly, bi-weekly, monthly, or custom intervals; optionally pin to a specific day of the week
- **Unpaid allowance tracking** — batch-review and apply missed allowances
- **Donation tracking** — calculates tithing based on a configurable percentage, with support for tithing-exempt income
- **Google Sheets backend** — all data lives in a Google Sheet the user owns; accessible directly from the app menu

## Requirements

- Android 7.0+ (API 24)
- Google account with access to Google Sheets

## Setup

### 1. Google Cloud Project

1. Create a project at [console.cloud.google.com](https://console.cloud.google.com)
2. Enable the **Google Sheets API**
3. Create an **OAuth 2.0 Client ID** for Android
4. Register your app's SHA-1 signing certificate fingerprint

### 2. Build

```bash
# Clone the repo
git clone git@github.com:superjax/coin.git
cd coin

# Build debug APK
./gradlew assembleDebug

# Install on connected device/emulator
./gradlew installDebug
```

Or open in Android Studio and run from there.

### 3. First Launch

On first launch the app will prompt for Google Sign-In. After authentication it creates a new Google Sheet titled **"Balance Buddy Data"** with three tabs:

| Sheet | Contents |
|-------|----------|
| Children | Child profiles and allowance configuration |
| Transactions | All income, expense, and donation records |
| Config | Global settings (donation %, allowance day) |
