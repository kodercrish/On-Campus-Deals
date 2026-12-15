"""Fills a running local stack with sample data: 14 students, about 150 listings with photos, some sold, and chats.

    python scripts/seed/seed.py            # skips if the marketplace already has listings
    python scripts/seed/seed.py --reset    # first removes the listings of the sample students, then seeds again

Everything goes through the gateway like the browser would. Needs the whole stack up with password sign-in (the
default; accounts are created the first time, see SEED_PASSWORD in catalog.py), and photos in scripts/seed/images (python scripts/seed/fetch_images.py).
Listings are checked by the ML moderation like any other, and the number that were refused is printed.
Only needs Python, no packages.
"""
import argparse
import http.cookiejar
import json
import os
import random
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

from catalog import CLOSING_LINES, CONDITION_LINES, ITEMS, SEED_PASSWORD, USERS

GATEWAY = os.environ.get("GATEWAY", "http://localhost:8080")
PASSWORD = os.environ.get("SEED_PASSWORD", SEED_PASSWORD)
IMAGES = Path(__file__).parent / "images"
CONDITION_FACTOR = {"NEW": 1.0, "LIKE_NEW": 0.75, "USED": 0.5}
TITLE_ENDINGS = [" - like new", " (negotiable)", " - good condition", " - hostel pickup", " - with bill", " - works perfectly"]


class Student:
    """One signed-in student: a cookie jar and a few helpers around it."""

    def __init__(self, name: str):
        self.name = name
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def call(self, method: str, path: str, body=None):
        data = json.dumps(body).encode() if body is not None else None
        request = urllib.request.Request(GATEWAY + path, data=data, method=method,
                                         headers={"Content-Type": "application/json"} if data else {})
        try:
            with self.opener.open(request, timeout=60) as response:
                raw = response.read()
        except urllib.error.HTTPError as e:
            detail = e.read().decode(errors="replace")
            raise Refused(e.code, detail) from None
        return json.loads(raw) if raw else None

    def sign_in(self) -> None:
        """Signs in with the sample password, creating the account the first time. The cookie lands in the jar."""
        email = f"{self.name}@campus.dev"
        try:
            self.call("POST", "/api/auth/signin", {"email": email, "password": PASSWORD})
        except Refused as e:
            if e.status != 401:
                raise
            self.call("POST", "/api/auth/register", {"name": self.name.capitalize(), "email": email, "password": PASSWORD})
        self.call("GET", "/api/auth/me")


class Refused(Exception):
    def __init__(self, status: int, detail: str):
        super().__init__(f"{status} {detail[:160]}")
        self.status = status
        self.detail = detail


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")


def round_price(value: float) -> int:
    step = 5 if value < 100 else 10
    return int(max(step, round(value / step) * step))


def make_price(rng: random.Random, new_price: int, condition: str) -> int:
    """What it should sell for, with some noise. A few are bargains and a few are optimistic."""
    price = new_price * CONDITION_FACTOR[condition] * rng.lognormvariate(0, 0.13)
    roll = rng.random()
    if roll < 0.14:
        price *= rng.uniform(0.55, 0.72)
    elif roll > 0.92:
        price *= rng.uniform(1.4, 1.75)
    return round_price(price)


CONTENT_TYPES = {".jpg": "image/jpeg", ".png": "image/png", ".webp": "image/webp"}


def photos_of(title: str) -> list[Path]:
    return sorted(p for p in IMAGES.glob(f"{slug(title)}-*.*") if p.suffix in CONTENT_TYPES)


def upload_photo(seller: Student, listing_id: str, path: Path) -> None:
    data = path.read_bytes()
    content_type = CONTENT_TYPES[path.suffix]
    permit = seller.call("POST", f"/api/listings/{listing_id}/media",
                         {"type": "IMAGE", "contentType": content_type, "sizeBytes": len(data)})
    put = urllib.request.Request(permit["uploadUrl"], data=data, method=permit.get("method", "PUT"),
                                 headers={"Content-Type": content_type})
    urllib.request.urlopen(put, timeout=60).read()
    seller.call("POST", f"/api/listings/{listing_id}/media/{permit['mediaId']}/confirm")


# ---- chats ----

CONVERSATIONS = [
    [("b", "Hi! Is the {item} still available?"), ("s", "Yes it is. When would you like to see it?"),
     ("b", "Could I come by tomorrow evening? Would you take {offer}?"),
     ("s", "I can do {counter}. You can check it before paying."), ("b", "Deal. Main gate at 6?"),
     ("s", "Works for me, see you there 👍")],
    [("b", "Hello, is this still for sale?"), ("s", "Yes, still with me."),
     ("b", "Can you send a couple more photos?"), ("s", "Sure, I will add them to the listing tonight."),
     ("b", "Great, I will message again tomorrow.")],
    [("b", "Hi, what is the lowest you can do for the {item}?"), ("s", "{counter} is the best I can do, sorry."),
     ("b", "Okay, that works. Can we meet near the library?"), ("s", "Yes, I am there most afternoons.")],
    [("b", "Is the {item} in good working condition?"),
     ("s", "Yes, works perfectly. I am selling because I am graduating."),
     ("b", "Nice. Can I pick it up on Saturday?"), ("s", "Saturday morning is fine."),
     ("b", "Perfect, thank you!"), ("s", "No problem.")],
    [("b", "Hey, I am interested in the {item}."), ("s", "Hi! Happy to help, any questions?"),
     ("b", "Where in the hostel are you? I am in block C."), ("s", "Block B, so very close. Come around 7?"),
     ("b", "Sounds good 👍")],
]


