# Changelog

Every push to `main` builds an APK and publishes it under Releases. The release notes on GitHub are written from this file by CI, so edit them here.

## build-10: UX overhaul

**Headline**
- The big number is now hours (with minutes under it), shown first, above the calendar
- One headline number: total screen time since January 1, the same thing Digital Wellbeing counts. Android keeps screen on/off detail only for recent days, so the year is estimated from time in apps × the last 7 days' screen-time ratio (capped at 2.5×). Falls back to time in apps when that's not available
- "How is this counted?" explains the method with your own numbers
- Context line: full work months and share of every waking day

**Permission**
- If you come back from Settings without access, a help card shows the "Allow restricted settings" steps with a button straight to App info

**Report**
- Banner at the top when the phone's history doesn't reach January 1
- New stat: this week vs last week (time in apps), when Android kept last week's detail
- Month chart: tap a bar to see its value; months estimated from Android's yearly summary are merged into one dashed bar; clearer month labels (numbers in Arabic, Jan/Feb in English)
- "Social" tag next to social and video apps
- Equivalents now: family dinners, books, whole weekends, months of full-time work
- "Set a daily limit for your apps" opens the phone's screen-time app
- Header tidied: language moved into the ⋮ menu; legend wraps cleanly
- Privacy line at the bottom; calendar described for TalkBack

**Share**
- "Share my result" now shares a picture card (1080×1350) with the hours, the calendar and the app name, plus the text

## build-9: honest app bars

**Changes**
- App bars in "Where the time went" now show each app's share of your total screen time (YouTube ≈ 26%), not its size compared with the top app, which always filled the bar
- Percentage shown next to the hours

## build-8: clearer naming

**Changes**
- "Screen on" renamed to "Total screen time" (the same name Digital Wellbeing uses), next to "Time in apps", with a plain explanation of the difference

## build-7: Release notes for every build

**Changes**
- Each release on GitHub now shows its features, fixes and known problems, taken from this changelog
- No app changes: same as build 6

## build-6: language switch

**New**
- Arabic / English button on the first screen and on the report. Defaults to the phone's language
- On Android 12 and older the chosen language is remembered by AndroidX (stores only "ar" or "en"); on Android 13+ Android keeps it in system settings

**Verified permissions:** PACKAGE_USAGE_STATS only. No internet.

## build-5: rescan and screen-on time

**New**
- "Scan again" button with the time of the last scan. Reopening the app shows the last report; you choose whether to rescan
- "Screen on, last 7 days" measured from screen on/off events, the same way Digital Wellbeing counts (home and lock screen included). Time inside apps is shown under it for comparison

## build-4: accuracy fixes

**Fixes**
- Overlapping usage buckets were counted more than once. Each moment is now counted once, so total hours and daily average agree
- Social media is now an explicit list (Instagram, TikTok, YouTube, Facebook, LinkedIn, Snapchat, X, Reddit, Netflix, Shahid, Watch It and others). Gmail, Chrome and WhatsApp are no longer counted
- Month chart shows average per day per month, so December isn't shown as low; months estimated from Android's yearly summary are drawn lighter

**New**
- "Last 7 days, per day" stat to compare with Digital Wellbeing

**Known limitation**
- Counts time inside apps only, so it reads lower than Digital Wellbeing's screen time (addressed in build 5)

## build-3: privacy hardening

**Changes**
- Turned off EmojiCompat auto-start so the app talks to nothing outside itself
- CI privacy check: the build fails if the APK requests internet or any sensitive permission (contacts, SMS, location, camera, microphone, storage)

**Verified permissions:** PACKAGE_USAGE_STATS only. No internet.

**Known problems (fixed in build 4)**
- Double-counted usage and inflated social media number, as in build 2

## build-2: first working build

**Features**
- Reads Android usage history since January 1 (Usage access permission)
- Report: year calendar with days lost, total hours, daily average, social & video time
- Month-by-month chart and top 8 apps with icons
- "What that time could have been" equivalents and a "cut X a day" slider
- Share result as text
- Arabic and English (follows phone language)

**Known problems (fixed later)**
- Total hours double-counted overlapping usage buckets, so total and daily average disagreed (fixed in build 4)
- Gmail, Chrome and WhatsApp counted as social media (fixed in build 4)
- EmojiCompat could contact the Google fonts provider (fixed in build 3)

Note: build 1 failed in CI (outdated setup-android step) and has no APK.

