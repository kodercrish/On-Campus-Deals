"""Downloads two photos for every item in catalog.py from Openverse (openly licensed images).

    python scripts/seed/fetch_images.py

Photos go to scripts/seed/images/<slug>-1.jpg and -2.jpg, and who made each one is written to
images/CREDITS.md. Items that already have their photos are skipped, so it can be re-run.
Only photos whose title or tags mention the item are kept, because a plain search returns a lot
of unrelated pictures. Only needs Python, no packages.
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

# Photos of people are not a photo of the thing being sold.
PEOPLE_WORDS = {"people", "portrait", "woman", "women", "man", "men", "group", "crowd", "ceremony", "conference",
                "wedding", "girl", "boy", "team", "audience", "party", "protest", "meeting"}
GENERIC_WORDS = {"computer", "set", "pack", "box", "tools", "game", "ball"}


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


def words_of(text: str) -> set[str]:
    return set(re.findall(r"[a-z0-9]+", text.lower()))


def about(result: dict, query: str) -> bool:
    """Does the photo say it is of the thing searched for? Its title or tags must have the item's key words."""
    text_words = words_of(result.get("title") or "")
    for tag in result.get("tags") or []:
        text_words |= words_of(tag.get("name") or "")
    wanted = {w for w in words_of(query) if w not in GENERIC_WORDS} or words_of(query)
    # Singular and plural both count ("keyboards" for "keyboard").
    stems = {w.rstrip("s") for w in text_words}
    head = query.lower().split()[-1].rstrip("s")
    if head in GENERIC_WORDS:
        head = query.lower().split()[0].rstrip("s")
    if head not in stems:
        return False
    if (text_words & PEOPLE_WORDS) and not (words_of(query) & PEOPLE_WORDS):
        return False
    return len(wanted & stems) >= 1


def search(query: str) -> list[dict]:
    params = urllib.parse.urlencode({"q": query, "page_size": 50, "category": "photograph", "mature": "false",
                                     "extension": "jpg"})
    found = json.loads(get(API + "?" + params))["results"]
    good = [r for r in found
            if (r.get("width") or 0) >= 500 and 0.7 <= (r.get("width") or 1) / (r.get("height") or 1) <= 1.7]
    return [r for r in good if about(r, query)]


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
        saved = 0
        # The item's own search words first, then its title as a second try.
        for attempt in dict.fromkeys([query, title.lower()]):
            if saved == PER_ITEM:
                break
            try:
                results = search(attempt)
            except urllib.error.URLError as e:
                print(f"{title}: search failed ({e})")
                continue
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
            time.sleep(1.0)     # stay under the anonymous rate limit
        print(f"{title}: {saved} photos", flush=True)
        missing += PER_ITEM - saved

    lines = ["# Photo credits", "", "Sample photos come from Openverse and are openly licensed.", "",
             "| File | Title | Creator | License | Source |", "|---|---|---|---|---|"]
    lines += [credits[key] for key in sorted(credits)]
    credits_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("done" if not missing else f"done, {missing} photos missing: run again to retry")
    return 0


if __name__ == "__main__":
    sys.exit(main())
