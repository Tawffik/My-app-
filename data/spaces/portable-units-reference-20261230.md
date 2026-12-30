# Portable units — final shape returned to source (2026-12-30)
Owner rule: final piece returns to where it was taken from as reference.
Runnable home: Tawffik/claude-hackbot branch muse/codespaces-migration-20261230.
| Unit | Part | Verdict | Source home |
|---|---|---|---|
| scope_compiler | scope | KEEP fixture 10/10 | estate |
| recon_map | recon | KEEP fixture | estate |
| dataflow_map | analyze | KEEP fixture | estate |
| cell_planner | plan | KEEP fixture 5 | estate |
| authz_oracle | hunt | KEEP 3/3 | estate-library families |
| upload_probe | hunt | KEEP 3/3 vs naive 1/3 | estate-library families |
| prove_gate | prove | KEEP 5/5 vs naive 1/5 | estate |
| report_builder | report | KEEP 5/5 | estate |
| reward_ledger | reward | KEEP fixture | estate |
| brain_search TF-IDF | library | KEEP 4/4 vs naive 0/4 | estate-library |
| employment_gate | harness | KEEP selftest 3/3 | estate |
| radar_scope | radar | KEEP selftest 2/2, score never gate | estate radar |
Kill 2027-01-11 if no real cell passes. Parked rapid probes kill 2027-01-13.
