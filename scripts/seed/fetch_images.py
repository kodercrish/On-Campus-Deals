"""Downloads photos of the items in catalog.py.

    python scripts/seed/fetch_images.py

Two sources, both free and without an account:
- product shots from the DummyJSON test catalog, for the items it has (laptops, phones, cricket bats...);
- photos from Openverse (openly licensed) for the rest, keeping only ones whose title or tags name the item.

Photos go to scripts/seed/images/<slug>-1.<ext> and -2.<ext>, and where each one came from is written to
images/CREDITS.md. Items that already have a photo are skipped, so it can be re-run. A photo that turns
out wrong can be deleted and its source URL added to images/REJECTED.txt, so it is not fetched again.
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
PER_ITEM = 2
HEADERS = {"User-Agent": "oncampus-deals-seed/1.0 (student project)"}
OPENVERSE = "https://api.openverse.org/v1/images/"
DUMMYJSON = "https://dummyjson.com/products?limit=0&select=title,images"

# Items that have a matching product in the DummyJSON catalog: our title -> its product titles.
PRODUCTS = {
    "Laptop 8GB RAM": ["Lenovo Yoga 920", "New DELL XPS 13 9300 Laptop"],
    "Smartphone": ["Samsung Galaxy S10", "Realme X"],
    "Tablet 10 inch": ["Samsung Galaxy Tab S8 Plus Grey", "Samsung Galaxy Tab White"],
    "Bluetooth headphones": ["Apple AirPods Max Silver"],
    "Earphones with mic": ["Beats Flex Wireless Earphones"],
    "Power bank 10000mAh": ["Apple MagSafe Battery Pack"],
    "Desk lamp LED": ["Table Lamp"],
    "Office chair": ["Knoll Saarinen Executive Conference Chair"],
    "Cricket bat": ["Cricket Bat"],
    "Football": ["Football"],
    "Basketball": ["Basketball"],
    "Tennis racket": ["Tennis Racket"],
    "Shuttlecock tube": ["Feather Shuttlecock"],
    "Formal shirt": ["Men Check Shirt", "Blue & Black Check Shirt"],
    "T-shirt combo pack": ["Gigabyte Aorus Men Tshirt"],
    "Sneakers": ["Puma Future Rider Trainers", "Sports Sneakers Off White & Red"],
    "Lunch box": ["Lunch Box"],
    "Induction cooktop": ["Electric Stove"],
    "Backpack": ["White Faux Leather Backpack"],
}

# A photo of people, a place or an event is not a photo of the thing being sold.
SKIP_WORDS = {"people", "portrait", "woman", "women", "man", "men", "group", "crowd", "ceremony", "conference",
              "wedding", "girl", "boy", "team", "audience", "party", "protest", "meeting", "map", "street",
              "festival", "museum", "statue", "race", "racing", "parade", "landscape", "mountain", "beach"}
GENERIC_WORDS = {"computer", "set", "pack", "box", "tools", "game", "pens"}


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")


def get(url: str, retries: int = 4) -> bytes:
    for attempt in range(retries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=40) as response:
                return response.read()
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503) and attempt < retries - 1:
                time.sleep(10 * (attempt + 1))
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
    """Does the photo say it is of the thing searched for? The item's main word must be in its title or tags."""
    found = words_of(result.get("title") or "")
    for tag in result.get("tags") or []:
        found |= words_of(tag.get("name") or "")
    stems = {w.rstrip("s") for w in found}
    key = [w for w in query.lower().split() if w not in GENERIC_WORDS] or query.lower().split()
    if key[-1].rstrip("s") not in stems:
        return False
    return not (found & SKIP_WORDS)


def from_dummyjson(catalog: dict, title: str) -> list[tuple]:
    photos = []
    for product in PRODUCTS.get(title, []):
        for url in catalog.get(product, []):
            photos.append((url, product, "DummyJSON", "test data", "https://dummyjson.com/docs/products"))
    return photos


def from_openverse(query: str) -> list[tuple]:
    params = urllib.parse.urlencode({"q": query, "page_size": 20, "category": "photograph", "mature": "false"})
    found = json.loads(get(f"{OPENVERSE}?{params}"))["results"]
    photos = []
    for r in found:
        ratio = (r.get("width") or 1) / (r.get("height") or 1)
        if (r.get("width") or 0) < 500 or not 0.7 <= ratio <= 1.7 or not about(r, query):
            continue
        license_name = f"{r['license'].upper()} {r.get('license_version') or ''}".strip()
        photos.append((r["thumbnail"], (r.get("title") or "untitled")[:60], (r.get("creator") or "unknown")[:60],
                       license_name, r["foreign_landing_url"]))
    return photos


def extension(url: str, data: bytes) -> str:
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        return "webp"
    if data[:8] == b"\x89PNG\r\n\x1a\n":
        return "png"
    return "jpg"


def main() -> int:
    IMAGES.mkdir(exist_ok=True)
    credits_file, rejected_file = IMAGES / "CREDITS.md", IMAGES / "REJECTED.txt"
    rejected = set(rejected_file.read_text(encoding="utf-8").split()) if rejected_file.exists() else set()
    credits = {}
    if credits_file.exists():
        for line in credits_file.read_text(encoding="utf-8").splitlines():
            if line.startswith("| ") and not line.startswith("| File"):
                credits[line.split("|")[1].strip()] = line

    catalog = {p["title"]: p["images"] for p in json.loads(get(DUMMYJSON))["products"]}
    missing = 0
    for title, _category, _price, query, _blurb in ITEMS:
        name = slug(title)
        if list(IMAGES.glob(f"{name}-*.*")):
            continue
        candidates = from_dummyjson(catalog, title)
        if len(candidates) < PER_ITEM:
            try:
                candidates += from_openverse(query)
                time.sleep(1.5)     # the anonymous limit is about one search a second
            except urllib.error.URLError as e:
                print(f"{title}: search failed ({e})")
        saved = 0
        for url, label, creator, license_name, page in candidates:
            if saved == PER_ITEM:
                break
            if url in rejected:
                continue
            try:
                data = get(url)
            except urllib.error.URLError:
                continue
            if len(data) < 6000:     # an error placeholder, not a photo
                continue
            path = IMAGES / f"{name}-{saved + 1}.{extension(url, data)}"
            path.write_bytes(data)
            credits[path.name] = f"| {path.name} | {label.replace('|', ' ')} | {creator.replace('|', ' ')} | {license_name} | {page} | {url} |"
            saved += 1
        print(f"{title}: {saved} photos", flush=True)
        missing += PER_ITEM - saved

    lines = ["# Photo credits", "", "Sample photos for local testing. Each row says where it came from.", "",
             "| File | Title | Creator | License | Page | Image |", "|---|---|---|---|---|---|"]
    lines += [credits[key] for key in sorted(credits)]
    credits_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("done" if not missing else f"done, {missing} photos missing: run again to retry")
    return 0


if __name__ == "__main__":
    sys.exit(main())
