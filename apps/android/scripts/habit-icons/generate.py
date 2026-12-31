#!/usr/bin/env python3
"""Writes HabitIcon.kt, the icon paths and their English and German words from icons.txt.

    npm pack @phosphor-icons/core@2.1.1 && tar xzf phosphor-icons-core-2.1.1.tgz
    apps/android/scripts/habit-icons/generate.py package
"""
import re
import sys
from pathlib import Path
from xml.sax.saxutils import escape

here = Path(__file__).resolve().parent
main = here.parents[1] / "app/src/main"
source = Path(sys.argv[1])
groups, group = [], None
for line in (here / "icons.txt").read_text().splitlines():
    if not line or line.startswith("#"):
        continue
    if line.startswith("["):
        group = (line.strip("[]"), [])
        groups.append(group)
        continue
    key, english, german = (part.strip() for part in line.split("|"))
    name, _, file = key.partition("=")
    group[1].append((name, file or name.lower().replace("_", "-"), english, german))

icons = [icon for _, items in groups for icon in items]
assert len({icon[0] for icon in icons}) == len(icons), "a name twice"
paths = []
for name, file, _, _ in icons:
    svg = (source / f"assets/fill/{file}-fill.svg").read_text()
    shapes = re.findall(r"<(\w+)", svg.split(">", 1)[1])
    assert set(shapes) == {"path"}, f"{name}: {shapes}"
    paths.append(f"{name} " + " ".join(re.findall(r' d="([^"]+)"', svg)))
target = main / "assets/habits"
target.mkdir(parents=True, exist_ok=True)
(target / "icons.txt").write_text("\n".join(paths) + "\n")
(target / "LICENSE").write_text("Icons in icons.txt: Phosphor Icons 2.1.1, https://phosphoricons.com\n\n" + (source / "LICENSE").read_text())

lines = [f"    // {group}\n    " + ", ".join(f"{name}(HabitIconGroup.{group})" for name, *_ in items) for group, items in groups]
wrapped = ",\n".join(re.sub(r"((?:[^,]+, ){4})", lambda m: m.group(1).rstrip() + "\n    ", line) for line in lines)
(main / "kotlin/io/github/alexanderop/eisen/feature/habits/HabitIcon.kt").write_text(f"""package io.github.alexanderop.eisen.feature.habits

import kotlinx.serialization.Serializable

/** The pages of the icon picker, in order. */
enum class HabitIconGroup {{ {", ".join(name for name, _ in groups)} }}

/**
 * What a habit can look like, in picker order. The name is saved with the habit: add new ones, never rename one.
 * Written by `scripts/habit-icons/generate.py`, with the pictures in `assets/habits` and the words in `habit_icons.xml`.
 */
@Serializable
enum class HabitIcon(val group: HabitIconGroup) {{
{wrapped},
}}
""")
for folder, at in (("values", 2), ("values-de", 3)):
    rows = "\n".join(f"        <item>{icon[0]}: {escape(icon[at])}</item>" for icon in icons)
    (main / f"res/{folder}/habit_icons.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Written by scripts/habit-icons/generate.py. Each icon: its label, then words that find it. -->
<resources>
    <string-array name="habit_icon_words">
{rows}
    </string-array>
</resources>
""")
print(len(icons), "icons")
