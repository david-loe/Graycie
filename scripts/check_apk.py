"""Check the installed app's permissions, entry points and backup rules with SDK aapt2."""
import argparse
import os
import re
import subprocess
import xml.etree.ElementTree as ET

PACKAGE = "now.abhi.graycie"
PERMISSIONS = {
    "android.permission.WRITE_SECURE_SETTINGS",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
DOMAINS = {"root", "file", "database", "sharedpref", "external",
           "device_root", "device_file", "device_database", "device_sharedpref"}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def dump(apk, command, *args):
    return subprocess.check_output(
        [os.getenv("AAPT2", "aapt2"), "dump", command, apk, *args], text=True)


def xml_tree(apk, path):
    # aapt2 reports the hierarchy by indentation, including for optimized release XML.
    stack = [(-1, ET.Element("document"))]
    for line in dump(apk, "xmltree", "--file", path).splitlines():
        indent = len(line) - len(line.lstrip())
        text = line.strip()
        if text.startswith("E: "):
            while stack[-1][0] >= indent:
                stack.pop()
            node = ET.SubElement(stack[-1][1], text.split()[1])
            stack.append((indent, node))
        elif text.startswith("A: "):
            key, value = text[3:].split("=", 1)
            key = key.removeprefix("http://schemas.android.com/apk/res/android:").split("(")[0]
            stack[-1][1].set(key, value.split(" (Raw:")[0].strip('"'))
    return stack[0][1][0]


def check_manifest(root, debug):
    require(root.get("package") == PACKAGE, "Unexpected application ID")
    permissions = {node.get("name") for node in root if node.tag.startswith("uses-permission")}
    require(permissions == PERMISSIONS, f"Permission changes: {permissions ^ PERMISSIONS}")
    app = root.find("application")
    require(app.get("debuggable", "false") == str(debug).lower(), "Wrong build variant")
    require(app.get("allowBackup") == app.get("fullBackupContent") == "false",
            "Android backups must stay disabled")
    require(all(node.get("name") != "androidx.emoji2.text.EmojiCompatInitializer"
                for node in app.iter("meta-data")), "Emoji font initializer is enabled")
    expected = {
        ("activity", PACKAGE + ".MainActivity", None),
        ("service", PACKAGE + ".ForegroundAccessibilityService",
         "android.permission.BIND_ACCESSIBILITY_SERVICE"),
        ("receiver", "androidx.profileinstaller.ProfileInstallReceiver", "android.permission.DUMP"),
    }
    if debug:
        expected.update({("activity", "androidx.activity.ComponentActivity", None),
                         ("activity", "androidx.compose.ui.tooling.PreviewActivity", None)})
    exported = set()
    for node in app:
        if node.tag in {"activity", "activity-alias", "provider", "service", "receiver"}:
            require(node.get("exported") in {"true", "false"}, "Missing explicit exported flag")
            if node.get("exported") == "true":
                exported.add((node.tag, node.get("name"), node.get("permission")))
    require(exported == expected, f"Exported component changes: {exported ^ expected}")


def check_backup(rules):
    for kind in ("cloud-backup", "device-transfer"):
        exclusions = {node.get("domain") for node in rules.findall(kind + "/exclude")
                      if node.get("path") == "."}
        require(exclusions == DOMAINS, f"{kind} exclusion changes: {exclusions ^ DOMAINS}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("variant", choices=("debug", "release"))
    parser.add_argument("apk")
    args = parser.parse_args()
    root = xml_tree(args.apk, "AndroidManifest.xml")
    check_manifest(root, args.variant == "debug")
    resource = root.find("application").get("dataExtractionRules", "")
    match = re.search(r"resource (0x\w+) xml/data_extraction_rules\s+\(\) \(file\) (\S+)",
                      dump(args.apk, "resources"))
    require(match and resource == "@" + match[1], "Missing backup rules reference")
    check_backup(xml_tree(args.apk, match[2]))
    print(f"Privacy checks passed for {args.apk}")


if __name__ == "__main__":
    main()
