#!/usr/bin/env python3
"""
绘制 ShadowFish 默认主题「和风像素」的全部贴图（调色板和画法沿用 ShadowShop / ShadowAuction 的 wafu 主题），
并打成资源包：

    python3 tools/themes/draw_wafu_fish.py [输出目录] [--preview 预览目录]

- 拆开的贴图写到仓库的 resourcepack/assets/shadowui/textures/gui/shadowfish/wafu/（入库，插件测试会核对
  代码里用到的贴图名都画了）；
- 资源包 ShadowFish-wafu-1.12.2.zip 写到输出目录（默认 plugin/src/main/resources/resourcepack/，
  打进插件 jar，第一次启动时放到 plugins/ShadowFish/resourcepack/）。
菜单贴图按面板里组件的实际大小画（1 个贴图像素 = 1 个界面像素）；HUD 的图片组件会把贴图拉伸到组件大小，
所以条子类的贴图也按实际大小画。只依赖 Pillow；随机纹理用固定种子，重复运行结果完全一样。
"""
import io
import json
import os
import random
import sys
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_OUT = os.path.join(HERE, "..", "..", "plugin", "src", "main", "resources", "resourcepack")
UNPACKED = os.path.join(HERE, "..", "..", "resourcepack")
SUBDIR = "assets/shadowui/textures/gui/shadowfish/wafu"

# ---------------------------------------------------------------- 调色板（和 ShadowMap wafu_pixel 一致）
PAL = {
    ".": None,
    "k": (0x2A, 0x24, 0x21, 255),  # 墨
    "K": (0x14, 0x10, 0x0E, 255),  # 浓墨
    "r": (0xD2, 0x46, 0x2C, 255),  # 朱
    "R": (0x9E, 0x2B, 0x1B, 255),  # 朱（暗）
    "h": (0xEC, 0x74, 0x4E, 255),  # 朱（亮）
    "g": (0xD9, 0xA9, 0x34, 255),  # 金
    "G": (0x9C, 0x74, 0x20, 255),  # 金（暗）
    "y": (0xF6, 0xD8, 0x72, 255),  # 金（亮）
    "p": (0xF4, 0xB6, 0xC2, 255),  # 樱
    "P": (0xDE, 0x84, 0x9B, 255),  # 樱（深）
    "l": (0xFC, 0xE4, 0xEA, 255),  # 樱（浅）
    "w": (0xEF, 0xE4, 0xC8, 255),  # 和纸
    "W": (0xD9, 0xCB, 0xA6, 255),  # 和纸（阴影）
    "s": (0xBF, 0xAE, 0x86, 255),  # 和纸（深）
    "n": (0x2B, 0x3A, 0x67, 255),  # 藏青
    "N": (0x1A, 0x23, 0x42, 255),  # 藏青（暗）
    "b": (0x4F, 0x9F, 0xB0, 255),  # 浅葱
    "e": (0xFF, 0xF4, 0xE0, 255),  # 白
    "m": (0x4F, 0x7A, 0x4A, 255),  # 松
    "M": (0x34, 0x55, 0x31, 255),  # 松（暗）
}
INK = PAL["k"]

def grid(rows):
    h = len(rows)
    w = max(len(r) for r in rows)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            col = PAL[c]
            if col is not None:
                px[x, y] = col
    return img


def outline(img, color=INK):
    w, h = img.size
    out = Image.new("RGBA", (w + 2, h + 2), (0, 0, 0, 0))
    out.paste(img, (1, 1))
    src = out.copy().load()
    px = out.load()
    for y in range(h + 2):
        for x in range(w + 2):
            if src[x, y][3] != 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w + 2 and 0 <= ny < h + 2 and src[nx, ny][3] != 0:
                    px[x, y] = color
                    break
    return out


def washi_pixel(rnd, base="w"):
    v = rnd.random()
    if v < 0.10:
        return PAL["W"]
    if v < 0.13:
        return PAL["s"]
    if v > 0.97:
        return (0xF8, 0xF0, 0xDA, 255)
    return PAL[base]


def lacquer(rnd, calm=False):
    """朱漆木纹；calm 时纹理少一些（按钮上用，文字更好认）。"""
    v = rnd.random()
    if v < (0.05 if calm else 0.12):
        return PAL["R"]
    if v > (0.97 if calm else 0.93):
        return PAL["h"]
    return PAL["r"]


# ---------------------------------------------------------------- 小图标

LANTERN = outline(grid([
    "..GyyG..",
    "rrrrrrrr",
    "rhhrrrRr",
    "kkkkkkkk",
    "rhrrrrRr",
    "rhrrrrRr",
    "kkkkkkkk",
    "rhrrrrRR",
    ".rrrrRR.",
    "..GggG..",
]))

