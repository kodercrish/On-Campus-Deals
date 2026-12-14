from app.features import moderation_text, price_text
from training.data import CATALOG, CATEGORY_BASE, CONDITION_FACTOR, make_listings, make_moderation_examples


def test_the_same_seed_gives_the_same_listings():
    assert make_listings(50, seed=1) == make_listings(50, seed=1)
    assert make_listings(50, seed=1) != make_listings(50, seed=2)


def test_listings_cover_every_category_and_condition():
    listings = make_listings(2000)

    assert {listing.category for listing in listings} == set(CATALOG)
    assert {listing.condition for listing in listings} == set(CONDITION_FACTOR)


def test_prices_are_positive_whole_numbers_and_follow_condition():
    listings = make_listings(4000)

    assert all(listing.price > 0 and listing.price == int(listing.price) for listing in listings)

    def average(condition):
        prices = [x.price / CATEGORY_BASE[x.category] for x in listings if x.condition == condition]
        return sum(prices) / len(prices)

    assert average("NEW") > average("LIKE_NEW") > average("USED")


def test_a_laptop_costs_more_than_a_notebook_pack():
    listings = make_listings(6000)

    def average(title_part):
        prices = [x.price for x in listings if title_part in x.title]
        return sum(prices) / len(prices)

    assert average("Laptop") > 10 * average("Notebook pack")


def test_listing_text_has_category_and_condition_as_words():
    listing = make_listings(1)[0]

    assert listing.text == price_text(listing.title, listing.description, listing.category, listing.condition)
    assert f"cat_{listing.category.lower()}" in listing.text
    assert f"cond_{listing.condition.lower()}" in listing.text


def test_moderation_examples_are_mostly_fine_and_deterministic():
    texts, labels = make_moderation_examples(4000, seed=3)

    assert len(texts) == len(labels) == 4000
    assert 0.10 < sum(labels) / len(labels) < 0.20
    assert (texts, labels) == make_moderation_examples(4000, seed=3)


def test_violations_look_different_from_normal_listings():
    texts, labels = make_moderation_examples(3000)
    bad = " ".join(text for text, label in zip(texts, labels) if label == 1).lower()
    good = " ".join(text for text, label in zip(texts, labels) if label == 0).lower()

    assert "advance" in bad and "telegram" in bad
    assert "telegram" not in good
    assert moderation_text("a", "b") == "a. b"
