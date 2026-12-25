# Draws a page recorded by CoreTests as a picture: python3 preview.py page.txt out.png [background.png]
import sys
from PIL import Image, ImageDraw, ImageFont
S = 3
W, H = 640 * S, 360 * S
im = (Image.open(sys.argv[3]).convert("RGB").resize((W, H)) if len(sys.argv) > 3 else Image.new("RGB", (W, H), (70, 100, 70)))
wide = lambda c: 2 if c in "i!,.:;|'" else 3 if c == "l" else 4 if c in " tI[]" else 5 if c in 'fk"(){}<>' else 6
texts = []
def flush():
    global im
    d = ImageDraw.Draw(im, "RGBA")
    for x, y, size, c, s in texts:
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf", round(8.6 * size * S))
        for ch in s:
            d.text((x * S, (y - .8) * S), ch, font=f, fill=c); x += wide(ch) * size
    texts.clear()
for line in open(sys.argv[1]):
    p = line.rstrip("\n").split(" ")
    if p[0] == "L": flush()
    elif p[0] == "R":
        x, y, w, h, r, g, b, a = map(float, p[1:9])
        box = [round(x * S), round(y * S), max(round(x * S) + 1, round((x + w) * S)) - 1, max(round(y * S) + 1, round((y + h) * S)) - 1]
        ImageDraw.Draw(im, "RGBA").rectangle(box, fill=(round(r * 255), round(g * 255), round(b * 255), round(a * 255)))
    else:
        v = list(map(float, p[1:8])); texts.append((v[0], v[1], v[2], tuple(round(q * 255) for q in v[3:7]), " ".join(p[8:])))
flush(); im.save(sys.argv[2])
