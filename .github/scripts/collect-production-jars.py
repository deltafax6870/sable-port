#!/usr/bin/env python3
"""Select the built Minecraft 26.1.2 production mod artifact(s)."""
from pathlib import Path
from zipfile import BadZipFile, ZipFile
import json
import re
import shutil
import sys
import tomllib

root = Path.cwd()
expected_mod_ids = {'sable'}
out = root / "release-artifacts"
shutil.rmtree(out, ignore_errors=True)
out.mkdir()
metadata_names = ("fabric.mod.json", "META-INF/neoforge.mods.toml", "META-INF/mods.toml")
candidates = sorted(
    p for p in root.glob("**/build/libs/*.jar")
    if ".gradle" not in p.relative_to(root).parts and ".local" not in p.relative_to(root).parts and "release-artifacts" not in p.relative_to(root).parts
)
valid = []
for jar in candidates:
    name = jar.stem.lower()
    if any(name.endswith(s) for s in ("-sources", "-javadoc", "-dev", "-test", "-fixture", "-bootstrap")):
        continue
    try:
        with ZipFile(jar) as archive:
            names = set(archive.namelist())
            mod_ids = set()
            mc_ranges = []
            for metadata in metadata_names[1:]:
                if metadata not in names:
                    continue
                data = tomllib.loads(archive.read(metadata).decode("utf-8"))
                mod_ids.update(entry.get("modId") for entry in data.get("mods", []) if entry.get("modId"))
                for dependencies in data.get("dependencies", {}).values():
                    if not isinstance(dependencies, list):
                        continue
                    mc_ranges.extend(entry.get("versionRange", "") for entry in dependencies if entry.get("modId") == "minecraft")
            if "fabric.mod.json" in names:
                data = json.loads(archive.read("fabric.mod.json"))
                if data.get("id"):
                    mod_ids.add(data["id"])
                mc_range = data.get("depends", {}).get("minecraft")
                if isinstance(mc_range, str):
                    mc_ranges.append(mc_range)
            if not (mod_ids & expected_mod_ids):
                continue
            if not any(re.search(r"(?<![0-9])26\.1\.2(?![0-9])", version_range) for version_range in mc_ranges):
                continue
            if not any(item.endswith(".class") for item in names):
                raise ValueError("production mod jar contains no compiled classes")
            corrupt_entry = archive.testzip()
            if corrupt_entry is not None:
                raise ValueError(f"corrupt ZIP entry: {corrupt_entry}")
    except (BadZipFile, OSError, ValueError, json.JSONDecodeError, tomllib.TOMLDecodeError) as exc:
        print(f"Invalid production jar {jar.relative_to(root)}: {exc}", file=sys.stderr)
        sys.exit(1)
    label = "-".join(jar.relative_to(root).parent.parent.parts)
    destination = out / f"{label}-{jar.name}"
    shutil.copy2(jar, destination)
    valid.append(destination)
if not valid:
    print(
        "Full build produced no valid Minecraft 26.1.2 production jar "
        f"for expected mod ids {sorted(expected_mod_ids)}; refusing publication.",
        file=sys.stderr,
    )
    sys.exit(1)
for jar in valid:
    print(f"Validated production jar: {jar.relative_to(root)}")
