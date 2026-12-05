"""Validate release artifacts without starting a Minecraft server."""
import json
import sys
from pathlib import Path
from zipfile import ZipFile

version = sys.argv[1]
modules = {
    "paper": ("eventbridge-paper", "com/eventbridge/paper/EventBridgePaper"),
    "velocity": ("eventbridge-velocity", "com/eventbridge/velocity/EventBridgeVelocity"),
    "hungergames-paper": ("hungergames-paper", "com/eventbridge/hg/HungerGamesPaper"),
    "spleef-paper": ("spleef-paper", "com/eventbridge/spleef/SpleefPaper"),
    "api": ("eventbridge-api", None),
}
api_classes = {f"com/eventbridge/api/{name}.class" for name in (
    "EventBridgeApi", "GameAddon", "AddonEvent", "AddonField", "AddonField$Type", "AddonResult"
)}
for module, (base, main) in modules.items():
    path = Path(module, "build", "libs", f"{base}-{version}.jar")
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        if main and main + ".class" not in names:
            raise SystemExit(f"{path}: missing plugin implementation {main}")
        if module in {"api", "velocity"} and not api_classes <= names:
            raise SystemExit(f"{path}: missing API classes: {api_classes - names}")
        if module == "api" and any(n.endswith(".class") and not n.startswith("com/eventbridge/api/") for n in names):
            raise SystemExit(f"{path}: non-API classes would be published")
        if module == "velocity":
            descriptors = [i for i in jar.infolist() if i.filename == "velocity-plugin.json"]
            if len(descriptors) != 1:
                raise SystemExit(f"{path}: expected exactly one Velocity descriptor")
            actual = json.loads(jar.read(descriptors[0]))["version"]
        elif module != "api":
            actual = next(line.split(":", 1)[1].strip().strip(chr(34)).strip(chr(39))
                          for line in jar.read("plugin.yml").decode().splitlines() if line.startswith("version:"))
        else:
            actual = version
        if actual != version:
            raise SystemExit(f"{path}: descriptor version {actual} != {version}")
    print(f"Verified {path}")
