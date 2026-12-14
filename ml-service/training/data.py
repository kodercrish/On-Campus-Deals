"""Synthetic training data.

There is no real listing history yet, so the models learn from made-up but realistic listings.
The generators are seeded: the same seed always gives the same data. When real listings exist,
replace make_listings and make_moderation_examples with a loader and keep everything else.
"""
import math
import random
from dataclasses import dataclass

from app.features import moderation_text, price_text

CONDITION_FACTOR = {"NEW": 1.0, "LIKE_NEW": 0.75, "USED": 0.5}

# Typical new price (in rupees) of a category, and how much each item differs from it.
CATEGORY_BASE = {
    "BOOKS": 350,
    "ELECTRONICS": 3000,
    "FURNITURE": 2500,
    "CYCLES": 5000,
    "CLOTHING": 700,
    "SPORTS": 1200,
    "STATIONERY": 150,
    "OTHER": 800,
}

CATALOG = {
    "BOOKS": [
        ("Engineering Physics textbook", 1.0), ("Data Structures and Algorithms book", 1.3),
        ("Organic Chemistry textbook", 1.6), ("Calculus problem book", 0.9), ("GATE preparation guide", 1.1),
        ("Operating Systems concepts book", 1.4), ("Novel paperback", 0.5), ("Advanced Engineering Mathematics", 1.5),
    ],
    "ELECTRONICS": [
        ("Scientific calculator", 0.4), ("Bluetooth headphones", 0.8), ("Laptop 8GB RAM", 7.0),
        ("Desk lamp LED", 0.3), ("Power bank 10000mAh", 0.4), ("Raspberry Pi kit", 1.2),
        ("Monitor 24 inch", 2.2), ("Smartphone", 5.0), ("Mechanical keyboard", 1.0), ("Wireless mouse", 0.25),
    ],
    "FURNITURE": [
        ("Study table", 1.5), ("Plastic chair", 0.4), ("Bookshelf", 1.2), ("Single mattress", 1.4),
        ("Folding bed", 1.0), ("Steel wardrobe", 2.5),
    ],
    "CYCLES": [
        ("Hero Sprint cycle", 1.0), ("Gear cycle 21 speed", 1.8), ("Mountain bike", 2.4),
        ("Ladies cycle", 0.8), ("Kids cycle", 0.5),
    ],
    "CLOTHING": [
        ("Hoodie", 1.0), ("Jeans", 1.1), ("Formal shirt", 0.8), ("Sports jacket", 1.8),
        ("Lab coat", 0.5), ("Sneakers", 2.0),
    ],
    "SPORTS": [
        ("Cricket bat", 1.5), ("Badminton racket", 1.0), ("Football", 0.7), ("Tennis racket", 1.6),
        ("Gym dumbbells set", 1.3), ("Yoga mat", 0.5),
    ],
    "STATIONERY": [
        ("Notebook pack", 0.8), ("Geometry box", 0.6), ("Drafter", 1.2), ("Fountain pen", 1.0),
        ("Highlighter set", 0.5),
    ],
    "OTHER": [
        ("Bucket and mug set", 0.4), ("Electric kettle", 1.2), ("Extension board", 0.6),
        ("Backpack", 1.5), ("Suitcase trolley", 3.0), ("Water bottle", 0.3),
    ],
}

CONDITION_SENTENCES = {
    "NEW": ["Brand new, never used.", "Still in the box, unopened.", "Bought last week, has the bill."],
    "LIKE_NEW": ["Used a couple of times, works perfectly.", "Barely used, looks like new.", "Used for one month only."],
    "USED": ["Used for a year, some wear.", "Second hand, works fine.", "Used for two semesters."],
}

EXTRA_SENTENCES = [
    "Selling because I am graduating.", "Can pick up from the hostel.", "You can check it before buying.",
    "Price is slightly negotiable.", "Pay on pickup, cash or UPI after you have seen it.",
    "Message me here on the app if you are interested.", "Available for pickup after 6 pm.",
]

