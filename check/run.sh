set -x -o pipefail
T=com.jk.expensetracker.test/androidx.test.runner.AndroidJUnitRunner; C=com.jk.expensetracker.BalanceTest
adb shell settings put global hide_error_dialogs 1
[ "$1" = small ] && adb shell wm size 720x1280 && adb shell wm density 320
[ "$1" = dark ] && adb shell cmd uimode night yes
sleep 8
adb shell am force-stop com.google.android.apps.nexuslauncher
# the app as released, filled with entries and budgets, then updated in place
adb install -r apks/expense-tracker.apk
adb install -r apks/test.apk
adb shell am instrument -w -e class com.jk.expensetracker.ChartsTest#before $T | tee out/1-before.txt
adb install -r apks/xp-balance-preview.apk
adb logcat -c
adb shell am instrument -w -e mode $1 -e class $C#flows $T | tee out/2-flows.txt
adb shell am force-stop com.jk.expensetracker
adb shell am instrument -w -e mode $1 -e class $C#afterRestart $T | tee out/3-restart.txt
adb logcat -d -v brief '*:E' | grep -iE "expensetracker|AndroidRuntime" | tail -60 > out/logcat.txt
adb pull /sdcard/Android/data/com.jk.expensetracker/files/shots out/shots
adb pull /sdcard/Android/data/com.jk.expensetracker/files/steps.txt out/steps.txt
grep -q "^OK" out/1-before.txt && grep -q "^OK" out/2-flows.txt && grep -q "^OK" out/3-restart.txt
