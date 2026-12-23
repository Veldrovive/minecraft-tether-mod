"""Draws the inventory button's two sprites, normal and highlighted: an anchor pole on a button in the style and the
colours of vanilla's recipe book button. Usage: make_button_sprites.py (writes into the mod's resources)"""
import os, struct, zlib
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                   "../src/main/resources/assets/tetherline/textures/gui/sprites/inventory")
WIDTH, HEIGHT = 18, 18
# The pole of render/PoleShape.java, in the colours of render/TetherStyle.java, on a face 14 pixels wide and high.
ICON = ["..............",
        "......GG......",
        "......GG......",
        "......pp......",
        "......pp......",
        "....hhhhhh....",
        "....gGGGGg....",
        "....gGGGGg....",
        "...hhhhhhhh...",
        "......pp......",
        "......pp......",
        "......pp......",
        "......pp......",
        "......pp......"]
ICON_COLORS = {"G": 0xFFC02E, "g": 0xD6951A, "p": 0x4A505C, "h": 0x23262E}
# Outline, lit edge, face, shaded edge.
FRAMES = {"anchor_button": (0x000000, 0xFFFFFF, 0xC6C6C6, 0x555555),
          "anchor_button_highlighted": (0x00073E, 0xFFFFFF, 0x8892C9, 0x343E75)}

def pixel(x, y, frame):
    outline, lit, face, shaded = frame
    # Distance to the nearest edge on each axis; the corners are cut off.
    dx, dy = min(x, WIDTH - 1 - x), min(y, HEIGHT - 1 - y)
    if dx + dy < 2: return None
    if dx == 0 or dy == 0 or dx == dy == 1: return outline
    if x == 1 or y == 1: return lit
    if dx == 1 or dy == 1: return shaded
    return ICON_COLORS.get(ICON[y - 2][x - 2], face)

def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

os.makedirs(OUT, exist_ok=True)
for name, frame in FRAMES.items():
    rows = b""
    for y in range(HEIGHT):
        rows += b"\0"
        for x in range(WIDTH):
            color = pixel(x, y, frame)
            rows += bytes(4) if color is None else struct.pack(">I", color << 8 | 0xFF)
    with open(f"{OUT}/{name}.png", "wb") as file:
        file.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 6, 0, 0, 0))
                   + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))
