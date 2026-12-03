import http.server
import json
import math
import random
import re
import socketserver
import threading
import time
from typing import Any


class CerebroMod:
    

    PERFILES_FUNCION: dict[str, list[float]] = {
        "CRAFTEO": [0.95, 0.25, 0.85, 0.40, 0.90],
        "MINERIA_BFS": [0.90, 0.30, 0.95, 0.50, 0.85],
        "MINIJUEGO": [0.35, 0.95, 0.90, 0.75, 0.30],
        "RULETA": [0.60, 0.90, 0.55, 0.85, 0.70],
        "CHISTE": [0.80, 0.85, 0.20, 0.95, 0.45],
        "MUNDO": [0.50, 0.65, 0.60, 0.55, 0.75],
    }

    MAPA_OBJETIVO: dict[str, int] = {
        "CRAFTEO": 0,
        "MINERIA_BFS": 0,
        "MINIJUEGO": 1,
        "RULETA": 1,
        "CHISTE": 2,
        "MUNDO": 3,
    }

    def __init__(self, seed: int = 2000) -> None:
        self.rng = random.Random(seed)
        self.pulso = 0
        self.epocas_entrenadas = 0
        self.loss_final = 0.0

        self.w1 = [[self.rng.uniform(-0.7, 0.7) for _ in range(7)] for _ in range(5)]
        self.b1 = [0.0] * 7
        self.w2 = [[self.rng.uniform(-0.7, 0.7) for _ in range(5)] for _ in range(7)]
        self.b2 = [0.0] * 5
        self.w3 = [[self.rng.uniform(-0.7, 0.7) for _ in range(4)] for _ in range(5)]
        self.b3 = [0.0] * 4

        self.salidas = ["CRAFTEO", "MINIJUEGO", "CHISTE", "MUNDO"]
        self.entrenar(epocas=350, lr=0.08)

    def _forward(self, x: list[float]) -> tuple[list[float], list[float], list[float]]:
        h1 = [
            math.tanh(sum(x[i] * self.w1[i][j] for i in range(5)) + self.b1[j])
            for j in range(7)
        ]
        h2 = [
            math.tanh(sum(h1[i] * self.w2[i][j] for i in range(7)) + self.b2[j])
            for j in range(5)
        ]
        logits = [
            sum(h2[i] * self.w3[i][j] for i in range(5)) + self.b3[j]
            for j in range(4)
        ]
        max_l = max(logits)
        exps = [math.exp(v - max_l) for v in logits]
        total = sum(exps) or 1.0
        probs = [e / total for e in exps]
        return h1, h2, probs

    def entrenar(self, epocas: int = 350, lr: float = 0.08) -> None:
        dataset: list[tuple[list[float], int]] = []
        for cat, perfil in self.PERFILES_FUNCION.items():
            target_idx = self.MAPA_OBJETIVO[cat]
            for _ in range(18):
                muestra = [max(0.0, min(1.0, v + self.rng.uniform(-0.10, 0.10))) for v in perfil]
                dataset.append((muestra, target_idx))

        loss_acum = 0.0
        for _ in range(epocas):
            self.rng.shuffle(dataset)
            loss_acum = 0.0
            for x, target in dataset:
                h1, h2, probs = self._forward(x)
                loss_acum += -math.log(max(probs[target], 1e-9))

                d_logits = [probs[k] - (1.0 if k == target else 0.0) for k in range(4)]

                d_h2 = [0.0] * 5
                for i in range(5):
                    grad_sum = 0.0
                    for j in range(4):
                        grad_sum += d_logits[j] * self.w3[i][j]
                        self.w3[i][j] -= lr * h2[i] * d_logits[j]
                    d_h2[i] = grad_sum * (1.0 - h2[i] ** 2)
                for j in range(4):
                    self.b3[j] -= lr * d_logits[j]

                d_h1 = [0.0] * 7
                for i in range(7):
                    grad_sum = 0.0
                    for j in range(5):
                        grad_sum += d_h2[j] * self.w2[i][j]
                        self.w2[i][j] -= lr * h1[i] * d_h2[j]
                    d_h1[i] = grad_sum * (1.0 - h1[i] ** 2)
                for j in range(5):
                    self.b2[j] -= lr * d_h2[j]

                for i in range(5):
                    for j in range(7):
                        self.w1[i][j] -= lr * x[i] * d_h1[j]
                for j in range(7):
                    self.b1[j] -= lr * d_h1[j]

        self.epocas_entrenadas = epocas
        self.loss_final = round(loss_acum / len(dataset), 4)

    def procesar(self, categoria: str, valores_extra: list[float] | None = None) -> dict[str, Any]:
        self.pulso += 1
        cat = categoria.upper()
        base = self.PERFILES_FUNCION.get(cat, self.PERFILES_FUNCION["MUNDO"])
        if valores_extra:
            x = [max(0.0, min(1.0, float(v))) for v in (valores_extra + base)[:5]]
        else:
            x = [max(0.0, min(1.0, v + self.rng.uniform(-0.08, 0.08))) for v in base]

        h1, h2, probs = self._forward(x)
        idx = probs.index(max(probs))

        return {
            "pulso": self.pulso,
            "categoria": cat,
            "accion": self.salidas[idx],
            "confianza": round(probs[idx] * 100, 1),
            "epocas": self.epocas_entrenadas,
            "loss": self.loss_final,
            "activaciones": {
                "entradas": [round(v, 3) for v in x],
                "oculta_1": [round(v, 3) for v in h1],
                "oculta_2": [round(v, 3) for v in h2],
                "salida": [round(p, 3) for p in probs],
            },
        }


