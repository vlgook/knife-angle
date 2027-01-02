#!/usr/bin/env bash
# Перевірка на емуляторі: площадка -6° (до стійки), потім стрижень під різними кутами.
# Код виходу 1 зупиняє реліз.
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

BAD=0
need() { grep -qF "$2" "shots/$1.xml" || { echo "::error::$3 (shots/$1.png)"; BAD=1; }; }

hand() { adb emu sensor set acceleration 0:9.2:3.4; sleep 3; } # телефон у руці, вертикально

hand
adb shell am start -W -n io.github.vlgook.knifeangle/.MainActivity; sleep 4
shot 1-home
need 1-home "Кут заточки" "Застосунок не запустився"
tap "Міряти" 1-home; sleep 3; shot 1-start; need 1-start "Обнулити на площадці" "Кнопка «Міряти» не відкрила вимірювання"
tilt -6
tap "Обнулити" 1-start; sleep 3
shot 2-zeroed
tilt 3.1; shot 3-below
# сигнал: час вібрацій застосунку з системного журналу до цілі, на тремтливій цілі та після неї
vib() { { echo "== $1, now $(adb shell date +%T.%N)"; adb shell dumpsys vibrator_manager | grep 'knifeangle' | grep -oE 'startTime: [^,]*|count[^,]*|durationMs: [0-9]+|status: [a-z_]+' | paste -sd' '; } >> shots/signal.txt; }
vib before
for i in $(seq 1 25); do for a in 5.5 7.5; do
  adb emu sensor set acceleration "$(awk -v a=$a 'BEGIN{r=a*3.14159265/180; printf "%.4f:%.4f:0", 9.80665*cos(r), 9.80665*sin(r)}')" >/dev/null; done; done
