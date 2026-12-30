#!/bin/bash
set -x
mkdir -p shots
adb install -r app/build/outputs/apk/demo/*.apk
adb shell monkey -p io.github.brianhariutomo19.rainai.dev -c android.intent.category.LAUNCHER 1
sleep 25
for i in 1 2 3; do
  adb exec-out screencap -p > shots/step$i.png
  adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml shots/step$i.xml
  # tutup dialog awal bila ada
  xy=$(python3 - shots/step$i.xml <<'PY'
import re,sys
for n in re.findall(r'<node [^>]*>',open(sys.argv[1]).read()):
    t=re.search(r' text="([^"]*)"',n).group(1)
    if t.strip().lower() in ('i understand','agree','i agree','accept','continue','ok','got it','allow','confirm','agree and continue'):
        a,b,c,d=map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1)))
        print((a+c)//2,(b+d)//2);break
PY
)
  [ -z "$xy" ] && break
  adb shell input tap $xy
  sleep 8
done
adb exec-out screencap -p > shots/final.png
adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml shots/final.xml
echo "UITEXT: $(grep -o ' text="[^"]\+"' shots/final.xml | cut -d'"' -f2 | tr '\n' '|')"
adb logcat -d -b crash | tail -40
adb shell pidof io.github.brianhariutomo19.rainai.dev && echo APP_ALIVE
for tab in Chats Settings Profile Home; do
  adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml shots/t.xml
  xy=$(python3 -c '
import re,sys
for n in re.findall(r"<node [^>]*>",open("shots/t.xml").read()):
    if re.search(r" text=\"%s\""%sys.argv[1],n):
        a,b,c,d=map(int,re.findall(r"\d+",re.search(r"bounds=\"([^\"]*)\"",n).group(1)));last=((a+c)//2,(b+d)//2)
print(*last)' $tab)
  adb shell input tap $xy; sleep 6
  adb exec-out screencap -p > shots/$tab.png
  adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml shots/$tab.xml
  echo "TAB_$tab: $(grep -o ' text="[^"]\+"' shots/$tab.xml | cut -d'"' -f2 | head -25 | tr '\n' '|')"
done
adb logcat -d -b crash | tail -30
adb shell pidof io.github.brianhariutomo19.rainai.dev && echo APP_STILL_ALIVE
