#!/usr/bin/env python3
"""Fail CI if Android manifest/backup privacy safeguards drift."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID = "{http://schemas.android.com/apk/res/android}"
ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
FULL_BACKUP = ROOT / "app/src/main/res/xml/backup_rules.xml"
EXTRACTION = ROOT / "app/src/main/res/xml/data_extraction_rules.xml"
EXPECTED_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.ACCESS_COARSE_LOCATION",
    "android.permission.ACCESS_FINE_LOCATION",
}
SENSITIVE_PREFS = {"forecast_cache_v1.xml", "saved_locations.xml"}


def fail(message):
    print(f"PRIVACY CHECK FAILED: {message}", file=sys.stderr)
    raise SystemExit(1)


def excluded_paths(parent):
    return {
        node.get("path")
        for node in parent.findall("exclude")
        if node.get("domain") == "sharedpref"
    }


def missing_sensitive_exclusions(parent):
    return SENSITIVE_PREFS - excluded_paths(parent)


def declared_permissions(manifest):
    """Collect permission declarations across Android's supported manifest tags."""
    tags = {"uses-permission", "uses-permission-sdk-23"}
    return {
        node.get(ANDROID + "name")
        for node in manifest
        if node.tag in tags
    }


def permission_drift(actual):
    return actual ^ EXPECTED_PERMISSIONS


def cleartext_enabled(application):
    return application.get(ANDROID + "usesCleartextTraffic", "false").lower() == "true"


def main():
    manifest = ET.parse(MANIFEST).getroot()
    declarations = [
        node for node in manifest
        if node.tag in {"uses-permission", "uses-permission-sdk-23"}
    ]
    if any(not node.get(ANDROID + "name") for node in declarations):
        fail("permission declaration is missing android:name")
    permissions = declared_permissions(manifest)
    drift = permission_drift(permissions)
    if drift:
        fail(f"permission allowlist drifted; differences {sorted(drift)}")
    app = manifest.find("application")
    if app is None:
        fail("application element missing")
    if app.get(ANDROID + "allowBackup") != "true":
        fail("backup behavior must remain explicitly configured")
    if app.get(ANDROID + "fullBackupContent") != "@xml/backup_rules":
        fail("fullBackupContent must reference backup_rules")
    if app.get(ANDROID + "dataExtractionRules") != "@xml/data_extraction_rules":
        fail("dataExtractionRules must reference data_extraction_rules")
    if cleartext_enabled(app):
        fail("cleartext HTTP must not be enabled")

    full = ET.parse(FULL_BACKUP).getroot()
    if missing_sensitive_exclusions(full):
        fail("legacy full backup must exclude saved locations and coordinate forecast cache")

    rules = ET.parse(EXTRACTION).getroot()
    for section_name in ("cloud-backup", "device-transfer"):
        section = rules.find(section_name)
        if section is None:
            fail(f"{section_name} rules missing")
        if missing_sensitive_exclusions(section):
            fail(f"{section_name} must exclude saved locations and coordinate forecast cache")

    print("Privacy manifest checks passed: permission allowlist, HTTPS-only policy, and backup exclusions.")


if __name__ == "__main__":
    main()
