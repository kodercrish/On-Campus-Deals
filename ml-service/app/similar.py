"""Finds the listings most like a given one, by comparing the words of their titles and descriptions."""
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

SAME_CATEGORY_BONUS = 0.15
MIN_SCORE = 0.08


def _text(title: str, description: str) -> str:
    return f"{title}. {title}. {description}"       # the title counts double


def rank_similar(target: dict, candidates: list[dict], limit: int) -> list[tuple[str, float]]:
    """The ids of the closest candidates with their scores (0 to 1), best first."""
    if not candidates:
        return []
    documents = [_text(c["title"], c["description"]) for c in candidates]
    # The word weights come from the listings being compared, so words that every listing uses count for little.
    vectorizer = TfidfVectorizer(stop_words="english", sublinear_tf=True)
    matrix = vectorizer.fit_transform(documents + [_text(target["title"], target["description"])])
    scores = cosine_similarity(matrix[-1], matrix[:-1])[0]

    ranked = []
    for candidate, score in zip(candidates, scores):
        if target.get("category") and candidate["category"] == target["category"]:
            score = score + SAME_CATEGORY_BONUS
        if score >= MIN_SCORE:
            ranked.append((candidate["id"], round(float(min(score, 1.0)), 4)))
    ranked.sort(key=lambda pair: pair[1], reverse=True)
    return ranked[:limit]
