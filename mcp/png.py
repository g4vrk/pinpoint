"""Bounded PNG thumbnails for Minecraft NativeImage screenshots."""

from itertools import islice
from pathlib import Path
from struct import pack, unpack, unpack_from
import zlib


_SIGNATURE = b"\x89PNG\r\n\x1a\n"
_MAX_BYTES = 64 * 1024 * 1024
_MAX_PIXELS = 16 * 1024 * 1024


def _decode(data: bytes) -> tuple[int, int, int, bytes]:
    if len(data) > _MAX_BYTES or not data.startswith(_SIGNATURE):
        raise ValueError("Invalid or oversized PNG")
    pos = len(_SIGNATURE)
    compressed = bytearray()
    for _ in range(16384):
        if pos + 12 > len(data):
            raise ValueError("Truncated PNG")
        size, tag = unpack_from(">I4s", data, pos)
        end = pos + 8 + size
        if end + 4 > len(data) or zlib.crc32(memoryview(data)[pos + 4:end]) != unpack_from(">I", data, end)[0]:
            raise ValueError("Damaged PNG chunk")
        if pos == len(_SIGNATURE):
            if tag != b"IHDR" or size != 13:
                raise ValueError("Missing PNG header")
            width, height, depth, color, method, filtering, interlace = unpack_from(">IIBBBBB", data, pos + 8)
            if not (0 < width <= 16384 and 0 < height <= 16384 and width * height <= _MAX_PIXELS):
                raise ValueError("Invalid or oversized PNG dimensions")
            if depth != 8 or color not in (2, 6) or method or filtering or interlace:
                raise ValueError("Expected a non-interlaced 8-bit RGB or RGBA PNG")
            channels = 3 if color == 2 else 4
        elif tag == b"IDAT":
            compressed.extend(memoryview(data)[pos + 8:end])
        elif tag == b"IEND":
            if size or end + 4 != len(data):
                raise ValueError("Invalid PNG end")
            break
        elif tag == b"tRNS" or (tag != b"PLTE" and not tag[0] & 32):
            raise ValueError("Unsupported PNG chunk")
        pos = end + 4
    else:
        raise ValueError("Too many PNG chunks")

    expected = (width * channels + 1) * height
    decoder = zlib.decompressobj()
    try:
        pixels = decoder.decompress(compressed, expected + 1)
    except zlib.error as exc:
        raise ValueError("Damaged PNG data") from exc
    if len(pixels) != expected or not decoder.eof or decoder.unused_data:
        raise ValueError("Invalid PNG data length")
    return width, height, channels, pixels


def _rows(pixels: bytes, stride: int, channels: int):
    previous = bytearray(stride)
    for start in range(0, len(pixels), stride + 1):
        mode = pixels[start]
        row = bytearray(pixels[start + 1:start + 1 + stride])
        if mode == 1:
            for i in range(channels, stride):
                row[i] = (row[i] + row[i - channels]) & 255
        elif mode == 2:
            row = bytearray((a + b) & 255 for a, b in zip(row, previous))
        elif mode in (3, 4):
            for i, above in enumerate(previous):
                left = row[i - channels] if i >= channels else 0
                if mode == 3:
                    prediction = (left + above) // 2
                else:
                    # Paeth chooses the closest neighbor, breaking ties left, up, diagonal.
                    diagonal = previous[i - channels] if i >= channels else 0
                    if above == diagonal or left == above:
                        prediction = left
                    elif left == diagonal:
                        prediction = above
                    else:
                        a, b = above - diagonal, left - diagonal
                        pa, pb, pc = abs(a), abs(b), abs(a + b)
                        prediction = left if pa <= pb and pa <= pc else above if pb <= pc else diagonal
                row[i] = (row[i] + prediction) & 255
        elif mode:
            raise ValueError("Invalid PNG filter")
        yield row
        previous = row


def _chunk(tag: bytes, body: bytes) -> bytes:
    return pack(">I", len(body)) + tag + body + pack(">I", zlib.crc32(body, zlib.crc32(tag)))


def resize(source: Path, destination: Path, max_px: int) -> None:
    """Fit the longest edge within max_px, averaging each source pixel box."""
    if type(max_px) is not int or max_px < 1:
        raise ValueError("max_px must be a positive integer")
    with source.open("rb") as stream:
        data = stream.read(_MAX_BYTES + 1)
    width, height, channels, pixels = _decode(data)
    longest = max(width, height)
    if longest <= max_px:
        if any(mode > 4 for mode in pixels[::width * channels + 1]):
            raise ValueError("Invalid PNG filter")
        destination.write_bytes(data)
        return

    w = max(1, round(width * max_px / longest))
    h = max(1, round(height * max_px / longest))
    edges = [round(x * width / w) * channels for x in range(w + 1)]
    rows = _rows(pixels, width * channels, channels)
    output = bytearray()
    top = 0
    for y in range(1, h + 1):
        bottom = round(y * height / h)
        count = bottom - top
        sums = next(rows) if count == 1 else list(map(sum, zip(*islice(rows, count))))
        output.append(0)
        for left, right in zip(edges, edges[1:]):
            area = count * ((right - left) // channels)
            for c in range(channels):
                output.append((sum(sums[left + c:right:channels]) + area // 2) // area)
        top = bottom
    header = pack(">IIBBBBB", w, h, 8, 2 if channels == 3 else 6, 0, 0, 0)
    destination.write_bytes(_SIGNATURE + _chunk(b"IHDR", header)
                            + _chunk(b"IDAT", zlib.compress(output, 3)) + _chunk(b"IEND", b""))
