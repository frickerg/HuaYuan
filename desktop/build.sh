#!/usr/bin/env bash
# Builds desktop/build/HuaYuan.app: the window app, the server jar and a trimmed Java 21 runtime.
# Needs: the jar (cd backend && ./gradlew bootJar, or ./gradlew macApp to do both), Java 21, Xcode Command Line Tools.
set -euo pipefail
cd "$(dirname "$0")"

JAR=../backend/build/libs/huayuan.jar
[ -f "$JAR" ] || { echo "No jar: run 'cd backend && ./gradlew bootJar' first." >&2; exit 1; }
JDK=$(/usr/libexec/java_home -v 21)
APP=build/HuaYuan.app
# what the server needs (jdeps on the jar), plus crypto, zip and charsets used at run time
MODULES=java.base,java.compiler,java.desktop,java.instrument,java.management,java.net.http,java.prefs,java.scripting,java.security.jgss,java.sql.rowset,jdk.jfr,jdk.unsupported,jdk.crypto.ec,jdk.zipfs,jdk.charsets,jdk.management

rm -rf build
mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources" build/tmp

echo "Compiling the window app"
swiftc -O -swift-version 5 -framework Cocoa -framework WebKit -o "$APP/Contents/MacOS/HuaYuan" HuaYuan.swift
cp Info.plist "$APP/Contents/Info.plist"

echo "Drawing the icon"
swiftc -O -swift-version 5 -framework Cocoa -o build/tmp/icon Icon.swift
build/tmp/icon build/tmp/icon.png
mkdir build/tmp/AppIcon.iconset
for s in 16 32 128 256 512; do
  sips -z $s $s build/tmp/icon.png --out "build/tmp/AppIcon.iconset/icon_${s}x${s}.png" >/dev/null
  sips -z $((s * 2)) $((s * 2)) build/tmp/icon.png --out "build/tmp/AppIcon.iconset/icon_${s}x${s}@2x.png" >/dev/null
done
iconutil -c icns build/tmp/AppIcon.iconset -o "$APP/Contents/Resources/AppIcon.icns"

echo "Packing the server and a Java 21 runtime"
cp "$JAR" "$APP/Contents/Resources/huayuan.jar"
"$JDK/bin/jlink" --add-modules "$MODULES" --strip-debug --no-header-files --no-man-pages --compress=zip-6 \
  --output "$APP/Contents/Resources/runtime"

echo "Signing (ad hoc, for this Mac)"
codesign --force --deep --sign - "$APP"
rm -rf build/tmp

echo "Built $(pwd)/$APP ($(du -sh "$APP" | cut -f1))"
