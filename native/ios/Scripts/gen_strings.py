#!/usr/bin/env python3
"""Builds HomeManager/Resources/Localizable.xcstrings (English + Arabic).

Sources, in order (later ones win on the same key):
  1. ../../src/i18n/strings.ts       (`en`, `ar`)       — the web app's UI text
  2. ../../src/i18n/strings-more.ts  (`enMore`, `arMore`)
  3. Scripts/ios_strings.json         (`en`, `ar`)       — text only the iOS app uses

Keys keep the web's `{name}` placeholders and `_one/_two/_few/_many/_other` plural keys;
the Swift `L` helper fills them in. Run from native/ios:

    python3 Scripts/gen_strings.py          # write the catalog
    python3 Scripts/gen_strings.py --check  # also verify every key used in Swift exists
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent          # native/ios
REPO = ROOT.parent.parent                                       # repository root
OUT = ROOT / "HomeManager" / "Resources" / "Localizable.xcstrings"

ENTRY = re.compile(r"""(?P<key>[A-Za-z_][A-Za-z0-9_]*)\s*:\s*(?P<val>'(?:[^'\\]|\\.)*'|"(?:[^"\\]|\\.)*"|`(?:[^`\\]|\\.)*`)""", re.S)


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return "\n".join(line for line in text.splitlines() if not line.strip().startswith("//"))


def unquote(raw: str) -> str:
    body = raw[1:-1]
    return re.sub(r"\\(.)", lambda m: {"n": "\n", "t": "\t"}.get(m.group(1), m.group(1)), body)


def parse_object(source: str, start_marker: str) -> dict:
    start = source.index(start_marker) + len(start_marker)
    depth, i = 1, start
    in_str = None
    while i < len(source) and depth:
        ch = source[i]
        if in_str:
            if ch == "\\":
                i += 1
            elif ch == in_str:
                in_str = None
        elif ch in "'\"`":
            in_str = ch
        elif ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
        i += 1
    body = strip_comments(source[start:i - 1])
    return {m.group("key"): unquote(m.group("val")) for m in ENTRY.finditer(body)}


def load_sources():
    en, ar = {}, {}
    strings = (REPO / "src/i18n/strings.ts").read_text(encoding="utf-8")
    en.update(parse_object(strings, "export const en = {"))
    ar.update(parse_object(strings, "export const ar: Record<StringKey, string> = {"))
    more_path = REPO / "src/i18n/strings-more.ts"
    if more_path.exists():
        more = more_path.read_text(encoding="utf-8")
        en.update(parse_object(more, "export const enMore = {"))
        ar.update(parse_object(more, "export const arMore: Record<MoreKey, string> = {"))
    ios = json.loads((ROOT / "Scripts/ios_strings.json").read_text(encoding="utf-8"))
    en.update(ios["en"])
    ar.update(ios["ar"])
    return en, ar


def write_catalog(en: dict, ar: dict):
    strings = {}
    for key in sorted(en):
        locs = {"en": {"stringUnit": {"state": "translated", "value": en[key]}}}
        if key in ar:
            locs["ar"] = {"stringUnit": {"state": "translated", "value": ar[key]}}
        strings[key] = {"extractionState": "manual", "localizations": locs}
    catalog = {"sourceLanguage": "en", "strings": strings, "version": "1.0"}
    OUT.write_text(json.dumps(catalog, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    missing_ar = [k for k in en if k not in ar]
    print(f"Wrote {OUT.relative_to(ROOT)}: {len(strings)} keys, {len(missing_ar)} without Arabic")
    if missing_ar:
        print("  No Arabic:", ", ".join(sorted(missing_ar)))


# Values of the enums used in dynamic keys like L.t("role_\(role.rawValue)").
PREFIX_VALUES = {
    "role_": "driver cook nanny housekeeper gardener security farmWorker other",
    "kind_": "home farm apartment restHouse other recurring repair",
    "method_": "cash bank",
    "benefit_": "ticket insurance medical iqama visa other",
    "doc_": "passport iqama contract medical receipt warranty manual registration insurance drawing other",
    "mode_": "system light dark",
    "accent_": "coral tangerine green teal ocean indigo plum graphite",
    "em_": "cash mada credit applePay bank staffCash",
    "status_": "pending approved rejected active left",
    "type_": "vehicle system appliance electronics smartDevice valuable property other",
    "astatus_": "working needsRepair broken sold disposed wishlist",
    "trade_": "plumber electrician ac pest cleaning carpenter painter mechanic landscaping contractor other",
    "pkind_": "landscape facelift roof interior renovation other",
    "pstatus_": "idea planning inProgress done",
    "jobStatus_": "open scheduled done",
    "ve_": "fine accident",
    "act_": "add change delete",
    "bill_": "electricity water internet mobile gas rent other",
    "cash_": "topup expense return",
    "coll_": "properties staff payments deductions loans benefits documents leaves clearances tasks taskCompletions categories "
             "stores expenses bills billStatements subscriptions budgets cash assets assetCosts vehicleEvents jobs jobLogs reports "
             "providers projects inventory shopping stockChecks",
    "leave_": "annual sick emergency unpaid",
    "report_": "new converted dismissed",
}
PLURAL_FORMS = ["one", "two", "few", "many", "other"]


def check(en: dict, ar: dict) -> int:
    used, dynamic, plurals = set(), set(), set()
    for path in (ROOT / "HomeManager").rglob("*.swift"):
        text = path.read_text(encoding="utf-8")
        used.update(re.findall(r'L\.t\("([A-Za-z0-9_]+)"', text))
        dynamic.update(re.findall(r'L\.t\("([A-Za-z0-9_]+_)\\\(', text))
        plurals.update(re.findall(r'L\.plural\("([A-Za-z0-9_]+)"', text))
        used.update(re.findall(r'"(accent_)\\\(', text) and [])
    problems = 0
    for key in sorted(used):
        if key not in en:
            print("missing key:", key); problems += 1
        elif key not in ar:
            print("missing Arabic:", key); problems += 1
    for prefix in sorted(dynamic | {"accent_"}):
        values = PREFIX_VALUES.get(prefix)
        if values is None:
            print("unknown dynamic prefix:", prefix); problems += 1
            continue
        for v in values.split():
            if prefix + v not in en:
                print("missing dynamic key:", prefix + v); problems += 1
    for base in sorted(plurals):
        if base + "_other" not in en:
            print("missing plural:", base); problems += 1
        for form in PLURAL_FORMS:
            if base + "_" + form in en and base + "_" + form not in ar:
                print("missing Arabic plural form:", base + "_" + form); problems += 1
    print(f"Checked {len(used)} keys, {len(dynamic)} dynamic prefixes, {len(plurals)} plurals: {problems} problems")
    return problems


if __name__ == "__main__":
    en, ar = load_sources()
    write_catalog(en, ar)
    if "--check" in sys.argv:
        sys.exit(1 if check(en, ar) else 0)
