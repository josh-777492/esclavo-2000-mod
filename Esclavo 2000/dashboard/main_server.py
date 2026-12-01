import http.server
import json
import math
import random
import socketserver
import threading
import time
from typing import Any


class CerebroMod:
    """Red neuronal que cambia sus pesos y activaciones según la función ejecutada en Minecraft."""

    PERFILES_FUNCION: dict[str, list[float]] = {
        "CRAFTEO": [0.95, 0.25, 0.85, 0.40, 0.90],
        "MINIJUEGO": [0.35, 0.95, 0.90, 0.75, 0.30],
        "CHISTE": [0.80, 0.85, 0.20, 0.95, 0.45],
        "MINERIA_BFS": [0.90, 0.30, 0.95, 0.50, 0.85],
        "RULETA": [0.60, 0.90, 0.55, 0.85, 0.70],
        "MUNDO": [0.50, 0.65, 0.60, 0.55, 0.75],
    }

    def __init__(self, seed: int = 2000) -> None:
        self.rng = random.Random(seed)
        self.pulso = 0
        self.w1 = [[self.rng.uniform(-1.1, 1.1) for _ in range(7)] for _ in range(5)]
        self.w2 = [[self.rng.uniform(-1.1, 1.1) for _ in range(5)] for _ in range(7)]
        self.w3 = [[self.rng.uniform(-1.1, 1.1) for _ in range(4)] for _ in range(5)]
        self.salidas = ["CRAFTEO", "MINIJUEGO", "CHISTE", "MUNDO"]

    def procesar(self, categoria: str, valores_extra: list[float] | None = None) -> dict[str, Any]:
        self.pulso += 1
        cat = categoria.upper()
        base = self.PERFILES_FUNCION.get(cat, self.PERFILES_FUNCION["MUNDO"])
        if valores_extra:
            x = [max(0.0, min(1.0, float(v))) for v in (valores_extra + base)[:5]]
        else:
            x = [max(0.0, min(1.0, v + self.rng.uniform(-0.12, 0.12))) for v in base]

        # Modula conexiones según la categoría de función activada en el mundo
        fase = sum(ord(c) for c in cat) * 0.03 + self.pulso * 0.65
        for i in range(5):
            for j in range(7):
                self.w1[i][j] = max(-1.5, min(1.5, self.w1[i][j] * 0.85 + math.sin(fase + i * 1.3 + j) * 0.55))

        h1 = [math.tanh(sum(x[i] * self.w1[i][j] for i in range(5))) for j in range(7)]
        h2 = [math.tanh(sum(h1[i] * self.w2[i][j] for i in range(7))) for j in range(5)]
        logits = [sum(h2[i] * self.w3[i][j] for i in range(5)) for j in range(4)]

        mapa_salida = {
            "CRAFTEO": 0,
            "MINERIA_BFS": 0,
            "MINIJUEGO": 1,
            "RULETA": 1,
            "CHISTE": 2,
            "MUNDO": 3,
        }
        logits[mapa_salida.get(cat, 3)] += 2.4

        max_l = max(logits)
        exps = [math.exp(v - max_l) for v in logits]
        total = sum(exps) or 1.0
        probs = [e / total for e in exps]
        idx = probs.index(max(probs))

        return {
            "pulso": self.pulso,
            "categoria": cat,
            "accion": self.salidas[idx],
            "confianza": round(probs[idx] * 100, 1),
            "activaciones": {
                "entradas": [round(v, 3) for v in x],
                "oculta_1": [round(v, 3) for v in h1],
                "oculta_2": [round(v, 3) for v in h2],
                "salida": [round(p, 3) for p in probs],
            },
        }


