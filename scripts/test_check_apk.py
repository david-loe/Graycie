"""Negative controls for the APK privacy checks."""
import unittest
from xml.etree import ElementTree as ET

from check_apk import check_manifest, check_backup, PERMISSIONS, DOMAINS


class PrivacyTest(unittest.TestCase):
    def setUp(self):
        self.root = ET.fromstring("""
            <manifest package="now.abhi.graycie">
                <application allowBackup="false" fullBackupContent="false">
                    <activity name="now.abhi.graycie.MainActivity" exported="true"/>
                    <service name="now.abhi.graycie.ForegroundAccessibilityService"
                        permission="android.permission.BIND_ACCESSIBILITY_SERVICE" exported="true"/>
                    <receiver name="androidx.profileinstaller.ProfileInstallReceiver"
                        permission="android.permission.DUMP" exported="true"/>
                </application>
            </manifest>""")
        for permission in PERMISSIONS:
            ET.SubElement(self.root, "uses-permission", name=permission)
        check_manifest(self.root, False)

    def test_internet_permission(self):
        for tag in ("uses-permission", "uses-permission-sdk-23"):
            node = ET.SubElement(self.root, tag, name="android.permission.INTERNET")
            with self.assertRaisesRegex(ValueError, "Permission changes"):
                check_manifest(self.root, False)
            self.root.remove(node)

    def test_extra_exported_component(self):
        ET.SubElement(self.root.find("application"), "provider", name="example", exported="true")
        with self.assertRaisesRegex(ValueError, "Exported component"):
            check_manifest(self.root, False)

    def test_emoji_initializer(self):
        ET.SubElement(self.root.find("application"), "meta-data",
                      name="androidx.emoji2.text.EmojiCompatInitializer")
        with self.assertRaisesRegex(ValueError, "Emoji"):
            check_manifest(self.root, False)

    def test_device_transfer(self):
        rules = ET.Element("data-extraction-rules")
        for mode in ("cloud-backup", "device-transfer"):
            section = ET.SubElement(rules, mode)
            for domain in DOMAINS:
                ET.SubElement(section, "exclude", domain=domain, path=".")
        check_backup(rules)
        section.remove(section.find("exclude[@domain='sharedpref']"))
        with self.assertRaisesRegex(ValueError, "device-transfer"):
            check_backup(rules)


if __name__ == "__main__":
    unittest.main()
