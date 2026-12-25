# Turns the 48px icon PNGs into rows of same-brightness pixels, which the game can draw as plain rectangles.
import sys, re
from PIL import Image
src, modcpp, out = sys.argv[1:4]
N = 16
names = re.findall(r'(?:add\(Cat::\w+, |troll\()"([^"]+)"', open(modcpp).read())
extra = ["Combat","Movement","Visual","Player","World","Troll","Active","Search","Close"]
alias = {"regeneration":"heal","always-day":"fullbright","clear-skies":"fake-lightning"}
level = lambda a: 3 if a > 150 else 1 if a > 60 else 0
rows, table = [], []
for n in names + extra:
    slug = n.lower().replace(" ", "-")
    im = Image.open(f"{src}/{alias.get(slug, slug)}.png").convert("RGBA").getchannel("A").resize((N, N), Image.LANCZOS)
    start = len(rows)
    for y in range(N):
        x = 0
        while x < N:
            q = level(im.getpixel((x, y))); e = x + 1
            while e < N and level(im.getpixel((e, y))) == q: e += 1
            if q: rows.append((x, y, e - x, q))
            x = e
    table.append((n, start, len(rows) - start))
with open(out, "w") as f:
    f.write("// Made by tools/icons.py from Lucide icons (ISC license, see licenses/lucide.txt).\n#include \"gui/Icons.h\"\n\nnamespace ns::gui {\n")
    f.write(f"int const iconSize = {N};\nIconRun const iconRuns[] = {{\n")
    for i in range(0, len(rows), 12): f.write("    " + "".join("{%d,%d,%d,%d}," % r for r in rows[i:i+12]) + "\n")
    f.write("};\nIconEntry const icons[] = {\n")
    for n, s, c in table: f.write(f'    {{"{n}", {s}, {c}}},\n')
    f.write(f"}};\nint const iconCount = {len(table)};\n}} // namespace ns::gui\n")
print(len(table), "icons,", len(rows), "runs, most", max(t[2] for t in table))
