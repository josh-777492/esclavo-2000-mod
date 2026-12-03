from __future__ import annotations

from collections import deque
from dataclasses import dataclass, field
import time
from typing import Callable

Coord3D = tuple[int, int, int]
DIRECTIONS_6: tuple[Coord3D, ...] = (
    (0, 1, 0),   # arriba
    (0, -1, 0),  # abajo
    (1, 0, 0),   # derecha / este
    (-1, 0, 0),  # izquierda / oeste
    (0, 0, 1),   # enfrente / sur
    (0, 0, -1),  # atrás / norte
)

VALID_ORES = {"IRON", "GOLD", "DIAMOND"}


@dataclass(slots=True)
class BfsTrace:
    """Registro de nodos explorados por BFS para el Dashboard."""
    explored_count: int = 0
    nodes: list[dict[str, object]] = field(default_factory=list)

    def record(self, depth: int, label: str, parent: str | None = None) -> None:
        self.explored_count += 1
        if len(self.nodes) < 250:  # Límite para no saturar la UI en tiempo real
            self.nodes.append({"depth": depth, "label": label, "parent": parent})


# ==============================================================================
# 1. MINERÍA CIEGA CON BFS (6 DIRECCIONES, SIN MAPA NI RADAR)
# ==============================================================================

@dataclass(slots=True)
class MiningResult:
    found: bool
    ore_found: str | None
    explored_blocks: int
    steps: int
    path: list[Coord3D]
    report_message: str
    trace: BfsTrace


def bfs_blind_mine(
    start: Coord3D,
    get_block_at: Callable[[Coord3D], str],
    is_passable_or_mineable: Callable[[Coord3D, str], bool],
    difficulty: str = "EASY",
    book_filter_ore: str | None = None,
) -> MiningResult:
    """
    Explora por capas (BFS) en las 6 direcciones sin radar ni mapa.
    - EASY: hasta 20 bloques explorados.
    - HARD: hasta 100 bloques explorados.
    """
    max_blocks = 20 if difficulty.upper() == "EASY" else 100
    target_ores = {book_filter_ore.upper()} if book_filter_ore else VALID_ORES

    queue: deque[tuple[Coord3D, int, list[Coord3D]]] = deque([(start, 0, [start])])
    visited: set[Coord3D] = {start}
    trace = BfsTrace()
    trace.record(0, f"START {start}", None)

    while queue and trace.explored_count < max_blocks:
        current, depth, path = queue.popleft()
        block_type = get_block_at(current).upper()

        if current != start and block_type in target_ores:
            steps = len(path) - 1
            msg = f"Exploré {trace.explored_count} bloques, encontré {block_type} en {steps} pasos."
            return MiningResult(
                found=True,
                ore_found=block_type,
                explored_blocks=trace.explored_count,
                steps=steps,
                path=path,
                report_message=msg,
                trace=trace,
            )

        if not is_passable_or_mineable(current, block_type) and current != start:
            continue

        for dx, dy, dz in DIRECTIONS_6:
            nxt = (current[0] + dx, current[1] + dy, current[2] + dz)
            if nxt in visited or trace.explored_count >= max_blocks:
                continue
            visited.add(nxt)
            next_depth = depth + 1
            trace.record(next_depth, f"BLK {nxt}", str(current))
            queue.append((nxt, next_depth, path + [nxt]))

    msg = f"Exploré {trace.explored_count} bloques, no encontré mineral objetivo."
    return MiningResult(
        found=False,
        ore_found=None,
        explored_blocks=trace.explored_count,
        steps=0,
        path=[],
        report_message=msg,
        trace=trace,
    )


# ==============================================================================
# 2. CRAFTEO INTELIGENTE CON BFS Y FÓRMULA DE PUNTAJE
# ==============================================================================

