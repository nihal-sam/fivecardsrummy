import time
import uuid
from fastapi import Depends, FastAPI, HTTPException, Query, status
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import desc, func, select
from sqlalchemy.orm import Session, selectinload

from database import Base, engine, get_db
from models import Device, FiveCardMatch, MatchPlayerRow, MatchRoundScore, utc_now
from schemas import (
    CreateMatchRequest,
    DeleteMatchResponse,
    DeviceRegisterRequest,
    DeviceRegisterResponse,
    FinishMatchRequest,
    LeaderboardEntryResponse,
    MatchResponse,
    PlayerDto,
    UpdateMatchRequest,
)

Base.metadata.create_all(bind=engine)

app = FastAPI(
    title="Five Cards Scoreboard API",
    version="1.0.0",
    description="Device-scoped backend API and SQL persistence for 5 Cards matches.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


def _ensure_device(db: Session, device_id: str, platform: str = "android", app_version: str | None = None) -> Device:
    clean_id = device_id.strip()
    if not clean_id:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="device_id must not be blank")
    device = db.get(Device, clean_id)
    now = utc_now()
    if device is None:
        device = Device(
            device_id=clean_id,
            platform=platform.strip() or "android",
            app_version=app_version,
            created_at=now,
            last_seen_at=now,
        )
        db.add(device)
    else:
        device.last_seen_at = now
        if app_version:
            device.app_version = app_version
    return device


def _serialize_match(match: FiveCardMatch) -> MatchResponse:
    player_dtos: list[PlayerDto] = []
    for player in sorted(match.players, key=lambda p: p.player_order):
        scores_by_idx = {r.round_index: r.score_value for r in player.round_scores}
        max_idx = max(scores_by_idx.keys(), default=-1)
        score_list: list[str | None] = []
        for idx in range(max_idx + 1):
            raw = scores_by_idx.get(idx, "")
            score_list.append(raw if raw != "" else None)
        player_dtos.append(PlayerDto(name=player.name, scores=score_list))

    return MatchResponse(
        id=match.id,
        device_id=match.device_id,
        game_name=match.game_name,
        target_score=match.target_score,
        wrong_show_points=match.wrong_show_points,
        date_millis=match.date_millis,
        players=player_dtos,
        is_finished=match.is_finished,
        winner_name=match.winner_name,
    )


def _replace_players(db: Session, match: FiveCardMatch, players: list[PlayerDto]) -> None:
    match.players.clear()
    db.flush()

    for order_idx, p in enumerate(players[:10]):
        clean_name = p.name.strip()[:50] or f"Player {order_idx + 1}"
        player_row = MatchPlayerRow(
            match_id=match.id,
            player_order=order_idx,
            name=clean_name,
        )
        for round_idx, score_val in enumerate(p.scores[:100]):
            clean_score = (score_val or "").strip()[:16]
            player_row.round_scores.append(
                MatchRoundScore(
                    round_index=round_idx,
                    score_value=clean_score,
                )
            )
        match.players.append(player_row)


def _load_owned_match(db: Session, match_id: str, device_id: str) -> FiveCardMatch:
    stmt = (
        select(FiveCardMatch)
        .options(selectinload(FiveCardMatch.players).selectinload(MatchPlayerRow.round_scores))
        .where(FiveCardMatch.id == match_id, FiveCardMatch.device_id == device_id.strip())
    )
    match = db.scalar(stmt)
    if match is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="5 Cards match not found")
    return match


@app.get("/health")
def health_check():
    return {"status": "ok"}


@app.post("/api/v1/devices/register", response_model=DeviceRegisterResponse)
def register_device(payload: DeviceRegisterRequest, db: Session = Depends(get_db)):
    device = _ensure_device(
        db=db,
        device_id=payload.device_id,
        platform=payload.platform,
        app_version=payload.app_version,
    )
    db.commit()
    return DeviceRegisterResponse(
        device_id=device.device_id,
        status="connected",
        registered_at_millis=int(time.time() * 1000),
    )


