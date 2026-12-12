# Sable: optimization report

[README](README.md) · [Benchmark contribution guide](CONTRIBUTING.md)

## Recorded results

“Original” means the compatible native baseline before the measured optimization.
It does not compare a running Minecraft 1.21.1 instance with Minecraft 26.1.2.
The numbers describe only the operation named in each row.

| Measured operation | Unit | Original median | Optimized median | Samples per variant |
|---|---|---:|---:|---:|
| Entity extraction allocation | bytes / extraction | 5,913.49 | 5,024.88 | 1 |
| GPU arena reservation | MiB reserved | 416 | 98 | 1 |

![Original versus optimized measurements](benchmarks/results/original-vs-optimized.svg)

[Raw measured CSV](benchmarks/results/matched-comparison.csv) · [Normalized plotting data](benchmarks/results/comparison.csv) · [Machine-readable summary](benchmarks/results/summary.json)

## What changed and what was measured

The retained matched native client checks compare section GPU arena reservation
and transient entity-extraction allocation. Both variants used the same packaged
Sable/Sodium fixture configuration. The arena measurement is reserved GPU storage,
not Java heap or system RSS. Entity extraction is allocated Java bytes divided by
5,000 extractions after 2,000 warmup iterations.

The existing fixtures under port-26.1.2/src/fullRuntime preserve the render,
allocation, and lifecycle checks. Use the native client validation tasks documented
by the port build. The committed CSV is a sanitized subset of the successful
matched records, including sample counts and source-log hashes.

## Statistical limits

Each plotted value is one retained aggregate, not thirty independent benchmark
runs. Accordingly the chart shows no fabricated error bars or per-iteration
sample distribution. GPU reservation has one scalar observation per variant.
A smaller reservation is not evidence that gameplay FPS or total Java RAM changed
by the same percentage. Software-rendered isolated fixture results require later
validation on a representative real graphics driver and full modpack.

## Recreate the plot

Install the plotting requirements in a separate Python environment, then run:

```sh
python3 -m pip install -r benchmarks/requirements.txt
python3 benchmarks/plot.py
```

The plotting script reads only committed comparison.csv. It does not inspect local
logs, authentication, launcher configuration, user directories, or network data.
Bars represent medians, dots show individual retained samples, and whiskers show
the interquartile range when enough samples are present. A single aggregate is
shown as a scalar with no invented uncertainty. SVG and PNG outputs are retained.

## Privacy and interpretation

Committed data retains sample numbers, units, game/toolchain versions, source
revisions, and integrity hashes. Names, player IDs, IP/MAC addresses, hostnames,
absolute workspace paths, tokens, and credentials are omitted. Original creator
attribution and license notices remain intact in the source repository.

Allocation is newly allocated bytes on the measuring thread; it is not retained
heap, RSS, or GPU memory. CPU time is not player-visible network latency. A cache
can reduce allocation while retaining memory, and multithreading can add overhead.
Neither a successful build nor a shorter startup log is a performance benchmark.
Full-modpack TPS, FPS, memory, and multiplayer behavior need their own matched
workloads before those broader improvements can be claimed.