SAKURA = outline(grid([
    "....pp....",
    "...plpP...",
    ".pp.pp.pp.",
    "plpppppplP",
    "PppppgpppP",
    ".Pppgygpp.",
    "..ppPgPpp.",
    ".plpP.Pplp",
    ".pppP.Pppp",
    "..PP...PP.",
]))

# 福袋（待领取）
ICON_CLAIM = outline(grid([
    "...gyg....",
    "...gGg....",
    "..rrrrr...",
    ".rhrrrrR..",
    "rhrrgrrrR.",
    "rhrgygrrRR",
    "rrrrgrrrRR",
    "rrrrrrrRRR",
    ".rRRRRRRR.",
    "..RRRRRR..",
]))



def paste(dst, img, x, y):
    dst.alpha_composite(img, (x, y))



# 小判（金币）
KOBAN = outline(grid([
    "..gggggg..",
    ".gyyyyyyg.",
    "gyyGGGGygG",
    "gyyyyyyygG",
    "gyGGGGGygG",
    "gyyyyyyygG",
    "gyGGGGGygG",
    "gyyyyyyygG",
    ".gggggggG.",
    "..GGGGGG..",
]))


def hline(img, x0, x1, y, ch):
    px = img.load()
    for x in range(x0, x1):
        px[x, y] = PAL[ch]


def vline(img, x, y0, y1, ch):
    px = img.load()
    for y in range(y0, y1):
        px[x, y] = PAL[ch]


def petals(img, area, n, seed):
    """和纸上飘几片很淡的樱花瓣（不挡文字）。"""
    x0, y0, x1, y1 = area
    px = img.load()
    rnd = random.Random(seed)
    for _ in range(n):
        x = rnd.randrange(x0, x1 - 1)
        y = rnd.randrange(y0, y1 - 1)
        px[x, y] = PAL["l"]
        px[x + 1, y] = PAL["p"]


def lacquer_button(size, state, seed):
    """朱漆大按钮：墨线圆角外框，金线内框，按下时整体下移 1 像素、颜色变暗；不可用时是暗和纸。"""
    w, h = size
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(seed)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            if (x in (0, w - 1)) and (y in (0, h - 1)):
                continue
            if d == 0:
                c = PAL["K"]
                if state == "hover":
                    c = PAL["G"]
            elif state == "disabled":
                c = washi_pixel(rnd, "W")
                if d == 1 and (y == h - 2 or x == w - 2):
                    c = PAL["s"]
            elif d == 1:
                if state == "pressed":
                    c = PAL["R"] if y <= 1 or x == 1 else PAL["G"]
                elif y == 1 or x == 1:
                    c = PAL["y"] if state == "hover" else PAL["g"]
                else:
                    c = PAL["G"]
            else:
                c = lacquer(rnd, calm=True)
                if state == "hover" and rnd.random() < 0.25:
                    c = PAL["h"]
                if state == "pressed":
                    c = PAL["R"] if rnd.random() < 0.5 else PAL["r"]
                    if y == 2:
                        c = PAL["K"]
                elif y == 2 and 2 < x < w - 3:
                    c = PAL["h"]
            px[x, y] = c
    return img


