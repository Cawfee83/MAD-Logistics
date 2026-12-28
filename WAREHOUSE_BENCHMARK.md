# Warehouse benchmark · Logistics 0.1.110

[Server run 52387141328](https://github.com/Cawfee83/MAD-Logistics/actions/runs/52387141328) · [Tested code 2f621475](https://github.com/Cawfee83/MAD-Logistics/tree/2f6214754251fb6d7539828c2414cf40e5ef7bb3) · NeoForge 1.21.1

All 24 trials finished. The server delivered 192 orders containing 49,152 items. At four couriers the Tower finished four seconds behind the Hall while using 110 ground blocks instead of 238 including the Hall awning. Leave the fourth hook available. Going from three to four workers reduced batch time by 31.2% in the Hall and 34.4% in the Tower. Eight equal jobs divide evenly across four workers, so a lighter or uneven workload can change that advantage.

## Results

Each row covers three runs. Batch seconds are the median last receipt tick divided by 20. Mean receipt seconds are the median of the three per-run averages. Idle is the median fraction of observed worker ticks in the awaiting-work state. Host time includes world simulation, the test harness and runner variability. It cannot isolate the cost of a worker.

| Layout | Crew | Batch ticks in run order | Batch seconds | Mean receipt seconds | Idle | Host ms per tick |
|---|---:|---|---:|---:|---:|---:|
| Hall | 1 | 3709, 3719, 3709 | 185.45 | 100.08 | 1.89% | 0.373 |
| Tower | 1 | 3929, 3939, 3929 | 196.45 | 106.20 | 1.79% | 0.216 |
| Hall | 2 | 1859, 1859, 1859 | 92.95 | 54.64 | 1.62% | 0.251 |
| Tower | 2 | 2049, 2049, 2049 | 102.45 | 57.20 | 2.72% | 0.281 |
| Hall | 3 | 1379, 1359, 1379 | 68.95 | 41.01 | 8.78% | 0.253 |
| Tower | 3 | 1569, 1569, 1569 | 78.45 | 44.20 | 13.07% | 0.263 |
| Hall | 4 | 949, 949, 949 | 47.45 | 32.95 | 1.06% | 0.282 |
| Tower | 4 | 1029, 1029, 1029 | 51.45 | 36.14 | 0.98% | 0.291 |

No mailbox queue ticks or navigator stuck transitions were recorded. Separate destinations reduce queue pressure. The stuck flag alone missed an earlier staircase obstruction, which the delivery deadline caught.

## Reproduction

See [QA.md](QA.md) and [WarehouseTrials.java](qa/server/com/cawfee83/logistics/WarehouseTrials.java). Each trial starts with a powered north-facing warehouse, no speed upgrades and packs on hooks. Server-spawned couriers leave the cellar and fetch supplies. Each of eight assigned mailboxes needs 256 items from a different rack, distributed across four double chests. The test supplies signed requests, counts actual inbox contents and checks the packs and chests are empty. Timing ends at the last receipt. It excludes collection of the initial papers, the final trip back and worker consumption. Flat terrain and loaded chunks keep the focus on internal routing. This is a burst comparison, not an estimate of deliveries per day.

## Survival use

Place the warehouse controller and three corner foundations in the usual 5×5 square. Sneak and right-click with an empty hand. Press either bracket key to switch layouts. H cycles the Tower preview through upper floor, lower floor, cellar and full view. Enter saves the design. Use the same material kit and redstone power as the Hall. Install 16 double chests per floor facing the aisles. Racks 1–2 and 5–6 are downstairs, 3–4 and 7–8 are upstairs. The first pack is included. Add up to three more in the cellar.
