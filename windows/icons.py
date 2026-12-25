"""Windows icons from the brand marks: python3 windows/icons.py (needs Pillow). The results are committed."""
from pathlib import Path
from PIL import Image

here = Path(__file__).parent
brand, out = here.parent / "brand", here / "KiteLink" / "Assets"

def save(img, name, sizes):
    frames = [img.resize((s, s), Image.LANCZOS) for s in sizes]
    frames[-1].save(out / name, sizes=[(s, s) for s in sizes], append_images=frames[:-1], bitmap_format="bmp" if sizes[-1] < 256 else "png")

def square(img, margin):
    """The drawing itself, centred in a square with this share of it left free on each side."""
    img = img.crop(img.getchannel("A").getbbox())
    side = round(max(img.size) / (1 - 2 * margin))
    sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.paste(img, ((side - img.width) // 2, (side - img.height) // 2))
    return sq

# App icon: the kite alone. The tile behind it is how macOS draws icons; on Windows an icon is a free shape that fills
# its square, on taskbars both light and dark.
save(square(Image.open(brand / "mark-512.png").convert("RGBA"), 0.02), "KiteLink.ico", [16, 20, 24, 32, 40, 48, 64, 128, 256])

# Tray: the mono glyph, white on a dark taskbar and black on a light one; outline when the proxy is off.
for state, src in (("on", "mark-mono-256.png"), ("off", "mark-mono-off-256.png")):
    a = square(Image.open(brand / src).convert("RGBA"), 0.02).getchannel("A")
    for theme, v in (("dark", 255), ("light", 0)):
        g = Image.new("RGBA", a.size, (v, v, v, 0))
        g.putalpha(a)
        save(g, f"tray-{state}-{theme}.ico", [16, 20, 24, 32, 40, 48])