def tile(w, h, state, seed):
    """物品格子：和纸底，墨线框；悬停时金框、底色偏樱粉。"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(seed)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            if d == 0:
                c = PAL["g"] if state == "hover" else PAL["W"]
            elif d == 1:
                c = PAL["G"] if state == "hover" else PAL["s"] if (x == w - 2 or y == h - 2) else PAL["e"]
            else:
                c = PAL["l"] if state == "hover" and rnd.random() < 0.55 else washi_pixel(rnd, "w")
            px[x, y] = c
    return img


def png_bytes(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def write_zip(path, files):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        for name in sorted(files):
            info = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, files[name])



# ---------------------------------------------------------------- 钓鱼用的小图

def _koi(body, spot, eye="k"):
    rows = [
        "....SSS...",
        "S..SBBBSS.",
        "SS.BBBSSEB",
        "SSSBBBBBBB",
        "SS.BBSSBBB",
        "S..SBBBBS.",
        "....SS....",
        "..........",
    ]
    return outline(grid([r.replace("B", body).replace("S", spot).replace("E", eye) for r in rows]))


KOI = _koi("e", "r")          # 红白锦鲤（歇气）
KOI_PULL = _koi("h", "R")     # 挣扎时整条发红
WAVE = outline(grid([
    "..bbb...",
    ".beeeb..",
    "bebbbeb.",
    "bbnnnbbb",
]))
QMARK = [
    ".eee.",
    "e...e",
    "....e",
    "..ee.",
    "..e..",
    ".....",
    "..e..",
]


# ---------------------------------------------------------------- 菜单面板（ShadowUI 1.12.2）

PW, PH = 300, 190
PB = 4            # 边框宽
BAND = (4, 20)    # 标题栏（标题文字 y=5）
SIDE = 70         # 左边页签栏右边线 x


def small_corners(img):
    W, H = img.size
    px = img.load()
    corner = ["KKKKKK", "KyyygG", "KyggG.", "KygG..", "KgG...", "KG...."]
    for fx, fy in ((False, False), (True, False), (False, True), (True, True)):
        for cy, row in enumerate(corner):
            for cx, ch in enumerate(row):
                col = PAL.get(ch)
                if col is None:
                    continue
                if (fx or fy) and ch == "y":
                    col = PAL["g"]
                px[W - 1 - cx if fx else cx, H - 1 - cy if fy else cy] = col


def panel_bg():
    """朱漆细边框 + 藏青标题栏 + 和纸底；左边页签栏是深一点的和纸，右边一道墨线 + 金线；角上金具。"""
    img = Image.new("RGBA", (PW, PH), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(101)
    for y in range(PH):
        for x in range(PW):
            d = min(x, y, PW - 1 - x, PH - 1 - y)
            if d < PB:
                c = PAL["K"] if d == 0 else PAL["g"] if d == 3 else lacquer(rnd)
            elif BAND[0] <= y < BAND[1]:
                if y == BAND[1] - 1:
                    c = PAL["K"]
                elif y == BAND[1] - 2:
                    c = PAL["g"]
                else:
                    c = PAL["N"] if rnd.random() < 0.2 else PAL["n"]
            elif x < SIDE:
                c = washi_pixel(rnd, "W")
            else:
                c = washi_pixel(rnd)
            px[x, y] = c
    vline(img, SIDE, BAND[1], PH - PB, "k")
    vline(img, SIDE + 1, BAND[1], PH - PB, "g")
    small_corners(img)
    # 标题栏右边一只提灯（关闭按钮左边），左下角樱花，右下角浪花
    paste(img, LANTERN, PW - 34, 5)
    paste(img, SAKURA, 28, PH - PB - SAKURA.size[1] - 2)
    paste(img, WAVE, PW - PB - WAVE.size[0] - 4, PH - PB - WAVE.size[1] - 2)
    petals(img, (SIDE + 6, 114, PW - 30, PH - 8), 9, 102)
    return img


def tab(state, seed, w=60, h=20):
    """页签 60x20：选中是朱漆（左边金条），悬停时左边一条朱色、底色偏樱粉，其余是和纸。"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(seed)
    for y in range(h):
        for x in range(w):
            if state == "on":
                c = lacquer(rnd, calm=True)
                if x < 3:
                    c = PAL["g"] if x else PAL["G"]
                if y == h - 1:
                    c = PAL["R"]
                elif y == 0:
                    c = PAL["h"]
            else:
                c = washi_pixel(rnd, "w")
                if state == "hover" and rnd.random() < 0.5:
                    c = PAL["l"]
                if y == h - 1 or x == w - 1:
                    c = PAL["s"]
                elif y == 0 or x == 0:
                    c = PAL["e"]
                if x < 3 and 0 < y < h - 1:
                    c = PAL["r"] if state == "hover" else PAL["W"]
            px[x, y] = c
    return img


def cell_selected(n=22):
    """选中框：金色双线，四角朱点，中间透明（叠在格子上）。"""
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    px = img.load()
    for y in range(n):
        for x in range(n):
            d = min(x, y, n - 1 - x, n - 1 - y)
            if d == 0:
                px[x, y] = PAL["G"]
            elif d == 1:
                px[x, y] = PAL["y"]
    for cx, cy in ((0, 0), (n - 3, 0), (0, n - 3), (n - 3, n - 3)):
        for dy in range(3):
            for dx in range(3):
                px[cx + dx, cy + dy] = PAL["r"] if (dx, dy) != (1, 1) else PAL["h"]
    return img


def cell_locked(n=16):
    """没钓到过的鱼：墨色剪影方块 + 问号。"""
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    px = img.load()
    for y in range(1, n - 1):
        for x in range(1, n - 1):
            px[x, y] = (0x2A, 0x24, 0x21, 200)
    for y, row in enumerate(QMARK):
        for x, ch in enumerate(row):
            if ch == "e":
                px[5 + x, 4 + y] = PAL["W"]
    return img


