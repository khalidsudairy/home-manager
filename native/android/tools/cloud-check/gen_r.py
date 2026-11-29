import re, sys
src = sys.argv[1]; out = sys.argv[2]
s = open(src, encoding="utf-8").read()
strings = re.findall(r'<string name="([^"]+)"', s)
plurals = re.findall(r'<plurals name="([^"]+)"', s)
with open(out, "w") as f:
    f.write("package app.homemanager\n\nobject R {\n    object string {\n")
    for i, n in enumerate(strings): f.write(f"        const val {n} = {1000 + i}\n")
    f.write("    }\n    object plurals {\n")
    for i, n in enumerate(plurals): f.write(f"        const val {n} = {5000 + i}\n")
    f.write("    }\n}\n")