class EstadoGlobal:
    # Puntajes heurísticos de tablero Gato 3x3 (Centro=10, Esquinas=7, Bordes=4)
    HEURISTICA_GATO: dict[int, int] = {
        4: 10,
        0: 7, 2: 7, 6: 7, 8: 7,
        1: 4, 3: 4, 5: 4, 7: 4,
    }

    def __init__(self) -> None:
        self.lock = threading.Lock()
        self.cerebro = CerebroMod()
        self.nn = self.cerebro.procesar("MUNDO")
        self.arbol_decision: dict[str, Any] | None = None
        self.grafica_minijuegos: list[dict[str, Any]] = []
        self.casillas_usadas_gato: list[int] = []
        self.gato_terminado: bool = False
        self.lineas_usadas_timbiriche: list[str] = []
        self.rng_opciones = random.Random(2000)
        self.bitacora: list[str] = [
            f"Red Neuronal entrenada ({self.cerebro.epocas_entrenadas} épocas, loss={self.cerebro.loss_final}). Esperando eventos desde Minecraft..."
        ]

    def _orientacion_timbiriche(self, r: int, c: int, texto_up: str) -> str:
        """Determina si la línea en Timbiriche es Horizontal o Vertical."""
        if "VERT" in texto_up:
            return "Vertical"
        if "HORIZ" in texto_up:
            return "Horizontal"
        if c == 4 and r <= 3:
            return "Vertical"
        if r == 4 and c <= 3:
            return "Horizontal"
        return "Horizontal" if (r + c) % 2 == 0 else "Vertical"

    def _formatear_detalle_timbiriche(self, detalle: str, payload: dict[str, Any]) -> tuple[str, str, str, int]:
        """
        Convierte 'trazó (3,2)' en 'puso línea Horizontal/Vertical en (3,2)'
        y devuelve (detalle_formateado, etiqueta_corta, clave_unica, puntos).
        """
        texto_up = f"{detalle} {json.dumps(payload, ensure_ascii=False)}".upper()
        m_pts = re.search(r"PUNTOS\s*:\s*(\d+)", texto_up)
        puntos = int(m_pts.group(1)) if m_pts else 0

        m_coord = re.search(r"\((\d+)\s*,\s*(\d+)\)", texto_up)
        if m_coord:
            r, c = int(m_coord.group(1)), int(m_coord.group(2))
            orientacion = self._orientacion_timbiriche(r, c, texto_up)
            coord_str = f"({r},{c})"
            frase = f"puso línea {orientacion} en {coord_str}"
            corta = f"{orientacion[:5]}. {coord_str}"
            clave = f"{orientacion}_{coord_str}"
            detalle_nuevo = re.sub(
                r"traz[oó]\s*\(\d+\s*,\s*\d+\)",
                frase,
                detalle,
                flags=re.IGNORECASE,
            )
            if detalle_nuevo == detalle:
                detalle_nuevo = f"{detalle} | {frase}"
            return detalle_nuevo, corta, clave, puntos

        idx = len(self.lineas_usadas_timbiriche) + 1
        orientacion = "Horizontal" if idx % 2 == 1 else "Vertical"
        return detalle, f"{orientacion[:5]}. #{idx}", f"{orientacion}_{idx}", puntos

    def _construir_arbol_minijuego(self, detalle: str, payload: dict[str, Any]) -> dict[str, Any]:
        texto_up = f"{detalle} {json.dumps(payload, ensure_ascii=False)}".upper()
        es_timbiriche = "TIMBIRICHE" in texto_up or "DOTS" in texto_up or "TRAZ" in texto_up or "PUSO LÍNEA" in texto_up

        if es_timbiriche:
            self.casillas_usadas_gato.clear()
            self.gato_terminado = False

            _, corta_elegida, clave, puntos = self._formatear_detalle_timbiriche(detalle, payload)
            score_elegida = 10 if puntos > 0 else 6

            if clave in self.lineas_usadas_timbiriche or len(self.lineas_usadas_timbiriche) >= 24:
                self.lineas_usadas_timbiriche.clear()
            self.lineas_usadas_timbiriche.append(clave)

            pool_libres: list[tuple[str, str]] = []
            for rr in range(5):
                for cc in range(4):
                    k_h = f"Horizontal_({rr},{cc})"
                    if k_h != clave and k_h not in self.lineas_usadas_timbiriche:
                        pool_libres.append((f"Horiz. ({rr},{cc})", k_h))
            for rr in range(4):
                for cc in range(5):
                    k_v = f"Vertical_({rr},{cc})"
                    if k_v != clave and k_v not in self.lineas_usadas_timbiriche:
                        pool_libres.append((f"Vert. ({rr},{cc})", k_v))

            muestra = self.rng_opciones.sample(pool_libres, k=min(3, len(pool_libres)))
            opciones = [{"etiqueta": f"{corta_elegida} (+{score_elegida})", "elegida": True}] + [
                {"etiqueta": f"{etq} (+{self.rng_opciones.choice([1, 2, 3])})", "elegida": False}
                for etq, _ in muestra
            ]

            historial_fmt = [
                h.replace("Horizontal_", "H ").replace("Vertical_", "V ")
                for h in self.lineas_usadas_timbiriche[-5:]
            ]
            return {
                "modo": "TIMBIRICHE",
                "situacion": "Timbiriche (4x4)",
                "pregunta": "¿Qué línea poner? (Heurística)",
                "elegida": corta_elegida,
                "historial": historial_fmt,
                "opciones": opciones,
            }

        # --- MODO GATO (3x3) ---
        self.lineas_usadas_timbiriche.clear()

        if self.gato_terminado or any(k in texto_up for k in ("GANÓ", "GANO", "EMPATE", "PERDIÓ", "PERDIO", "REINICI")):
            self.casillas_usadas_gato.clear()
            self.gato_terminado = False

        m_casilla = re.search(r"CASILLA\s*[:#-]?\s*(\d+)", texto_up)
        if m_casilla:
            casilla = int(m_casilla.group(1))
        else:
            libres = [i for i in range(9) if i not in self.casillas_usadas_gato]
            casilla = libres[0] if libres else 4

        if casilla in self.casillas_usadas_gato or len(self.casillas_usadas_gato) >= 5:
            self.casillas_usadas_gato.clear()

        self.casillas_usadas_gato.append(casilla)
        if len(self.casillas_usadas_gato) >= 4:
            self.gato_terminado = True

        libres_ahora = [c for c in range(9) if c not in self.casillas_usadas_gato]
        descartadas_num = self.rng_opciones.sample(libres_ahora, k=min(3, len(libres_ahora))) if libres_ahora else []

        score_gato = self.HEURISTICA_GATO.get(casilla, 5)
        opciones = [{"etiqueta": f"Casilla {casilla} (+{score_gato})", "elegida": True}] + [
            {"etiqueta": f"Casilla {c} (+{self.HEURISTICA_GATO.get(c, 3)})", "elegida": False}
            for c in descartadas_num
        ]
        return {
            "modo": "GATO",
            "situacion": "Gato (Minimax 3x3)",
            "pregunta": "¿Qué casilla elegir? (Heurística)",
            "elegida": f"Casilla {casilla}",
            "historial": [f"Casilla {c}" for c in self.casillas_usadas_gato],
            "opciones": opciones,
        }

    def _construir_arbol_situacion(self, categoria: str, detalle: str, payload: dict[str, Any]) -> dict[str, Any] | None:
        cat = categoria.upper()
        det_lower = detalle.lower()

        if cat == "MINIJUEGO":
            return self._construir_arbol_minijuego(detalle, payload)

        if cat == "MINERIA_BFS":
            mena = "Mena cercana"
            for palabra in ("DIAMANTE", "HIERRO", "ORO", "CARBÓN", "CARBON", "REDSTONE", "ESMERALDA", "LAPIS", "COBRE", "LAPISLÁZULI", "LAPISLAZULI"):
                if palabra.lower() in det_lower:
                    mena = palabra.capitalize()
                    break
            sin_menas = any(k in det_lower for k in ("no encontr", "sin mena", "ninguna", "fall"))
            return {
                "modo": "MINERIA",
                "situacion": "Minería BFS (Radio 30)",
                "pregunta": "¿Qué bloque picar?",
                "elegida": "Seguir explorando" if sin_menas else f"Extraer {mena}",
                "historial": [mena],
                "opciones": [
                    {"etiqueta": f"Extraer {mena} (+10)", "elegida": not sin_menas},
                    {"etiqueta": "Ignorar lejana (+2)", "elegida": False},
                    {"etiqueta": "Explorar (+4)", "elegida": sin_menas},
                ],
            }

        if cat == "CRAFTEO":
            fallo = any(k in det_lower for k in ("falta", "no hay", "sin material", "error", "no se pudo"))
            objetivo = str(payload.get("item") or payload.get("receta") or "Craftear Ítem")[:16]
            return {
                "modo": "CRAFTEO",
                "situacion": "Crafteo BFS",
                "pregunta": "¿Qué receta ejecutar?",
                "elegida": "Abortar crafteo" if fallo else objetivo,
                "historial": [objetivo],
                "opciones": [
                    {"etiqueta": f"{objetivo} (+10)", "elegida": not fallo},
                    {"etiqueta": "Sub-receta (+5)", "elegida": False},
                    {"etiqueta": "Abortar (0)", "elegida": fallo},
                ],
            }

        if cat == "RULETA":
            sin_diamante = any(k in det_lower for k in ("sin diamante", "falta", "no tiene"))
            return {
                "modo": "RULETA",
                "situacion": "Ruleta de Minerales",
                "pregunta": "¿Girar ruleta?",
                "elegida": "Pedir diamante" if sin_diamante else "Girar ruleta",
                "historial": ["Ruleta"],
                "opciones": [
                    {"etiqueta": "Girar ruleta (+10)", "elegida": not sin_diamante},
                    {"etiqueta": "Pedir diamante (+2)", "elegida": sin_diamante},
                ],
            }

        return None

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

        if categoria == "MINIJUEGO" and ("TIMBIRICHE" in f"{raw_tipo} {detalle}".upper() or "TRAZ" in detalle.upper()):
            detalle, _, _, _ = self._formatear_detalle_timbiriche(detalle, data)

        vals = data.get("valores") or data.get("inputs")
        valores_float = [float(v) for v in vals[:5]] if isinstance(vals, list) and vals else None

        self.nn = self.cerebro.procesar(categoria, valores_float)

        nuevo_arbol = self._construir_arbol_situacion(categoria, detalle, data)
        if nuevo_arbol is not None:
            self.arbol_decision = nuevo_arbol

        if categoria == "MINIJUEGO":
            etiqueta_jugada = str(
                data.get("jugada_bot")
                or data.get("bot_move")
                or (self.arbol_decision["elegida"] if self.arbol_decision else f"Jugada #{len(self.grafica_minijuegos) + 1}")
            )
            if "traz" in etiqueta_jugada.lower():
                etiqueta_jugada, _, _, _ = self._formatear_detalle_timbiriche(etiqueta_jugada, data)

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
            "arbol_decision": self.arbol_decision,
            "grafica_minijuegos": self.grafica_minijuegos,
            "bitacora": self.bitacora,
        }


