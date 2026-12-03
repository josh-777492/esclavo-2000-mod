from __future__ import annotations

from dataclasses import dataclass, field


@dataclass(slots=True)
class NeuralSnapshot:
    bot_name: str = "Esclavo 2000"
    health: float = 20.0
    hunger: float = 20.0
    on_shoulder: bool = False
    is_dead: bool = False
    layers: list[list[float]] = field(default_factory=list)
    selected_action: str = "FOLLOW_PLAYER"


@dataclass(slots=True)
class BfsTreeSnapshot:
    context: str = "IDLE"  # MINING | CRAFTING | GATO | TIMBIRICHE
    explored_count: int = 0
    nodes: list[dict[str, object]] = field(default_factory=list)