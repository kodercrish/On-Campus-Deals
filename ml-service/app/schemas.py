from typing import Literal

from pydantic import BaseModel, Field

Category = Literal["BOOKS", "ELECTRONICS", "FURNITURE", "CYCLES", "CLOTHING", "SPORTS", "STATIONERY", "OTHER"]
Condition = Literal["NEW", "LIKE_NEW", "USED"]


class PriceRequest(BaseModel):
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)
    category: Category
    condition: Condition


class PriceResponse(BaseModel):
    suggested_price: float
    low: float
    high: float
    model_version: str


class ModerationRequest(BaseModel):
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)


class ModerationResponse(BaseModel):
    flagged: bool
    score: float
    model_version: str


class CategoryRequest(BaseModel):
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)


class CategoryGuess(BaseModel):
    category: Category
    confidence: float


class CategoryResponse(BaseModel):
    category: Category
    confidence: float
    alternatives: list[CategoryGuess]
    model_version: str


class DealItem(BaseModel):
    id: str = Field(min_length=1, max_length=64)
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)
    category: Category
    condition: Condition
    price: float = Field(gt=0)


class DealsRequest(BaseModel):
    items: list[DealItem] = Field(max_length=100)


DealRating = Literal["GREAT", "FAIR", "HIGH"]


class Deal(BaseModel):
    id: str
    rating: DealRating
    fair_price: float
    ratio: float           # asking price divided by the fair price


class DealsResponse(BaseModel):
    deals: list[Deal]
    model_version: str


class SimilarTarget(BaseModel):
    """A listing, or just what someone searched for: then there is no description and maybe no category."""
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)
    category: Category | None = None


class SimilarCandidate(BaseModel):
    id: str = Field(min_length=1, max_length=64)
    title: str = Field(min_length=1, max_length=120)
    description: str = Field(default="", max_length=4000)
    category: Category


class SimilarRequest(BaseModel):
    target: SimilarTarget
    candidates: list[SimilarCandidate] = Field(max_length=500)
    limit: int = Field(default=6, ge=1, le=20)


class SimilarMatch(BaseModel):
    id: str
    score: float


class SimilarResponse(BaseModel):
    matches: list[SimilarMatch]
