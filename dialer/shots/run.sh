set -x
P=com.bebo.dialo; S=dialer/shots; O=shots-out; mkdir -p $O
t(){ python3 $S/tap.py Wait 2>/dev/null; python3 $S/tap.py "$@"; sleep 2.5; }
fresh(){ adb shell am force-stop $P; adb shell am start -n $P/com.bebo.dialer.MainActivity; sleep 5; }
shot(){ sleep 2; python3 $S/tap.py Wait 2>/dev/null; python3 $S/tap.py "Close app" 2>/dev/null; sleep 1; adb exec-out screencap -p > $O/$1.png; adb exec-out uiautomator dump /dev/tty > $O/$1.xml 2>/dev/null || true; }
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural || true
adb shell settings put global heads_up_notifications_enabled 0
adb install -r -g Dialo.apk
for p in READ_CONTACTS WRITE_CONTACTS CALL_PHONE READ_CALL_LOG READ_PHONE_STATE POST_NOTIFICATIONS RECORD_AUDIO; do adb shell pm grant $P android.permission.$p || true; done
adb shell cmd role add-role-holder android.app.role.DIALER $P 0 || true
adb shell appops set $P SYSTEM_ALERT_WINDOW allow || true
i=0
for c in "Sara:5551234567" "Omar:5559876543" "Mom:5552223344" "Nour:5554445566" "Adam:5557778899" "Lina:5553332211"; do
  i=$((i+1)); n=${c%%:*}; num=${c##*:}
  adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
  adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$i --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:$n
  adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$i --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:$num --bind data2:i:2
done
# first launch creates data dir, then stop and inject prefs/media
adb shell am start -n $P/com.bebo.dialer.MainActivity; sleep 6; adb shell am force-stop $P
cat > custom.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><int name="lang" value="0"/><int name="theme" value="1"/><int name="accent" value="8"/><int name="edge" value="1"/><int name="cStyle" value="1"/><int name="frame" value="7"/><int name="nav" value="1"/><float name="dim" value="0.25"/><boolean name="favPhone" value="true"/><boolean name="onboarded" value="true"/></map>
X
cd $S
for f in bg_main.jpg bg_call.jpg; do adb push $f /data/local/tmp/$f; adb shell run-as $P cp /data/local/tmp/$f files/$f; done
adb shell run-as $P mkdir -p files/avatars
for c in Sara:51234567 Omar:59876543 Mom:52223344 Nour:54445566 Adam:57778899 Lina:53332211; do n=${c%%:*}; k=5${c##*:}; adb push av_$n.jpg /data/local/tmp/a.jpg; adb shell run-as $P cp /data/local/tmp/a.jpg files/avatars/$k.jpg; done
cd -
adb push custom.xml /data/local/tmp/custom.xml; adb shell run-as $P mkdir -p shared_prefs; adb shell run-as $P cp /data/local/tmp/custom.xml shared_prefs/custom.xml
sleep 20; python3 $S/tap.py Wait; adb shell am start -n $P/com.bebo.dialer.MainActivity; sleep 8
shot 00_launch
t Contacts; shot 03_contacts
t Sara; shot 02_contact
fresh; t Keypad; for d in 5 5 5 1 2 3 4; do python3 $S/tap.py $d last; sleep 0.4; done; shot 04_keypad
fresh; t Settings hold; shot 07_settings
t "Contact card & frames"; shot 05_frames
fresh; t Settings hold; t "Edge lighting"; shot 08_edge
fresh; t Settings hold; t "Look & theme"; shot 09_theme
adb shell input keyevent KEYCODE_HOME; sleep 2
adb emu gsm call 5551234567; sleep 9; shot 01_incoming
adb emu gsm accept 5551234567; sleep 6; shot 06_incall
adb emu gsm cancel 5551234567; sleep 2
ls -la $O
