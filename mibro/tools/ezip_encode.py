import struct, zlib, os
import numpy as np
from ezip_codec import (CL_ORDER, LEN_BASE, LEN_EXTRA, DIST_BASE, DIST_EXTRA, decode_ezip)

def crc32_mpeg2(data):
    crc = 0xffffffff
    for byte in data:
        crc ^= (byte << 24) & 0xffffffff
        for _ in range(8):
            crc = ((crc << 1) ^ 0x04C11DB7) & 0xffffffff if (crc & 0x80000000) else (crc << 1) & 0xffffffff
    return crc & 0xffffffff

def len_to_sym(l):
    for i in range(28, -1, -1):
        if l >= LEN_BASE[i]:
            return 257 + i, l - LEN_BASE[i], LEN_EXTRA[i]
def dist_to_sym(dd):
    for i in range(29, -1, -1):
        if dd >= DIST_BASE[i]:
            return i, dd - DIST_BASE[i], DIST_EXTRA[i]

def lz77(data):
    out = []; n = len(data); i = 0
    pos_by_hash = {}
    def h3(p): return data[p] | (data[p+1] << 8) | (data[p+2] << 16)
    while i < n:
        best_len = 0; best_dist = 0
        if i + 3 <= n:
            key = h3(i)
            cand = pos_by_hash.get(key, [])
            for j in reversed(cand[-128:]):
                d = i - j
                l = 0; maxl = min(258, n - i)
                while l < maxl and data[j+l] == data[i+l]: l += 1
                if l > best_len: best_len = l; best_dist = d
                if best_len >= 258: break
            pos_by_hash.setdefault(key, []).append(i)
        if best_len >= 3:
            out.append(('m', best_len, best_dist))
            for k in range(i+1, min(i+best_len, n-2)):
                pos_by_hash.setdefault(h3(k), []).append(k)
            i += best_len
        else:
            out.append(('l', data[i])); i += 1
    return out

def huff_lengths(freqs, maxbits=15):
    import heapq
    syms = [s for s, f in freqs.items() if f > 0]
    if not syms: return {}
    if len(syms) == 1: return {syms[0]: 1}
    lengths = {s: 0 for s in syms}
    heap = [(freqs[s], i, [s]) for i, s in enumerate(syms)]
    heapq.heapify(heap); cnt = len(heap)
    while len(heap) > 1:
        f1, _, s1 = heapq.heappop(heap); f2, _, s2 = heapq.heappop(heap)
        for s in s1 + s2: lengths[s] += 1
        heapq.heappush(heap, (f1 + f2, cnt, s1 + s2)); cnt += 1
    maxl = max(lengths.values())
    if maxl <= maxbits:
        return lengths
    # Length-limit to maxbits while keeping Kraft == 1 (JPEG Annex K rebalance).
    bits = [0] * (maxl + 1)
    for l in lengths.values(): bits[l] += 1
    for i in range(maxl, maxbits, -1):
        while bits[i] > 0:
            j = i - 2
            while bits[j] == 0: j -= 1
            bits[i] -= 2
            bits[i - 1] += 1
            bits[j + 1] += 2
            bits[j] -= 1
    # Reassign: most frequent symbols get the shortest codes.
    order = sorted(syms, key=lambda s: (-freqs[s], s))
    newlen = {}; idx = 0
    for l in range(1, maxbits + 1):
        for _ in range(bits[l]):
            newlen[order[idx]] = l; idx += 1
    return newlen

def canon_codes(lengths):
    maxlen = max(lengths.values()) if lengths else 0
    bl = [0]*(maxlen+1)
    for l in lengths.values(): bl[l] += 1
    code = 0; nxt = [0]*(maxlen+1)
    for b in range(1, maxlen+1):
        code = (code + bl[b-1]) << 1; nxt[b] = code
    codes = {}
    for s in sorted(lengths):
        l = lengths[s]
        if l > 0: codes[s] = (nxt[l], l); nxt[l] += 1
    return codes

class BitW:
    def __init__(s): s.buf = bytearray(); s.cur = 0; s.nb = 0
    def wbit(s, b):
        s.cur |= (b & 1) << s.nb; s.nb += 1
        if s.nb == 8: s.buf.append(s.cur); s.cur = 0; s.nb = 0
    def wbits(s, v, n):
        for i in range(n): s.wbit((v >> i) & 1)
    def wcode(s, code_len):
        code, l = code_len
        for i in range(l-1, -1, -1): s.wbit((code >> i) & 1)
    def align_byte(s):
        if s.nb: s.buf.append(s.cur); s.cur = 0; s.nb = 0

