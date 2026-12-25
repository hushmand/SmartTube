mkdir -p out; P=org.smarttube.beta
key(){ for k in "$@"; do adb shell input keyevent "$k"; sleep 1; done; }
shot(){ sleep 2; adb exec-out screencap -p > "out/$1.png"; }
adb install -r smarttubetv/build/outputs/apk/stbeta/debug/*_x86.apk
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LEANBACK_LAUNCHER 1
sleep 25; shot 01-start
key KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN; sleep 8; shot 02-sidebar
key KEYCODE_DPAD_RIGHT; sleep 3; shot 03-content
key KEYCODE_DPAD_RIGHT; shot 04-content2
key KEYCODE_DPAD_CENTER; sleep 15; shot 05-player
key KEYCODE_DPAD_DOWN; shot 06-player-controls
key KEYCODE_BACK KEYCODE_BACK; sleep 3; shot 07-back
adb shell am force-stop $P
adb shell monkey -p $P -c android.intent.category.LEANBACK_LAUNCHER 1; sleep 15
for i in $(seq 1 18); do adb shell input keyevent KEYCODE_DPAD_DOWN; done
sleep 4; shot 08-sidebar-bottom
key KEYCODE_DPAD_RIGHT; shot 09-settings
key KEYCODE_DPAD_RIGHT; shot 10-settings-focus
key KEYCODE_DPAD_CENTER; sleep 3; shot 11-dialog
key KEYCODE_DPAD_DOWN; shot 12-dialog-focus
adb logcat -d > out/logcat.txt
adb logcat -d -b crash > out/crash.txt
true
