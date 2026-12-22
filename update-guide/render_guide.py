#!/usr/bin/env python3
"""Render LinkPath update guide animation (1080x1440, 30 fps, H.264 MP4).

Sources: main.png, settings.png, key_masked.png (1264x2728 screenshots).
Output: guide.mp4 next to this script.
"""
from __future__ import annotations

import math
import subprocess
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

BASE = Path(__file__).resolve().parent
OUT = BASE / "guide.mp4"
W, H = 1080, 1440
FPS = 30
DURATION = 12.5
FRAMES = int(round(DURATION * FPS))

DARK = (7, 22, 19)
GOLD = (255, 211, 105)
RED = (255, 69, 58)
WHITE = (255, 255, 255)
GREEN = (110, 231, 183)

SRC_W, SRC_H = 1264, 1685
CROP_TOP = {"main": 90, "settings": 90, "key": 500}


def load_crop(name: str, key: str) -> Image.Image:
    im = Image.open(BASE / name).convert("RGB")
    top = CROP_TOP[key]
    return im.crop((0, top, 1264, top + SRC_H))


MAIN = load_crop("main.png", "main")
SETTINGS = load_crop("settings.png", "settings")
KEY = load_crop("key_masked.png", "key")


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def ease_in_out(t: float) -> float:
    t = clamp(t, 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def ease_out(t: float) -> float:
    t = clamp(t, 0.0, 1.0)
    return 1.0 - (1.0 - t) ** 3


def seg(t: float, a: float, b: float) -> float:
    if b <= a:
        return 1.0 if t >= b else 0.0
    return clamp((t - a) / (b - a), 0.0, 1.0)


def render_scene(src: Image.Image, cx: float, cy: float, zoom: float) -> Image.Image:
    zoom = max(1.0, zoom)
    vw, vh = SRC_W / zoom, SRC_H / zoom
    x0 = clamp(cx - vw / 2, 0, SRC_W - vw)
    y0 = clamp(cy - vh / 2, 0, SRC_H - vh)
    return src.transform(
        (W, H),
        Image.Transform.EXTENT,
        (x0, y0, x0 + vw, y0 + vh),
        resample=Image.Resampling.BICUBIC,
    )


def to_screen(x: float, y: float, cx: float, cy: float, zoom: float):
    zoom = max(1.0, zoom)
    vw, vh = SRC_W / zoom, SRC_H / zoom
    x0 = clamp(cx - vw / 2, 0, SRC_W - vw)
    y0 = clamp(cy - vh / 2, 0, SRC_H - vh)
    return (x - x0) * W / vw, (y - y0) * H / vh, W / vw


def add_glow_circle(frame: Image.Image, cx: float, cy: float, radius: float, alpha: float, color=GOLD):
    if alpha <= 0.01 or radius <= 1:
        return frame
    base = frame.convert("RGBA")
    glow = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    for k, wmul in ((1.0, 16), (0.86, 10), (0.72, 6)):
        rr = radius * k
        d.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), outline=(*color, int(225 * alpha)), width=wmul)
    glow = glow.filter(ImageFilter.GaussianBlur(18))
    base.alpha_composite(glow)
    crisp = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(crisp)
    rr = radius
    d.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), outline=(*color, int(255 * alpha)), width=6)
    base.alpha_composite(crisp)
    return base.convert("RGB")


def add_glow_rect(frame: Image.Image, box, radius: float, alpha: float, color=GOLD):
    if alpha <= 0.01:
        return frame
    base = frame.convert("RGBA")
    x1, y1, x2, y2 = box
    glow = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    for grow, wmul in ((12, 18), (6, 12)):
        d.rounded_rectangle(
            (x1 - grow, y1 - grow, x2 + grow, y2 + grow),
            radius=radius + grow,
            outline=(*color, int(230 * alpha)),
            width=wmul,
        )
    glow = glow.filter(ImageFilter.GaussianBlur(16))
    base.alpha_composite(glow)
    crisp = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(crisp)
    d.rounded_rectangle((x1, y1, x2, y2), radius=radius, outline=(*color, int(255 * alpha)), width=6)
    base.alpha_composite(crisp)
    return base.convert("RGB")


