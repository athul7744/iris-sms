#!/usr/bin/env python3
"""Build the fixed-weight UI fonts in app/src/main/res/font.

Usage: python -I scripts/build_fonts.py <dir with fraunces.ttf and inter.ttf> <out dir>

The inputs are the variable fonts from https://github.com/google/fonts
(ofl/fraunces and ofl/inter). Android 6-7 ignore variable font settings, so
the app ships fixed weights, cut down to the scripts each font covers.
Needs fonttools==4.60.1.
"""

import sys
from pathlib import Path

from fontTools.subset import Options, Subsetter
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

FRAUNCES = {"opsz": 28, "SOFT": 0, "WONK": 0}
INTER = {"opsz": 14}
FONTS = [
    ("fraunces.ttf", "fraunces_semibold.ttf", {**FRAUNCES, "wght": 600}),
    ("fraunces.ttf", "fraunces_bold.ttf", {**FRAUNCES, "wght": 700}),
    ("inter.ttf", "inter_regular.ttf", {**INTER, "wght": 400}),
    ("inter.ttf", "inter_medium.ttf", {**INTER, "wght": 500}),
    ("inter.ttf", "inter_semibold.ttf", {**INTER, "wght": 600}),
    ("inter.ttf", "inter_bold.ttf", {**INTER, "wght": 700}),
]
# Latin, Greek, Cyrillic, punctuation, currency signs, arrows, maths signs.
RANGES = [
    (0x20, 0x24F),
    (0x2B0, 0x52F),
    (0x1E00, 0x1EFF),
    (0x2000, 0x20CF),
    (0x2100, 0x22FF),
    (0xFB00, 0xFB06),
]


def main() -> None:
    source, out = Path(sys.argv[1]), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    for name, target, axes in FONTS:
        font = instantiateVariableFont(TTFont(source / name), axes, updateFontNames=False)
        font["OS/2"].usWeightClass = axes["wght"]
        options = Options()
        options.layout_features = ["kern", "mark", "mkmk", "ccmp", "locl", "liga", "calt", "lnum", "tnum", "pnum"]
        options.hinting = False
        options.name_IDs = ["*"]
        subsetter = Subsetter(options)
        subsetter.populate(unicodes=[c for low, high in RANGES for c in range(low, high + 1)])
        subsetter.subset(font)
        font.save(out / target)
        print(target, (out / target).stat().st_size)


if __name__ == "__main__":
    main()
