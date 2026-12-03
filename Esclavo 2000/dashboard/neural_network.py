from __future__ import annotations

import math


def _sigmoid(x: float) -> float:
    return 1.0 / (1.0 + math.exp(-max(-10.0, min(10.0, x))))


class NeuralBrainVisualizer:
    """
    Calcula activaciones por capa (Entrada [4] -> Oculta [5] -> Salida [4])
    a partir de salud, hambre, estado en hombro y actividad BFS.
    """

    ACTIONS: tuple[str, ...] = (
        "FOLLOW_PLAYER",
        "SEEK_FOOD",
        "RUN_BFS_TASK",
        "DEFEND_SHIELD",
    )

    def evaluate(
        self,
        health: float,
        hunger: float,
        on_shoulder: bool,
        bfs_active: bool,
    ) -> tuple[list[list[float]], str]:
        h_norm = max(0.0, min(1.0, health / 20.0))
        f_norm = max(0.0, min(1.0, hunger / 20.0))
        s_val = 1.0 if on_shoulder else 0.0
        b_val = 1.0 if bfs_active else 0.0

        input_layer = [h_norm, f_norm, s_val, b_val]

        hidden_weights = [
            [1.4, -2.2, 0.5, 0.2],
            [-1.5, 1.8, -0.4, 0.3],
            [0.4, 0.3, 1.6, -0.5],
            [-0.6, -0.8, 0.2, 2.1],
            [1.1, 1.0, -0.7, 0.4],
        ]
        hidden_layer = [
            round(_sigmoid(sum(w * x for w, x in zip(row, input_layer)) - 0.3), 3)
            for row in hidden_weights
        ]

        output_weights = [
            [1.2, 0.9, 1.1, -0.4, 0.8],   # FOLLOW_PLAYER
            [-1.8, -1.5, 0.2, 0.4, -0.6],  # SEEK_FOOD
            [0.3, 0.4, -0.5, 2.2, 0.2],    # RUN_BFS_TASK
            [-1.4, 0.2, 0.8, -0.2, 1.3],   # DEFEND_SHIELD
        ]
        output_layer = [
            round(_sigmoid(sum(w * h for w, h in zip(row, hidden_layer)) - 0.5), 3)
            for row in output_weights
        ]

        best_idx = max(range(len(output_layer)), key=lambda i: output_layer[i])
        return [input_layer, hidden_layer, output_layer], self.ACTIONS[best_idx]