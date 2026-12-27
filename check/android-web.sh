set -x
adb shell pm list packages | grep -i chrome; adb shell dumpsys package com.android.chrome | grep versionName | head -1
adb root; sleep 3; adb wait-for-device
adb shell "echo '_ --disable-fre --no-first-run --no-default-browser-check --disable-notifications' > /data/local/tmp/chrome-command-line"; adb shell chmod 644 /data/local/tmp/chrome-command-line; adb shell am set-debug-app --persistent com.android.chrome; adb shell pm grant com.android.chrome android.permission.POST_NOTIFICATIONS
python3 -m http.server 8123 >/dev/null 2>&1 &
adb reverse tcp:8123 tcp:8123; adb shell am start -a android.intent.action.VIEW -d http://localhost:8123/ com.android.chrome; sleep 15; adb forward tcp:9222 localabstract:chrome_devtools_remote
adb exec-out screencap -p > out/web-first.png
timeout 600 node check/android-web.js 2>&1 | tee out/log.txt
