mkdir -p out; P=org.smarttube.beta
A=$P/com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity
key(){ for k in "$@"; do adb shell input keyevent "KEYCODE_$k"; sleep 1; done; }
shot(){ sleep 1; adb exec-out screencap -p > "out/$1.png"; }
# Speed: 40 quick moves between the cards, before and after the redesign
perf(){ for n in 1 2 3; do adb shell dumpsys gfxinfo $P reset >/dev/null; adb shell 'for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 22; done; for i in 1 2 3 4 5 6 7 8 9; do input keyevent 21; done'; sleep 2; adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|percentile" | grep -v gpu | sed "s/^/$1 $n /" >> out/perf.txt; done; }
adb install -r "$RUNNER_TEMP/base.apk"; adb shell am start -n $A; sleep 30; adb shell input keyevent 22; adb shell input keyevent 21; sleep 3; perf old; shot 00-old-home
adb uninstall $P
adb install -r smarttubetv/build/outputs/apk/stbeta/debug/*_x86.apk
adb logcat -c
adb shell am start -n $A; sleep 30; shot 01-home
perf new; shot 01a-after-perf
key DPAD_RIGHT DPAD_RIGHT; sleep 2; shot 01b-home-right
key DPAD_DOWN; sleep 3; shot 01c-home-row2
for i in $(seq 12); do adb shell input keyevent KEYCODE_DPAD_RIGHT; done; sleep 3; shot 01d-home-fast
key DPAD_UP; sleep 2; shot 01e-home-up
for i in $(seq 20); do adb shell input keyevent KEYCODE_DPAD_LEFT; done; sleep 3; shot 02-sidebar
key DPAD_DOWN; sleep 6; shot 02b-section2
key DPAD_RIGHT; sleep 3; shot 02c-section2-content
key DPAD_LEFT DPAD_LEFT DPAD_UP; sleep 5
for i in 1 2 3 4 5 6; do adb shell input keyevent KEYCODE_DPAD_DOWN; sleep 0.5; done
sleep 4; key DPAD_RIGHT DPAD_RIGHT; shot 03-settings
key DPAD_CENTER; sleep 3; shot 04-dialog
key BACK BACK
adb shell am start -a android.intent.action.VIEW -d "https://www.youtube.com/watch?v=aqz-KE-bpKQ" -n $A
sleep 20; shot 05-player
key DPAD_UP; shot 06-player-bar
key DPAD_DOWN; shot 07-player-buttons
key DPAD_RIGHT DPAD_RIGHT; shot 08-player-buttons2
key DPAD_UP DPAD_RIGHT DPAD_RIGHT; shot 09-player-seek
key DPAD_DOWN DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_CENTER; sleep 3; shot 10-player-settings
key BACK; sleep 1; key DPAD_UP DPAD_DOWN DPAD_DOWN; sleep 2; shot 11-player-suggestions
adb logcat -d -v time '*:W' > out/logcat.txt
adb logcat -d -b crash > out/crash.txt
true
