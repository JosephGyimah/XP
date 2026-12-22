set -x
adb shell settings put global hide_error_dialogs 1
sleep 8
adb shell am force-stop com.google.android.apps.nexuslauncher
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
adb shell am instrument -w -e mode $1 -e class com.jk.expensetracker.ScreensTest#lastText com.jk.expensetracker.test/androidx.test.runner.AndroidJUnitRunner | tee out/test.txt
adb shell dumpsys gfxinfo com.jk.expensetracker | head -40 > out/gfx.txt
adb logcat -d -v brief '*:E' | grep -iE "expensetracker|AndroidRuntime|RuntimeShader|skia|hwui" | tail -80 > out/logcat.txt
adb pull /sdcard/Android/data/com.jk.expensetracker/files/shots out/shots || adb shell ls -R /sdcard/Android/data/com.jk.expensetracker

grep -q "^OK" out/test.txt
