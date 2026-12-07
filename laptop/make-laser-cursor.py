#!/usr/bin/env python3
"""Generate a 'pocket-laser' Xcursor theme: a glowing red dot, hotspot in the centre.

Every common cursor name points at the same image, so the dot stays a dot
whether the pointer is over text, a link, or a resize edge.
Usage: make-laser-cursor.py [output-dir]   (default ~/.local/share/icons/pocket-laser)
"""
import math, os, struct, sys

SIZES = (32, 48, 64, 96, 128)
NAMES = """default left_ptr arrow top_left_arrow pointer hand hand1 hand2 pointing_hand
text xterm ibeam vertical-text crosshair cross tcross cell grab grabbing openhand
closedhand fleur move all-scroll size_all wait watch progress left_ptr_watch
half-busy help question_arrow whats_this context-menu not-allowed no-drop
forbidden crossed_circle copy alias dnd-move dnd-copy dnd-link col-resize
row-resize sb_h_double_arrow sb_v_double_arrow ew-resize ns-resize nesw-resize
nwse-resize e-resize w-resize n-resize s-resize ne-resize nw-resize se-resize
sw-resize size_hor size_ver size_bdiag size_fdiag right_side left_side top_side
bottom_side top_left_corner top_right_corner bottom_left_corner
bottom_right_corner zoom-in zoom-out""".split()

def image(size):
    """Premultiplied ARGB pixels: solid red core, white-hot centre, soft red glow."""
    c = (size - 1) / 2
    core, glow = size * 0.16, size * 0.5
    px = []
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - c, y - c)
            if d <= core:
                t = d / core                                  # 0 centre .. 1 edge
                r, g, b, a = 255, int(170 * (1 - t) ** 2 + 30), int(150 * (1 - t) ** 2 + 20), 255
                a = int(255 * min(1, (core - d) + 1))         # anti-aliased edge
            elif d <= glow:
                t = (d - core) / (glow - core)
                r, g, b, a = 255, 40, 30, int(150 * (1 - t) ** 2.2)
            else:
                r = g = b = a = 0
            k = a / 255
            px.append((a << 24) | (int(r * k) << 16) | (int(g * k) << 8) | int(b * k))
    return px

def xcursor():
    imgs = [(s, image(s)) for s in SIZES]
    out = bytearray(struct.pack("<4sIII", b"Xcur", 16, 0x10000, len(imgs)))
    pos = 16 + 12 * len(imgs)
    for s, px in imgs:
        out += struct.pack("<III", 0xFFFD0002, s, pos)
        pos += 36 + 4 * len(px)
    for s, px in imgs:
        out += struct.pack("<IIIIIIIII", 36, 0xFFFD0002, s, 1, s, s, s // 2, s // 2, 0)
        out += struct.pack(f"<{len(px)}I", *px)
    return bytes(out)

dest = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/.local/share/icons/pocket-laser")
cur = os.path.join(dest, "cursors")
os.makedirs(cur, exist_ok=True)
with open(os.path.join(cur, "default"), "wb") as f:
    f.write(xcursor())
for n in NAMES[1:]:
    p = os.path.join(cur, n)
    if os.path.lexists(p): os.remove(p)
    os.symlink("default", p)
with open(os.path.join(dest, "index.theme"), "w") as f:
    f.write("[Icon Theme]\nName=Pocket Laser\nComment=Red laser dot (Pocket Presenter)\n")
print(f"wrote {dest} ({len(NAMES)} cursor names)")
