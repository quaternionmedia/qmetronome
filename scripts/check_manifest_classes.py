#!/usr/bin/env python3
"""Refuse an APK or app bundle that lacks a class its manifest names.

    python scripts/check_manifest_classes.py MERGED_MANIFEST ARCHIVE...

MERGED_MANIFEST is the merged AndroidManifest.xml the build writes under
app/build/intermediates/merged_manifest/. Every application, activity, service,
receiver and provider it names is looked for, as a type descriptor, in the
archive's .dex entries. Android starts these classes by name, so one that is
absent builds, installs and fails only when the system asks for it.
"""
import sys
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
COMPONENTS = ("application", "activity", "service", "receiver", "provider")


def named_classes(manifest_path):
    root = ET.parse(manifest_path).getroot()
    package = root.get("package", "")
    names = []
    for element in root.iter():
        if element.tag not in COMPONENTS:
            continue
        name = element.get(ANDROID + "name")
        if not name:
            continue
        if name.startswith("."):
            name = package + name
        names.append(name)
    return names


def main(argv):
    if len(argv) < 2:
        print("usage: check_manifest_classes.py MERGED_MANIFEST ARCHIVE...", file=sys.stderr)
        return 2
    names = named_classes(argv[0])
    if not names:
        print(f"{argv[0]}: names no component, so there is nothing to look for")
        return 1
    missing = []
    for path in argv[1:]:
        with zipfile.ZipFile(path) as archive:
            dex = [archive.read(entry) for entry in archive.namelist() if entry.endswith(".dex")]
        if not dex:
            missing.append(f"{path}: no .dex entry, so there is no compiled code to read")
            continue
        for name in names:
            descriptor = ("L" + name.replace(".", "/") + ";").encode("utf-8")
            if not any(descriptor in data for data in dex):
                missing.append(f"{path}: the manifest names {name}, which is not in the archive")
    for line in missing:
        print(line)
    if not missing:
        print(f"all {len(names)} classes the manifest names are in {', '.join(argv[1:])}")
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
