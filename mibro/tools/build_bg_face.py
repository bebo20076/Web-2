#!/usr/bin/env python3
# Build a Mibro Watch Lite3 watch-face zip: replace the wf_50154 background
# with your own 360x360 image, encoded with our pure-Python SiFli ezip encoder.
# Usage: python build_bg_face.py your_image.png face_dir out.zip
# (face_dir = an unzipped original wf_50154 face folder)
import sys, os, zipfile, numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ezip_encode import encode_ezip
img = np.asarray(Image.open(sys.argv[1]).convert('RGB').resize((360,360)))
enc = encode_ezip(img)
face, out = sys.argv[2], sys.argv[3]
for d,_,fs in os.walk(face):
    for f in fs:
        if f.endswith('_bg.bin'): open(os.path.join(d,f),'wb').write(enc)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
    for d,_,fs in os.walk(face):
        for f in fs: z.write(os.path.join(d,f), os.path.relpath(os.path.join(d,f),face))
print('wrote', out, '(bg', len(enc), 'bytes)')
