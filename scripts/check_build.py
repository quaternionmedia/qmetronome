#!/usr/bin/env python3
"""Read the source tree, or what a build produced, for the faults a build does not report.

    python scripts/check_build.py source
    python scripts/check_build.py archive --variant debug app/build/outputs/apk/debug/app-debug.apk
    python scripts/check_build.py archive --variant release --without-glyph-sdk \\
        app/build/outputs/bundle/release/app-release.aab

Run from the repository root, straight after the Gradle build whose output it reads: the
merged manifest and the R8 records are that build's, and the next build replaces them.

`source` refuses Nothing's namespace anywhere but `app/src/glyph/`, the one directory a
build given -PwithoutGlyphSdk leaves out.

`archive` reads each APK or bundle given:
  - every application, activity, service, receiver and provider the merged manifest names
    is in a .dex entry. Android starts these by name, so one the build left out fails only
    on a device, when the system asks for it;
  - for the release variant, R8's seeds.txt lists the constructors the libraries call by
    reflection. Without them a minified build stops at launch or runs no widget update;
  - with --without-glyph-sdk, no entry holds a name in Nothing's namespace or the SDK's
    manifest key, as a class or as a string, in UTF-8 or UTF-16.
"""
import argparse
import pathlib
import sys
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
COMPONENTS = ("application", "activity", "service", "receiver", "provider")
NOTHING = ("com/nothing/", "com.nothing.", "NothingKey")
SHIPPED_SOURCE = ("app/src/main", "app/src/noglyph")
# Created by reflection through these constructors; a library's own keep rule holds the class
# and not the constructor. app/src/main/keepRules/rules.keep holds the rules.
REFLECTED_CONSTRUCTORS = (
    "androidx.work.impl.WorkDatabase_Impl: WorkDatabase_Impl()",
    "androidx.work.OverwritingInputMerger: OverwritingInputMerger()",
)


def check_source():
    found = []
    for top in SHIPPED_SOURCE:
        files = [p for p in pathlib.Path(top).rglob("*") if p.is_file()]
        if not files:
            found.append(f"{top}: no files, so there is nothing to read")
        for path in files:
            data = path.read_bytes()
            for needle in NOTHING:
                if needle.encode("utf-8") in data:
                    found.append(f"{path.as_posix()}: names {needle}, which belongs under app/src/glyph/")
    return found


def manifest_classes(variant):
    path = pathlib.Path(
        f"app/build/intermediates/merged_manifest/{variant}/process{variant.capitalize()}MainManifest/AndroidManifest.xml"
    )
    root = ET.parse(path).getroot()
    package = root.get("package", "")
    names = []
    for element in root.iter():
        name = element.get(ANDROID + "name") if element.tag in COMPONENTS else None
        if name:
            names.append(package + name if name.startswith(".") else name)
    return path, names


def check_archive(archive_path, names, without_glyph_sdk):
    found = []
    with zipfile.ZipFile(archive_path) as archive:
        entries = {entry: archive.read(entry) for entry in archive.namelist()}
    dex = [data for entry, data in entries.items() if entry.endswith(".dex")]
    if not dex:
        return [f"{archive_path}: no .dex entry, so there is no compiled code to read"]
    for name in names:
        descriptor = ("L" + name.replace(".", "/") + ";").encode("utf-8")
        if not any(descriptor in data for data in dex):
            found.append(f"{archive_path}: the manifest names {name}, which is not in the archive")
    if without_glyph_sdk:
        for entry, data in entries.items():
            for needle in NOTHING:
                if needle.encode("utf-8") in data or needle.encode("utf-16-le") in data:
                    found.append(f"{archive_path}: {entry} holds {needle}")
    return found


def check_seeds():
    path = pathlib.Path("app/build/outputs/mapping/release/seeds.txt")
    seeds = set(path.read_text(encoding="utf-8").splitlines())
    return [f"{path.as_posix()}: R8 did not keep {line}" for line in REFLECTED_CONSTRUCTORS if line not in seeds]


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("source")
    archive = commands.add_parser("archive")
    archive.add_argument("--variant", choices=("debug", "release"), required=True)
    archive.add_argument("--without-glyph-sdk", action="store_true")
    archive.add_argument("archives", nargs="+")
    args = parser.parse_args(argv)

    if args.command == "source":
        found = check_source()
        passed = f"Nothing's namespace is named nowhere in {' or '.join(SHIPPED_SOURCE)}"
    else:
        manifest, names = manifest_classes(args.variant)
        found = [] if names else [f"{manifest.as_posix()}: names no component, so there is nothing to look for"]
        for path in args.archives:
            found += check_archive(path, names, args.without_glyph_sdk)
        if args.variant == "release":
            found += check_seeds()
        parts = [f"all {len(names)} classes the manifest names are present"]
        if args.variant == "release":
            parts.append("the reflected constructors are kept")
        if args.without_glyph_sdk:
            parts.append("nothing of the Glyph Matrix SDK is present")
        passed = f"{', '.join(args.archives)}: {'; '.join(parts)}"

    for line in found:
        print(line)
    if not found:
        print(passed)
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
