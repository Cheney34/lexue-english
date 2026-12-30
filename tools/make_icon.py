#!/usr/bin/env python3
"""生成应用图标（多密度 PNG，旧链 build.sh / build.ps1 用），不依赖任何第三方素材。

Phase 1 起改为与自适应图标（res/drawable/ic_launcher_foreground.xml、
res/drawable/ic_launcher_background.xml）同一套设计：品牌蓝渐变底 + 翻开的书 + 金色四角星火。
API 26+ 实际显示的是 mipmap-anydpi-v26/ic_launcher.xml 那套矢量自适应图标，
这里生成的 PNG 只作低密度兜底与资源完整性保留，几何与配色和矢量版逐点对应。
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "res")

DENSITIES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}

# 与 res/drawable/ic_launcher_background.xml 的渐变一致（上 → 下）
BG_TOP = (0x4C, 0x6F, 0x9D)
BG_BOTTOM = (0x22, 0x36, 0x4F)

# 三项前景颜色与 ic_launcher_foreground.xml 对应
LEFT_PAGE = (255, 255, 255)
RIGHT_PAGE = (0xD9, 0xE5, 0xF6)
SPARK = (0xF0, 0xC4, 0x6A)

# 前景路径（108 单位视口，与 vector 的 pathData 相同）
# 左页 / 右页：M C L C Z；星火：四段二次贝塞尔 Q
PATHS = [
    (LEFT_PAGE, [
        ("M", 52.4, 42.6),
        ("C", 46.5, 39.2, 38.5, 38.0, 29.5, 39.4),
        ("L", 29.5, 68.6),
        ("C", 38.5, 67.2, 46.5, 68.3, 52.4, 71.9),
        ("Z",),
    ]),
    (RIGHT_PAGE, [
        ("M", 55.6, 42.6),
        ("C", 61.5, 39.2, 69.5, 38.0, 78.5, 39.4),
        ("L", 78.5, 68.6),
        ("C", 69.5, 67.2, 61.5, 68.3, 55.6, 71.9),
        ("Z",),
    ]),
    (SPARK, [
        ("M", 54.0, 23.6),
        ("Q", 54.9, 27.7, 58.5, 28.6),
        ("Q", 54.9, 29.5, 54.0, 33.6),
        ("Q", 53.1, 29.5, 49.5, 28.6),
        ("Q", 53.1, 27.7, 54.0, 23.6),
        ("Z",),
    ]),
]

# 108 视口 → PNG 像素：以 (54,54) 为中心、放大到画布的 84/108，
# 让前景在整块圆角方形里占比接近常见 Launcher 图标（自适应版由系统按 72/108 裁切）
FIT_SCALE = 108.0 / 84.0
BEZIER_STEPS = 16


def rounded_mask(size, radius):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return m


def sample_path(cmds):
    """把 M/L/C/Q/Z 折线化为一串点（108 视口坐标）。"""
    pts = []
    x = y = 0.0
    for c in cmds:
        op = c[0]
        if op in ("M", "L"):
            x, y = c[1], c[2]
            pts.append((x, y))
        elif op == "C":
            x1, y1, x2, y2, x3, y3 = c[1:]
            for i in range(1, BEZIER_STEPS + 1):
                t = i / BEZIER_STEPS
                bx = (1 - t) ** 3 * x + 3 * (1 - t) ** 2 * t * x1 + 3 * (1 - t) * t * t * x2 + t ** 3 * x3
                by = (1 - t) ** 3 * y + 3 * (1 - t) ** 2 * t * y1 + 3 * (1 - t) * t * t * y2 + t ** 3 * y3
                pts.append((bx, by))
            x, y = x3, y3
        elif op == "Q":
            x1, y1, x2, y2 = c[1:]
            for i in range(1, BEZIER_STEPS + 1):
                t = i / BEZIER_STEPS
                bx = (1 - t) ** 2 * x + 2 * (1 - t) * t * x1 + t * t * x2
                by = (1 - t) ** 2 * y + 2 * (1 - t) * t * y1 + t * t * y2
                pts.append((bx, by))
            x, y = x2, y2
    return pts


def make_icon(size):
    # 渐变背景（上 → 下，与自适应图标背景层一致）
    grad = Image.new("RGB", (1, size))
    for y in range(size):
        t = y / max(1, size - 1)
        grad.putpixel((0, y), tuple(
            int(BG_TOP[i] + (BG_BOTTOM[i] - BG_TOP[i]) * t) for i in range(3)))
    grad = grad.resize((size, size))

    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    img.paste(grad, (0, 0), rounded_mask(size, int(size * 0.22)))
    d = ImageDraw.Draw(img)

    def to_px(p):
        return ((p[0] - 54.0) * FIT_SCALE + 54.0) * size / 108.0, \
               ((p[1] - 54.0) * FIT_SCALE + 54.0) * size / 108.0

    for color, cmds in PATHS:
        d.polygon([to_px(p) for p in sample_path(cmds)], fill=color + (255,))
    return img


def main():
    for folder, px in DENSITIES.items():
        out_dir = os.path.join(RES, folder)
        os.makedirs(out_dir, exist_ok=True)
        icon = make_icon(px)
        icon.save(os.path.join(out_dir, "ic_launcher.png"), "PNG")
        print("wrote", os.path.join(out_dir, "ic_launcher.png"), px)


if __name__ == "__main__":
    main()
