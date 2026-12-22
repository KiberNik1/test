#!/usr/bin/env python3
"""Static checks that work without Minecraft: Java syntax and resource references."""
import glob, json, os, re, subprocess, tempfile
os.chdir(os.path.join(os.path.dirname(__file__), ".."))
A = "src/main/resources/assets/ninefold/"
bad = []
for f in glob.glob("src/main/resources/**/*.json", recursive=True): json.load(open(f))
weapons = [w.lower() for w in re.findall(r'^    (\w+)\s+\("', open("src/main/java/dev/ninefold/core/WeaponType.java").read(), re.M)]
for w in weapons:
    for p in (f"models/item/{w}.json", f"sounds/fire_{w}.ogg"):
        if not os.path.exists(A+p): bad.append("missing " + p)
for n in json.load(open(A+"sounds.json")):
    if not os.path.exists(f"{A}sounds/{n}.ogg"): bad.append("missing sound " + n)
for name, m in ((f, json.load(open(f))) for f in glob.glob(A+"models/item/*.json")):
    for e in m["elements"]:
        if not all(-16 <= v <= 32 for v in e["from"]+e["to"]) or any(a >= b for a, b in zip(e["from"], e["to"])):
            bad.append("bad element in " + name)
with tempfile.TemporaryDirectory() as out:
    r = subprocess.run(["javac", "-Xmaxerrs", "5000", "-XDrawDiagnostics", "-d", out] + glob.glob("src/main/java/**/*.java", recursive=True),
                       capture_output=True, text=True)
# without Minecraft on the classpath only unresolved-symbol errors are expected
expected = ("cant.resolve", "doesnt.exist", "does.not.override", "cant.apply.diamond", "cant.access")
other = [l for l in r.stderr.splitlines() if ".java:" in l and not any(k in l for k in expected)]
print(f"weapons: {len(weapons)}, resource problems: {len(bad)}, non-dependency javac diagnostics: {len(other)}")
print("\n".join(bad + other[:30]))
