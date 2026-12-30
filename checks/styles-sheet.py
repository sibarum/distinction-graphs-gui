"""Makes the tiles' pictures from what styles.txt photographed: run it from the project's folder, after that script. Needs Pillow."""
import re
from PIL import Image

SIDE = 192
ROOT = 'algcad-gui/'
names = re.findall(r'^    ([A-Z]+)\("', open('algcad-core/src/main/java/sibarum/algcad/core/Style.java', encoding='utf8').read(), re.M)
sheet = Image.new('RGB', (SIDE * len(names), SIDE))
for i, name in enumerate(names):
    shot = Image.open(f'{ROOT}target/shots/style-{name.lower()}.png').convert('RGB')
    # The ball, in the middle of the picture of a window of the usual size.
    sheet.paste(shot.crop((675, 235, 1105, 665)).resize((SIDE, SIDE), Image.LANCZOS), (i * SIDE, 0))
sheet.save(ROOT + 'src/main/resources/sibarum/algcad/styles.png', optimize=True)
