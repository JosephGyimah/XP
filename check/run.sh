set -x -o pipefail
T=com.jk.expensetracker.test/androidx.test.runner.AndroidJUnitRunner; P=com.jk.expensetracker
adb shell settings put global hide_error_dialogs 1
[ "$1" = small ] && adb shell wm size 720x1280 && adb shell wm density 320
[ "$1" = dark ] && adb shell cmd uimode night yes
sleep 8
adb shell am force-stop com.google.android.apps.nexuslauncher
# the app as released, filled with entries and budgets, then updated in place
adb install -r apks/expense-tracker.apk
adb install -r apks/test.apk
adb shell am instrument -w -e class com.jk.expensetracker.ChartsTest#before $T | tee out/1-before.txt
adb shell am instrument -w -e mode $1 -e class $P.SwipeTest#baseline $T; adb pull /sdcard/Android/data/com.jk.expensetracker/files/steps.txt out/steps-released.txt
adb install -r apks/xp-swipe-preview.apk
adb logcat -c
D=/sdcard/Android/data/com.jk.expensetracker/files
if [ "$1" = light ]; then (adb shell screenrecord --time-limit 60 --bit-rate 12000000 /sdcard/demo.mp4 &) ; sleep 2; adb shell am instrument -w -e mode $1 -e class $P.SwipeTest#demo $T | tee out/demo.txt; adb shell pkill -INT screenrecord; sleep 4; adb pull /sdcard/demo.mp4 out/demo.mp4; fi
adb shell am instrument -w -e mode $1 -e class $P.SwipeTest#flows $T | tee out/2-swipe.txt
adb pull $D/steps.txt out/steps-swipe.txt; adb pull $D/shots out/shots; adb shell rm -r $D/shots; for f in screens bar "list, for comparison"; do adb pull "$D/frames-$f.txt" out/; done
if [ "$1" = dark ]; then adb shell am instrument -w -e mode $1 -e class $P.ChartsTest#flows $T | tee out/3-old.txt
else adb shell am instrument -w -e mode $1 -e class $P.DialTest#flows $T | tee out/3-old.txt; adb shell am force-stop com.jk.expensetracker; adb shell am instrument -w -e mode $1 -e class $P.DialTest#afterRestart $T | tee out/4-restart.txt; grep -q "^OK" out/4-restart.txt || touch out/BAD; fi
adb logcat -d -v brief '*:E' | grep -iE "expensetracker|AndroidRuntime" | tail -60 > out/logcat.txt
adb pull /sdcard/Android/data/com.jk.expensetracker/files/shots out/shots-old
adb pull /sdcard/Android/data/com.jk.expensetracker/files/steps.txt out/steps.txt
[ ! -e out/BAD ] && grep -q "^OK" out/1-before.txt && grep -q "^OK" out/2-swipe.txt && grep -q "^OK" out/3-old.txt
