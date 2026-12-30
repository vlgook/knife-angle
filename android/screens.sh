#!/usr/bin/env bash
# Перевірка на емуляторі: площадка 12° до горизонту, потім стрижень під різними кутами.
set -u
mkdir -p shots
adb shell settings put global hide_error_dialogs 1
adb install -r Knife-Angle.apk
adb shell "settings put system system_locales uk-UA; setprop persist.sys.locale uk-UA" || true
adb root >/dev/null; sleep 3; adb wait-for-device
adb shell cmd locale set-app-locales io.github.vlgook.knifeangle --locales uk-UA

tilt() { # нахил ребра в градусах, телефон на лівому ребрі
  adb emu sensor set acceleration "$(awk -v a="$1" 'BEGIN{r=a*3.14159265/180; printf "%.4f:%.4f:0", 9.80665*cos(r), 9.80665*sin(r)}')"
  sleep 2
}
shot() { adb exec-out screencap -p > "shots/$1.png"; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml > "shots/$1.xml"; }
tap() { # натиснути елемент з текстом $1 за останнім дампом $2
  local b; b=$(python3 - "$1" "shots/$2.xml" <<'P'
import re,sys
x=open(sys.argv[2],encoding="utf-8").read()
for n in re.findall(r"<node[^>]*>",x):
    if sys.argv[1] in n:
        a=list(map(int,re.findall(r"\d+",re.search(r'bounds="([^"]*)"',n)[1]))); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
P
); adb shell input tap $b; }

tilt 12
adb shell am start -W -n io.github.vlgook.knifeangle/.MainActivity; sleep 4
shot 1-start
tap "Обнулити" 1-start; sleep 3
shot 2-zeroed
tilt 28.6; shot 3-below
vib() { adb shell dumpsys vibrator_manager | grep -c 'io.github.vlgook.knifeangle'; }
echo "vibrations before target: $(vib)" > shots/signal.txt
for i in $(seq 1 12); do for a in 31 33; do
  adb emu sensor set acceleration "$(awk -v a=$a 'BEGIN{r=a*3.14159265/180; printf "%.4f:%.4f:0", 9.80665*cos(r), 9.80665*sin(r)}')" >/dev/null; done; done
echo "after shaky target: $(vib)" >> shots/signal.txt
adb shell dumpsys vibrator_manager | grep 'io.github.vlgook.knifeangle' | tail -4 >> shots/signal.txt
adb shell dumpsys audio | grep -iE "USAGE_ALARM" | tail -6 >> shots/signal.txt
tilt 32; shot 4-hit
tilt -32; shot 5-reversed
tilt 32
tap "Як вимірювати" 4-hit; sleep 1; shot 6-help
adb shell input keyevent BACK
adb shell cmd uimode night yes; sleep 3; shot 7-dark

# оновлення: ставимо збірку 0.0.1, застосунок має знайти реліз, завантажити його й віддати інсталятору
adb shell cmd uimode night no
adb uninstall io.github.vlgook.knifeangle; adb install Knife-Angle-old.apk
adb shell cmd locale set-app-locales io.github.vlgook.knifeangle --locales uk-UA
adb shell appops set io.github.vlgook.knifeangle REQUEST_INSTALL_PACKAGES allow
adb shell am start -W -n io.github.vlgook.knifeangle/.MainActivity; sleep 8; shot 8-update
tap '"Оновити"' 8-update; sleep 12; shot 9-installer
tap '"Update"' 9-installer; sleep 12; shot 10-after
adb shell dumpsys package io.github.vlgook.knifeangle | grep -E "versionName|versionCode" > shots/version.txt
adb logcat -d -s Updater > shots/updater.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.txt
exit 0
