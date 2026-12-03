from __future__ import annotations

import random
import tkinter as tk
from tkinter import ttk

from dashboard.neural_network import NeuralBrainVisualizer
from dashboard.Telemetry_models import BfsTreeSnapshot, NeuralSnapshot


class EsclavoDashboardApp:
    """
    Dashboard en tiempo real para Esclavo 2000:
    - Panel izquierdo: Activaciones por capa de la red neuronal.
    - Panel derecho: Árbol / niveles de nodos BFS.
    """

    def __init__(self, root: tk.Tk, poll_ms: int = 250) -> None:
        self.root = root
        self.root.title("Esclavo 2000 — AI Dashboard (Python 3.14.7)")
        self.root.geometry("1160x660")
        self.root.configure(bg="#0d1117")

        self.poll_ms = poll_ms
        self.brain = NeuralBrainVisualizer()
        self.neural_state = NeuralSnapshot()
        self.bfs_state = BfsTreeSnapshot()

        self._build_ui()
        self._schedule_tick()

    def _build_ui(self) -> None:
        header = tk.Frame(self.root, bg="#161b22", padx=14, pady=10)
        header.pack(fill=tk.X)

        self.title_lbl = tk.Label(
            header,
            text="ESCLAVO 2000 // TELEMETRÍA NEURONAL & BFS",
            font=("Consolas", 13, "bold"),
            fg="#58a6ff",
            bg="#161b22",
        )
        self.title_lbl.pack(side=tk.LEFT)

        self.status_lbl = tk.Label(
            header,
            text="Estado: ACTIVO | Acción: FOLLOW_PLAYER",
            font=("Consolas", 10),
            fg="#3fb950",
            bg="#161b22",
        )
        self.status_lbl.pack(side=tk.RIGHT)

        container = ttk.PanedWindow(self.root, orient=tk.HORIZONTAL)
        container.pack(fill=tk.BOTH, expand=True, padx=10, pady=10)

        left_frame = tk.Frame(container, bg="#0d1117")
        right_frame = tk.Frame(container, bg="#0d1117")
        container.add(left_frame, weight=1)
        container.add(right_frame, weight=2)

        tk.Label(
            left_frame,
            text="RED NEURONAL (ACTIVACIONES POR CAPA)",
            font=("Consolas", 10, "bold"),
            fg="#c9d1d9",
            bg="#0d1117",
        ).pack(anchor=tk.W, pady=(0, 4))

        self.nn_canvas = tk.Canvas(
            left_frame, bg="#161b22", highlightthickness=1, highlightbackground="#30363d"
        )
        self.nn_canvas.pack(fill=tk.BOTH, expand=True)

        tk.Label(
            right_frame,
            text="ÁRBOL DE TOMA DE DECISIONES — NODOS BFS",
            font=("Consolas", 10, "bold"),
            fg="#c9d1d9",
            bg="#0d1117",
        ).pack(anchor=tk.W, pady=(0, 4))

        self.bfs_canvas = tk.Canvas(
            right_frame, bg="#161b22", highlightthickness=1, highlightbackground="#30363d"
        )
        self.bfs_canvas.pack(fill=tk.BOTH, expand=True)

    def push_telemetry(
        self, neural: NeuralSnapshot, bfs: BfsTreeSnapshot
    ) -> None:
        """Llamar desde el servidor de sockets/WebSocket al recibir datos de MC/BFS."""
        self.neural_state = neural
        self.bfs_state = bfs

    def _simulate_demo_step(self) -> None:
        """Simulación local de respaldo para visualizar el dashboard en pruebas."""
        hunger = max(0.0, (self.neural_state.hunger - 0.15) if self.neural_state.hunger > 1.0 else 20.0)
        health = 10.0 if hunger <= 0.5 else 20.0
        on_shoulder = random.choice([True, False])
        bfs_active = random.choice([True, False, True])

        layers, action = self.brain.evaluate(health, hunger, on_shoulder, bfs_active)
        self.neural_state = NeuralSnapshot(
            bot_name="Esclavo 2000",
            health=health,
            hunger=round(hunger, 1),
            on_shoulder=on_shoulder,
            is_dead=False,
            layers=layers,
            selected_action=action,
        )

        contexts = ["MINING_BFS", "CRAFT_BFS", "GATO_BFS", "TIMBIRICHE_BFS"]
        ctx = random.choice(contexts)
        nodes: list[dict[str, object]] = [{"depth": 0, "label": f"ROOT:{ctx}", "parent": None}]
        for depth in range(1, 4):
            for idx in range(1, 4):
                label = f"N{depth}_{idx}"
                parent = f"ROOT:{ctx}" if depth == 1 else f"N{depth-1}_{idx}"
                nodes.append({"depth": depth, "label": label, "parent": parent})

        self.bfs_state = BfsTreeSnapshot(
            context=ctx,
            explored_count=self.bfs_state.explored_count + random.randint(4, 18),
            nodes=nodes,
        )

    def _draw_neural_network(self) -> None:
        c = self.nn_canvas
        c.delete("all")
        w = max(320, c.winfo_width())
        h = max(360, c.winfo_height())

        layers = self.neural_state.layers
        if not layers:
            return

        layer_names = ["Entrada", "Oculta", "Salida"]
        cols = len(layers)
        x_positions = [int(w * (i + 0.5) / cols) for i in range(cols)]
        positions: list[list[tuple[int, int, float]]] = []

        for l_idx, neurons in enumerate(layers):
            c.create_text(
                x_positions[l_idx],
                22,
                text=layer_names[l_idx] if l_idx < len(layer_names) else f"L{l_idx}",
                fill="#8b949e",
                font=("Consolas", 9, "bold"),
            )
            count = len(neurons)
            usable_h = h - 70
            layer_pts: list[tuple[int, int, float]] = []
            for n_idx, act in enumerate(neurons):
                y = 50 + int(usable_h * (n_idx + 0.5) / max(1, count))
                layer_pts.append((x_positions[l_idx], y, act))
            positions.append(layer_pts)

        # Conexiones entre capas
        for l_idx in range(len(positions) - 1):
            for x1, y1, a1 in positions[l_idx]:
                for x2, y2, a2 in positions[l_idx + 1]:
                    strength = (a1 + a2) / 2.0
                    color = "#2ea043" if strength > 0.55 else "#30363d"
                    c.create_line(x1, y1, x2, y2, fill=color, width=1 + int(strength * 2))

        # Nodos neuronales
        for layer_pts in positions:
            for x, y, act in layer_pts:
                r = 14
                fill = "#3fb950" if act >= 0.6 else ("#58a6ff" if act >= 0.35 else "#21262d")
                c.create_oval(x - r, y - r, x + r, y + r, fill=fill, outline="#f0f6fc", width=1.5)
                c.create_text(x, y, text=f"{act:.1f}", fill="#ffffff", font=("Consolas", 8, "bold"))

    def _draw_bfs_tree(self) -> None:
        c = self.bfs_canvas
        c.delete("all")
        w = max(480, c.winfo_width())
        h = max(360, c.winfo_height())

        nodes = self.bfs_state.nodes
        if not nodes:
            return

        c.create_text(
            14,
            18,
            anchor=tk.W,
            text=f"Modo: {self.bfs_state.context} | Nodos explorados: {self.bfs_state.explored_count}",
            fill="#79c0ff",
            font=("Consolas", 9, "bold"),
        )

        by_depth: dict[int, list[dict[str, object]]] = {}
        for node in nodes:
            d = int(node.get("depth", 0))
            by_depth.setdefault(d, []).append(node)

        max_d = max(by_depth.keys(), default=0)
        coords: dict[str, tuple[int, int]] = {}

        for d in range(max_d + 1):
            group = by_depth.get(d, [])
            y = 58 + int((h - 90) * d / max(1, max_d))
            for idx, item in enumerate(group):
                x = int(w * (idx + 0.5) / max(1, len(group)))
                label = str(item.get("label", f"D{d}_{idx}"))
                coords[label] = (x, y)

        # Aristas padre -> hijo
        for item in nodes:
            label = str(item.get("label", ""))
            parent = item.get("parent")
            if parent and str(parent) in coords and label in coords:
                px, py = coords[str(parent)]
                cx, cy = coords[label]
                c.create_line(px, py, cx, cy, fill="#484f58", width=1.5)

        # Nodos BFS
        for item in nodes:
            d = int(item.get("depth", 0))
            label = str(item.get("label", ""))
            if label not in coords:
                continue
            x, y = coords[label]
            fill = "#a371f7" if d == 0 else ("#1f6feb" if d == 1 else "#238636")
            c.create_rectangle(x - 36, y - 12, x + 36, y + 12, fill=fill, outline="#c9d1d9")
            c.create_text(x, y, text=label[:11], fill="#ffffff", font=("Consolas", 8))

    def _schedule_tick(self) -> None:
        self._simulate_demo_step()
        self.status_lbl.config(
            text=(
                f"{self.neural_state.bot_name} | Vida: {self.neural_state.health:.0f}/20 | "
                f"Hambre: {self.neural_state.hunger:.1f}/20 | Acción: {self.neural_state.selected_action}"
            )
        )
        self._draw_neural_network()
        self._draw_bfs_tree()
        self.root.after(self.poll_ms, self._schedule_tick)


def main() -> None:
    root = tk.Tk()
    EsclavoDashboardApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()