vib shaky
tilt 6.5; shot 4-hit
need 4-hit "Кут виставлено" "На цілі 12,5° немає підтвердження"
vib steady
adb emu sensor set acceleration -9.52:-2.37:0; sleep 2; shot 5-reversed
tilt 14
# взяли телефон у руку: головний екран відкривається сам
hand; shot 6-home; need 6-home "Міряти" "Телефон узяли вертикально, а головний екран не відкрився"
tap "Довідка" 6-home; sleep 1; shot 6-help
for i in $(seq 1 9); do adb shell input swipe 540 2000 540 600 1500; sleep 1; shot 6-help-$i; done
adb shell input keyevent BACK; sleep 1
tap "Шеф-ніж" 6-home; sleep 1; shot 6a-list; tap "Туристичний" 6a-list; sleep 1; shot 6b-pocket
tap "Більше на пів" 6b-pocket; sleep 1; shot 6b-custom
# свої ножі: додати, побачити в списку, змінити, видалити
tap "Свій кут" 6b-custom; sleep 1; shot 6f-list; tap "Додати свій" 6f-list; sleep 1; shot 6g-new
tap "Назва ножа" 6g-new; sleep 2; adb shell input text Santoku; sleep 1; shot 6h-typed
adb shell input keyevent BACK; sleep 1; shot 6h-done; tap "Одна фаска" 6h-done; sleep 1; tap '"Зберегти"' 6h-done; sleep 1; shot 6i-saved
need 6i-saved "повний 18,0°" "Одна фаска: повний кут подвоєно"
# журнал: поставити на ребро, зафіксувати кут і записати заточку до свого ножа
tilt 14; sleep 2; shot 6i-edge; need 6i-edge "Зафіксувати" "Телефон став на ребро, а вимірювання не відкрилося"
tap "Зафіксувати" 6i-edge; sleep 3; shot 6i-record; need 6i-record "Заточено: Santoku" "Немає запису заточки"
tap "Заточено: Santoku" 6i-record; sleep 3; shot 6i-home; need 6i-home "20,0°" "Остання заточка не з’явилася на головному екрані"
hand
tap "Santoku" 6i-home; sleep 1; shot 6j-list; need 6j-list "заточено" "Дата заточки не з’явилася у списку"
# файл: зберегти ножі через системне вікно
tap "Файл ножів" 6j-list; sleep 1; shot 6u-file; tap "Зберегти у файл" 6u-file; sleep 5; shot 6u-save
tap "android:id/button1" 6u-save; sleep 4; shot 6u-saved; need 6u-saved "Збережено ножів: 1" "Ножі не збереглися у файл"
tap "Готово" 6u-saved; sleep 1; tap "Santoku" 6i-home; sleep 1
tap "Змінити" 6j-list; sleep 1; shot 6k-edit; need 6k-edit "Прибрати запис" "У картці немає історії заточок"
# доки відкрито картку, положення телефона екрана не перемикає
tilt 14; sleep 2; shot 6k-edge; need 6k-edge "Прибрати запис" "Картка ножа закрилася, коли телефон нахилили"; hand
tap "Видалити" 6k-edit; sleep 1; shot 6k-sure; need 6k-sure "Точно видалити" "Видалення без підтвердження"
tap "Точно видалити" 6k-sure; sleep 1; shot 6l-deleted
# фіксація: сторона 1 = 20°, сторона 2 = 18,5°, зберегти як ніж
tilt 14; sleep 2; shot 6l-edge; tap "Зафіксувати" 6l-edge; sleep 3; shot 6m-captured
# зміна теми не має скинути зафіксований кут
adb shell cmd uimode night yes; sleep 3; shot 6m-captured-dark; need 6m-captured-dark "Це сторона 1" "Зміна теми скинула вимір"
adb shell cmd uimode night no; sleep 3
tap "Це сторона 1" 6m-captured; sleep 1; shot 6n-side1
tilt 12.5; tap "Зафіксувати" 6n-side1; sleep 3; shot 6o-compare
tap "Зберегти як ніж" 6o-compare; sleep 1; shot 6p-save; need 6p-save "Сторона 2" "Різні сторони не підставилися в картку"; adb shell input keyevent BACK; sleep 1; shot 6q-after
tap "Забути сторону" 6q-after; hand; shot 6q-home
# інший камінь: 5 → 7 мм при цілі 18° = 2,1 мм угору
tap "Камінь на стрижні" 6q-home; sleep 1; shot 6r-stone
tap "Старий камінь" 6r-stone; sleep 2; adb shell input text 5; shot 6r-stone-old
tap "Новий камінь" 6r-stone-old; sleep 1; adb shell input text 7; sleep 1; adb shell input keyevent ENTER; sleep 2; shot 6r-stone-result
need 6r-stone-result "Підніми напрямну на 2,1" "Неправильна поправка на камінь"
tap "Готово" 6r-stone-result; sleep 2; shot 6s-main; need 6s-main "Міряти" "Вікно каменя не закрилося"
# мої камені: додати два (Enter переходить між полями), поставити перший замість 7 мм, потім другий
stone() { tap "Назва каменя" "$1"; sleep 2; for w in "$2" "$3" "$4"; do adb shell input text "$w"; sleep 1; adb shell input keyevent ENTER; sleep 1; done; shot "$5"; tap '"Зберегти"' "$5"; sleep 1; }
tap "Камінь на стрижні" 6s-main; sleep 1; shot 6x-form; tap "Додати камінь" 6x-form; sleep 1; shot 6x-new; stone 6x-new Shapton 1000 7 6x-typed
shot 6x-one; tap "Додати камінь" 6x-one; sleep 1; shot 6x-new2; stone 6x-new2 Aoto 400 5 6x-typed2
shot 6x-list; tap "Aoto 400" 6x-list; sleep 1; shot 6x-down; need 6x-down "Опусти напрямну на 2,1" "Мої камені: неправильна поправка"
tap "Готово" 6x-down; sleep 1; tap "Камінь на стрижні" 6s-main; sleep 1; shot 6x-again; need 6x-again "На стрижні: Aoto 400" "Поставлений камінь не запам’ятався"
tap "Shapton 1000" 6x-again; sleep 1; shot 6x-up; need 6x-up "Підніми напрямну на 2,1" "Мої камені: неправильна поправка"; tap "Готово" 6x-up; sleep 1
# голос: увімкнути й пройти від 14° до цілі 18°; фрази видно в журналі, навіть якщо в емуляторі немає українського голосу
tap "Сигнали" 6s-main; sleep 1; shot 6s-signals; tap "Голос" 6s-signals; sleep 3; shot 6s-voice; tap "Готово" 6s-voice
tilt 8; sleep 4; tilt 12; sleep 2; tilt 16; sleep 3; hand
adb logcat -d -s Voice > shots/voice.txt
for w in "Вище на 4 градуси" "Кут виставлено" "Нижче на 4 градуси"; do grep -q "$w" shots/voice.txt || { echo "::error::Голос не сказав: $w"; BAD=1; }; done
tap "Сигнали" 6s-main; sleep 1; tap "Голос" 6s-signals; sleep 1; tap "Готово" 6s-voice; sleep 1
# допуск ±2°: кут 20° при цілі 18° уже в допуску; парктронік увімкнено, кут рухається до цілі
tap "Сигнали" 6s-main; sleep 1; shot 6t-signals; tap "±2°" 6t-signals; tap "Парктронік" 6t-signals; sleep 1; shot 6t-chosen; tap "Готово" 6t-chosen; sleep 1
tilt 14; sleep 2; shot 6t-wide
need 6t-wide "Кут виставлено" "Допуск ±2° не діє"
tilt 7; tilt 8; tilt 9; shot 6t-pacing; hand
tap "Сигнали" 6s-main; sleep 1; tap "±0,5°" 6t-signals; tap "Парктронік" 6t-signals; sleep 1; tap "Готово" 6t-chosen; sleep 1
# видалений ніж повертається з файлу; далі даємо йому різні кути сторін: 18° і 23°
tap "Свій кут" 6s-main; sleep 1; shot 6v-list; tap "Файл ножів" 6v-list; sleep 1; shot 6v-file; tap "Завантажити" 6v-file; sleep 5; shot 6v-open
# дотик до назви лише виділяє файл, відкриває його сама плитка
adb shell input tap 290 880; sleep 4; shot 6v-loaded; need 6v-loaded "Додано ножів: 1" "Ножі не завантажилися з файлу"
tap "Готово" 6v-loaded; sleep 1; tap "Свій кут" 6s-main; sleep 1; shot 6v-list2; need 6v-list2 "Santoku" "Ножа з файлу немає у списку"
tap "Змінити" 6v-list2; sleep 1; shot 6w-edit; tap "Різні кути" 6w-edit; sleep 1; shot 6w-uneven
tap "Сторона 2" 6w-uneven; sleep 2; adb shell input keyevent MOVE_END DEL DEL DEL DEL; adb shell input text 23; sleep 1; shot 6w-typed; adb shell input keyevent BACK; sleep 1; shot 6w-done
tap '"Зберегти"' 6w-done; sleep 2; shot 6w-side1; need 6w-side1 "повний 41,0°" "Різні кути: неправильний повний кут"
tap "Сторона 1" 6w-side1; sleep 1; shot 6w-side2; need 6w-side2 "23,0°" "Ціль не перейшла на другу сторону"
# камені мають потрапити до запису заточки
tilt 14; sleep 2; shot 6y-edge; tap "Зафіксувати" 6y-edge; sleep 3; shot 6y-captured; need 6y-captured "Камені: Aoto 400, Shapton 1000" "Немає каменів біля запису заточки"
tap "Заточено: Santoku" 6y-captured; sleep 3; hand; shot 6y-home; need 6y-home "Aoto 400, Shapton 1000" "Каменів немає в останній заточці"
tap "Остання заточка" 6y-home; sleep 1; shot 6y-card; need 6y-card "Прибрати запис" "Дотик до останньої заточки не відкрив картку"; adb shell input keyevent BACK; sleep 1
# екран власника
adb shell wm size 1159x2576; adb shell wm density 474; sleep 3; shot 6c-his-home; tilt 14; sleep 2; shot 6c-his-screen; hand
# вузький екран 360×640 dp, потім ще й збільшений шрифт
adb shell wm size 1080x1920; adb shell wm density 480; sleep 3; shot 6d-small-home
tap "Santoku" 6d-small-home; sleep 1; shot 6d-small-list; tap "Змінити" 6d-small-list; sleep 1; shot 6d-small-edit; adb shell input keyevent BACK; sleep 1
tap "Камінь на стрижні" 6d-small-home; sleep 1; shot 6d-small-stones; tap "Aoto 400" 6d-small-stones; sleep 1; shot 6d-small-shift; adb shell input keyevent BACK; sleep 1
tilt 14; sleep 2; shot 6d-small; adb shell settings put system font_scale 1.3; sleep 3; shot 6e-small-bigfont; hand; shot 6e-small-home
tap "Сигнали" 6e-small-home; sleep 1; shot 6e-small-signals; adb shell input keyevent BACK; sleep 1; tap "Камінь на стрижні" 6e-small-home; sleep 1; shot 6e-small-stones; adb shell input keyevent BACK; adb shell settings put system font_scale 1.0
adb shell wm size reset; adb shell wm density reset; sleep 3
adb shell cmd uimode night yes; sleep 3; shot 7-dark-home; tilt 14; sleep 2; shot 7-dark; hand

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
# лише збої застосунку: системні програми емулятора теж інколи падають
adb logcat -d -s AndroidRuntime:E | grep -A 30 "Process: io.github.vlgook.knifeangle" > shots/crash.txt
if [ -s shots/crash.txt ]; then echo "::error::Застосунок збійнув"; cat shots/crash.txt; BAD=1; fi
grep -q "versionName=" shots/version.txt && ! grep -q "versionName=0.0.1" shots/version.txt || { echo "::error::Стара версія не оновилася"; BAD=1; }
exit $BAD
