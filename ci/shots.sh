mkdir -p out; P=org.smarttube.beta
A=$P/com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity
key(){ for k in "$@"; do adb shell input keyevent "KEYCODE_$k"; sleep 1; done; }
shot(){ sleep 2; adb exec-out screencap -p > "out/$1.png"; }
adb install -r smarttubetv/build/outputs/apk/stbeta/debug/*_x86.apk
adb logcat -c
adb shell am start -n $A; sleep 25
key DPAD_LEFT DPAD_LEFT; sleep 2; shot 01-sidebar
for i in $(seq 1 16); do adb shell input keyevent KEYCODE_DPAD_DOWN; sleep 0.5; done
sleep 4; shot 02-settings-header
key DPAD_RIGHT; shot 03-settings-grid
key DPAD_RIGHT DPAD_RIGHT; shot 04-settings-focus
key DPAD_CENTER; sleep 3; shot 05-dialog
key DPAD_DOWN DPAD_DOWN; shot 06-dialog-focus
key DPAD_CENTER; sleep 2; shot 07-dialog-sub
key DPAD_DOWN; shot 08-dialog-sub-focus
key BACK BACK
adb shell am start -a android.intent.action.VIEW -d "https://www.youtube.com/watch?v=aqz-KE-bpKQ" -n $A
sleep 20; shot 09-player
key DPAD_CENTER; shot 10-player-controls
key DPAD_DOWN DPAD_DOWN; sleep 3; shot 11-player-suggestions
key BACK BACK; sleep 1
adb shell am start -n $P/com.liskovsoft.smartyoutubetv2.tv.launchers.SearchLauncherActivity
sleep 6; shot 12-search
adb logcat -d -v time '*:W' > out/logcat.txt
adb logcat -d -b crash > out/crash.txt
true
