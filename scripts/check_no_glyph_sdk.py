#!/usr/bin/env python3
"""Refuse an APK or app bundle that carries any part of Nothing's Glyph Matrix SDK.

    python scripts/check_no_glyph_sdk.py app/build/outputs/bundle/release/app-release.aab

Reads every entry of each archive and exits non-zero when one holds an SDK class name, the
SDK's permission, the Glyph Toy intent action or the SDK's manifest key, in UTF-8 or UTF-16.
An archive with no compiled code in it is refused too, as one this check cannot read.
"""
import sys
import zipfile

NEEDLES = ("com/nothing/ketchum", "com.nothing.ketchum", "com.nothing.glyph", "NothingKey")


def findings(path):
    found, dex = [], 0
    with zipfile.ZipFile(path) as archive:
        for entry in archive.namelist():
            data = archive.read(entry)
            dex += entry.endswith(".dex")
            for needle in NEEDLES:
                if needle.encode("utf-8") in data or needle.encode("utf-16-le") in data:
                    found.append(f"{path}: {entry} holds {needle}")
    if not dex:
        found.append(f"{path}: no .dex entry, so there is no compiled code to read")
    return found


def main(paths):
    if not paths:
        print("usage: check_no_glyph_sdk.py ARCHIVE...", file=sys.stderr)
        return 2
    found = [line for path in paths for line in findings(path)]
    for line in found:
        print(line)
    if not found:
        print(f"no Glyph Matrix SDK in {', '.join(paths)}")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
