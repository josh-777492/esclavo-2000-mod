import os
import random
import struct
import zlib

# Localiza la carpeta forge-1.21.1-52.1.20-mdk sin importar desde qué carpeta ejecutes el script
BASE_DIR = os.path.dirname(os.path.abspath(__file__))
FORGE_ROOT = BASE_DIR
if not os.path.exists(os.path.join(FORGE_ROOT, "src", "main")):
    candidate = os.path.join(BASE_DIR, "forge-1.21.1-52.1.20-mdk")
    if os.path.exists(candidate):
        FORGE_ROOT = candidate

OUT_PATH = os.path.join(
    FORGE_ROOT,
    "src", "main", "resources", "assets", "esclavo2000", "textures", "entity", "esclavo.png"
)
os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)

W, H = 64, 64
pixels = [[(0, 0, 0, 0) for _ in range(W)] for _ in range(H)]

# Paleta mini furro: pelaje rosa suave, hocico crema, casco café y lámpara brillante
PINK_BASE = (244, 154, 193, 255)
PINK_LIGHT = (255, 188, 217, 255)
PINK_DARK = (206, 108, 152, 255)
EAR_INNER = (255, 206, 226, 255)

CREAM = (252, 238, 218, 255)
CREAM_SHADE = (232, 210, 184, 255)
NOSE_DARK = (74, 42, 56, 255)

EYE_BG = (255, 255, 255, 255)
EYE_IRIS = (68, 46, 98, 255)
EYE_SHINE = (255, 255, 255, 255)

HAT_BROWN = (122, 74, 43, 255)
HAT_LIGHT = (154, 98, 60, 255)
HAT_DARK = (86, 49, 27, 255)
LAMP_METAL = (95, 102, 112, 255)
LAMP_LIGHT = (255, 250, 175, 255)

OVERALL_CREAM = (242, 224, 202, 255)
OVERALL_PINK = (224, 134, 176, 255)
PAW_DARK = (178, 86, 130, 255)


def put_px(x, y, col):
    if 0 <= x < W and 0 <= y < H:
        pixels[y][x] = col


def rect(x, y, w, h, col):
    for py in range(y, y + h):
        for px in range(x, x + w):
            put_px(px, py, col)


def noise(x, y, w, h, cols, seed=1):
    rng = random.Random(seed)
    for py in range(y, y + h):
        for px in range(x, x + w):
            if rng.random() < 0.3:
                put_px(px, py, rng.choice(cols))


# =========================================================================
# 1. CABEZA: texOffs(0, 0), caja (9, 8, 9) -> UV ancho 36, alto 17
# Top (9,0,9,9), Bottom (18,0,9,9)
# Right (0,9,9,8), Front (9,9,9,8), Left (18,9,9,8), Back (27,9,9,8)
# =========================================================================
rect(9, 0, 9, 9, PINK_BASE)
rect(18, 0, 9, 9, PINK_DARK)
rect(0, 9, 36, 8, PINK_BASE)
noise(0, 9, 36, 8, [PINK_LIGHT, PINK_DARK], seed=101)

# Hocico crema y naricita cute en el frente de la cabeza (x=9..17, y=9..16)
rect(11, 13, 5, 4, CREAM)
rect(12, 14, 3, 3, CREAM_SHADE)
rect(13, 13, 1, 1, NOSE_DARK)

# Ojos grandes estilo chibi en el frente (y=11..12)
rect(10, 11, 2, 2, EYE_IRIS)
rect(15, 11, 2, 2, EYE_IRIS)
put_px(10, 11, EYE_SHINE)
put_px(15, 11, EYE_SHINE)

