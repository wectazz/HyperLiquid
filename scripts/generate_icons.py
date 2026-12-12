"""Resample the supplied artwork into Android drawable densities (requires Pillow)."""
from pathlib import Path
from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
source = Image.open(ROOT / "artwork/hyperliquid.png").convert("RGB")
mask = ImageOps.grayscale(source)
bounds = mask.point(lambda p: 255 if p > 8 else 0).getbbox()
if bounds is None:
    raise ValueError("Icon artwork is empty")
glyph = mask.crop(bounds)
for density, scale in [("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)]:
    folder = ROOT / f"app/src/main/res/drawable-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    size = round(48 * scale)
    source.resize((size, size), Image.Resampling.LANCZOS).save(folder / "ic_hyperliquid.png", optimize=True)
    # 64 dp glyph inside a 108 dp adaptive layer; keep it within the safe zone.
    size = round(108 * scale)
    alpha = Image.new("L", (size, size))
    width = round(64 * scale)
    height = round(width * glyph.height / glyph.width)
    alpha.paste(glyph.resize((width, height), Image.Resampling.LANCZOS), ((size-width)//2, (size-height)//2))
    foreground = Image.new("RGBA", (size, size), "white")
    foreground.putalpha(alpha)
    foreground.save(folder / "ic_hyperliquid_foreground.png", optimize=True)
