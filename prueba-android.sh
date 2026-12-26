#!/bin/bash
# Instala Disco en el teléfono virtual, lo recorre y guarda capturas.
adb root; sleep 3; adb wait-for-device
adb shell settings put global hidden_api_policy 1
adb shell settings put global hide_error_dialogs 1
until adb shell ls /sdcard/Music >/dev/null 2>&1; do sleep 2; done
for f in uno dos tres; do adb push $f.mp3 /storage/emulated/0/Music/$f.mp3; done
# Pide a Android que registre las canciones y espera a que aparezcan.
for i in $(seq 1 12); do
  adb shell content call --uri content://media/ --method scan_volume --arg external_primary >scan.txt 2>&1
  for f in uno dos tres; do adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///storage/emulated/0/Music/$f.mp3 >/dev/null; done
  sleep 5
  [ "$(adb shell content query --uri content://media/external/audio/media --projection title | grep -c Row)" -ge 3 ] && break
done
echo "::notice::Canciones: $(adb shell content query --uri content://media/external/audio/media --projection title:duration:is_music | tr "\n" " " | cut -c1-300) $(tr "\n" " " < scan.txt | cut -c1-150)"
adb install -r -g Disco.apk; adb install -r -g prueba.apk
adb shell pm grant com.joel.mimusica android.permission.READ_MEDIA_AUDIO
adb logcat -c
adb shell am instrument -w com.joel.mimusica.test/androidx.test.runner.AndroidJUnitRunner | tee res.txt
adb logcat -d -s RECORRIDO:I | grep -o "RECORRIDO: .*" | cut -c12- | while read -r l; do echo "::notice::$l"; done
adb pull /sdcard/Android/data/com.joel.mimusica/files cap
montage cap/*.png -resize 360x -tile 7x -geometry +8+8 -quality 80 pantallas.jpg
if ! grep -q "OK (1 test)" res.txt; then
  grep -E "Error|Exception|at com.joel" res.txt | head -5 | while read -r l; do echo "::error::$l"; done
  adb logcat -d -b crash | head -12 | while read -r l; do echo "::error::$l"; done
  exit 1
fi
