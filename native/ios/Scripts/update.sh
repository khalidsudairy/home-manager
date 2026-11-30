#!/bin/bash
# Get the latest Home Manager code and reopen the iPhone app in Xcode.
# Run it from anywhere:  ~/home-manager/native/ios/Scripts/update.sh
# It keeps the Apple team you picked in Xcode › Signing & Capabilities, which would otherwise be
# lost when the Xcode project is regenerated.
set -euo pipefail
cd "$(dirname "$0")/.."   # native/ios
PBX="HomeManager.xcodeproj/project.pbxproj"
LOCAL="Config.local.xcconfig"

if [ -f "$PBX" ] && ! grep -qs '^DEVELOPMENT_TEAM *= *[A-Z0-9]\{10\}' "$LOCAL"; then
  TEAM=$(sed -nE 's/.*DEVELOPMENT_TEAM = ([A-Z0-9]{10});.*/\1/p' "$PBX" | head -1)
  if [ -n "$TEAM" ]; then
    printf '\nDEVELOPMENT_TEAM = %s\n' "$TEAM" >> "$LOCAL"
    echo "Saved your Apple team ($TEAM) so updates keep it."
  fi
fi

echo "Getting the latest code…"
git pull --ff-only
xcodegen --quiet
echo "Done. In Xcode press ▶ (if it asks, choose Revert)."
open HomeManager.xcodeproj
