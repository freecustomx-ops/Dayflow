# Dayflow for Android

1. Install Android Studio: https://developer.android.com/studio
2. Unzip this folder, then File > Open and pick the DayflowAndroid folder.
   Let Gradle sync finish (first time downloads the Android SDK pieces; ~5-10 min).
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
   Android Studio shows a "locate" link; the file is app/build/outputs/apk/debug/app-debug.apk
4. Copy the APK to your phone, open it, allow "install unknown apps" when asked.
   (Or plug in the phone with USB debugging on and press the green Run button.)
5. On the phone: long-press the home screen > Widgets > Dayflow.
   Allow notifications when the app asks.

The UI is app/src/main/assets/index.html. Widget code: DayflowWidget.kt. Alarms: Alarms.kt.
