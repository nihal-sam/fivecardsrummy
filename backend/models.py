from datetime import datetime, timezone
from sqlalchemy import BigInteger, Boolean, DateTime, ForeignKey, Integer, String, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column, relationship

from database import Base


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


class Device(Base):
    __tablename__ = "devices"

    device_id: Mapped[str] = mapped_column(String(128), primary_key=True)
    platform: Mapped[str] = mapped_column(String(32), nullable=False, default="android")
    app_version: Mapped[str | None] = mapped_column(String(32), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utc_now)
    last_seen_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utc_now, onupdate=utc_now)

    matches: Mapped[list["FiveCardMatch"]] = relationship(
        back_populates="device",
        cascade="all, delete-orphan",
    )


class FiveCardMatch(Base):
    __tablename__ = "five_card_matches"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    device_id: Mapped[str] = mapped_column(
        String(128),
        ForeignKey("devices.device_id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    game_name: Mapped[str] = mapped_column(String(32), nullable=False, default="5 CARDS")
    target_score: Mapped[int] = mapped_column(Integer, nullable=False)
    wrong_show_points: Mapped[int] = mapped_column(Integer, nullable=False, default=50)
    date_millis: Mapped[int] = mapped_column(BigInteger, nullable=False)
    is_finished: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    winner_name: Mapped[str | None] = mapped_column(String(60), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False, default=utc_now, onupdate=utc_now)

    device: Mapped["Device"] = relationship(back_populates="matches")
    players: Mapped[list["MatchPlayerRow"]] = relationship(
        back_populates="match",
        cascade="all, delete-orphan",
        order_by="MatchPlayerRow.player_order",
    )


class MatchPlayerRow(Base):
    __tablename__ = "match_players"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    match_id: Mapped[str] = mapped_column(
        String(64),
        ForeignKey("five_card_matches.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    player_order: Mapped[int] = mapped_column(Integer, nullable=False)
    name: Mapped[str] = mapped_column(String(50), nullable=False)

    match: Mapped["FiveCardMatch"] = relationship(back_populates="players")
    round_scores: Mapped[list["MatchRoundScore"]] = relationship(
        back_populates="player",
        cascade="all, delete-orphan",
        order_by="MatchRoundScore.round_index",
    )


class MatchRoundScore(Base):
    __tablename__ = "match_round_scores"
    __table_args__ = (
        UniqueConstraint("player_id", "round_index", name="uq_player_round"),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    player_id: Mapped[int] = mapped_column(
        Integer,
        ForeignKey("match_players.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    round_index: Mapped[int] = mapped_column(Integer, nullable=False)
    score_value: Mapped[str] = mapped_column(String(16), nullable=False, default="")

    player: Mapped["MatchPlayerRow"] = relationship(back_populates="round_scores")
