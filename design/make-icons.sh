#!/bin/sh
# Regenerates the Android and iOS app icons from icon.py.
set -e
cd "$(dirname "$0")"
python3 icon.py
mkdir -p ../ios/PhoneKey/Assets.xcassets/AppIcon.appiconset
swift render-ios-icon.swift icon-shapes.json ../ios/PhoneKey/Assets.xcassets/AppIcon.appiconset/icon-1024.png
# A Play Store listing icon too (512 px).
sips -Z 512 ../ios/PhoneKey/Assets.xcassets/AppIcon.appiconset/icon-1024.png --out play-store-icon-512.png >/dev/null