@dataclass(frozen=True, slots=True)
class CraftRecipe:
    name: str
    ingredients: dict[str, int]
    damage: int
    durability: int
    extra_diamonds: int = 0

    @property
    def score(self) -> float:
        # Puntaje = (Daño * 10) + (Durabilidad / 10) - (Diamantes * 5)
        total_diamonds = self.extra_diamonds + self.ingredients.get("DIAMOND", 0)
        return (self.damage * 10.0) + (self.durability / 10.0) - (total_diamonds * 5.0)

    @property
    def total_materials(self) -> int:
        return sum(self.ingredients.values()) + self.extra_diamonds


@dataclass(slots=True)
class CraftOption:
    category: str
    recipe: CraftRecipe
    score: float


@dataclass(slots=True)
class SmartCraftResult:
    cheapest: CraftOption | None
    strongest: CraftOption | None
    most_profitable: CraftOption | None
    explored_combinations: int
    elapsed_seconds: float
    trace: BfsTrace


def bfs_smart_craft(
    available_materials: dict[str, int],
    recipes: list[CraftRecipe],
    start_diamond_paid: int = 1,
    max_depth: int = 4,
) -> SmartCraftResult:
    """
    Explora combinaciones de crafteo mediante BFS a partir de los materiales disponibles
    (tras haber cobrado 1 diamante para iniciar).
    """
    t0 = time.perf_counter()
    trace = BfsTrace()

    initial_inv = dict(available_materials)
    queue: deque[tuple[dict[str, int], list[CraftRecipe], int]] = deque(
        [(initial_inv, [], 0)]
    )
    seen_states: set[tuple[tuple[str, int], ...]] = set()
    valid_combos: list[list[CraftRecipe]] = []

    trace.record(0, "INIT_INV", None)

    while queue:
        inv, chosen, depth = queue.popleft()
        if depth >= max_depth:
            continue

        for recipe in recipes:
            if all(inv.get(mat, 0) >= qty for mat, qty in recipe.ingredients.items()):
                next_inv = dict(inv)
                for mat, qty in recipe.ingredients.items():
                    next_inv[mat] -= qty

                next_chosen = [*chosen, recipe]
                valid_combos.append(next_chosen)

                state_sig = tuple(sorted((k, v) for k, v in next_inv.items() if v > 0))
                next_depth = depth + 1
                trace.record(next_depth, recipe.name, "->".join(r.name for r in chosen) or "INIT_INV")

                if (state_sig, next_depth) not in seen_states:
                    seen_states.add((state_sig, next_depth))
                    queue.append((next_inv, next_chosen, next_depth))

    elapsed = round(time.perf_counter() - t0, 4)
    if not valid_combos:
        return SmartCraftResult(
            cheapest=None,
            strongest=None,
            most_profitable=None,
            explored_combinations=trace.explored_count,
            elapsed_seconds=elapsed,
            trace=trace,
        )

    def combo_damage(combo: list[CraftRecipe]) -> int:
        return sum(r.damage for r in combo)

    def combo_cost(combo: list[CraftRecipe]) -> int:
        return start_diamond_paid + sum(r.total_materials for r in combo)

    def combo_score(combo: list[CraftRecipe]) -> float:
        return round(sum(r.score for r in combo) - (start_diamond_paid * 5.0), 2)

    cheapest_combo = min(valid_combos, key=lambda c: (combo_cost(c), -combo_score(c)))
    strongest_combo = max(valid_combos, key=lambda c: (combo_damage(c), combo_score(c)))
    profitable_combo = max(valid_combos, key=combo_score)

    return SmartCraftResult(
        cheapest=CraftOption("La más barata", cheapest_combo[-1], combo_score(cheapest_combo)),
        strongest=CraftOption("La más fuerte", strongest_combo[-1], combo_score(strongest_combo)),
        most_profitable=CraftOption("La más rentable", profitable_combo[-1], combo_score(profitable_combo)),
        explored_combinations=trace.explored_count,
        elapsed_seconds=elapsed,
        trace=trace,
    )


