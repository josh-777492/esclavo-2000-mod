from __future__ import annotations

from dataclasses import dataclass, field
import random


CUSTOM_CHAT_PHRASES: list[str] = [
    "¡Oye! ¿Ya revisaste si hay diamantes cerquita o seguimos paseando?",
    "Prometo no tropezar... bueno, casi nunca.",
    "Explorando por niveles como buen BFS, sin atajos tramposos.",
]

DARK_JOKES: list[str] = [
    "Mi batería social se agota más rápido que mi barra de hambre en el piso.",
    "Si el plan falla, siempre podemos culpar a un bug de colisión.",
    "A veces pienso que el verdadero jefe final es la lag del servidor.",
]

# Evento de audio configurable al ocurrir la muerte definitiva
PERMANENT_DEATH_AUDIO_EVENT: str = "esclavo2000:sound.permanent_death_alarm"


@dataclass(slots=True)
class BotState:
    bot_name: str = "Esclavo 2000"
    world_id: str = "default_world"
    spawned_in_world: bool = False
    health: float = 20.0
    hunger: float = 20.0
    on_shoulder: bool = False
    is_dead_permanently: bool = False
    bfs_active: bool = False

    # Contadores de ticks acumulados
    hunger_ticks: int = 0
    starvation_ticks: int = 0
    hunger_alert_cooldown_ticks: int = 0
    comment_ticks: int = 0
    next_comment_target_ticks: int = field(default_factory=lambda: random.randint(6000, 8400))

    # Evita repetir chistes hasta agotar la lista
    _unused_jokes: list[str] = field(default_factory=lambda: random.sample(DARK_JOKES, len(DARK_JOKES)))

    def next_joke(self) -> str:
        if not self._unused_jokes:
            self._unused_jokes = random.sample(DARK_JOKES, len(DARK_JOKES))
        return self._unused_jokes.pop()

    def next_comment(self) -> str:
        pool = CUSTOM_CHAT_PHRASES or ["¡Sigo aquí!"]
        return random.choice(pool)

    def reset_comment_timer(self) -> None:
        self.comment_ticks = 0
        self.next_comment_target_ticks = random.randint(6000, 8400)  # 5 a 7 minutos


class WorldPersistenceManager:
    """Guarda qué mundos tienen muerte definitiva para no revivir ahí."""

    def __init__(self) -> None:
        self._dead_worlds: set[str] = set()

    def mark_dead(self, world_id: str) -> None:
        self._dead_worlds.add(world_id)

    def is_dead(self, world_id: str) -> bool:
        return world_id in self._dead_worlds