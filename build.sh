#!/usr/bin/env bash
# Builds LeonidaGuide.apk on Ubuntu 24.04 (or WSL on Windows).
# Install the tools once:
#   sudo apt install default-jdk-headless aapt android-sdk-platform-23 apksigner zipalign dalvik-exchange zip python3 python3-pil
# Run:  ./build.sh /path/to/Leonida_Field_Manual_v2     (the folder must contain map/)
# Map pictures are compressed to keep the app small. For the originals (about 65 MB app):
#       TILE_QUALITY=0 ./build.sh /path/to/Leonida_Field_Manual_v2
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
GUIDE="${1:?Usage: ./build.sh /path/to/Leonida_Field_Manual_v2}"
[ -f "$GUIDE/map/data/gtavi.json" ] || { echo "No map in $GUIDE. Run the map setup first." >&2; exit 1; }
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
VERSION_CODE=1
VERSION_NAME=1.0
KEY="$HERE/signing/leonida.keystore"
PASS="$HERE/signing/password.txt"
OUT="$HERE/out"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/stage/assets" "$HERE/signing"

# One signing key for every build, so a new version installs over the old one and keeps your progress.
if [ ! -f "$KEY" ]; then
  python3 -c 'import secrets; print(secrets.token_urlsafe(18))' > "$PASS"
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass:file "$PASS" -alias leonida \
    -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Leonida Guide"
fi

python3 "$HERE/prepare_web.py" "$GUIDE" "$OUT/stage/assets/web" "$HERE/overlay"

aapt2 compile --dir "$HERE/res" -o "$OUT/res.zip"
aapt2 link -o "$OUT/unsigned.apk" -I "$JAR" --manifest "$HERE/AndroidManifest.xml" --java "$OUT/gen" \
  --min-sdk-version 24 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" "$OUT/res.zip"
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d "$OUT/classes" \
  $(find "$HERE/src" "$OUT/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output="$OUT/classes.dex" "$OUT/classes"

( cd "$OUT" && zip -q unsigned.apk classes.dex )
( cd "$OUT/stage" && zip -q -r -9 -n .jpg:.jpeg:.png:.webp:.woff2 ../unsigned.apk assets )
zipalign -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
apksigner sign --ks "$KEY" --ks-pass "file:$PASS" --out "$OUT/LeonidaGuide.apk" "$OUT/aligned.apk"
apksigner verify "$OUT/LeonidaGuide.apk"
rm -rf "$OUT/unsigned.apk" "$OUT/aligned.apk" "$OUT/LeonidaGuide.apk.idsig" "$OUT/stage" "$OUT/classes" "$OUT/gen" "$OUT/res.zip" "$OUT/classes.dex"
echo "Built $OUT/LeonidaGuide.apk"