# ==============================================================================
# 3. JUGADAS CON BFS: GATO (3x3) Y EL ENCERRADO / TIMBIRICHE (8x8 o 10x10)
# ==============================================================================

WIN_LINES_GATO: tuple[tuple[int, int, int], ...] = (
    (0, 1, 2), (3, 4, 5), (6, 7, 8),  # horizontales
    (0, 3, 6), (1, 4, 7), (2, 5, 8),  # verticales
    (0, 4, 8), (2, 4, 6),           # diagonales
)


def _gato_winner(board: list[str]) -> str | None:
    for a, b, c in WIN_LINES_GATO:
        if board[a] != "" and board[a] == board[b] == board[c]:
            return board[a]
    if "" not in board:
        return "DRAW"
    return None


def bfs_gato_move(board: list[str], bot_symbol: str = "O") -> tuple[int, BfsTrace]:
    """
    board: lista de 9 elementos con 'X', 'O' o ''.
    Explora estados por niveles (BFS) priorizando victoria inmediata, bloqueo o mejor expansión.
    """
    opp_symbol = "X" if bot_symbol == "O" else "O"
    trace = BfsTrace()
    trace.record(0, "ROOT_3x3", None)

    available = [i for i, cell in enumerate(board) if cell == ""]
    if not available:
        return -1, trace

    # 1) Victoria inmediata del bot
    for idx in available:
        candidate = list(board)
        candidate[idx] = bot_symbol
        trace.record(1, f"MOVE_{idx}_{bot_symbol}", "ROOT_3x3")
        if _gato_winner(candidate) == bot_symbol:
            return idx, trace

    # 2) Bloqueo si el rival gana en su próximo turno
    for idx in available:
        threat_board = list(board)
        threat_board[idx] = opp_symbol
        if _gato_winner(threat_board) == opp_symbol:
            return idx, trace

    # 3) Exploración BFS nivel a nivel de continuación
    best_idx = available[0]
    best_score = -10_000

    for first_idx in available:
        start_board = list(board)
        start_board[first_idx] = bot_symbol
        queue: deque[tuple[list[str], str, int]] = deque([(start_board, opp_symbol, 1)])
        score = 0

        while queue:
            state, turn, depth = queue.popleft()
            if depth > 3:
                continue
            win = _gato_winner(state)
            if win == bot_symbol:
                score += 10 // depth
                continue
            if win == opp_symbol:
                score -= 10 // depth
                continue

            empty_cells = [i for i, v in enumerate(state) if v == ""]
            next_turn = opp_symbol if turn == bot_symbol else bot_symbol
            for nxt_cell in empty_cells[:4]:
                nxt_state = list(state)
                nxt_state[nxt_cell] = turn
                trace.record(depth + 1, f"D{depth+1}_C{nxt_cell}", f"D{depth}_C{first_idx}")
                queue.append((nxt_state, next_turn, depth + 1))

        if first_idx == 4:  # Centro estratégico en 3x3
            score += 2
        if score > best_score:
            best_score = score
            best_idx = first_idx

    return best_idx, trace


# Edge: ((r1, c1), (r2, c2)) entre dos puntos adyacentes en cuadrícula N x N (N = 8 o 10)
Edge = tuple[tuple[int, int], tuple[int, int]]


def _normalize_edge(p1: tuple[int, int], p2: tuple[int, int]) -> Edge:
    return (p1, p2) if p1 <= p2 else (p2, p1)


