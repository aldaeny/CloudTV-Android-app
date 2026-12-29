#!/usr/bin/env python3
"""Pixel-based black-screen check for Android screencap PNGs (standard library only).

Usage: png_black_check.py <image.png> <x0> <y0> <x1> <y1>
       (x0, y0, x1, y1 are fractions 0..1 of the image width/height)

Prints: VIDEO|DIM|BLACK mean=<luminance> bright_fraction=<fraction> size=<w>x<h>
Exit code 0 only when the region is classified as VIDEO (non-black pixels present).
"""
import struct
import sys
import zlib


def read_png(path):
    with open(path, "rb") as handle:
        data = handle.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG file")
    pos = 8
    idat = b""
    width = height = bit_depth = color_type = None
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos + 4])[0]
        chunk_type = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if chunk_type == b"IHDR":
            width, height, bit_depth, color_type, _comp, _flt, interlace = struct.unpack(
                ">IIBBBBB", chunk
            )
            if bit_depth != 8 or interlace != 0:
                raise ValueError("unsupported PNG format")
        elif chunk_type == b"IDAT":
            idat += chunk
        elif chunk_type == b"IEND":
            break
    channels = {0: 1, 2: 3, 4: 2, 6: 4}.get(color_type)
    if channels is None:
        raise ValueError("unsupported color type")
    raw = zlib.decompress(idat)
    stride = width * channels
    rows = []
    prev = bytearray(stride)
    p = 0
    for _y in range(height):
        ftype = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if ftype == 1:
            for i in range(channels, stride):
                line[i] = (line[i] + line[i - channels]) & 255
        elif ftype == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 255
        elif ftype == 3:
            for i in range(stride):
                a = line[i - channels] if i >= channels else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 255
        elif ftype == 4:
            for i in range(stride):
                a = line[i - channels] if i >= channels else 0
                b = prev[i]
                c = prev[i - channels] if i >= channels else 0
                pa = abs(b - c)
                pb = abs(a - c)
                pc = abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        rows.append(line)
        prev = line
    return width, height, channels, rows


def main():
    if len(sys.argv) != 6:
        print("usage: png_black_check.py <png> <x0> <y0> <x1> <y1>")
        sys.exit(2)
    path = sys.argv[1]
    x0, y0, x1, y1 = [float(v) for v in sys.argv[2:6]]
    width, height, channels, rows = read_png(path)
    xa = max(0, int(width * x0))
    xb = min(width, max(int(width * x1), xa + 1))
    ya = max(0, int(height * y0))
    yb = min(height, max(int(height * y1), ya + 1))
    total = 0
    bright = 0
    lum_sum = 0
    for y in range(ya, yb):
        row = rows[y]
        for x in range(xa, xb, 2):
            i = x * channels
            if channels >= 3:
                r, g, b = row[i], row[i + 1], row[i + 2]
            else:
                r = g = b = row[i]
            lum = (299 * r + 587 * g + 114 * b) // 1000
            lum_sum += lum
            total += 1
            if lum > 40:
                bright += 1
    mean = lum_sum / max(total, 1)
    frac = bright / max(total, 1)
    # A live broadcast can legitimately be a dark night scene (e.g. ~5% bright pixels,
    # mean ~19), while a dead/black player surface has essentially no bright pixels, so a
    # small bright fraction still proves picture content is present.
    if frac >= 0.015:
        cls = "VIDEO"
    elif frac >= 0.004:
        cls = "DIM"
    else:
        cls = "BLACK"
    print(f"{cls} mean={mean:.1f} bright_fraction={frac:.4f} size={width}x{height}")
    sys.exit(0 if cls == "VIDEO" else 1)


if __name__ == "__main__":
    main()
