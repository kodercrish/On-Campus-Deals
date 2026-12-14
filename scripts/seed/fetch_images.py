"""Downloads two photos for every item in catalog.py.

    python scripts/seed/fetch_images.py

Photos come from the matching category on Wikimedia Commons (openly licensed, no account needed). For better, more product-like
photos get a free key at https://www.pexels.com/api/ and run with PEXELS_API_KEY set: Pexels is used instead.

Photos go to scripts/seed/images/<slug>-1.jpg and -2.jpg, and who made each one is written to
images/CREDITS.md. Items that already have their photos are skipped, so it can be re-run.
Photos of people, maps and the like are skipped by their title.
Only needs Python, no packages.
"""
import json
import os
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
PER_ITEM = 2
HEADERS = {"User-Agent": "oncampus-deals-seed/1.0 (student project; contact via GitHub)"}
COMMONS = "https://commons.wikimedia.org/w/api.php"
PEXELS = "https://api.pexels.com/v1/search"

# A photo of people, a map or a book cover is not a photo of the thing being sold.
SKIP_WORDS = {"people", "portrait", "woman", "women", "man", "men", "group", "crowd", "ceremony", "conference",
              "wedding", "girl", "boy", "team", "audience", "party", "protest", "meeting", "map", "diagram",
              "logo", "poster", "stamp", "locomotive", "war", "museum", "statue", "street", "road", "race",
              "racing", "tour", "parking", "rack", "graffiti", "advertisement", "ad"}
GENERIC_WORDS = {"computer", "set", "pack", "box", "tools", "game", "ball", "pen", "pens"}


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")


def get(url: str, headers: dict | None = None, retries: int = 5) -> bytes:
    for attempt in range(retries):
        try:
            request = urllib.request.Request(url, headers={**HEADERS, **(headers or {})})
            with urllib.request.urlopen(request, timeout=40) as response:
                return response.read()
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503) and attempt < retries - 1:
                time.sleep(6 * (attempt + 1))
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


def names_the_item(title: str, query: str) -> bool:
    """Is the photo's title about the thing searched for, and not about people or places?"""
    title_words = words_of(title)
    stems = {w.rstrip("s") for w in title_words}
    key = [w for w in query.lower().split() if w not in GENERIC_WORDS] or query.lower().split()
    if key[-1].rstrip("s") not in stems:
        return False
    return not (title_words & SKIP_WORDS) or bool(words_of(query) & SKIP_WORDS)


# ---- sources: each returns [(thumbnail url, title, creator, license, page)] ----

def plural(word: str) -> str:
    if word.endswith("s"):
        return word
    if word.endswith("y") and word[-2] not in "aeiou":
        return word[:-1] + "ies"
    return word + ("es" if word.endswith(("ch", "sh", "x")) else "s")


def commons_files(params: dict) -> list[dict]:
    answer = json.loads(get(f"{COMMONS}?{urllib.parse.urlencode(params)}"))
    return list((answer.get("query", {}).get("pages", {}) or {}).values())


def from_commons(query: str) -> list[tuple]:
    """Files of the Commons category named after the item (people sort these by hand, so they are on topic)."""
    words = query.split()
    categories = [" ".join(words[:-1] + [plural(words[-1])]).capitalize(), query.capitalize()]
    pages = []
    for name in dict.fromkeys(categories):
        pages = commons_files({
            "action": "query", "format": "json", "generator": "categorymembers", "gcmtitle": f"Category:{name}",
            "gcmtype": "file", "gcmlimit": 40, "prop": "imageinfo", "iiprop": "url|size|mime|extmetadata",
            "iiurlwidth": 640})
        if pages:
            break
        time.sleep(0.5)
    found = []
    for page in sorted(pages, key=lambda p: p["title"]):
        info = page["imageinfo"][0]
        title = page["title"].removeprefix("File:").rsplit(".", 1)[0]
        ratio = info["width"] / info["height"]
        if info["mime"] != "image/jpeg" or info["width"] < 700 or not 0.75 <= ratio <= 1.7:
            continue
        if words_of(title) & SKIP_WORDS:
            continue
        meta = info["extmetadata"]
        creator = re.sub(r"<[^>]+>", "", meta.get("Artist", {}).get("value", "unknown"))
        found.append((info["thumburl"], title, creator.strip()[:60], meta.get("LicenseShortName", {}).get("value", "see page"),
                      info["descriptionurl"]))
    return found


def from_pexels(query: str) -> list[tuple]:
    params = urllib.parse.urlencode({"query": query, "per_page": 6, "orientation": "landscape"})
    answer = json.loads(get(f"{PEXELS}?{params}", headers={"Authorization": os.environ["PEXELS_API_KEY"]}))
    return [(p["src"]["large"], p.get("alt") or query, p["photographer"], "Pexels License", p["url"])
            for p in answer.get("photos", [])]


def main() -> int:
    source = from_pexels if os.environ.get("PEXELS_API_KEY") else from_commons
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
        for attempt in [query]:
            if saved == PER_ITEM:
                break
            try:
                results = source(attempt)
            except (urllib.error.URLError, KeyError, ValueError) as e:
                print(f"{title}: search failed ({e})")
                continue
            for url, label, creator, license_name, page in results:
                if saved == PER_ITEM:
                    break
                path = IMAGES / f"{name}-{saved + 1}.jpg"
                try:
                    data = get(url)
                except urllib.error.URLError:
                    continue
                if len(data) < 8000:    # an error placeholder, not a photo
                    continue
                path.write_bytes(data)
                credits[path.name] = (f"| {path.name} | {label.replace('|', ' ')[:60]} | {creator.replace('|', ' ')} "
                                      f"| {license_name} | {page} |")
                saved += 1
                time.sleep(0.4)
            time.sleep(0.8)     # be polite to the servers
        print(f"{title}: {saved} photos", flush=True)
        missing += PER_ITEM - saved

    lines = ["# Photo credits", "", "Sample photos are openly licensed. Each row says who made it and where it is from.", "",
             "| File | Title | Creator | License | Source |", "|---|---|---|---|---|"]
    lines += [credits[key] for key in sorted(credits)]
    credits_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("done" if not missing else f"done, {missing} photos missing: run again to retry")
    return 0


if __name__ == "__main__":
    sys.exit(main())
