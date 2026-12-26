#!/usr/bin/env python3
"""Makes the mod's texture files: placeholders to paint over, put together from pixels that exist already.

    tools/make_placeholder_textures.py [--jar <Minecraft jar>] [--only <part of a path>]

It OVERWRITES the files, so a texture that was painted by hand is lost: use --only to make one again and leave the others.

Items and blocks are made of pixels of the game's torch, iron block and block of coal, which are read from the Minecraft
jar. Lines and drawn poles have the colours that the mod's shaders and shapes had before they took them from textures.
AGENTS.md, "Changing the looks with a resource pack", says what each file shows. Needs only Python's own library.
"""
import argparse
import struct
import zipfile
import zlib
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
FIRST_JAR = REPO / "src/client/resources/assets/tethercrumbs/textures"
SECOND_JAR = REPO / "crafted/src/main/resources/assets/tethercrumbs/textures"
JAR = Path.home() / "Library/Application Support/minecraft/versions/26.4/26.4.jar"

CLEAR = (0, 0, 0, 0)
WHITE = (255, 255, 255, 255)
# The default of the setting "Anchor color".
GOLD = (0xFF, 0xC0, 0x2E)


# PNG files

def write_png(path, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\0" + bytes(value for pixel in row for value in pixel) for row in rows)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    header = struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def read_png(data):
    """Rows of (red, green, blue, alpha). Knows what the game's block textures use: no interlacing, up to 8 bits."""
    position, packed, palette, transparency = 8, b"", b"", b""
    while position < len(data):
        length, kind = struct.unpack(">I4s", data[position:position + 8])
        body = data[position + 8:position + 8 + length]
        position += 12 + length
        if kind == b"IHDR":
            width, height, depth, color_type, _, _, interlaced = struct.unpack(">IIBBBBB", body)
            assert depth <= 8 and not interlaced
        elif kind == b"IDAT":
            packed += body
        elif kind == b"PLTE":
            palette = body
        elif kind == b"tRNS":
            transparency = body
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color_type]
    pixel_bytes = max(1, channels * depth // 8)
    row_bytes = (width * channels * depth + 7) // 8
    raw = zlib.decompress(packed)
    above, rows = bytes(row_bytes), []
    for y in range(height):
        start = y * (row_bytes + 1)
        method, line = raw[start], bytearray(raw[start + 1:start + 1 + row_bytes])
        for i in range(row_bytes):
            left = line[i - pixel_bytes] if i >= pixel_bytes else 0
            corner = above[i - pixel_bytes] if i >= pixel_bytes else 0
            line[i] = (line[i] + predict(method, left, above[i], corner)) & 0xFF
        above = bytes(line)
        rows.append([read_pixel(line, x, depth, color_type, channels, palette, transparency) for x in range(width)])
    return rows


def predict(method, left, up, corner):
    if method == 4:
        guess = left + up - corner
        return min((left, up, corner), key=lambda value: abs(guess - value))
    return (0, left, up, (left + up) // 2)[method]


def read_pixel(line, x, depth, color_type, channels, palette, transparency):
    if color_type == 3:
        index = line[x * depth // 8] >> (8 - depth - x * depth % 8) & (1 << depth) - 1
        return (*palette[index * 3:index * 3 + 3], transparency[index] if index < len(transparency) else 255)
    assert depth == 8
    values = tuple(line[x * channels:(x + 1) * channels])
    if channels < 3:
        values = values[:1] * 3 + values[1:]
    return values if len(values) == 4 else (*values, 255)


# Drawing

def picture(width, height, color=CLEAR):
    return [[color] * width for _ in range(height)]


def put(target, x, y, rows):
    for dy, row in enumerate(rows):
        target[y + dy][x:x + len(row)] = row


def fill(target, x, y, width, height, color):
    put(target, x, y, picture(width, height, color))


def opaque(rgb):
    return (rgb >> 16, rgb >> 8 & 0xFF, rgb & 0xFF, 255)


def scaled(red, green, blue, brightness=1.0):
    return (*(round(value * brightness * 255) for value in (red, green, blue)), 255)


# Items and blocks, of the game's pixels

class GamePixels:
    def __init__(self, jar):
        with zipfile.ZipFile(jar) as files:
            self.torch, self.iron, self.coal = (
                read_png(files.read(f"assets/minecraft/textures/block/{name}.png")) for name in ("torch", "iron_block", "coal_block"))

    def stick(self, height):
        """The wood of the torch, whose rows 9 to 12 are repeated as often as it takes."""
        rows = [8] + [9 + i % 4 for i in range(height - 4)] + [13, 14, 15]
        return [self.torch[row][7:9] for row in rows]

    def fire(self):
        """The two rows of the torch's flame, and one of coal."""
        return [self.torch[6][7:9], self.torch[7][7:9], self.coal[3][4:6]]

    def band(self, width):
        """Two rows of the iron block with its dark edges left and right."""
        half = width // 2
        return [self.iron[row][:half] + self.iron[row][16 - half:] for row in (1, 3)]

    def bar(self):
        """A wider band in the colour of anchors."""
        return [[(*(value * tint // 255 for value, tint in zip(pixel, GOLD)), 255) for pixel in row] for row in self.band(6)]


def pole(game, height, foot, stick_top, band, bar=None, has_fire=False):
    """A pole on a picture 16 wide, seen from the side. All places are rows from the top; foot is the row below it."""
    target = picture(16, height)
    put(target, 7, stick_top, game.stick(foot - stick_top))
    if has_fire:
        put(target, 7, stick_top - 3, game.fire())
    put(target, 6, band, game.band(4))
    if bar is not None:
        put(target, 5, bar, game.bar())
    return target


def items_and_blocks(game):
    # An item has to fit into 16 rows, so what is on top makes the stick shorter.
    yield "item/tether", pole(game, 16, 16, 0, band=1)
    yield "item/torch_tether", pole(game, 16, 16, 3, band=4, has_fire=True)
    yield "item/anchor_tether", pole(game, 16, 16, 0, band=5, bar=1)
    yield "item/torch_anchor_tether", pole(game, 16, 16, 3, band=8, bar=4, has_fire=True)
    # A block is as tall as it stands in the world, 16 rows to a block. The band is where the lines are tied.
    yield "block/tether", pole(game, 16, 16, 0, band=1)
    yield "block/torch_tether", pole(game, 32, 32, 16, band=17, has_fire=True)
    yield "block/anchor_tether", pole(game, 32, 32, 11, band=17, bar=13)
    yield "block/torch_anchor_tether", pole(game, 32, 32, 11, band=17, bar=13, has_fire=True)


# Lines: across the line from left to right, along it from top to bottom

def glow_line():
    """What is added to the tether colour, and how opaque the line is: a white core and a soft edge."""
    def smoothstep(low, high, value):
        t = min(max((value - low) / (high - low), 0.0), 1.0)
        return t * t * (3.0 - 2.0 * t)

    row = []
    for x in range(32):
        from_centre = abs((x + 0.5) / 16.0 - 1.0)
        core = round((1.0 - smoothstep(0.0, 0.6, from_centre)) * 0.75 * 255)
        row.append((core, core, core, round((1.0 - smoothstep(0.7, 1.0, from_centre)) * 255)))
    return [list(row) for _ in range(32)]


def rope_line():
    """Strands that run diagonally, with a groove between them, and darker at the edges of the rope."""
    groove, hemp, ridge = (0.43, 0.32, 0.20), (0.61, 0.49, 0.31), (0.76, 0.64, 0.42)
    strand = (groove, hemp, ridge, hemp, hemp)
    return [[scaled(*strand[(x + y) % 5], 0.72 if x in (0, 3) else 1.0) for x in range(4)] for y in range(5)]


def chain_line():
    """A link from its flat side, a ring, and between two of them the link that is seen from its edge."""
    colors = {".": CLEAR, "d": scaled(0.23, 0.26, 0.32), "i": scaled(0.42, 0.45, 0.51), "l": scaled(0.62, 0.65, 0.71)}
    return [[colors[texel] for texel in row] for row in ("ili", "idi", "l.l", "l.l", "idi", "ili", ".d.", ".d.")]


# Poles that the mod draws itself. Where each part is on the picture is in TetherStyle.java and PoleShape.java. White
# parts get their colour in the game: that of tethers, of anchors or of a mark.

def pole_parts():
    """What poles of all styles have: coal, flame, and a mark's band and hanging end."""
    target = picture(32, 32)
    fill(target, 26, 0, 6, 8, WHITE)
    fill(target, 26, 9, 2, 5, WHITE)
    fill(target, 26, 16, 3, 3, opaque(0xFFA63A))
    fill(target, 26, 20, 4, 3, opaque(0x26211E))
    return target


def glow_pole():
    target = pole_parts()
    post, head = opaque(0x4A505C), opaque(0x23262E)
    fill(target, 4, 0, 6, 4, WHITE)
    fill(target, 6, 4, 2, 6, post)
    fill(target, 2, 10, 10, 2, head)
    fill(target, 3, 12, 8, 4, WHITE)
    fill(target, 0, 16, 14, 2, head)
    fill(target, 5, 18, 4, 14, post)
    return target


def rope_pole():
    target = pole_parts()
    dark_hemp, hemp = opaque(0x7D633D), opaque(0xB69674)
    fill(target, 0, 5, 8, 2, dark_hemp)
    fill(target, 0, 7, 8, 2, hemp)
    fill(target, 0, 9, 8, 2, dark_hemp)
    fill(target, 2, 12, 4, 3, opaque(0xC29D62))
    for i, wood in enumerate((0x8A6C3E, 0x67502C, 0x9F844D, 0x8A6C3E)):
        fill(target, i * 2, 16, 2, 16, opaque(wood))
    fill(target, 12, 0, 8, 6, WHITE)
    fill(target, 12, 8, 3, 12, WHITE)
    fill(target, 17, 8, 3, 10, WHITE)
    return target


def chain_pole():
    target = pole_parts()
    dark_iron, iron = opaque(0x4C5261), opaque(0x7A8190)
    fill(target, 2, 4, 4, 2, opaque(0xA0A7B5))
    fill(target, 1, 8, 6, 4, dark_iron)
    fill(target, 3, 14, 2, 14, iron)
    fill(target, 0, 30, 8, 2, dark_iron)
    fill(target, 12, 0, 6, 4, WHITE)
    fill(target, 12, 6, 10, 2, WHITE)
    fill(target, 12, 8, 2, 8, WHITE)
    fill(target, 20, 8, 2, 8, WHITE)
    fill(target, 12, 16, 10, 2, WHITE)
    return target


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--jar", type=Path, default=JAR, help="the Minecraft jar to take pixels from")
    parser.add_argument("--only", default="", help="make only files with this in their path, such as line/rope")
    options = parser.parse_args()
    files = {SECOND_JAR / f"{name}.png": rows for name, rows in items_and_blocks(GamePixels(options.jar))}
    for style, line, drawn_pole in (("glow", glow_line, glow_pole), ("rope", rope_line, rope_pole), ("chain", chain_line, chain_pole)):
        files[FIRST_JAR / f"line/{style}.png"] = line()
        files[FIRST_JAR / f"pole/{style}.png"] = drawn_pole()
    for path, rows in files.items():
        if options.only in path.as_posix():
            write_png(path, rows)
            print(f"{len(rows[0])}x{len(rows)} {path.relative_to(REPO)}")


if __name__ == "__main__":
    main()
