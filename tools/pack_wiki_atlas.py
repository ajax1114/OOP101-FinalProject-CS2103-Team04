#!/usr/bin/env python3
"""Pack the Bestiary/Wiki art into assets/wiki/wiki.atlas + wiki*.png pages.

The runtime only reads the packed atlas. Keep the editable source PNGs in
wiki-src/ and run this script whenever a card, blur card, or animation changes:

    python tools/pack_wiki_atlas.py

Animation sheets are horizontal strips of nine 256x256 frames. They are split
into individual regions named anim_<id> with index 0..8, matching the layout
the game expects (LoreScreen.loadAnimation -> TextureAtlas.findRegions).
"""

from __future__ import annotations

import os
import sys
from dataclasses import dataclass

from PIL import Image

PAGE_SIZE = 2048
PADDING = 2
ANIM_FRAMES = 9


@dataclass
class Region:
    name: str
    index: int
    image: Image.Image
    x: int = 0
    y: int = 0
    page: int = 0

    @property
    def w(self) -> int:
        return self.image.width

    @property
    def h(self) -> int:
        return self.image.height


def collect_regions(src_dir: str) -> list[Region]:
    regions: list[Region] = []
    for filename in sorted(os.listdir(src_dir)):
        if not filename.lower().endswith(".png"):
            continue
        path = os.path.join(src_dir, filename)
        image = Image.open(path).convert("RGBA")
        name = os.path.splitext(filename)[0]

        if name.startswith("anim_"):
            if image.width % ANIM_FRAMES != 0:
                raise ValueError(f"{filename}: width {image.width} is not divisible by {ANIM_FRAMES}")
            frame_w = image.width // ANIM_FRAMES
            for i in range(ANIM_FRAMES):
                frame = image.crop((i * frame_w, 0, (i + 1) * frame_w, image.height))
                regions.append(Region(name, i, frame))
        else:
            regions.append(Region(name, -1, image))
    return regions


def pack(regions: list[Region], page_size: int) -> list[list[Region]]:
    """Skyline bottom-left packer. Returns one list of regions per page."""
    remaining = sorted(regions, key=lambda r: (-r.h, -r.w))
    pages: list[list[Region]] = []

    while remaining:
        skyline = [(0, 0, page_size)]  # (x, y, width)
        placed: list[Region] = []
        deferred: list[Region] = []

        for region in remaining:
            rw, rh = region.w + PADDING, region.h + PADDING
            best = None
            for sx, sy, sw in skyline:
                if sw < rw:
                    continue
                # Height of the highest skyline segment under this rectangle.
                y = 0
                for ax, ay, aw in skyline:
                    if ax < sx + rw and ax + aw > sx:
                        y = max(y, ay)
                if y + rh <= page_size:
                    score = (y, sx)
                    if best is None or score < best[0]:
                        best = (score, sx, y)

            if best is None:
                deferred.append(region)
                continue

            _, x, y = best
            region.x, region.y, region.page = x, y, len(pages)
            placed.append(region)

            # Split/trim the skyline around the newly occupied area.
            new_skyline = []
            for ax, ay, aw in skyline:
                aend = ax + aw
                if aend <= x or ax >= x + rw:
                    new_skyline.append((ax, ay, aw))
                    continue
                if ax < x:
                    new_skyline.append((ax, ay, x - ax))
                if aend > x + rw:
                    new_skyline.append((x + rw, ay, aend - (x + rw)))
            new_skyline.append((x, y + rh, rw))
            new_skyline.sort()
            skyline = new_skyline

        if not placed:
            raise RuntimeError("A region is too large for the atlas page.")
        pages.append(placed)
        remaining = deferred

    return pages


def write_atlas(pages: list[list[Region]], out_dir: str, page_size: int) -> None:
    for old in os.listdir(out_dir):
        lower = old.lower()
        if lower == "wiki.png" or (lower.startswith("wiki") and lower.endswith(".png") and lower[4:-4].isdigit()):
            os.remove(os.path.join(out_dir, old))

    page_files = []
    for page_index, page in enumerate(pages):
        canvas = Image.new("RGBA", (page_size, page_size), (0, 0, 0, 0))
        for region in page:
            canvas.alpha_composite(region.image, (region.x, region.y))
        page_name = "wiki.png" if page_index == 0 else f"wiki{page_index + 1}.png"
        canvas.save(os.path.join(out_dir, page_name), optimize=True)
        page_files.append(page_name)

    lines = []
    for page_index, page in enumerate(pages):
        lines.append(page_files[page_index])
        lines.append(f"size: {page_size}, {page_size}")
        lines.append("format: RGBA8888")
        lines.append("filter: Linear, Linear")
        lines.append("repeat: none")
        for region in sorted(page, key=lambda r: (r.name, r.index)):
            # libGDX atlases use bottom-left origin coordinates.
            atlas_y = page_size - region.y - region.h
            lines.append(region.name)
            lines.append("  rotate: false")
            lines.append(f"  xy: {region.x}, {atlas_y}")
            lines.append(f"  size: {region.w}, {region.h}")
            lines.append(f"  orig: {region.w}, {region.h}")
            lines.append("  offset: 0, 0")
            lines.append(f"  index: {region.index}")
        lines.append("")

    with open(os.path.join(out_dir, "wiki.atlas"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))


def main() -> int:
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    src_dir = sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "wiki-src")
    out_dir = sys.argv[2] if len(sys.argv) > 2 else os.path.join(root, "assets", "wiki")
    page_size = int(sys.argv[3]) if len(sys.argv) > 3 else PAGE_SIZE

    regions = collect_regions(src_dir)
    pages = pack(regions, page_size)
    write_atlas(pages, out_dir, page_size)

    print(f"Packed {len(regions)} regions into {len(pages)} page(s) -> {out_dir}")
    for i, page in enumerate(pages):
        used = sum(r.w * r.h for r in page)
        print(f"  page {i + 1}: {len(page)} regions, {used / (page_size * page_size):.0%} filled")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
