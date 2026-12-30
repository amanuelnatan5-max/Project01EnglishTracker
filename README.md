# Project 01 English Tracker

A lightweight native Android checklist app for the Project 01 English 365-day speaking challenge.

## Features
- 365-day challenge calendar.
- Four daily pillar challenges loaded from the supplied CSV.
- Individual checkboxes for daily practice, recording and publishing.
- Weekly five-prompt and monthly six-part reviews.
- Local progress storage.
- JSON backup and restore.
- No account, backend, analytics, or AI integration.

## Import the challenge plan
On first launch, choose **Import challenge CSV** and select:
`Project_01_English_365_Day_Video_Plan.csv`

The CSV is used as the challenge content. Progress is stored separately on the device.

## Build
Open the project in Android Studio and sync Gradle. A GitHub Actions workflow also builds the debug APK and uploads it as an artifact.

- JDK 17
- Gradle 8.13
- Android Gradle Plugin 8.13.2
- Kotlin 2.3.21
- compileSdk 36
- minSdk 23

## Privacy
All tracking data stays on the device unless you export a backup. The app does not request internet permission.

## Package
`com.project01.tracker`
