"""Regenerate Kasb icons from one silhouette. Requires Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

RES = Path('app/src/main/res')
WHITE = '#FFFFFF'
INK = '#050507'
TILE = '#14141D'
LINE = '#303041'
K = 'M29,22 H41 V44 L62,22 H78 L53,46 L79,74 H63 L45,54 L41,58 V74 H29 Z'
BOX = 'M24,4 H72 Q92,4 92,24 V72 Q92,92 72,92 H24 Q4,92 4,72 V24 Q4,4 24,4 Z'
FULL = 'M21,0 H75 Q96,0 96,21 V75 Q96,96 75,96 H21 Q0,96 0,75 V21 Q0,0 21,0 Z'

def path(data, color, stroke=None):
    edge = f' android:strokeColor="{stroke}" android:strokeWidth="2"' if stroke else ''
    return f'<path android:fillColor="{color}"{edge} android:pathData="{data}" />'

def vector(name, dp, size, body):
    (RES / 'drawable' / f'{name}.xml').write_text(f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{dp}dp"
    android:height="{dp}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">
    {body}
</vector>
''')

vector('kasb_mark', 96, 96, path(BOX, TILE, LINE) + '\n    ' + path(K, WHITE))
# 108dp adaptive layer: keep the letter inside the 66dp mask-safe area.
adaptive_k = '<group android:scaleX="0.86" android:scaleY="0.86" android:translateX="8" android:translateY="13">' + path(K, WHITE) + '</group>'
vector('ic_launcher_foreground', 108, 108, adaptive_k)
vector('ic_notification_k', 24, 96, path(K, WHITE))

def png(size, out, store=False):
    hi = size * 4
    img = Image.new('RGBA', (hi, hi), TILE if store else (0,0,0,0))
    draw = ImageDraw.Draw(img)
    at = lambda v: int(v / 96 * hi)
    if not store:
        draw.rounded_rectangle((at(4),at(4),at(92),at(92)), radius=at(20), fill=TILE, outline=LINE, width=max(1,at(2)))
    vertices = [(29,22),(41,22),(41,44),(62,22),(78,22),(53,46),(79,74),(63,74),(45,54),(41,58),(41,74),(29,74)]
    draw.polygon([(at(x),at(y)) for x,y in vertices], fill=WHITE)
    img = img.resize((size,size), Image.Resampling.LANCZOS)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, optimize=True)

for density, px in [('ldpi',36),('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    png(px, RES / f'mipmap-{density}' / 'ic_launcher.png')
png(512, Path('branding/play-icon-512.png'), store=True)