@app.get("/api/v1/five-cards/matches", response_model=list[MatchResponse])
def list_matches(
    device_id: str = Query(min_length=1, max_length=128),
    db: Session = Depends(get_db),
):
    clean_device = device_id.strip()
    _ensure_device(db, clean_device)
    db.commit()

    stmt = (
        select(FiveCardMatch)
        .options(selectinload(FiveCardMatch.players).selectinload(MatchPlayerRow.round_scores))
        .where(FiveCardMatch.device_id == clean_device)
        .order_by(desc(FiveCardMatch.date_millis))
    )
    matches = db.scalars(stmt).all()
    return [_serialize_match(m) for m in matches]


@app.post("/api/v1/five-cards/matches", response_model=MatchResponse, status_code=status.HTTP_201_CREATED)
def create_match(payload: CreateMatchRequest, db: Session = Depends(get_db)):
    clean_device = payload.device_id.strip()
    _ensure_device(db, clean_device)

    now = utc_now()
    date_millis = payload.date_millis or int(time.time() * 1000)
    match = FiveCardMatch(
        id=str(uuid.uuid4()),
        device_id=clean_device,
        game_name="5 CARDS",
        target_score=payload.target_score,
        wrong_show_points=payload.wrong_show_points,
        date_millis=date_millis,
        is_finished=False,
        winner_name=None,
        created_at=now,
        updated_at=now,
    )
    db.add(match)
    db.commit()
    db.refresh(match)
    return _serialize_match(match)


@app.get("/api/v1/five-cards/matches/{match_id}", response_model=MatchResponse)
def get_match(
    match_id: str,
    device_id: str = Query(min_length=1, max_length=128),
    db: Session = Depends(get_db),
):
    match = _load_owned_match(db, match_id, device_id)
    return _serialize_match(match)


@app.put("/api/v1/five-cards/matches/{match_id}", response_model=MatchResponse)
def update_match(
    match_id: str,
    payload: UpdateMatchRequest,
    db: Session = Depends(get_db),
):
    match = _load_owned_match(db, match_id, payload.device_id)
    match.target_score = payload.target_score
    match.wrong_show_points = payload.wrong_show_points
    match.is_finished = payload.is_finished
    match.winner_name = payload.winner_name.strip()[:60] if payload.winner_name else None
    match.updated_at = utc_now()
    _replace_players(db, match, payload.players)
    db.commit()
    return _serialize_match(_load_owned_match(db, match_id, payload.device_id))


@app.post("/api/v1/five-cards/matches/{match_id}/finish", response_model=MatchResponse)
def finish_match(
    match_id: str,
    payload: FinishMatchRequest,
    db: Session = Depends(get_db),
):
    match = _load_owned_match(db, match_id, payload.device_id)
    match.wrong_show_points = payload.wrong_show_points
    match.is_finished = True
    clean_winner = payload.winner_name.strip()[:60] if payload.winner_name else "No Winner"
    match.winner_name = clean_winner or "No Winner"
    match.updated_at = utc_now()
    _replace_players(db, match, payload.players)
    db.commit()
    return _serialize_match(_load_owned_match(db, match_id, payload.device_id))


@app.delete("/api/v1/five-cards/matches/{match_id}", response_model=DeleteMatchResponse)
def delete_match(
    match_id: str,
    device_id: str = Query(min_length=1, max_length=128),
    db: Session = Depends(get_db),
):
    match = _load_owned_match(db, match_id, device_id)
    db.delete(match)
    db.commit()
    return DeleteMatchResponse(deleted=True, match_id=match_id)


@app.get("/api/v1/five-cards/leaderboard", response_model=list[LeaderboardEntryResponse])
def get_leaderboard(
    device_id: str = Query(min_length=1, max_length=128),
    limit: int = Query(default=5, ge=1, le=20),
    db: Session = Depends(get_db),
):
    clean_device = device_id.strip()
    stmt = (
        select(
            FiveCardMatch.winner_name,
            func.count(FiveCardMatch.id).label("wins"),
        )
        .where(
            FiveCardMatch.device_id == clean_device,
            FiveCardMatch.is_finished.is_(True),
            FiveCardMatch.winner_name.is_not(None),
            FiveCardMatch.winner_name != "",
            func.lower(FiveCardMatch.winner_name) != "no winner",
        )
        .group_by(FiveCardMatch.winner_name)
        .order_by(desc("wins"), FiveCardMatch.winner_name)
        .limit(limit)
    )
    rows = db.execute(stmt).all()
    return [LeaderboardEntryResponse(winner_name=row[0], wins=int(row[1])) for row in rows]
