from pydantic import BaseModel, Field


class DeviceRegisterRequest(BaseModel):
    device_id: str = Field(min_length=1, max_length=128)
    platform: str = Field(default="android", max_length=32)
    app_version: str | None = Field(default=None, max_length=32)


class DeviceRegisterResponse(BaseModel):
    device_id: str
    status: str
    registered_at_millis: int


class PlayerDto(BaseModel):
    name: str = Field(min_length=1, max_length=50)
    scores: list[str | None] = Field(default_factory=list, max_length=100)


class CreateMatchRequest(BaseModel):
    device_id: str = Field(min_length=1, max_length=128)
    target_score: int = Field(ge=1, le=100000)
    wrong_show_points: int = Field(default=50, ge=0, le=1000)
    date_millis: int | None = None


class UpdateMatchRequest(BaseModel):
    device_id: str = Field(min_length=1, max_length=128)
    target_score: int = Field(ge=1, le=100000)
    wrong_show_points: int = Field(ge=0, le=1000)
    players: list[PlayerDto] = Field(default_factory=list, max_length=10)
    is_finished: bool = False
    winner_name: str | None = Field(default=None, max_length=60)


class FinishMatchRequest(BaseModel):
    device_id: str = Field(min_length=1, max_length=128)
    wrong_show_points: int = Field(ge=0, le=1000)
    players: list[PlayerDto] = Field(default_factory=list, max_length=10)
    winner_name: str | None = Field(default=None, max_length=60)


class MatchResponse(BaseModel):
    id: str
    device_id: str
    game_name: str
    target_score: int
    wrong_show_points: int
    date_millis: int
    players: list[PlayerDto]
    is_finished: bool
    winner_name: str | None = None


class DeleteMatchResponse(BaseModel):
    deleted: bool
    match_id: str


class LeaderboardEntryResponse(BaseModel):
    winner_name: str
    wins: int
