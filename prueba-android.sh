#!/bin/bash
# Instala Disco en el teléfono virtual, lo recorre y guarda capturas.
adb root; sleep 3; adb wait-for-device
adb shell settings put global hidden_api_policy 1
for f in uno dos tres; do adb push $f.mp3 /sdcard/Music/$f.mp3; adb shell content call --uri content://media --method scan_file --arg /sdcard/Music/$f.mp3; done
sleep 4
echo "::notice::Canciones: $(adb shell content query --uri content://media/external/audio/media --projection title:duration:is_music | tr "\n" " " | cut -c1-300)"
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
