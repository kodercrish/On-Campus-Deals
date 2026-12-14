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