def fill(template: str, item: str, price: int) -> str:
    return template.format(item=item, offer=f"₹{round_price(price * 0.85)}", counter=f"₹{round_price(price * 0.92)}")


def converse(rng: random.Random, buyer: Student, seller: Student, listing: dict) -> bool:
    try:
        chat = buyer.call("POST", "/api/chats", {"listingId": listing["id"]})
        for who, template in rng.choice(CONVERSATIONS):
            speaker = buyer if who == "b" else seller
            speaker.call("POST", f"/api/chats/{chat['id']}/messages",
                         {"text": fill(template, listing["title"].split(" - ")[0], int(listing["price"]))})
        return True
    except Refused as e:
        print(f"  chat on '{listing['title']}' failed: {e}")
        return False


# ---- main ----

def reset(students: dict[str, Student]) -> None:
    removed = 0
    for student in students.values():
        for card in student.call("GET", "/api/listings/mine"):
            student.call("DELETE", f"/api/listings/{card['id']}")
            removed += 1
    print(f"removed {removed} listings of the sample students")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--reset", action="store_true", help="remove the sample students' listings first")
    parser.add_argument("--seed", type=int, default=7, help="same seed, same data")
    args = parser.parse_args()
    rng = random.Random(args.seed)

    students = {name: Student(name) for name in USERS}
    try:
        for student in students.values():
            student.sign_in()
    except (urllib.error.URLError, Refused) as e:
        print(f"Could not sign in through {GATEWAY}: {e}\nIs the stack running? Start it with scripts/start.cmd", file=sys.stderr)
        return 1
    print(f"signed in as {len(students)} students")

    if args.reset:
        reset(students)
    existing = students["asha"].call("GET", "/api/listings?size=1")["totalItems"]
    if existing >= 40:
        print(f"the marketplace already has {existing} listings; use --reset to start over")
        return 0

    created: list[tuple[Student, dict]] = []
    refused = 0
    with_photos = 0
    for title, category, new_price, _query, blurb in ITEMS:
        photos = photos_of(title)
        sellers = rng.sample(USERS, 2 if rng.random() < 0.65 else 1)
        for copy, name in enumerate(sellers):
            condition = rng.choices(list(CONDITION_FACTOR), weights=[15, 30, 55])[0]
            price = make_price(rng, new_price, condition)
            shown = title + (rng.choice(TITLE_ENDINGS) if rng.random() < 0.35 else "")
            description = " ".join([blurb, rng.choice(CONDITION_LINES[condition]), rng.choice(CLOSING_LINES)])
            seller = students[name]
            try:
                listing = seller.call("POST", "/api/listings", {
                    "title": shown, "description": description, "price": price, "category": category,
                    "condition": condition})
            except Refused as e:
                refused += 1
                print(f"  refused '{shown}': {e}")
                continue
            chosen = photos[copy % len(photos):] + photos[:copy % len(photos)] if photos else []
            for path in chosen[: rng.choice([1, 2, 2])]:
                try:
                    upload_photo(seller, listing["id"], path)
                except (Refused, urllib.error.URLError) as e:
                    print(f"  photo failed for '{shown}': {e}")
            with_photos += bool(chosen)
            created.append((seller, listing))
        if len(created) % 25 < len(sellers):
            print(f"  {len(created)} listings so far", flush=True)

    # some of them have sold already
    sold = 0
    for seller, listing in rng.sample(created, k=len(created) // 9):
        seller.call("POST", f"/api/listings/{listing['id']}/sold")
        listing["sold"] = True
        sold += 1

    # chats: the three main test users are in plenty of them, and then some between others
    open_listings = [(s, l) for s, l in created if not l.get("sold")]
    chats = 0
    for name in ("asha", "ben", "carol"):
        me = students[name]
        theirs = [(s, l) for s, l in open_listings if s is not me]
        mine = [(s, l) for s, l in open_listings if s is me]
        for seller, listing in rng.sample(theirs, 5):
            chats += converse(rng, me, seller, listing)
        for seller, listing in rng.sample(mine, min(3, len(mine))):
            buyer = rng.choice([s for s in students.values() if s is not seller])
            chats += converse(rng, buyer, seller, listing)
    for seller, listing in rng.sample(open_listings, 12):
        buyer = rng.choice([s for s in students.values() if s is not seller])
        chats += converse(rng, buyer, seller, listing)

    print(f"done: {len(created)} listings ({with_photos} with photos, {sold} sold, {refused} refused by moderation) "
          f"and {chats} chats.")
    print(f"Sign in at {GATEWAY} as asha@campus.dev, ben@campus.dev, carol@campus.dev or any of: "
          + ", ".join(f"{u}@campus.dev" for u in USERS[3:]) + ". Password: SEED_PASSWORD in catalog.py")
    return 0


if __name__ == "__main__":
    sys.exit(main())
