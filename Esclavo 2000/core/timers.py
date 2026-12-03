from __future__ import annotations

from dataclasses import dataclass, field
from core.state_manager import BotState, PERMANENT_DEATH_AUDIO_EVENT, WorldPersistenceManager


@dataclass(slots=True)
class TickActions:
    chat_messages: list[tuple[str, str]] = field(default_factory=list)  # (category, text)
    hud_sync: dict[str, object] | None = None
    permanent_death_event: dict[str, object] | None = None


def advance_ticks(
    state: BotState,
    persistence: WorldPersistenceManager,
    delta_ticks: int = 1,
) -> TickActions:
    """
    Avanza la simulación por ticks (20 ticks = 1 segundo).
    - Hambre en suelo: -1 cada 600 ticks (30 s).
    - Hambre en hombro: -1 cada 1,200 ticks (60 s).
    - Inanición (hambre == 0): -1 salud cada 80 ticks (4 s).
    - Alerta de hambre (<= 6 pts): aviso en chat con cooldown de 2,400 ticks (2 min).
    - Comentarios personalizados: cada 6,000 a 8,400 ticks (5 a 7 min).
    """
    actions = TickActions()
    if delta_ticks <= 0:
        return actions

    if state.is_dead_permanently or persistence.is_dead(state.world_id):
        state.is_dead_permanently = True
        state.health = 0.0
        return actions

    # 1) Desgaste de alimentación (0 a 20)
    if state.hunger > 0.0:
        state.hunger_ticks += delta_ticks
        drain_interval = 1200 if state.on_shoulder else 600
        while state.hunger_ticks >= drain_interval and state.hunger > 0.0:
            state.hunger_ticks -= drain_interval
            state.hunger = max(0.0, state.hunger - 1.0)

    # 2) Cooldown de alerta de hambre
    if state.hunger_alert_cooldown_ticks > 0:
        state.hunger_alert_cooldown_ticks = max(0, state.hunger_alert_cooldown_ticks - delta_ticks)

    # Alerta cuando hambre <= 6 (<= 30%)
    if state.hunger <= 6.0 and state.hunger_alert_cooldown_ticks == 0:
        actions.chat_messages.append(
            ("HUNGER_ALERT", f"[{state.bot_name}]: ¡Tengo hambre! ¿Tienes algo de comer?")
        )
        state.hunger_alert_cooldown_ticks = 2400  # 2 minutos

    # 3) Inanición si el hambre llega a 0
    if state.hunger <= 0.0:
        state.starvation_ticks += delta_ticks
        while state.starvation_ticks >= 80 and state.health > 0.0:
            state.starvation_ticks -= 80
            state.health = max(0.0, state.health - 1.0)  # 1 pt = medio corazón
            if state.health <= 0.0:
                state.is_dead_permanently = True
                persistence.mark_dead(state.world_id)
                actions.permanent_death_event = {
                    "world_id": state.world_id,
                    "bot_name": state.bot_name,
                    "audio_event": PERMANENT_DEATH_AUDIO_EVENT,
                }
                break

    # 4) Comentarios personalizados cada 5 a 7 minutos (6,000 - 8,400 ticks)
    if not state.is_dead_permanently:
        state.comment_ticks += delta_ticks
        if state.comment_ticks >= state.next_comment_target_ticks:
            phrase = state.next_comment()
            actions.chat_messages.append(("COMMENT", f"[{state.bot_name}]: {phrase}"))
            state.reset_comment_timer()

    actions.hud_sync = {
        "bot_name": state.bot_name,
        "health": state.health,
        "hunger": state.hunger,
        "on_shoulder": state.on_shoulder,
        "is_dead_permanently": state.is_dead_permanently,
    }
    return actions