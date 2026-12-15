"""Adds photos to sample listings that have none, without touching anything else.

    python scripts/seed/add_missing_photos.py

Handy after new photos were added to scripts/seed/images: the listings, sales and chats stay as they are.
"""
import sys

from catalog import ITEMS, USERS
from seed import Refused, Student, photos_of, upload_photo

TITLES = sorted((title for title, *_ in ITEMS), key=len, reverse=True)


def item_of(listing_title: str) -> str | None:
    """The catalog item a sample listing was made from ("Cycle pump - with bill" -> "Cycle pump")."""
    return next((t for t in TITLES if listing_title.startswith(t)), None)


def main() -> int:
    added = 0
    for name in USERS:
        student = Student(name)
        student.sign_in()
        for card in student.call("GET", "/api/listings/mine"):
            item = item_of(card["title"])
            if card["thumbnailUrl"] or not item:
                continue
            for path in photos_of(item)[:2]:
                try:
                    upload_photo(student, card["id"], path)
                    added += 1
                except Refused as e:
                    print(f"  photo failed for '{card['title']}': {e}")
    print(f"added {added} photos")
    return 0


if __name__ == "__main__":
    sys.exit(main())