# =========================================================================
# 2. CASCO CAFÉ: texOffs(0, 17), caja (10, 4, 10) -> UV ancho 40, alto 14
# Top (10,17,10,10), Bottom (20,17,10,10)
# Right (0,27,10,4), Front (10,27,10,4), Left (20,27,10,4), Back (30,27,10,4)
# =========================================================================
rect(10, 17, 10, 10, HAT_BROWN)
rect(20, 17, 10, 10, HAT_DARK)
rect(0, 27, 40, 4, HAT_BROWN)
rect(0, 30, 40, 1, HAT_DARK)
noise(10, 17, 10, 10, [HAT_LIGHT, HAT_DARK], seed=202)
noise(0, 27, 40, 4, [HAT_LIGHT, HAT_DARK], seed=203)

# =========================================================================
# 3. LÁMPARA EN EL CASCO: texOffs(36, 0), caja (3, 2.5, 1) -> UV ancho 8, alto 4
# =========================================================================
rect(36, 0, 8, 4, LAMP_METAL)
rect(38, 1, 4, 2, LAMP_LIGHT)

# =========================================================================
# 4. OREJITAS DE FURRO: texOffs(28, 17), caja (3, 4, 2) -> UV ancho 10, alto 6
# Top (30,17,3,2), Bottom (33,17,3,2), Faces (28,19,10,4)
# =========================================================================
rect(30, 17, 3, 2, PINK_LIGHT)
rect(33, 17, 3, 2, PINK_DARK)
rect(28, 19, 10, 4, PINK_BASE)
rect(30, 20, 2, 2, EAR_INNER)

# =========================================================================
# 5. TORSO: texOffs(0, 31), caja (7, 5, 4) -> UV ancho 22, alto 9
# Top (4,31,7,4), Bottom (11,31,7,4), Faces (0,35,22,5)
# =========================================================================
rect(4, 31, 7, 4, PINK_BASE)
rect(11, 31, 7, 4, PINK_DARK)
rect(0, 35, 22, 5, OVERALL_PINK)
rect(6, 36, 5, 4, CREAM)
rect(5, 35, 1, 5, HAT_BROWN)
rect(10, 35, 1, 5, HAT_BROWN)
rect(0, 39, 22, 1, HAT_DARK)

# =========================================================================
# 6. BRAZOS: texOffs(22, 31), caja (2.5, 5, 3) -> UV ancho 11, alto 8
# =========================================================================
rect(25, 31, 3, 3, PINK_BASE)
rect(28, 31, 3, 3, PINK_DARK)
rect(22, 34, 11, 5, PINK_BASE)
rect(22, 37, 11, 2, PAW_DARK)

# =========================================================================
# 7. PIERNAS: texOffs(34, 31), caja (3, 4, 3) -> UV ancho 12, alto 7
# =========================================================================
rect(37, 31, 3, 3, OVERALL_PINK)
rect(40, 31, 3, 3, HAT_DARK)
rect(34, 34, 12, 4, OVERALL_PINK)
rect(34, 36, 12, 2, HAT_BROWN)

# =========================================================================
# 8. COLA ESPONJOSA: texOffs(0, 40), caja (4, 4, 6) -> UV ancho 20, alto 10
# =========================================================================
rect(4, 40, 4, 6, PINK_BASE)
rect(8, 40, 4, 6, PINK_DARK)
rect(0, 46, 20, 4, PINK_BASE)
rect(12, 46, 4, 4, CREAM)
noise(0, 46, 20, 4, [PINK_LIGHT, PINK_DARK], seed=808)


def save_png(path, w, h, rows):
    raw = bytearray()
    for r in rows:
        raw.append(0)
        for rgba in r:
            raw.extend(rgba)

    def chunk(tag, payload):
        return (
            struct.pack("!I", len(payload))
            + tag
            + payload
            + struct.pack("!I", zlib.crc32(tag + payload) & 0xFFFFFFFF)
        )

    ihdr = struct.pack("!IIBBBBB", w, h, 8, 6, 0, 0, 0)
    data = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    with open(path, "wb") as f:
        f.write(data)


save_png(OUT_PATH, W, H, pixels)
print("Listo! Textura chibi generada en:", OUT_PATH)