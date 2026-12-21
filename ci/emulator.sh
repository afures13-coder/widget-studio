#!/bin/bash
# GitHub Actions emülatöründe: uygulamayı kur, tüm widget'ları çizdir, ekran görüntüleri ve logcat topla.
set -x
OUT=ci-out
mkdir -p $OUT
PKG=com.widgetstudio.app.debug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell appwidget grantbind --package $PKG --user 0 || true
adb logcat -c
adb shell am instrument -w -r ${PKG}.test/androidx.test.runner.AndroidJUnitRunner > $OUT/instrument.txt 2>&1 || true
adb pull /sdcard/Android/data/$PKG/files/renders $OUT/renders || true
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/com.widgetstudio.app.MainActivity
sleep 15
adb exec-out screencap -p > $OUT/01_app_kesfet.png
adb shell input swipe 540 1600 540 500 400
sleep 4
adb exec-out screencap -p > $OUT/02_app_kesfet_kaydir.png
adb shell input keyevent KEYCODE_HOME
sleep 2
adb exec-out screencap -p > $OUT/03_launcher.png
adb logcat -d > $OUT/logcat_full.txt
grep -E "AndroidRuntime|FATAL|widgetstudio|WidgetUpdater|RemoteViews|AppWidget" $OUT/logcat_full.txt | head -800 > $OUT/logcat_app.txt || true
exit 0