def _filter_chunks(raw, w, h, bpp, rows):
    stride = w*bpp; nblk = (h+rows-1)//rows
    chunks = []; filtered_full = bytearray()
    for c in range(nblk):
        y0 = c*rows; y1 = min(h, y0+rows); chunk = bytearray()
        prev = np.zeros(stride, np.uint8)
        for y in range(y0, y1):
            cur = raw[y]
            cand = {0: cur.astype(np.int16)}
            sub = cur.astype(np.int16).copy(); sub[bpp:] = cur[bpp:].astype(np.int16) - cur[:-bpp].astype(np.int16); cand[1] = sub
            cand[2] = cur.astype(np.int16) - prev.astype(np.int16)
            _ff = os.environ.get('FORCE_FILTER')
            best = int(_ff) if _ff is not None else min(cand, key=lambda f: int(np.abs(cand[f]).sum()))
            chunk.append(best); chunk += (cand[best] & 0xff).astype(np.uint8).tobytes(); prev = cur
        chunks.append(bytes(chunk)); filtered_full += chunk
    return chunks, bytes(filtered_full), nblk

def _compress(chunks, filtered_full, w, h, bpp, rows, nblk):
    toks = [lz77(ch) for ch in chunks]
    llf = {256: 1}; df = {}
    for tk in toks:
        for t in tk:
            if t[0] == 'l': llf[t[1]] = llf.get(t[1], 0)+1
            else:
                ls, _, _ = len_to_sym(t[1]); llf[ls] = llf.get(ls, 0)+1
                ds, _, _ = dist_to_sym(t[2]); df[ds] = df.get(ds, 0)+1
    if not df: df[0] = 1
    lll = huff_lengths(llf); dll = huff_lengths(df)
    if 256 not in lll: lll[256] = 1
    HLIT = max(max(lll)+1, 257); HDIST = max(dll)+1 if dll else 1
    ll_lengths = [lll.get(i, 0) for i in range(HLIT)]
    dl_lengths = [dll.get(i, 0) for i in range(HDIST)]
    llc = canon_codes({i: ll_lengths[i] for i in range(HLIT) if ll_lengths[i] > 0})
    dlc = canon_codes({i: dl_lengths[i] for i in range(HDIST) if dl_lengths[i] > 0})
    alllens = ll_lengths + dl_lengths
    clfreq = {}
    for L in alllens: clfreq[L] = clfreq.get(L, 0)+1
    cll = huff_lengths(clfreq, maxbits=7); clc = canon_codes(cll)
    tw = BitW()
    tw.wbits(HLIT-257, 5); tw.wbits(HDIST-1, 5); tw.wbits(19-4, 4)
    for i in range(19): tw.wbits(cll.get(CL_ORDER[i], 0), 3)
    for L in alllens: tw.wcode(clc[L])
    tw.align_byte(); th = bytes(tw.buf)
    blockbins = []
    for ci, tk in enumerate(toks):
        bw = BitW(); bw.wbit(1 if ci == nblk-1 else 0); bw.wbits(2, 2)
        for t in tk:
            if t[0] == 'l': bw.wcode(llc[t[1]])
            else:
                ls, ex, eb = len_to_sym(t[1]); bw.wcode(llc[ls]); bw.wbits(ex, eb)
                ds, dx, db = dist_to_sym(t[2]); bw.wcode(dlc[ds]); bw.wbits(dx, db)
        bw.wcode(llc[256]); bw.align_byte(); blockbins.append(bytes(bw.buf))
    header_size = 24 + 4*nblk
    aligned = bytearray(th); pos = header_size + len(th); bt = []
    for b in blockbins:
        pad = (-pos) % 4; aligned += b'\x00'*pad; pos += pad
        bt.append(pos); aligned += b; pos += len(b)
    adler = zlib.adler32(filtered_full) & 0xffffffff
    out = bytearray()
    out += struct.pack('<I', 2 | (w << 10) | (h << 21))
    out += struct.pack('>I', 0)
    out += bytes([0x4c, bpp*8, 32, 0])
    out += struct.pack('>H', w) + struct.pack('>H', h)
    out += bytes([0, 0, 0, 0])
    out += struct.pack('>H', rows) + struct.pack('>H', nblk)
    for off in bt: out += struct.pack('>I', off)
    out += aligned
    out[4:8] = struct.pack('>I', len(out))
    out += struct.pack('>I', adler)
    while len(out) % 4: out.append(0)
    out += struct.pack('<I', crc32_mpeg2(bytes(out)))
    return bytes(out)

def _rgba_to_px(img_rgb, alpha):
    h, w, _ = img_rgb.shape
    a = img_rgb.astype(np.uint16)
    v = ((a[..., 0] >> 3) << 11) | ((a[..., 1] >> 2) << 5) | (a[..., 2] >> 3)
    px = np.zeros((h, w, 3), np.uint8)
    px[..., 0] = v & 0xFF; px[..., 1] = (v >> 8) & 0xFF
    px[..., 2] = 0xFF if alpha is None else alpha
    return px.reshape(h, w*3), w, h

def encode_ezip(img_rgb, rows=4, alpha=None):
    raw, w, h = _rgba_to_px(img_rgb, alpha)
    raw = raw.reshape(h, w*3)
    chunks, ff, nblk = _filter_chunks(raw, w, h, 3, rows)
    return _compress(chunks, ff, w, h, 3, rows, nblk)

def encode_ezip_px(raw_px, w, h, rows=4):
    raw = raw_px.reshape(h, w*3)
    chunks, ff, nblk = _filter_chunks(raw, w, h, 3, rows)
    return _compress(chunks, ff, w, h, 3, rows, nblk)