def inset_bar(w, h, seed):
    """凹槽：上左墨线，下右亮线，里面暗和纸。"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(seed)
    for y in range(h):
        for x in range(w):
            if y == 0 or x == 0:
                c = PAL["k"]
            elif y == h - 1 or x == w - 1:
                c = PAL["e"]
            else:
                c = washi_pixel(rnd, "W") if rnd.random() < 0.5 else PAL["s"]
            px[x, y] = c
    return img


def fill_bar(w, h, light, base, dark):
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y in range(h):
        for x in range(w):
            if y == 0:
                c = PAL[light]
            elif y == h - 1:
                c = PAL[dark]
            else:
                c = PAL[base]
                if y == 1 and x % 6 == 0:
                    c = PAL[light]
            px[x, y] = c
    return img


BUTTONS = [(14, 14), (22, 14), (60, 16)]


def panel_textures():
    files = {
        "panel": panel_bg(),
        "tab_on": tab("on", 43),
        "tab_off": tab("off", 43),
        "tab_hover": tab("hover", 43),
        "cell": tile(22, 22, "normal", 41),
        "cell_hover": tile(22, 22, "hover", 41),
        "cell_sel": cell_selected(),
        "cell_locked": cell_locked(),
        "bar_bg": inset_bar(200, 8, 44),
        "bar_fill": fill_bar(198, 6, "y", "g", "G"),
    }
    for i, (w, h) in enumerate(BUTTONS):
        for state in ("normal", "hover", "pressed", "disabled"):
            files["btn_%dx%d_%s" % (w, h, state)] = lacquer_button((w, h), state, 50 + i)
    return files


# ---------------------------------------------------------------- 搏鱼 HUD（ShadowUI 声明式 HUD）

HW, HH = 200, 54
TRACK_W = 152


def hud_panel():
    """和纸底的小卷轴：上下两道朱漆细条，左右墨边，角上金具；底色稍透明一点，不太挡视线。"""
    img = Image.new("RGBA", (HW, HH), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(201)
    for y in range(HH):
        for x in range(HW):
            d = min(x, y, HW - 1 - x, HH - 1 - y)
            if d == 0:
                c = PAL["K"]
            elif d == 1:
                c = lacquer(rnd, calm=True)
            elif d == 2:
                c = PAL["g"]
            else:
                c = washi_pixel(rnd)
                c = (c[0], c[1], c[2], 236)
            px[x, y] = c
    small_corners(img)
    # 名字下面一道淡墨线
    for x in range(8, HW - 8):
        if x % 2 == 0:
            px[x, 15] = PAL["s"]
    return img


def hud_track():
    """水面：浅葱色，白色浪纹，上下墨线。鱼的小图在上面左右移动。"""
    img = Image.new("RGBA", (TRACK_W, 7), (0, 0, 0, 0))
    px = img.load()
    light = (0x8F, 0xD0, 0xDC, 255)
    for y in range(7):
        for x in range(TRACK_W):
            if y in (0, 6) or x in (0, TRACK_W - 1):
                c = PAL["k"]
            elif y == 5:
                c = PAL["n"]
            else:
                c = PAL["b"]
                phase = (x + (y - 1) * 2) % 8
                if y in (2, 3) and phase in (0, 1):
                    c = PAL["e"] if y == 2 else light
            px[x, y] = c
    return img


def hud_bite():
    """咬钩提示牌：和纸，朱漆边，金线，两边提灯；字（朱红 + 墨）由 HUD 的文字组件画在中间。"""
    w, h = 120, 30
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(202)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            if (x in (0, w - 1)) and (y in (0, h - 1)):
                continue
            if d == 0:
                c = PAL["K"]
            elif d in (1, 2):
                c = lacquer(rnd)
            elif d == 3:
                c = PAL["g"]
            else:
                c = washi_pixel(rnd)
            px[x, y] = c
    paste(img, LANTERN, 6, 9)
    paste(img, LANTERN, w - 6 - LANTERN.size[0], 9)
    return img


def hud_textures():
    return {
        "hud_panel": hud_panel(),
        "hud_track": hud_track(),
        "hud_fish": KOI,
        "hud_fish_pull": KOI_PULL,
        "hud_bar_bg": inset_bar(TRACK_W, 7, 203),
        "hud_fill_ok": fill_bar(TRACK_W - 2, 5, "e", "m", "M"),
        "hud_fill_warn": fill_bar(TRACK_W - 2, 5, "y", "g", "G"),
        "hud_fill_danger": fill_bar(TRACK_W - 2, 5, "h", "r", "R"),
        "hud_fill_power": fill_bar(TRACK_W - 2, 5, "l", "P", "R"),
        "hud_bite": hud_bite(),
    }


# ---------------------------------------------------------------- 预览

def preview_menu(tex):
    """图鉴页示意：贴图按面板坐标拼起来，物品和文字用色块代替。"""
    bg = tex["panel"].copy()
    for k in range(7):
        bg.alpha_composite(tex["tab_on" if k == 2 else "tab_hover" if k == 4 else "tab_off"], (6, 24 + k * 22))
    for i in range(36):
        x, y = 78 + (i % 9) * 22, 24 + (i // 9) * 22
        bg.alpha_composite(tex["cell_hover" if i == 12 else "cell"], (x, y))
        if i < 13:
            if i % 4 == 3:
                bg.alpha_composite(tex["cell_locked"], (x + 3, y + 3))
            else:
                bg.alpha_composite(KOI if i % 2 else KOI_PULL, (x + 5, y + 6))
    bg.alpha_composite(tex["cell_sel"], (78 + 5 * 22, 24))
    px = bg.load()
    for i, w in enumerate((70, 120, 100, 110)):
        for yy in range(120 + i * 11, 127 + i * 11):
            for xx in range(78, 78 + w):
                if (xx // 3) % 3:
                    px[xx, yy] = PAL["R"] if i == 0 else PAL["k"]
    bg.alpha_composite(tex["btn_22x14_disabled"], (78, 168))
    bg.alpha_composite(tex["btn_22x14_normal"], (104, 168))
    bg.alpha_composite(tex["btn_14x14_normal"], (PW - 18, 3))
    for i in range(2):
        bg.alpha_composite(tex["btn_60x16_hover" if i == 0 else "btn_60x16_normal"], (228, 120 + i * 20))
    return bg


def preview_hud(tex):
    """搏鱼 HUD 示意：天空 + 水面背景，HUD 在屏幕下方中间，上面是咬钩提示牌。"""
    W, H = 320, 180
    img = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    px = img.load()
    for y in range(H):
        for x in range(W):
            if y < 90:
                t = y / 90.0
                px[x, y] = (int(120 + 60 * t), int(170 + 40 * t), int(230 - 10 * t), 255)
            else:
                px[x, y] = (40, 90 + (x * 7 + y * 3) % 9, 140, 255)
    img.alpha_composite(tex["hud_bite"], ((W - 120) // 2, 52))
    hx, hy = (W - HW) // 2, H - 56 - 8
    img.alpha_composite(tex["hud_panel"], (hx, hy))
    img.alpha_composite(tex["hud_track"], (hx + 40, hy + 19))
    img.alpha_composite(KOI_PULL, (hx + 40 + 70, hy + 17))
    img.alpha_composite(tex["hud_bar_bg"], (hx + 40, hy + 31))
    img.alpha_composite(tex["hud_fill_warn"].crop((0, 0, 104, 5)), (hx + 41, hy + 32))
    img.alpha_composite(tex["hud_bar_bg"], (hx + 40, hy + 43))
    img.alpha_composite(tex["hud_fill_power"].crop((0, 0, 60, 5)), (hx + 41, hy + 44))
    return img


def main(argv):
    out = os.path.abspath(argv[0] if argv and not argv[0].startswith("--") else DEFAULT_OUT)
    tex = panel_textures()
    tex.update(hud_textures())
    for k, img in tex.items():
        p = os.path.join(UNPACKED, SUBDIR, k + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        img.save(p, "PNG", optimize=True)
    files = {"pack.mcmeta": json.dumps({"pack": {"pack_format": 3,
                                                  "description": "ShadowFish 和风像素（ShadowUI 1.12.2）"}},
                                       ensure_ascii=False, indent=2).encode("utf-8"),
             "pack.png": png_bytes(KOI.resize((60, 50), Image.NEAREST))}
    for k, img in tex.items():
        files[SUBDIR + "/" + k + ".png"] = png_bytes(img)
    write_zip(os.path.join(out, "ShadowFish-wafu-1.12.2.zip"), files)
    if "--preview" in argv:
        d = argv[argv.index("--preview") + 1]
        os.makedirs(d, exist_ok=True)
        m = preview_menu(tex)
        m.resize((m.size[0] * 3, m.size[1] * 3), Image.NEAREST).save(os.path.join(d, "preview-menu.png"))
        h = preview_hud(tex)
        h.resize((h.size[0] * 3, h.size[1] * 3), Image.NEAREST).save(os.path.join(d, "preview-hud.png"))
    print("贴图 %d 张 -> %s" % (len(tex), out))


if __name__ == "__main__":
    main(sys.argv[1:])
