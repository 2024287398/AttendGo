# AttendGo

Smart event attendance for Android. Organisers create events and show a QR code; students scan it, and the check-in only counts if their GPS shows they are actually at the venue.

ICT602 Mobile Technology and Development, UiTM.

## Features
- **QR code check-in:** organisers generate an event QR, and students scan it with the camera (ZXing)
- **GPS location verification:** the check-in is accepted only within the event's radius, with mock location detection
- **Google Maps:** venue map, venue picker for organisers, and directions
- **Notifications:** event reminders 1 hour before the start (AlarmManager)
- **Camera selfie:** optional proof photo after check-in
- **Firebase:** Authentication (sign up / log in / log out) and Realtime Database (CRUD for events and attendance)
- Splash screen, custom launcher icon, bottom navigation, search and filters

## Tech
Java · Android Studio · Firebase Auth · Firebase Realtime Database · Google Maps SDK · Play Services Location · ZXing

## How to run
1. Clone this repo and open it in Android Studio.
2. Add your own Google Maps API key. Open `local.properties` (in the project root) and add: MAPS_API_KEY=your_key_here
   `local.properties` is not uploaded to GitHub, so the key stays private.
3. Sync Gradle and run on a phone or emulator (Android 7.0+).

## Roles
- Everyone who signs up is a **student**.
- To make an **organiser**, open Firebase Console → Realtime Database → `users/{uid}/role` and change the value to `organiser`.

## Team
- MUHAMAD NAIM AKMAL BIN ZAMRI (2024287398)
- IQBAL BIN BAHARI (2024693668)
- MUHAMMAD AZRUL BIN ISMAIL (2024807336)
- MUHAMMAD FAIZ BIN MOHD HAZAM (2024438686)