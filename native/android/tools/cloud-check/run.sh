#!/usr/bin/env bash
# Cloud check: JVM unit tests + Compose UI type-check, without the Android SDK or Google Maven.
# Usage (from native/android): tools/cloud-check/run.sh [--cache]
#   --cache  start a local read-through cache that retries flaky Maven Central/plugin-portal
#            responses (useful behind the cloud egress proxy), and point Gradle at it.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ANDROID="$(cd "$HERE/../.." && pwd)"
GEN="$HERE/ui/build/generated"
mkdir -p "$GEN/app/homemanager" "$GEN/checkonly"

python3 -I "$ANDROID/tools/gen_strings.py" > /dev/null
python3 -I "$HERE/gen_r.py" "$ANDROID/app/src/main/res/values/strings.xml" "$GEN/app/homemanager/R.kt"

# AppShell's NavigationSuiteScaffold code, minus the Navigation Compose parts.
python3 -I - "$ANDROID/app/src/main/java/app/homemanager/ui/navigation/AppShell.kt" "$GEN/checkonly/AppShellCheck.kt" <<'PY'
import sys
s = open(sys.argv[1]).read()
s = s.replace("package app.homemanager.ui.navigation", "package checkonly")
for imp in ["import androidx.navigation.NavDestination.Companion.hasRoute\n", "import androidx.navigation.NavDestination.Companion.hierarchy\n",
            "import androidx.navigation.compose.currentBackStackEntryAsState\n", "import androidx.navigation.compose.rememberNavController\n"]:
    s = s.replace(imp, "")
s = s.replace("import app.homemanager.R\n", "import app.homemanager.R\nimport app.homemanager.ui.navigation.*\n")
s = s.replace("    val controller = rememberNavController()\n    val nav = remember(controller) { AppNav(controller) }", "    val nav = remember { AppNav() }")
s = s.replace("    val entry by controller.currentBackStackEntryAsState()\n", "")
s = s.replace("tabs.firstOrNull { spec -> entry?.destination?.hierarchy?.any { it.hasRoute(spec.graph) } == true }?.tab ?: lastTab", "tabs.firstOrNull { false }?.tab ?: lastTab")
s = s.replace("            AppNavHost(nav)\n", "").replace("fun AppShell(", "fun AppShellCheck(")
open(sys.argv[2], "w").write(s)
PY

ARGS=()
if [[ "${1:-}" == "--cache" ]]; then
  PORT=18765
  if ! curl -s -o /dev/null "http://127.0.0.1:$PORT/"; then
    mkdir -p "$HERE/build/repocache"
    nohup python3 -I "$HERE/retry_repo.py" "$PORT" "$HERE/build/repocache" > "$HERE/build/repo.log" 2>&1 &
    sleep 1
  fi
  ARGS+=("-PcheckRepo=http://127.0.0.1:$PORT/")
fi
cd "$HERE"
gradle --no-daemon -q "${ARGS[@]}" :core:test :ui:compileKotlin
echo "cloud-check: core tests passed, UI type-check passed"
