# Project 01 English Tracker

A lightweight native Android tracker for the 365-day public speaking-video challenge.

## What it tracks
- Four daily videos: Fluency & Flow, Real-World Communication, Vocabulary & Grammar, and Pronunciation & Accent.
- Individual challenge completion and video-published checkboxes.
- Daily AI conversation completion for the Real-World Communication pillar.
- 365-day calendar and progress by pillar.
- Private weekly five-prompt and monthly six-part assessments.
- Local progress storage and JSON backup/restore.

This app does **not** include daily practice routines, exercise prescriptions, an exercise guide, video recording, accounts, cloud sync, or AI chat.

## App lock
The app requires Android screen-lock security. It requests fingerprint authentication first when enrolled and uses the phone's device credential as the fallback. Set the phone's screen-lock type to **Pattern** to use the pattern fallback. The app locks again when it returns from the background.

## First launch
1. Open Project 01 Tracker.
2. Authenticate with fingerprint or your phone's pattern.
3. On the first use, tap **Import challenge CSV**.
4. Select Project_01_English_365_Day_Video_Plan.csv.

The imported plan must contain 1,460 rows: four pillars for each of 365 days. The app validates the CSV before saving it locally.

## Backup
Export a JSON progress backup before changing phones or clearing app data. The challenge CSV is imported separately.

## Build
- JDK 17
- Gradle 8.13
- Android Gradle Plugin 8.13.2
- Kotlin 2.3.21
- compileSdk 36
- minSdk 30

GitHub Actions builds the debug APK and uploads it as an artifact.

Package: com.project01.tracker
