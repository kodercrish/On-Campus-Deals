"""How a listing is turned into the text the models read.

Training and serving both use these two functions, so they can never disagree.
"""


def price_text(title: str, description: str, category: str, condition: str) -> str:
    """Category and condition go in as words, next to the title and description."""
    return f"cat_{category.lower()} cond_{condition.lower()} {title} {description}"


def moderation_text(title: str, description: str) -> str:
    return f"{title}. {description}"


def category_text(title: str, description: str) -> str:
    """The title says most about what an item is, so it goes in twice."""
    return f"{title}. {title}. {description}"
