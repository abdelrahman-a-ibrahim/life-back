# LifeBack — Android

Shows people how many full days of this year they've spent on their phone, from Android's own screen-time history, in one tap. Arabic and English, follows the phone's language.

## What it does

1. The first screen explains the app and asks for one permission: **Usage access**.
2. The person turns it on in Settings and comes back. The report then appears by itself.
3. The report shows:
   - A calendar of the year with the days lost to the screen shaded in
   - Total hours, daily average, social media and video time
   - Month-by-month bars and the top apps, with icons
   - What that time could have been (family dinners, books, languages, walks)
   - A "cut X a day" slider showing the time they'd win back
   - A share button that posts their result as text

No internet permission, no account, no ads, no analytics. Nothing leaves the phone.

## How accurate it is

Android keeps detailed history for recent days and only summary buckets for older months. The app combines all of them, finest first. If the phone's history doesn't reach back to January 1 (a new phone, a factory reset), the missing part is estimated from the daily average, and the report says so.

## Build and run

1. Install **Android Studio** (latest stable).
2. File → Open → pick the `LifeBack` folder. Let Gradle sync. Accept any suggested updates to the Android Gradle Plugin or SDK.
3. Plug in an Android phone with USB debugging on, then press Run.

## Before publishing

1. **Change the app ID.** In `app/build.gradle.kts`, set `applicationId` to something only you own, e.g. `com.yourname.lifeback`. It can never change after publishing.
2. **Sign a release build.** Build → Generate Signed App Bundle → Android App Bundle (.aab). Create a keystore and keep it safe; you need it for every update.
3. **Host the privacy policy.** Put `PRIVACY_POLICY.md` on any public page (GitHub Pages, Google Sites, Notion) and use that link in the Play Console.
4. **Store graphics.** Play needs a 512×512 icon, a 1024×500 feature graphic and at least 2 phone screenshots. Take screenshots of the report on your own phone.

## Publishing on Google Play

1. Create a developer account at play.google.com/console (one-time fee).
2. Create the app, then fill in the store listing from `STORE_LISTING.md`.
3. **App content** section:
   - Privacy policy: your hosted link.
   - Data safety: no data collected, no data shared. All processing happens on the device.
   - Ads: no. Target audience: 18+ is the simplest choice.
4. Upload the `.aab` to **Closed testing** first. New personal accounts must currently run a closed test with a minimum number of testers for a set number of days before they can publish to production; the Console shows the exact rule for your account.
5. Promote to **Production** when the test period is done.

### Notes on the permission

`PACKAGE_USAGE_STATS` is a special permission the user grants in Settings; it isn't a normal pop-up. Play accepts it for digital-wellbeing apps when the app clearly explains why it's needed before asking. The intro screen does that. Keep that screen if you redesign the app.

## Project layout

```
app/src/main/java/app/lifeback/
  MainActivity.kt          entry point, switches between screens
  MainViewModel.kt         permission check and loading state
  data/UsageRepository.kt  reads and combines Android usage history
  ui/Screens.kt            intro, loading, empty and report screens
  ui/Theme.kt              colors and type
app/src/main/res/values/strings.xml      English text
app/src/main/res/values-ar/strings.xml   Arabic text
```

## Ideas for version 2

- A home-screen widget with today's time
- A weekly reminder notification with the week's total
- A share image (card) in place of plain text
- Daily goals with streaks
