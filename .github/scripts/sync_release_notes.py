"""Write each release's title and notes from CHANGELOG.md (sections headed '## build-N: title')."""
import re
import subprocess

INSTALL = ("\n\n**Install:** open this page on your Android phone and tap LifeBack.apk. "
           "Uninstall the previous build first (each CI build is signed with a new debug key).")

text = open("CHANGELOG.md", encoding="utf-8").read()
existing = set(subprocess.run(
    ["gh", "release", "list", "--limit", "200", "--json", "tagName", "-q", ".[].tagName"],
    capture_output=True, text=True, check=True).stdout.split())

for section in re.split(r"^## ", text, flags=re.M)[1:]:
    head, _, body = section.partition("\n")
    tag, _, title = head.partition(":")
    tag = tag.strip()
    if not re.fullmatch(r"build-\d+", tag) or tag not in existing:
        continue
    name = f"LifeBack {tag.replace('-', ' ')}:{title}".rstrip()
    subprocess.run(["gh", "release", "edit", tag, "--title", name, "--notes", body.strip() + INSTALL], check=True)
    print("updated", tag)
