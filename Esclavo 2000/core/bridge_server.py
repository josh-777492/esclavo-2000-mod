from __future__ import annotations

import asyncio
import json
from typing import Any

from core.state_manager import BotState, WorldPersistenceManager
from core.timers import advance_ticks
from dashboard.app import EsclavoDashboardApp
from dashboard.neural_network import NeuralBrainVisualizer
from dashboard.Telemetry_models import BfsTreeSnapshot, NeuralSnapshot


class EsclavoBridgeServer:
    """
    Servidor TCP JSON-lines asíncrono para comunicar Minecraft 1.21.1 con Python 3.14.7
    y alimentar en tiempo real el Dashboard de Red Neuronal y BFS.
    """

    def __init__(
        self,
        host: str = "127.0.0.1",
        port: int = 8765,
        dashboard_app: EsclavoDashboardApp | None = None,
    ) -> None:
        self.host = host
        self.port = port
        self.dashboard_app = dashboard_app

        self.state = BotState()
        self.persistence = WorldPersistenceManager()
        self.brain = NeuralBrainVisualizer()
        self.latest_bfs = BfsTreeSnapshot()

        self._clients: set[asyncio.StreamWriter] = set()
        self._running = False

    async def broadcast(self, outbound_event: dict[str, Any]) -> None:
        if not self._clients:
            return
        raw = (json.dumps(outbound_event, ensure_ascii=False) + "\n").encode("utf-8")
        dead_writers: list[asyncio.StreamWriter] = []
        for writer in self._clients:
            try:
                writer.write(raw)
                await writer.drain()
            except OSError:
                dead_writers.append(writer)
        for writer in dead_writers:
            self._clients.discard(writer)

    def _push_dashboard_update(self) -> None:
        if self.dashboard_app is None:
            return
        layers, action = self.brain.evaluate(
            health=self.state.health,
            hunger=self.state.hunger,
            on_shoulder=self.state.on_shoulder,
            bfs_active=self.state.bfs_active,
        )
        neural_snap = NeuralSnapshot(
            bot_name=self.state.bot_name,
            health=self.state.health,
            hunger=self.state.hunger,
            on_shoulder=self.state.on_shoulder,
            is_dead=self.state.is_dead_permanently,
            layers=layers,
            selected_action=action,
        )
        bfs_snap = BfsTreeSnapshot(
            context=self.latest_bfs.context,
            explored_count=self.latest_bfs.explored_count,
            nodes=list(self.latest_bfs.nodes),
        )
        # Seguro entre hilos: agenda la actualización en el mainloop de Tkinter
        self.dashboard_app.root.after(
            0, lambda n=neural_snap, b=bfs_snap: self.dashboard_app.push_telemetry(n, b)
        )

    async def handle_event(self, payload: dict[str, Any]) -> None:
        event_name = str(payload.get("event", "")).upper()
        data = payload.get("data") if isinstance(payload.get("data"), dict) else {}

        if "world_id" in payload and payload["world_id"]:
            self.state.world_id = str(payload["world_id"])

        if event_name == "WORLD_LOADED":
            already_dead = self.persistence.is_dead(self.state.world_id)
            self.state.is_dead_permanently = already_dead
            if already_dead:
                await self.broadcast(
                    {
                        "event": "PERMANENT_DEATH",
                        "world_id": self.state.world_id,
                        "data": {"reason": "WORLD_ALREADY_DEAD"},
                    }
                )
            elif not self.state.spawned_in_world:
                self.state.spawned_in_world = True
                await self.broadcast(
                    {
                        "event": "SPAWN_BOT",
                        "world_id": self.state.world_id,
                        "data": {"bot_name": self.state.bot_name, "follow": True},
                    }
                )

        elif event_name == "RENAME_BOT":
            new_name = str(data.get("name", "")).strip()
            if new_name:
                self.state.bot_name = new_name

        elif event_name == "SHOULDER_TOGGLE":
            self.state.on_shoulder = bool(data.get("on_shoulder", not self.state.on_shoulder))

        elif event_name == "FEED_ATTEMPT":
            if not self.state.is_dead_permanently:
                restore = float(data.get("food_value", 4.0))
                self.state.hunger = min(20.0, self.state.hunger + restore)
                self.state.hunger_alert_cooldown_ticks = 0
                await self.broadcast(
                    {
                        "event": "FEED_CONFIRMED",
                        "data": {"hunger": self.state.hunger, "effects": True},
                    }
                )

        elif event_name == "MISSION_PROGRESS":
            mission = str(data.get("mission_type", "")).upper()
            count = int(data.get("count", 0))
            if mission == "WOOD" and count >= 10:
                await self.broadcast({"event": "SPAWN_REWARD", "data": {"items": ["minecraft:stick"]}})
            elif mission == "ZOMBIES" and count >= 10:
                await self.broadcast(
                    {"event": "SPAWN_REWARD", "data": {"items": ["minecraft:iron_ingot"] * 5}}
                )
            elif mission == "NETHER_PORTAL" and count >= 1:
                await self.broadcast(
                    {
                        "event": "SPAWN_REWARD",
                        "data": {"items": ["minecraft:shield", "minecraft:iron_helmet"]},
                    }
                )

        elif event_name == "REQUEST_JOKE":
            joke = self.state.next_joke()
            await self.broadcast(
                {"event": "CHAT_ANNOUNCE", "data": {"category": "JOKE", "message": joke}}
            )

        elif event_name == "BFS_TRACE_UPDATE":
            self.state.bfs_active = bool(data.get("active", True))
            self.latest_bfs = BfsTreeSnapshot(
                context=str(data.get("context", "MINING")),
                explored_count=int(data.get("explored_count", 0)),
                nodes=list(data.get("nodes", [])),
            )

        self._push_dashboard_update()

    async def _client_handler(
        self, reader: asyncio.StreamReader, writer: asyncio.StreamWriter
    ) -> None:
        self._clients.add(writer)
        try:
            while not reader.at_eof():
                line = await reader.readline()
                if not line:
                    break
                try:
                    decoded = json.loads(line.decode("utf-8").strip())
                    if isinstance(decoded, dict):
                        await self.handle_event(decoded)
                except json.JSONDecodeError:
                    await self.broadcast({"event": "ERROR", "data": {"detail": "INVALID_JSON"}})
        finally:
            self._clients.discard(writer)
            writer.close()
            await writer.wait_closed()

    async def _tick_loop(self) -> None:
        """Avanza 20 ticks cada 1.0 segundo de tiempo real."""
        while self._running:
            await asyncio.sleep(1.0)
            actions = advance_ticks(self.state, self.persistence, delta_ticks=20)

            for category, msg in actions.chat_messages:
                await self.broadcast(
                    {"event": "CHAT_ANNOUNCE", "data": {"category": category, "message": msg}}
                )

            if actions.hud_sync:
                await self.broadcast({"event": "HUD_SYNC", "data": actions.hud_sync})

            if actions.permanent_death_event:
                await self.broadcast(
                    {"event": "PERMANENT_DEATH", "data": actions.permanent_death_event}
                )

            self._push_dashboard_update()

    async def start(self) -> None:
        self._running = True
        server = await asyncio.start_server(self._client_handler, self.host, self.port)
        tick_task = asyncio.create_task(self._tick_loop())
        try:
            async with server:
                await server.serve_forever()
        finally:
            self._running = False
            tick_task.cancel()