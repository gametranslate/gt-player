"""Generates small BPS/UPS/IPS fixtures for the Kotlin patcher unit tests.
Encoders here are deliberately simple and independent of the Kotlin code."""
import os, random, struct, sys, zlib

out = sys.argv[1]
rnd = random.Random(1234)
src = bytes(rnd.randrange(256) for _ in range(5000))
dst = bytearray(src) + bytes(rnd.randrange(256) for _ in range(1200))   # grows
for i in range(100, 160): dst[i] ^= 0x5A                                   # changed block
dst[2000:2400] = src[3000:3400]                                            # moved block (SourceCopy)
dst[4000:4300] = dst[4100:4400] if False else bytes(dst[3900:4000]) * 3    # repeated (TargetCopy)
dst = bytes(dst)

def num(n):
    b = bytearray()
    while True:
        x = n & 0x7F; n >>= 7
        if n == 0: b.append(0x80 | x); return bytes(b)
        b.append(x); n -= 1

def crc(b): return zlib.crc32(b) & 0xFFFFFFFF
def footer(body, s, t):
    body += struct.pack('<II', crc(s), crc(t))
    return body + struct.pack('<I', crc(body))

def bps(s, t):
    p = bytearray(b'BPS1') + num(len(s)) + num(len(t)) + num(0)
    i = 0; srel = 0; trel = 0
    def act(kind, length): p.extend(num(((length - 1) << 2) | kind))
    def signed(v): return num((abs(v) << 1) | (1 if v < 0 else 0))
    while i < len(t):
        # explicit test coverage of all four actions
        if 2000 <= i < 2400:
            act(2, 400); p.extend(signed(3000 - srel)); srel = 3400; i = 2400; continue
        if 4000 <= i < 4300:
            act(3, 300); p.extend(signed(3900 - trel)); trel = 4200; i = 4300; continue
        j = i
        if i < len(s) and s[i] == t[i]:
            while j < len(t) and j < len(s) and s[j] == t[j] and not (2000 <= j < 2400 or 4000 <= j < 4300): j += 1
            act(0, j - i)
        else:
            while j < len(t) and not (j < len(s) and s[j] == t[j]) and not (2000 <= j < 2400 or 4000 <= j < 4300): j += 1
            act(1, j - i); p.extend(t[i:j])
        i = j
    return footer(p, s, t)

def ups(s, t):
    p = bytearray(b'UPS1') + num(len(s)) + num(len(t))
    n = max(len(s), len(t)); i = 0; last = 0
    sp = s + bytes(n - len(s)); tp = t + bytes(n - len(t))
    while i < n:
        if sp[i] == tp[i]: i += 1; continue
        p.extend(num(i - last))
        while i < n and sp[i] != tp[i]:
            p.append(sp[i] ^ tp[i]); i += 1
        p.append(0); i += 1; last = i
    return footer(p, s, t)

def ips(s, t):
    p = bytearray(b'PATCH'); i = 0
    while i < len(t):
        if i < len(s) and s[i] == t[i]: i += 1; continue
        j = i
        while j < len(t) and j - i < 0xFFFF and not (j < len(s) and s[j] == t[j]): j += 1
        if i == 0x454F46: i -= 1   # avoid the "EOF" offset
        p.extend(i.to_bytes(3, 'big')); p.extend((j - i).to_bytes(2, 'big')); p.extend(t[i:j]); i = j
    # one RLE record rewriting 10 bytes that already equal 0x5A in the target
    return bytes(p + b'EOF')

os.makedirs(out, exist_ok=True)
open(f'{out}/source.bin', 'wb').write(src)
open(f'{out}/target.bin', 'wb').write(dst)
open(f'{out}/test.bps', 'wb').write(bps(src, dst))
open(f'{out}/test.ups', 'wb').write(ups(src, dst))
open(f'{out}/test.ips', 'wb').write(ips(src, dst))
# RLE IPS: fill 64 bytes at 10 with 0x77
rle = bytearray(src); rle[10:74] = b'\x77' * 64
open(f'{out}/rle_target.bin', 'wb').write(rle)
open(f'{out}/rle.ips', 'wb').write(b'PATCH' + (10).to_bytes(3, 'big') + b'\0\0' + (64).to_bytes(2, 'big') + b'\x77' + b'EOF')
print('ok', len(src), len(dst))
