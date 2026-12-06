"""Unit tests for privacy manifest guard helpers."""
import unittest
import xml.etree.ElementTree as ET

from check_privacy_manifest import (
    ANDROID,
    EXPECTED_PERMISSIONS,
    cleartext_enabled,
    declared_permissions,
    excluded_paths,
    missing_sensitive_exclusions,
    permission_drift,
)


class PrivacyManifestGuardTest(unittest.TestCase):
    def test_exact_permission_allowlist_has_no_drift(self):
        self.assertEqual(permission_drift(set(EXPECTED_PERMISSIONS)), set())

    def test_added_permission_is_reported(self):
        self.assertEqual(
            permission_drift(set(EXPECTED_PERMISSIONS) | {"android.permission.CAMERA"}),
            {"android.permission.CAMERA"},
        )

    def test_sdk23_declaration_is_included_in_allowlist_check(self):
        root = ET.fromstring(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">'
            '<uses-permission-sdk-23 android:name="android.permission.CAMERA"/>'
            '</manifest>'
        )
        self.assertEqual(
            permission_drift(declared_permissions(root)),
            EXPECTED_PERMISSIONS | {"android.permission.CAMERA"},
        )

    def test_supported_permission_tags_are_collected(self):
        root = ET.fromstring(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">'
            '<uses-permission android:name="android.permission.INTERNET"/>'
            '<uses-permission-sdk-23 android:name="android.permission.ACCESS_FINE_LOCATION"/>'
            '</manifest>'
        )
        self.assertEqual(
            declared_permissions(root),
            {"android.permission.INTERNET", "android.permission.ACCESS_FINE_LOCATION"},
        )

    def test_exclusions_only_count_shared_preferences_domain(self):
        node = ET.fromstring(
            '<full-backup-content><exclude domain="sharedpref" path="saved_locations.xml"/>'
            '<exclude domain="file" path="forecast_cache_v1.xml"/></full-backup-content>'
        )
        self.assertEqual(excluded_paths(node), {"saved_locations.xml"})
        self.assertEqual(
            missing_sensitive_exclusions(node),
            {"forecast_cache_v1.xml"},
        )

    def test_cleartext_defaults_off_and_detects_explicit_true(self):
        self.assertFalse(cleartext_enabled(ET.Element("application")))
        self.assertTrue(
            cleartext_enabled(ET.Element("application", {ANDROID + "usesCleartextTraffic": "TRUE"}))
        )


if __name__ == "__main__":
    unittest.main()