def generar_arbol_decision(categoria: str, detalle: str, payload: dict[str, Any]) -> dict[str, Any]:
    cat = categoria.upper()
    if cat == "MINIJUEGO":
        juego = str(payload.get("juego", payload.get("game", "Gato / Timbiriche")))
        jugada_jugador = str(payload.get("jugada_jugador", payload.get("player_move", "Movimiento del jugador")))
        jugada_bot = str(payload.get("jugada_bot", payload.get("bot_move", "Respuesta táctica del bot")))
        return {
            "titulo": f"Árbol de Decisión Contrincante — {juego}",
            "subtitulo": f"Jugador: {jugada_jugador} | Bot: {jugada_bot}",
            "ramas": [
                {"nombre": f"1. Contraataque elegido: {jugada_bot}", "score": 95, "activa": True, "detalle": "Bloquea ventaja del jugador y abre línea ganadora"},
                {"nombre": "2. Defensa pasiva", "score": 71, "activa": False, "detalle": "Descartada: cede iniciativa al jugador"},
                {"nombre": "3. Jugada aleatoria", "score": 42, "activa": False, "detalle": "Descartada por baja probabilidad de victoria"},
            ],
        }
    if cat in ("CRAFTEO", "MINERIA_BFS"):
        return {
            "titulo": f"Árbol de Búsqueda Ciega (BFS) — {cat}",
            "subtitulo": detalle,
            "ramas": [
                {"nombre": "Rama óptima seleccionada", "score": 94, "activa": True, "detalle": detalle},
                {"nombre": "Rama alternativa de menor eficiencia", "score": 68, "activa": False, "detalle": "Mayor costo o menor durabilidad"},
            ],
        }
    if cat == "CHISTE":
        return {
            "titulo": "Árbol de Interacción — Humor / Comentario en el Mundo",
            "subtitulo": detalle,
            "ramas": [
                {"nombre": "Seleccionar chiste/comentario inédito", "score": 91, "activa": True, "detalle": detalle},
                {"nombre": "Repetir frase anterior", "score": 30, "activa": False, "detalle": "Bloqueado por filtro anti-repetición"},
            ],
        }
    return {
        "titulo": f"Árbol de Actividad en el Mundo — {cat}",
        "subtitulo": detalle,
        "ramas": [
            {"nombre": "Acción ejecutada en el mundo", "score": 89, "activa": True, "detalle": detalle},
            {"nombre": "Permanecer en espera", "score": 50, "activa": False, "detalle": "Superada por evento activo"},
        ],
    }


class EstadoGlobal:
    def __init__(self) -> None:
        self.lock = threading.Lock()
        self.cerebro = CerebroMod()
        self.nn = self.cerebro.procesar("MUNDO")
        self.arbol = generar_arbol_decision("MUNDO", "Esperando acciones del jugador o del bot en Minecraft...", {})
        self.grafica_minijuegos: list[dict[str, Any]] = []
        self.bitacora: list[str] = [
            "Esperando eventos desde Minecraft (crafteos, minijuegos, chistes y acciones en el mundo)..."
        ]

    def registrar_evento_mod(self, data: dict[str, Any]) -> None:
        raw_tipo = str(
            data.get("tipo")
            or data.get("type")
            or data.get("evento")
            or data.get("event")
            or data.get("accion")
            or data.get("action")
            or "MUNDO"
        ).upper()

        if any(k in raw_tipo for k in ("GATO", "TIMBIRICHE", "JUEGO", "GAME", "MINIGAME", "MINIJUEGO")):
            categoria = "MINIJUEGO"
        elif any(k in raw_tipo for k in ("CRAFT", "RECETA", "RECIPE")):
            categoria = "CRAFTEO"
        elif any(k in raw_tipo for k in ("CHISTE", "JOKE", "ACERTIJO", "COMENTARIO", "CHAT")):
            categoria = "CHISTE"
        elif any(k in raw_tipo for k in ("MINA", "MINER", "BFS", "ORE")):
            categoria = "MINERIA_BFS"
        elif any(k in raw_tipo for k in ("RULETA", "ROULETTE")):
            categoria = "RULETA"
        else:
            categoria = "MUNDO"

        actor = str(data.get("actor", data.get("origen", "Mundo")))
        detalle = str(
            data.get("detalle")
            or data.get("mensaje")
            or data.get("message")
            or data.get("descripcion")
            or f"[{actor}] ejecutó {raw_tipo}"
        )

        vals = data.get("valores") or data.get("inputs")
        valores_float = [float(v) for v in vals[:5]] if isinstance(vals, list) and vals else None

        self.nn = self.cerebro.procesar(categoria, valores_float)
        self.arbol = generar_arbol_decision(categoria, detalle, data)

        # La gráfica registra las decisiones cuando el bot juega como contrincante en minijuegos
        if categoria == "MINIJUEGO":
            etiqueta_jugada = str(
                data.get("jugada_bot")
                or data.get("bot_move")
                or data.get("jugada")
                or f"Jugada #{len(self.grafica_minijuegos) + 1}"
            )
            self.grafica_minijuegos.append({
                "turno": len(self.grafica_minijuegos) + 1,
                "jugada": etiqueta_jugada,
                "confianza": self.nn["confianza"],
            })
            self.grafica_minijuegos = self.grafica_minijuegos[-20:]

        self.bitacora.append(f"[{time.strftime('%H:%M:%S')}] [{categoria}] {detalle}")
        self.bitacora = self.bitacora[-100:]

    def to_dict(self) -> dict[str, Any]:
        return {
            "nn": self.nn,
            "arbol": self.arbol,
            "grafica_minijuegos": self.grafica_minijuegos,
            "bitacora": self.bitacora,
        }