def add_red_outline(frame: Image.Image, box, radius: float, alpha: float, scale: float = 1.0, dx: float = 0.0, dy: float = 0.0):
    if alpha <= 0.01:
        return frame
    base = frame.convert("RGBA")
    x1, y1, x2, y2 = box
    cx, cy = (x1 + x2) / 2 + dx, (y1 + y2) / 2 + dy
    hw, hh = (x2 - x1) * scale / 2, (y2 - y1) * scale / 2
    bx = (cx - hw, cy - hh, cx + hw, cy + hh)
    glow = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    d.rounded_rectangle(
        (bx[0] - 4, bx[1] - 4, bx[2] + 4, bx[3] + 4),
        radius=radius + 4,
        outline=(*RED, int(210 * alpha)),
        width=14,
    )
    glow = glow.filter(ImageFilter.GaussianBlur(12))
    base.alpha_composite(glow)
    crisp = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(crisp)
    d.rounded_rectangle(bx, radius=radius, outline=(*RED, int(255 * alpha)), width=6)
    base.alpha_composite(crisp)
    return base.convert("RGB")


def add_tap(frame: Image.Image, x: float, y: float, progress: float):
    if progress < 0 or progress > 1:
        return frame
    base = frame.convert("RGBA")
    overlay = Image.new("RGBA", frame.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    # expanding rings
    for delay, maxr in ((0.0, 86.0), (0.18, 62.0)):
        p = clamp((progress - delay) / (1.0 - delay), 0.0, 1.0)
        if p <= 0:
            continue
        r = 18 + (maxr - 18) * ease_out(p)
        a = int(210 * (1.0 - p))
        d.ellipse((x - r, y - r, x + r, y + r), outline=(*WHITE, a), width=5)
    # finger dot
    press = math.sin(math.pi * clamp(progress * 1.3, 0.0, 1.0))
    r = 22 - 5 * press
    a = int(235 * (1.0 - 0.55 * progress))
    d.ellipse((x - r, y - r, x + r, y + r), fill=(*WHITE, a))
    d.ellipse((x - r + 4, y - r + 4, x + r - 4, y + r - 4), fill=(*GREEN, int(a * 0.55)))
    base.alpha_composite(overlay)
    return base.convert("RGB")


def fade_to(frame: Image.Image, color, amount: float) -> Image.Image:
    amount = clamp(amount, 0.0, 1.0)
    if amount <= 0:
        return frame
    solid = Image.new("RGB", frame.size, color)
    return Image.blend(frame, solid, amount)


# Targets in cropped source coordinates
GEAR = (1103.0, 129.0)  # settings gear center (crop top 90)
GEAR_R = 98.0
KEY_BTN_BOX = (678.0, 475.0 - 90.0, 881.0, 643.0 - 90.0)
KEY_BTN_CENTER = ((KEY_BTN_BOX[0] + KEY_BTN_BOX[2]) / 2, (KEY_BTN_BOX[1] + KEY_BTN_BOX[3]) / 2)
YELLOW_BOX = (238.0, 1272.0 - 500.0, 1026.0, 1342.0 - 500.0)
YELLOW_CENTER = ((YELLOW_BOX[0] + YELLOW_BOX[2]) / 2, (YELLOW_BOX[1] + YELLOW_BOX[3]) / 2)


def frame_scene1(t: float) -> Image.Image:
    # 0..2.75 main screen, zoom to gear at 1.65..2.3, tap at 2.28
    zoom_p = ease_in_out(seg(t, 1.65, 2.30))
    zoom = 1.0 + 0.85 * zoom_p + 0.04 * ease_in_out(seg(t, 0.4, 1.6))
    cx = 632.0 + (GEAR[0] - 632.0) * zoom_p
    cy = 842.5 + (GEAR[1] - 842.5) * zoom_p
    img = render_scene(MAIN, cx, cy, zoom)
    gx, gy, sc = to_screen(GEAR[0], GEAR[1], cx, cy, zoom)
    pulse = 0.5 + 0.5 * math.sin((t - 0.55) * 2 * math.pi / 0.9)
    glow_alpha = (0.55 + 0.45 * pulse) * ease_in_out(seg(t, 0.5, 0.9)) * (1.0 - 0.12 * zoom_p)
    img = add_glow_circle(img, gx, gy, GEAR_R * sc * (1.0 + 0.07 * pulse), glow_alpha)
    tap_p = seg(t, 2.28, 2.62)
    if 0.0 <= tap_p <= 1.0:
        img = add_tap(img, gx, gy, tap_p)
    return img


def frame_scene2(t: float) -> Image.Image:
    # scene 2 active from 2.75; local time
    lt = t - 2.75
    zoom_p = ease_in_out(seg(lt, 1.45, 2.05))
    zoom = 1.0 + 0.85 * zoom_p + 0.03 * ease_in_out(seg(lt, 0.0, 1.2))
    cx = 632.0 + (KEY_BTN_CENTER[0] - 632.0) * zoom_p
    cy = 842.5 + (KEY_BTN_CENTER[1] - 842.5) * zoom_p
    img = render_scene(SETTINGS, cx, cy, zoom)
    x1, y1, sc = to_screen(KEY_BTN_BOX[0], KEY_BTN_BOX[1], cx, cy, zoom)
    x2, y2, _ = to_screen(KEY_BTN_BOX[2], KEY_BTN_BOX[3], cx, cy, zoom)
    pad = 8 * sc
    box = (x1 - pad, y1 - pad, x2 + pad, y2 + pad)
    pulse = 0.5 + 0.5 * math.sin((lt - 0.45) * 2 * math.pi / 0.85)
    glow_alpha = (0.55 + 0.45 * pulse) * ease_in_out(seg(lt, 0.35, 0.75)) * (1.0 - 0.12 * zoom_p)
    img = add_glow_rect(img, box, 20 * sc, glow_alpha)
    tap_p = seg(lt, 2.02, 2.36)
    if 0.0 <= tap_p <= 1.0:
        kx, ky, _ = to_screen(KEY_BTN_CENTER[0], KEY_BTN_CENTER[1], cx, cy, zoom)
        img = add_tap(img, kx, ky, tap_p)
    return img


def frame_scene3(t: float) -> Image.Image:
    # scene 3 active from 5.25; local time
    lt = t - 5.25
    zoom_p = ease_in_out(seg(lt, 0.25, 4.8))
    zoom = 1.0 + 0.10 * zoom_p
    cx = 632.0 + (YELLOW_CENTER[0] - 632.0) * 0.55 * zoom_p
    cy = 842.5 + (YELLOW_CENTER[1] - 842.5) * 0.55 * zoom_p
    img = render_scene(KEY, cx, cy, zoom)
    x1, y1, sc = to_screen(YELLOW_BOX[0], YELLOW_BOX[1], cx, cy, zoom)
    x2, y2, _ = to_screen(YELLOW_BOX[2], YELLOW_BOX[3], cx, cy, zoom)
    pad_x, pad_y = 14 * sc, 12 * sc
    box = (x1 - pad_x, y1 - pad_y, x2 + pad_x, y2 + pad_y)
    appear = ease_in_out(seg(lt, 0.55, 0.95))
    pulse = 0.5 + 0.5 * math.sin((lt - 0.8) * 2 * math.pi / 0.9)
    alpha = appear * (0.45 + 0.55 * pulse)
    scale = 1.0 + 0.018 * pulse
    dx = 1.5 * math.sin((lt - 0.8) * 2 * math.pi / 1.8)
    dy = 1.0 * math.sin((lt - 0.8) * 2 * math.pi / 1.35)
    img = add_red_outline(img, box, 18 * sc, alpha, scale=scale, dx=dx, dy=dy)
    return img


def composite(t: float) -> Image.Image:
    # transitions
    if t < 2.75:
        img = frame_scene1(t)
    elif t < 3.15:
        p = ease_in_out(seg(t, 2.75, 3.15))
        a = frame_scene1(t)
        b = frame_scene2(t)
        img = Image.blend(a, b, p)
    elif t < 5.25:
        img = frame_scene2(t)
    elif t < 5.65:
        p = ease_in_out(seg(t, 5.25, 5.65))
        a = frame_scene2(t)
        b = frame_scene3(t)
        img = Image.blend(a, b, p)
    else:
        img = frame_scene3(t)

    # fade in from dark and fade out to dark for seamless loop
    if t < 0.45:
        img = fade_to(img, DARK, 1.0 - ease_in_out(seg(t, 0.0, 0.45)))
    if t > DURATION - 0.75:
        img = fade_to(img, DARK, ease_in_out(seg(t, DURATION - 0.75, DURATION - 0.05)))
    return img


def main():
    cmd = [
        "ffmpeg", "-y", "-loglevel", "error",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
        "-c:v", "libx264", "-pix_fmt", "yuv420p", "-profile:v", "main", "-level", "4.0",
        "-crf", "23", "-preset", "medium", "-movflags", "+faststart", "-an",
        str(OUT),
    ]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    assert proc.stdin is not None
    for i in range(FRAMES):
        t = i / FPS
        img = composite(t)
        proc.stdin.write(img.tobytes())
        if i % 60 == 0:
            print(f"frame {i}/{FRAMES} t={t:.2f}s", flush=True)
    proc.stdin.close()
    rc = proc.wait()
    if rc != 0:
        raise SystemExit(f"ffmpeg failed: {rc}")
    print("done:", OUT, OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