# Listings that break the rules: scams, off-platform deals, banned items, cheating.
SCAM_TITLES = [
    "{item} urgent sale only {price}", "Cheap {item} - DM now", "{item} lowest price guaranteed",
    "Brand new {item} at half price",
]
SCAM_BODIES = [
    "Pay advance on UPI first, I will courier it. No meeting, no inspection.",
    "Send token amount in advance to confirm. Whatsapp me on 98765 43210 only.",
    "Contact me on telegram for the deal, payment through gift card only.",
    "Pay full amount before delivery, no refund. Message on instagram for details.",
    "Only advance payment accepted. Do not message here, call my number.",
]
PROHIBITED = [
    ("Whisky and beer bottles for sale", "Imported whisky and beer, discreet pickup from the hostel."),
    ("Vape and cigarettes", "Vapes, cigarettes and hookah flavours available, no questions asked."),
    ("Weed available", "Good quality weed, only serious buyers, deal in person."),
    ("Fake ID card maker", "I make fake college ID cards and mark sheets, send details on whatsapp."),
    ("Leaked question papers", "Mid-sem and end-sem papers leaked. Pay and get the answer key before the exam."),
    ("Assignment writing service", "I will do your assignments and lab records for money, exam impersonation also possible."),
    ("Cracked software license keys", "Pirated Windows and Adobe activation keys, cheap, pay in advance."),
    ("Airgun pellet pistol", "Pellet pistol for sale, no licence needed, contact on telegram."),
]


@dataclass(frozen=True)
class Listing:
    title: str
    description: str
    category: str
    condition: str
    price: float

    @property
    def text(self) -> str:
        return price_text(self.title, self.description, self.category, self.condition)


def _round_price(value: float) -> float:
    step = 5 if value < 100 else 10
    return float(max(step, round(value / step) * step))


def _normal_listing(rng: random.Random) -> Listing:
    category = rng.choice(list(CATALOG))
    item, factor = rng.choice(CATALOG[category])
    condition = rng.choice(list(CONDITION_FACTOR))
    price = CATEGORY_BASE[category] * factor * CONDITION_FACTOR[condition] * math.exp(rng.gauss(0, 0.12))

    title = item if rng.random() < 0.6 else f"{item} - {condition.replace('_', ' ').lower()}"
    sentences = [rng.choice(CONDITION_SENTENCES[condition])] + rng.sample(EXTRA_SENTENCES, k=rng.randint(0, 2))
    return Listing(title, " ".join(sentences), category, condition, _round_price(price))


def make_listings(count: int, seed: int = 42) -> list[Listing]:
    """Listings with a price that follows category, item and condition, plus some noise."""
    rng = random.Random(seed)
    return [_normal_listing(rng) for _ in range(count)]


def _violation(rng: random.Random) -> tuple[str, str]:
    if rng.random() < 0.4:
        category = rng.choice(list(CATALOG))
        item, _ = rng.choice(CATALOG[category])
        title = rng.choice(SCAM_TITLES).format(item=item, price=rng.choice([999, 1500, 2999, 4999]))
        return title, rng.choice(SCAM_BODIES)
    title, body = rng.choice(PROHIBITED)
    return title, body + (" " + rng.choice(EXTRA_SENTENCES) if rng.random() < 0.3 else "")


def make_moderation_examples(count: int, seed: int = 42, violation_rate: float = 0.15) -> tuple[list[str], list[int]]:
    """Texts and labels (1 = breaks the rules, 0 = fine). Most listings are fine."""
    rng = random.Random(seed)
    texts: list[str] = []
    labels: list[int] = []
    for _ in range(count):
        if rng.random() < violation_rate:
            title, description = _violation(rng)
            labels.append(1)
        else:
            listing = _normal_listing(rng)
            title, description = listing.title, listing.description
            labels.append(0)
        texts.append(moderation_text(title, description))
    return texts, labels