ESTADO = EstadoGlobal()

HTML = """<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<title>Esclavo 2000 — Telemetría en Vivo</title>
<style>
  * { box-sizing: border-box; }
  body { background: #090d16; color: #e2e8f0; font-family: Arial, sans-serif; margin: 0; padding: 14px; }
  .grid { display: grid; grid-template-columns: 1.15fr 1fr; gap: 14px; }
  .card { background: #111827; border: 1px solid #1f2937; border-radius: 10px; padding: 14px; margin-bottom: 14px; }
  h3 { margin: 0 0 10px; color: #38bdf8; font-size: 15px; display: flex; justify-content: space-between; }
  .tag { background: #1e293b; color: #22c55e; padding: 2px 8px; border-radius: 6px; font-size: 12px; }
  canvas { width: 100%; background: #060911; border-radius: 8px; border: 1px solid #1e293b; display: block; }
  .nodo { padding: 9px; margin: 7px 0; border-radius: 6px; border: 1px solid #334155; background: #0f172a; font-size: 12px; }
  .activa { border-color: #22c55e; background: #052e16; }
  .log { background: #060911; border-radius: 8px; padding: 10px; height: 240px; overflow-y: auto; font-family: monospace; font-size: 12px; line-height: 1.5; }
  .sub-info { margin-top: 8px; font-size: 12px; color: #94a3b8; font-family: monospace; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
</style>
</head>
<body>
  <div class="grid">
    <div>
      <div class="card">
        <h3>
          <span>Red Neuronal (Función activa)</span>
          <span class="tag" id="nnTag">MUNDO • Pulso #1</span>
        </h3>
        <canvas id="nnCanvas" height="270"></canvas>
      </div>

      <div class="card">
        <h3>
          <span>Gráfica de Toma de Decisiones (Contrincante en Minijuegos)</span>
          <span class="tag" id="gameTag">0 jugadas</span>
        </h3>
        <canvas id="decCanvas" height="190"></canvas>
        <div class="sub-info" id="ultimaJugadaInfo">Última jugada: —</div>
      </div>
    </div>

    <div>
      <div class="card">
        <h3><span>Árbol de Toma de Decisiones</span></h3>
        <div id="arbolBox"></div>
      </div>

      <div class="card">
        <h3><span>Proceso de Datos / Actividad en el Mundo</span></h3>
        <div class="log" id="logBox"></div>
      </div>
    </div>
  </div>

<script>
let ultimoEstado = null;
let puntosGrafica = [];
let puntoHover = null;

function dibujarNN(nn) {
  const c = document.getElementById('nnCanvas');
  const ctx = c.getContext('2d');
  c.width = c.clientWidth;
  ctx.clearRect(0, 0, c.width, c.height);

  const act = nn.activaciones;
  const layers = [act.entradas, act.oculta_1, act.oculta_2, act.salida];
  const xs = layers.map((_, i) => ((i + 1) / (layers.length + 1)) * c.width);
  const nodes = layers.map((vals, lIdx) => vals.map((v, nIdx) => ({
    x: xs[lIdx],
    y: ((nIdx + 1) / (vals.length + 1)) * c.height,
    v
  })));

  for (let l = 0; l < nodes.length - 1; l++) {
    for (const a of nodes[l]) {
      for (const b of nodes[l + 1]) {
        const fuerza = Math.min(1, Math.abs(a.v * b.v));
        ctx.strokeStyle = `rgba(56, 189, 248, ${0.14 + fuerza * 0.78})`;
        ctx.lineWidth = 1 + fuerza * 2.6;
        ctx.beginPath();
        ctx.moveTo(a.x, a.y);
        ctx.lineTo(b.x, b.y);
        ctx.stroke();
      }
    }
  }

  for (const layer of nodes) {
    for (const n of layer) {
      const mag = Math.min(1, Math.abs(n.v));
      ctx.fillStyle = n.v >= 0 ? `rgba(34, 197, 94, ${0.35 + mag * 0.65})` : `rgba(244, 63, 94, ${0.35 + mag * 0.65})`;
      ctx.beginPath();
      ctx.arc(n.x, n.y, 9 + mag * 4.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.strokeStyle = '#f8fafc';
      ctx.lineWidth = 1.3;
      ctx.stroke();
    }
  }
}

function dibujarGraficaMinijuegos(jugadas) {
  const c = document.getElementById('decCanvas');
  const ctx = c.getContext('2d');
  c.width = c.clientWidth;
  ctx.clearRect(0, 0, c.width, c.height);
  puntosGrafica = [];

  if (!jugadas || !jugadas.length) {
    ctx.fillStyle = '#64748b';
    ctx.font = '12px monospace';
    ctx.fillText('Aún no hay jugadas de minijuegos (Gato / Timbiriche) registradas desde el mundo.', 16, 95);
    return;
  }

  const padX = 34;
  const topY = 26;
  const bottomY = c.height - 26;
  const usableH = bottomY - topY;
  const step = jugadas.length === 1 ? 0 : (c.width - padX * 2) / (jugadas.length - 1);

  ctx.strokeStyle = 'rgba(148, 163, 184, 0.16)';
  ctx.lineWidth = 1;
  [0.5, 0.9].forEach(pct => {
    const gy = bottomY - pct * usableH;
    ctx.beginPath();
    ctx.moveTo(padX, gy);
    ctx.lineTo(c.width - padX, gy);
    ctx.stroke();
  });

  ctx.strokeStyle = '#22c55e';
  ctx.lineWidth = 2.2;
  ctx.beginPath();
  jugadas.forEach((d, i) => {
    const x = jugadas.length === 1 ? c.width / 2 : padX + i * step;
    const conf = Math.max(0, Math.min(100, Number(d.confianza ?? 50)));
    const y = bottomY - (conf / 100) * usableH;
    if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
    puntosGrafica.push({ x, y, d });
  });
  ctx.stroke();

  puntosGrafica.forEach((pt, i) => {
    const esUltimo = i === puntosGrafica.length - 1;
    const esHover = puntoHover === i;

    ctx.fillStyle = esHover ? '#38bdf8' : (esUltimo ? '#22c55e' : '#facc15');
    ctx.beginPath();
    ctx.arc(pt.x, pt.y, esHover || esUltimo ? 6 : 4.5, 0, Math.PI * 2);
    ctx.fill();

    // Solo etiqueta breve en el punto más reciente o al pasar el mouse para evitar encimarse
    if (esUltimo || esHover) {
      ctx.fillStyle = '#e2e8f0';
      ctx.font = '10px monospace';
      const corta = `T${pt.d.turno} (${pt.d.confianza}%)`;
      const lx = Math.min(c.width - 70, Math.max(8, pt.x - 24));
      const ly = pt.y > topY + 18 ? pt.y - 10 : pt.y + 16;
      ctx.fillText(corta, lx, ly);
    }
  });

  if (puntoHover !== null && puntosGrafica[puntoHover]) {
    const item = puntosGrafica[puntoHover];
    const texto = `T${item.d.turno}: ${item.d.jugada} (${item.d.confianza}%)`;
    ctx.font = '11px monospace';
    const w = Math.min(c.width - 20, ctx.measureText(texto).width + 16);
    const bx = Math.min(c.width - w - 10, Math.max(10, item.x - w / 2));
    const by = item.y > 54 ? item.y - 36 : item.y + 14;

    ctx.fillStyle = '#0f172a';
    ctx.strokeStyle = '#38bdf8';
    ctx.lineWidth = 1.2;
    ctx.fillRect(bx, by, w, 22);
    ctx.strokeRect(bx, by, w, 22);

    ctx.fillStyle = '#f8fafc';
    ctx.fillText(texto, bx + 8, by + 15);
  }
}

function render(s) {
  ultimoEstado = s;
  document.getElementById('nnTag').innerText = `${s.nn.categoria} • Pulso #${s.nn.pulso}`;
  const jugadas = s.grafica_minijuegos || [];
  document.getElementById('gameTag').innerText = `${jugadas.length} jugadas`;

  const ultEl = document.getElementById('ultimaJugadaInfo');
  if (jugadas.length) {
    const ult = jugadas[jugadas.length - 1];
    ultEl.innerText = `Última jugada -> T${ult.turno}: ${ult.jugada} (${ult.confianza}%)`;
  } else {
    ultEl.innerText = 'Última jugada: —';
  }

  const ar = s.arbol || {};
  const ramasHtml = (ar.ramas || []).map(r => `
    <div class="nodo ${r.activa ? 'activa' : ''}">
      <b>${r.activa ? '✔ ' : '• '}${r.nombre}</b> [${r.score} pts]<br>
      <span style="color:#94a3b8;">${r.detalle}</span>
    </div>
  `).join('');
  document.getElementById('arbolBox').innerHTML = `
    <div style="font-weight:bold;margin-bottom:4px;">${ar.titulo || ''}</div>
    <div style="color:#94a3b8;font-size:12px;margin-bottom:6px;">${ar.subtitulo || ''}</div>
    ${ramasHtml}
  `;

  const logEl = document.getElementById('logBox');
  logEl.innerHTML = (s.bitacora || []).map(l => `<div>${l}</div>`).join('');
  logEl.scrollTop = logEl.scrollHeight;

  dibujarNN(s.nn);
  dibujarGraficaMinijuegos(jugadas);
}

document.getElementById('decCanvas').addEventListener('mousemove', (ev) => {
  const c = ev.currentTarget;
  const rect = c.getBoundingClientRect();
  const mx = (ev.clientX - rect.left) * (c.width / rect.width);
  const my = (ev.clientY - rect.top) * (c.height / rect.height);

  let found = null;
  for (let i = 0; i < puntosGrafica.length; i++) {
    if (Math.hypot(puntosGrafica[i].x - mx, puntosGrafica[i].y - my) <= 12) {
      found = i;
      break;
    }
  }
  if (found !== puntoHover) {
    puntoHover = found;
    if (ultimoEstado) dibujarGraficaMinijuegos(ultimoEstado.grafica_minijuegos);
  }
});

async function actualizar() {
  try {
    const r = await fetch('/estado?t=' + Date.now(), { cache: 'no-store' });
    render(await r.json());
  } catch (e) {}
}

actualizar();
setInterval(actualizar, 800);
</script>
</body>
</html>
"""


class Manejador(http.server.BaseHTTPRequestHandler):
    def log_message(self, *args: Any) -> None:
        return

    def _responder_json(self, obj: dict[str, Any]) -> None:
        raw = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self) -> None:
        ruta = self.path.split("?")[0]
        if ruta == "/estado":
            with ESTADO.lock:
                self._responder_json(ESTADO.to_dict())
            return

        raw = HTML.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_POST(self) -> None:
        n = int(self.headers.get("Content-Length", "0"))
        cuerpo = self.rfile.read(n).decode("utf-8") or "{}"
        try:
            data = json.loads(cuerpo)
        except json.JSONDecodeError:
            data = {"detalle": cuerpo}

        with ESTADO.lock:
            ESTADO.registrar_evento_mod(data)
            self._responder_json(ESTADO.to_dict())


class ThreadHTTP(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True
    allow_reuse_address = True


def main() -> None:
    srv = ThreadHTTP(("127.0.0.1", 8765), Manejador)
    print("Dashboard limpio activo en http://127.0.0.1:8765")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        srv.shutdown()


if __name__ == "__main__":
    main()