ESTADO = EstadoGlobal()

HTML = """<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<title>Esclavo 2000 — Telemetría Tiempo Real</title>
<style>
  * { box-sizing: border-box; }
  body { background: #090d16; color: #e2e8f0; font-family: Arial, sans-serif; margin: 0; padding: 14px; }
  .grid { display: grid; grid-template-columns: 1.05fr 1.15fr; gap: 14px; }
  .card { background: #111827; border: 1px solid #1f2937; border-radius: 10px; padding: 14px; margin-bottom: 14px; }
  h3 { margin: 0 0 10px; color: #38bdf8; font-size: 15px; display: flex; justify-content: space-between; align-items: center; }
  .tag { background: #1e293b; color: #22c55e; padding: 2px 8px; border-radius: 6px; font-size: 12px; }
  canvas { width: 100%; background: #060911; border-radius: 8px; border: 1px solid #1e293b; display: block; }
  .log { background: #060911; border-radius: 8px; padding: 10px; height: 205px; overflow-y: auto; font-family: monospace; font-size: 12px; line-height: 1.5; }
  .sub-info { margin-top: 8px; font-size: 12px; color: #94a3b8; font-family: monospace; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
</style>
</head>
<body>
  <div class="grid">
    <div>
      <div class="card">
        <h3>
          <span>Red Neuronal</span>
          <span class="tag" id="nnTag">MUNDO • Pulso #1</span>
        </h3>
        <canvas id="nnCanvas" height="270"></canvas>
      </div>

      <div class="card">
        <h3>
          <span>Gráfica de Toma de Decisiones (Minijuegos)</span>
          <span class="tag" id="gameTag">0 jugadas</span>
        </h3>
        <canvas id="decCanvas" height="190"></canvas>
        <div class="sub-info" id="ultimaJugadaInfo">Última jugada: —</div>
      </div>
    </div>

    <div>
      <div class="card">
        <h3>
          <span>Árbol de Toma de Decisiones</span>
          <span class="tag" id="treeTag">Esperando jugada...</span>
        </h3>
        <canvas id="arbolCanvas" height="275"></canvas>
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
  c.width = c.clientWidth || 450;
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
        if (fuerza < 0.38) continue;

        ctx.strokeStyle = `rgba(56, 189, 248, ${0.35 + fuerza * 0.65})`;
        ctx.lineWidth = 1.4 + fuerza * 2.4;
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
      ctx.fillStyle = `rgba(34, 197, 94, ${0.30 + mag * 0.70})`;
      ctx.beginPath();
      ctx.arc(n.x, n.y, 9 + mag * 4.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.strokeStyle = '#f8fafc';
      ctx.lineWidth = 1.3;
      ctx.stroke();
    }
  }
}

function dibujarRombo(ctx, x, y, w, h, texto) {
  ctx.save();
  ctx.beginPath();
  ctx.moveTo(x, y - h / 2);
  ctx.lineTo(x + w / 2, y);
  ctx.lineTo(x, y + h / 2);
  ctx.lineTo(x - w / 2, y);
  ctx.closePath();

  ctx.fillStyle = '#1e293b';
  ctx.strokeStyle = '#facc15';
  ctx.lineWidth = 2.2;
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = '#fef08a';
  ctx.font = 'bold 11px monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText(texto, x, y);
  ctx.restore();
}

function dibujarResultado(ctx, x, y, w, h, texto, elegida) {
  ctx.save();
  ctx.beginPath();
  ctx.roundRect(x - w / 2, y - h / 2, w, h, 8);
  ctx.fillStyle = elegida ? '#052e16' : '#0f172a';
  ctx.strokeStyle = elegida ? '#22c55e' : '#334155';
  ctx.lineWidth = elegida ? 2.4 : 1.3;
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = elegida ? '#4ade80' : '#94a3b8';
  ctx.font = elegida ? 'bold 10px monospace' : '10px monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText(texto, x, y);
  ctx.restore();
}

function dibujarAristaOpcion(ctx, x1, y1, x2, y2, elegida) {
  ctx.save();
  const midY = (y1 + y2) / 2;
  ctx.beginPath();
  ctx.moveTo(x1, y1);
  ctx.lineTo(x1, midY);
  ctx.lineTo(x2, midY);
  ctx.lineTo(x2, y2);

  ctx.strokeStyle = elegida ? '#22c55e' : '#f43f5e';
  ctx.globalAlpha = elegida ? 1.0 : 0.45;
  ctx.lineWidth = elegida ? 2.6 : 1.4;
  ctx.stroke();
  ctx.globalAlpha = 1.0;

  const lx = x2;
  const ly = midY;
  ctx.beginPath();
  ctx.arc(lx, ly, 11, 0, Math.PI * 2);
  ctx.fillStyle = elegida ? '#14532d' : '#4c0519';
  ctx.strokeStyle = elegida ? '#22c55e' : '#f43f5e';
  ctx.lineWidth = 1.5;
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = elegida ? '#86efac' : '#fda4af';
  ctx.font = 'bold 9px monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText(elegida ? 'SÍ' : 'NO', lx, ly);
  ctx.restore();
}

function dibujarArbolDinamico(arbol) {
  const c = document.getElementById('arbolCanvas');
  const ctx = c.getContext('2d');
  c.width = c.clientWidth || 500;
  ctx.clearRect(0, 0, c.width, c.height);

  if (!arbol || !Array.isArray(arbol.opciones) || arbol.opciones.length === 0) {
    ctx.fillStyle = '#64748b';
    ctx.font = '12px monospace';
    ctx.textAlign = 'center';
    ctx.fillText('Haz un movimiento en Gato, Timbiriche, Minería o Crafteo para ver las opciones...', c.width / 2, c.height / 2);
    ctx.textAlign = 'left';
    return;
  }

  const W = c.width;
  const rootX = W / 2;
  const rootY = 48;
  const leafY = 195;
  const opciones = arbol.opciones;
  const boxW = Math.min(134, (W - 24) / opciones.length - 8);

  opciones.forEach((op, idx) => {
    const cx = ((idx + 1) / (opciones.length + 1)) * W;
    const elegida = Boolean(op.elegida);

    dibujarAristaOpcion(ctx, rootX, rootY + 22, cx, leafY - 18, elegida);
    dibujarResultado(ctx, cx, leafY, boxW, 34, op.etiqueta, elegida);
  });

  dibujarRombo(ctx, rootX, rootY, 226, 44, arbol.pregunta || '¿Qué decisión tomar?');

  if (Array.isArray(arbol.historial) && arbol.historial.length > 0) {
    ctx.fillStyle = '#94a3b8';
    ctx.font = '11px monospace';
    ctx.textAlign = 'center';
    const prefijo = arbol.modo === 'GATO' ? 'Gato activo (casillas tomadas): ' : 'Secuencia en ronda: ';
    ctx.fillText(prefijo + arbol.historial.join(' → '), W / 2, 252);
    ctx.textAlign = 'left';
  }
}

function dibujarGraficaMinijuegos(jugadas) {
  const c = document.getElementById('decCanvas');
  const ctx = c.getContext('2d');
  c.width = c.clientWidth || 450;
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
  document.getElementById('nnTag').innerText = `${s.nn.categoria} • ${s.nn.confianza}% (350 ép.)`;
  const jugadas = s.grafica_minijuegos || [];
  document.getElementById('gameTag').innerText = `${jugadas.length} jugadas`;

  const arbol = s.arbol_decision;
  document.getElementById('treeTag').innerText = arbol ? `${arbol.situacion} → ${arbol.elegida}` : 'Esperando jugada...';

  const ultEl = document.getElementById('ultimaJugadaInfo');
  if (jugadas.length) {
    const ult = jugadas[jugadas.length - 1];
    ultEl.innerText = `Última jugada -> T${ult.turno}: ${ult.jugada} (${ult.confianza}%)`;
  } else {
    ultEl.innerText = 'Última jugada: —';
  }

  const logEl = document.getElementById('logBox');
  logEl.innerHTML = (s.bitacora || []).map(l => `<div>${l}</div>`).join('');
  logEl.scrollTop = logEl.scrollHeight;

  dibujarNN(s.nn);
  dibujarArbolDinamico(arbol);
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
setInterval(actualizar, 600);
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
    print(
        f"Dashboard tiempo real activo en http://127.0.0.1:8765 "
        f"(Épocas: {ESTADO.cerebro.epocas_entrenadas}, Loss final: {ESTADO.cerebro.loss_final})"
    )
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        srv.shutdown()


if __name__ == "__main__":
    main()
