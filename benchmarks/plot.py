#!/usr/bin/env python3
"""Plot committed, deidentified matched measurements without reading machine logs."""
from pathlib import Path
from collections import defaultdict
import csv
import math
import statistics
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt

ROOT = Path(__file__).resolve().parent
rows = list(csv.DictReader((ROOT / 'results/comparison.csv').open()))
groups = defaultdict(lambda: defaultdict(list))
units = {}
for row in rows:
    groups[row['metric']][row['variant']].append(float(row['value']))
    units[row['metric']] = row['unit']
plt.rcParams.update({'font.family':'DejaVu Sans','font.size':10,'svg.hashsalt':'native-port-benchmarks-v1','axes.spines.top':False,'axes.spines.right':False})
columns = min(2, len(groups))
figure, axes = plt.subplots(math.ceil(len(groups) / columns), columns, figsize=(7.2 * columns, 4.3 * math.ceil(len(groups) / columns)), squeeze=False)
for axis, (metric, variants) in zip(axes.flat, groups.items()):
    for index, variant in enumerate(['original_port', 'optimized']):
        samples = variants[variant]
        median = statistics.median(samples)
        color = ['#64748b','#059669'][index]
        axis.bar(index, median, width=.55, color=color, alpha=.9)
        if len(samples) >= 4:
            q1, _, q3 = statistics.quantiles(samples, n=4, method='inclusive')
            axis.errorbar(index, median, yerr=[[median-q1],[q3-median]], color='#172534', capsize=5, fmt='none')
            offsets = [(i % 7 - 3) * .035 for i in range(len(samples))]
            axis.scatter([index+x for x in offsets], samples, color='#172534', s=13, alpha=.35, zorder=3)
        axis.annotate(f'{median:,.3g}', (index, median), xytext=(0, 9), textcoords='offset points', ha='center', fontweight='bold')
    axis.set_title(metric, loc='left', pad=20, fontweight='bold')
    axis.set_ylabel(units[metric])
    axis.set_xticks([0,1], ['Original port','Optimized'])
    axis.set_ylim(bottom=0)
    axis.margins(y=.25)
    axis.grid(axis='y', alpha=.15)
    axis.set_axisbelow(True)
for axis in list(axes.flat)[len(groups):]:
    axis.set_visible(False)
figure.suptitle('Original port vs optimized: measured operations', x=.055, ha='left', fontsize=17, fontweight='bold')
figure.text(.055,.015,'Bars: medians. Dots: retained samples. Whiskers: interquartile range when available.\nLower is better. Operation-specific measurements; not whole-game RAM, FPS, or TPS.',fontsize=9,color='#475569')
figure.tight_layout(rect=(.02,.095,1,.94))
for extension in ['svg','png']:
    options={'Date':None} if extension=='svg' else {'Software':'Matplotlib'}
    figure.savefig(ROOT / 'results' / ('original-vs-optimized.'+extension), dpi=160, metadata=options)
