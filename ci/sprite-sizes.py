# Lists the size and scaling of Minecraft's own HUD sprites, so ours can be drawn to match. Sizes only, no pictures.
import glob, os, re, struct, zipfile
for j in glob.glob(os.path.expanduser('~/.gradle/**/*.jar'), recursive=True) + glob.glob('mod/.gradle/**/*.jar', recursive=True):
    if 'minecraft' not in j: continue
    try: z = zipfile.ZipFile(j)
    except Exception: continue
    names = [n for n in z.namelist() if re.search(r'gui/sprites/(hud/|toast/|tooltip/|boss_bar/)', n) and '/heart/' not in n]
    if not names: continue
    print('sprites from', os.path.basename(j))
    for n in sorted(names):
        d = z.read(n)
        print(n.split('sprites/')[1], struct.unpack('>II', d[16:24]) if n.endswith('.png') else ' '.join(d.decode().split()))
    break
