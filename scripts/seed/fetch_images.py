"""Downloads the sample photos listed in images/CREDITS.md that are not on disk yet.

    python scripts/seed/fetch_images.py

The photos are picked by hand from Unsplash (free to use, https://unsplash.com/license) and are kept
in the repository, so this is only needed if some went missing. To use a different photo for an item,
replace its file in images/ and its line in CREDITS.md. Only needs Python, no packages.
"""
import re
import sys
import urllib.request
from pathlib import Path

IMAGES = Path(__file__).parent / "images"
SIZE = "?w=900&h=900&fit=crop&q=80&fm=jpg"


def main() -> int:
    rows = re.findall(r"^\| (\S+\.jpg) \| [^|]+ \| (https://images\.unsplash\.com/\S+) \|$",
                      (IMAGES / "CREDITS.md").read_text(encoding="utf-8"), re.MULTILINE)
    fetched = 0
    for name, url in rows:
        path = IMAGES / name
        if path.exists():
            continue
        request = urllib.request.Request(url + SIZE, headers={"User-Agent": "oncampus-deals-seed/1.0"})
        path.write_bytes(urllib.request.urlopen(request, timeout=60).read())
        fetched += 1
    print(f"{len(rows)} photos listed, {fetched} downloaded")
    return 0


if __name__ == "__main__":
    sys.exit(main())
