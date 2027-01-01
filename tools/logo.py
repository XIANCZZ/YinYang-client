"""Draws Zen's logo: a yin yang. Run from the repository root."""
from PIL import Image, ImageDraw

S = 1024  # drawn large, then shrunk for smooth edges
C, R = S / 2, 480
DARK, LIGHT = (10, 10, 10), (250, 250, 250)


def layer():
    image = Image.new("L", (S, S), 0)
    return image, ImageDraw.Draw(image)


def circle(draw, x, y, radius, value):
    draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=value)


def fill():
    """The dark disc."""
    image, draw = layer()
    circle(draw, C, C, R, 255)
    return image


def mark():
    """The light half, with its two dots."""
    image, draw = layer()
    draw.pieslice([C - R, C - R, C + R, C + R], -90, 90, fill=255)
    circle(draw, C, C - R / 2, R / 2, 255)
    circle(draw, C, C + R / 2, R / 2, 0)
    circle(draw, C, C - R / 2, R * 0.14, 0)
    circle(draw, C, C + R / 2, R * 0.14, 255)
    return image


def dot():
    """The rim, so the dark half still shows on black."""
    image, draw = layer()
    draw.ellipse([C - R - 20, C - R - 20, C + R + 20, C + R + 20], outline=255, width=30)
    return image


def white(mask, size):
    image = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    image.putalpha(mask.resize((size, size), Image.LANCZOS))
    return image


if __name__ == "__main__":
    base = "src/main/resources/assets/zen/"
    parts = {"fill": fill(), "mark": mark(), "dot": dot()}
    for name, mask in parts.items():
        white(mask, 128).save(base + "textures/gui/logo_" + name + ".png")
    icon = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    for name, colour in (("fill", DARK), ("mark", LIGHT), ("dot", LIGHT)):
        icon.paste(Image.new("RGBA", (S, S), colour + (255,)), (0, 0), parts[name])
    icon.resize((256, 256), Image.LANCZOS).save(base + "icon.png")
    # The little one that sits beside your name.
    icon.crop(icon.getbbox()).resize((32, 32), Image.LANCZOS).save(base + "textures/font/badge.png")