def _count_completed_boxes(
    grid_size: int,
    edges: set[Edge],
    new_edge: Edge,
) -> int:
    """Cuenta cuántos cuadros de 1x1 quedan cerrados al trazar new_edge."""
    (r1, c1), (r2, c2) = new_edge
    completed = 0

    if r1 == r2:  # Línea horizontal en fila r1, entre columnas c1 y c2 (c2 = c1 + 1)
        r, c = r1, min(c1, c2)
        for box_r in (r - 1, r):
            if 0 <= box_r < grid_size - 1 and 0 <= c < grid_size - 1:
                top = ((box_r, c), (box_r, c + 1))
                bot = ((box_r + 1, c), (box_r + 1, c + 1))
                left = ((box_r, c), (box_r + 1, c))
                right = ((box_r, c + 1), (box_r + 1, c + 1))
                if all(e in edges for e in (top, bot, left, right)):
                    completed += 1
    elif c1 == c2:  # Línea vertical en columna c1, entre filas r1 y r2 (r2 = r1 + 1)
        r, c = min(r1, r2), c1
        for box_c in (c - 1, c):
            if 0 <= r < grid_size - 1 and 0 <= box_c < grid_size - 1:
                top = ((r, box_c), (r, box_c + 1))
                bot = ((r + 1, box_c), (r + 1, box_c + 1))
                left = ((r, box_c), (r + 1, box_c))
                right = ((r, box_c + 1), (r + 1, box_c + 1))
                if all(e in edges for e in (top, bot, left, right)):
                    completed += 1

    return completed


def _all_possible_edges(grid_size: int) -> list[Edge]:
    moves: list[Edge] = []
    for r in range(grid_size):
        for c in range(grid_size):
            if c + 1 < grid_size:
                moves.append(_normalize_edge((r, c), (r, c + 1)))
            if r + 1 < grid_size:
                moves.append(_normalize_edge((r, c), (r + 1, c)))
    return moves


def bfs_timbiriche_move(
    grid_size: int,
    active_edges: set[Edge],
) -> tuple[Edge | None, BfsTrace]:
    """
    El Encerrado / Timbiriche en cuadrícula de 8x8 o 10x10.
    Usa BFS nivel a nivel para priorizar líneas que cierran cuadrados o evitan regalar cierres.
    """
    if grid_size not in (8, 10):
        raise ValueError("La cuadrícula de El Encerrado / Timbiriche debe ser 8x8 o 10x10.")

    trace = BfsTrace()
    trace.record(0, f"TIMBIRICHE_{grid_size}x{grid_size}", None)

    available_edges = [e for e in _all_possible_edges(grid_size) if e not in active_edges]
    if not available_edges:
        return None, trace

    # 1) Cierre inmediato de uno o más cuadros
    best_closing_edge: Edge | None = None
    max_boxes = 0
    for edge in available_edges:
        trial = set(active_edges) | {edge}
        boxes = _count_completed_boxes(grid_size, trial, edge)
        if boxes > max_boxes:
            max_boxes = boxes
            best_closing_edge = edge

    if best_closing_edge is not None:
        trace.record(1, f"CLOSE_{max_boxes}_{best_closing_edge}", f"TIMBIRICHE_{grid_size}x{grid_size}")
        return best_closing_edge, trace

    # 2) Exploración BFS a 2 niveles para minimizar cuántas cajas quedan listas para cerrar al rival
    queue: deque[tuple[Edge, set[Edge], int]] = deque()
    for edge in available_edges[:30]:
        nxt_edges = set(active_edges) | {edge}
        trace.record(1, f"EDGE_{edge}", f"TIMBIRICHE_{grid_size}x{grid_size}")
        queue.append((edge, nxt_edges, 1))

    best_edge = available_edges[0]
    best_penalty = 10_000

    while queue:
        root_edge, edges_state, depth = queue.popleft()
        if depth >= 2:
            continue

        # Evalúa cuántos cierres directos se abren para el siguiente turno
        open_threats = 0
        for candidate in available_edges:
            if candidate in edges_state:
                continue
            trial = set(edges_state) | {candidate}
            if _count_completed_boxes(grid_size, trial, candidate) > 0:
                open_threats += 1

        if open_threats < best_penalty:
            best_penalty = open_threats
            best_edge = root_edge

        trace.record(depth + 1, f"EVAL_T{open_threats}_{root_edge}", f"EDGE_{root_edge}")

    return best_edge, trace
