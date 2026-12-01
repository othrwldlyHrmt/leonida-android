"""Copy the guide into the app's web folder and adjust the wording for a phone. Usage: prepare_web.py GUIDE_DIR OUT_DIR OVERLAY_DIR"""
import glob, io, os, shutil, sys
from concurrent.futures import ProcessPoolExecutor

guide, out, overlay = sys.argv[1:4]
QUALITY = int(os.environ.get('TILE_QUALITY', '60'))
shutil.rmtree(out, ignore_errors=True)
skip = shutil.ignore_patterns('.git', '.github', '.gitignore', '.nojekyll', 'node_modules', 'tools', '__pycache__')
os.makedirs(out)
for name in ('index.html', 'atlas.html'):
    shutil.copy(os.path.join(guide, name), out)
for name in ('assets', 'map'):
    shutil.copytree(os.path.join(guide, name), os.path.join(out, name), ignore=skip)
for name in ('app.js', 'app.css'):
    shutil.copy(os.path.join(overlay, name), os.path.join(out, 'assets', name))

def edit(file, changes):
    path = os.path.join(out, file)
    with open(path, encoding='utf-8') as f:
        text = f.read()
    for old, new in changes:
        if old not in text:
            sys.exit(f'{file}: expected text not found: {old!r}. The guide changed; update prepare_web.py.')
        text = text.replace(old, new, 1)
    with open(path, 'w', encoding='utf-8') as f:
        f.write(text)

edit('index.html', [
    ('</head>', '<link rel="stylesheet" href="assets/app.css">\n</head>'),
    ('</body>', '<script src="assets/app.js"></script>\n</body>'),
    ('The map works offline after the one-time setup.', 'Works without internet.'),
    ('search with <b>/</b>, and click a marker to mark it found. Right-click to drop your own pin.',
     'search, and tap a marker to mark it found. Long-press to drop your own pin.'),
    ('Saved in this browser only.', 'Saved on this phone only.'),
    ('Copy captures from your PS5 to this PC, then add them here with a caption. They are stored in this browser and',
     'Get captures from your PS5 onto this phone, then add them here with a caption. They are stored in this app and'),
])
edit('atlas.html', [
    ('</head>', '<link rel="stylesheet" href="assets/app.css">\n</head>'),
    ('Right-click (or long-press)', 'Long-press'),
])
edit('assets/guide.js', [('Replace the progress in this browser with this backup?', 'Replace the progress in this app with this backup?')])
edit('assets/atlas.js', [('Found (click to undo)', 'Found (tap to undo)')])
edit('index.html', [('placeholder="Search everything: Thrax, revolver, flamingo"', 'placeholder="Search the guide"')])

# Re-compress the map pictures so the app is small enough to share. The files keep their names;
# Android recognises the picture type from the file's contents. TILE_QUALITY=0 keeps the originals.
def shrink(path):
    from PIL import Image
    buffer = io.BytesIO()
    with Image.open(path) as picture:
        picture.convert('RGB').save(buffer, 'WEBP', quality=QUALITY, method=6)
    if buffer.tell() < os.path.getsize(path):
        with open(path, 'wb') as f:
            f.write(buffer.getvalue())

if QUALITY:
    tiles = glob.glob(os.path.join(out, 'map', 'tiles', '*', '*.jpg'))
    print(f'Compressing {len(tiles)} map tiles (quality {QUALITY})...')
    with ProcessPoolExecutor() as pool:
        list(pool.map(shrink, tiles, chunksize=100))
    note = 'Changes for the Leonida Guide app: tile pictures re-compressed to WebP.\n'
    with open(os.path.join(out, 'map', 'tiles', 'CHANGES.txt'), 'w', encoding='utf-8') as f:
        f.write(note)
    edit('index.html', [('Tiles and landmarks: gtadb.org and contributors (CC BY 4.0).',
                         'Tiles and landmarks: gtadb.org and contributors (CC BY 4.0); tiles re-compressed for this app.')])
    edit('atlas.html', [('>CC BY 4.0</a>', '>CC BY 4.0</a> (tiles re-compressed)')])
