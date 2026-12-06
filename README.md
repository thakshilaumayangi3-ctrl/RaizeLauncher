# Raize Launcher – Android Studio project

## Build කරන හැටි
1. Android Studio (Koala හෝ ඊට පස්සේ) එකෙන් **Open** → මේ folder එක.
2. Gradle Sync ඉවර වෙනකම් ඉන්න. (Wrapper jar නැත්නම් AS auto-download කරනවා.)
3. Build > Build APK(s). APK: `app/build/outputs/apk/debug/app-debug.apk`
4. APK එක head unit එකට install කරන්න (USB / adb install).
5. Home button එබුවම "Always" තෝරලා **Raize Launcher** default launcher කරගන්න.

## Config
- `MainActivity.kt` උඩින් `RADIO_PACKAGE` එකට ඔයාගේ head unit radio app package එක දාන්න.
- Design එක `app/src/main/assets/index.html` (HTML/CSS/JS) – වෙනස් කරන්න පුළුවන්.

## Features
- Boot intro: Toyota logo + "Welcome To Toyota Airline" (Android TTS) + කාර් එක drive in
- Day/Night theme, GPS speed + heading, media key controls
- Dock → Navigation/Music/Video/Phone/Radio/Bluetooth/Settings, Apps → app drawer

## තවම නැති දේවල් (ඊළඟට)
- Now Playing track name/art (NotificationListenerService ඕන)
- Weather real data, OBD speed, steering wheel keys, voice file (res/raw) / intro video
