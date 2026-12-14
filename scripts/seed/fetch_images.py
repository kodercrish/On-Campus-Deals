"""Downloads two photos for every item in catalog.py from Openverse (openly licensed images).

    python scripts/seed/fetch_images.py

Photos go to scripts/seed/images/<slug>-1.jpg and -2.jpg, and who made each one is written to
images/CREDITS.md. Items that already have their photos are skipped, so it can be re-run.
Only needs Python, no packages.
"""
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from catalog import ITEMS

HERE = Path(__file__).parent
IMAGES = HERE / "images"
API = "https://api.openverse.org/v1/images/"
PER_ITEM = 2
HEADERS = {"User-Agent": "oncampus-deals-seed/1.0 (student project)"}


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")


def get(url: str, retries: int = 5) -> bytes:
    for attempt in range(retries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=40) as response:
                return response.read()
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503) and attempt < retries - 1:
                time.sleep(5 * (attempt + 1))
                continue
            raise
        except urllib.error.URLError:
            if attempt < retries - 1:
                time.sleep(3)
                continue
            raise
    raise RuntimeError("unreachable")


def search(query: str) -> list[dict]:
    params = urllib.parse.urlencode({"q": query, "page_size": 20, "category": "photograph", "mature": "false",
                                     "extension": "jpg"})
    found = json.loads(get(API + "?" + params))["results"]
    # Big enough to look fine in a card, and not a very wide or tall strip.
    return [r for r in found if (r.get("width") or 0) >= 500 and 0.6 <= (r.get("width") or 1) / (r.get("height") or 1) <= 1.8]


def main() -> int:
    IMAGES.mkdir(exist_ok=True)
    credits_file = IMAGES / "CREDITS.md"
    credits = {}
    if credits_file.exists():
        for line in credits_file.read_text(encoding="utf-8").splitlines():
            if line.startswith("| ") and not line.startswith("| File") and not line.startswith("|---"):
                credits[line.split("|")[1].strip()] = line
    missing = 0
    for title, _category, _price, query, _blurb in ITEMS:
        name = slug(title)
        if all((IMAGES / f"{name}-{n}.jpg").exists() for n in range(1, PER_ITEM + 1)):
            continue
        try:
            results = search(query)
            saved = 0
            for result in results:
                if saved == PER_ITEM:
                    break
                path = IMAGES / f"{name}-{saved + 1}.jpg"
                try:
                    data = get(result["thumbnail"])
                except urllib.error.URLError:
                    continue
                if len(data) < 8000:    # an error placeholder, not a photo
                    continue
                path.write_bytes(data)
                creator = (result.get("creator") or "unknown").replace("|", " ")
                label = (result.get("title") or "untitled").replace("|", " ")[:60]
                credits[path.name] = (f"| {path.name} | {label} | {creator} | {result['license'].upper()} "
                                      f"{result.get('license_version') or ''} | {result['foreign_landing_url']} |")
                saved += 1
            print(f"{title}: {saved} photos")
            missing += PER_ITEM - saved
        except urllib.error.URLError as e:
            print(f"{title}: failed ({e})")
            missing += PER_ITEM
        time.sleep(1.2)     # stay under the anonymous rate limit

    lines = ["# Photo credits", "", "Sample photos come from Openverse and are openly licensed.", "",
             "| File | Title | Creator | License | Source |", "|---|---|---|---|---|"]
    lines += [credits[key] for key in sorted(credits)]
    credits_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("done" if not missing else f"done, {missing} photos missing: run again to retry")
    return 0


if __name__ == "__main__":
    sys.exit(main())
