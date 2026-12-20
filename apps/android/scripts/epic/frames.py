"""Summarize the retained Android gfxinfo frame samples (nanoseconds)."""
import csv
import math
import sys
from pathlib import Path

for path in sys.argv[1:]:
    rows = []
    for block in Path(path).read_text().split('---PROFILEDATA---')[1::2]:
        for row in csv.DictReader(block.strip().splitlines()):
            if row['Flags'] == '0' and int(row['FrameCompleted']) > int(row['IntendedVsync']):
                rows.append(row)
    times = sorted((int(row['FrameCompleted']) - int(row['IntendedVsync'])) / 1e6 for row in rows)
    def percentile(p):
        return round(times[math.ceil(p * len(times)) - 1], 2)
    print(path, len(rows), percentile(.50), percentile(.95),
          sum(int(row['FrameCompleted']) > int(row['FrameDeadline']) for row in rows))
