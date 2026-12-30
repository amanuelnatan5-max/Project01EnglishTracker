# Speaking Tracker

A lightweight native Android checklist for a 365-day speaking challenge.

## Daily tracking
- Exactly four task checkboxes per day: Fluency & Flow, Real-World Communication, Vocabulary & Grammar, and Pronunciation & Accent.
- A day is complete when all four tasks are checked.
- Monthly calendar, annual progress, and progress by pillar.
- Separate private weekly and monthly assessment checklists.
- Local storage and JSON backup/restore.

No exercise routines, study instructions, timers, recording controls, publication sub-checklists, account, cloud sync, or AI integration.

## App lock
Android's secure system prompt requests fingerprint first when enrolled and uses the phone's screen-lock credential as fallback. Set the phone's screen-lock type to Pattern for pattern fallback. The app locks when returning from the background.

## First launch
1. Open Speaking Tracker and authenticate.
2. Import the file `Project_01_English_365_Day_Video_Plan.csv`.
3. Tick each of the four daily tasks when complete.

The CSV must contain exactly 1,460 rows: one titled task for each pillar on each of 365 days. The app validates the plan and stores it locally.

## Backup
Export a JSON backup to preserve checkmarks and the imported challenge plan before changing phones or clearing app data.

## Build
JDK 17 · Gradle 8.13 · Android Gradle Plugin 8.13.2 · Kotlin 2.3.21 · compileSdk 36 · minSdk 30.

Package: `com.project01.tracker`
