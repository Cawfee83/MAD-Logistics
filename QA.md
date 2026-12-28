# MAD quality review

Use this checklist for every feature and bug fix. Record results in HANDOFF.md. Keep the automated cases with the module that owns the rule.

1. Identify who owns each state change and which modules consume it. Read Core and the closest two existing implementations on development. Compare the target Minecraft version and loader before borrowing behavior. Keep optional integrations optional.
2. Write an expected result before testing. Trace a normal trip, then try to break each transition. Exercise zero, one, threshold minus one, threshold, threshold plus one, capacity and overflow. Change one input during travel. Repeat with two actors in opposite tick orders.
3. Check conservation. Track on-hand, reserved, in transit, delivered, pending and returned counts. Repeat a callback, remove the destination, disable a worker, change shifts and reload before and after handoff. Confirm progress after recovery. Preserve player edits and old saves.
4. For world behavior, verify loaded and entity-ticking chunks separately. Pause safely on unknown state. Check both directions across chunk borders, snow heights, slabs, doors, fluids, headroom, actual entity dimensions and carried loads. Bound searches and retries. Avoid force loading and per-tick world scans. Use a real server for collision, scheduling and navigation claims.
5. Try to disprove the fix. Inspect other consumers, stale snapshots, cancellation, double counting and client/server authority. Convert the smallest counterexample into an executable regression. Check that it fails before the repair when feasible. Run the module build and affected consumers, inspect failures, repair and rerun. Do not weaken expectations to make a test pass.
6. Report the commit, exact tests run, results and untested cases. Escalate only unresolved design tradeoffs. Keep release promotion separate.

## Running checks

Use the repository wrapper and the JDK in its build workflow. Run `bash gradlew clean build`. For Core consumers build the matching Core first and supply `-PmadCoreJar=/absolute/path/to/core.jar` where supported. Inspect the workflow for the actual command. The build runs the module checks and validates the QA matrix. A matrix entry describes a test obligation. It does not count as a passing runtime test.

## Module scenarios

### SupplyBook

- Two couriers request meat, fish and one bucket from one paper. Each line has one owner and alternatives share a balance.
- Deliver 32 of 64, consume 16 twice and reload. No first repeat, then exactly 32 extra, preserving other lines.

## Ordering checks

Run `bash gradlew checkHall` for JVM regression tests. Run `bash gradlew runGameTestServer -PmadQA` with the matching Core JAR for the isolated order lab. Require the MAD_QA_PARALLEL_CLAIMS_PASSED marker. Run a clean normal build to package. The server fixture uses a real double chest, controller, mailbox and assignment methods. It supplies the caretaker demand directly and invokes the board handoff. It does not walk NPCs or load Guardians.

For live play, repeat with both couriers, a wolf and a cat. Move chicken from a rack to the coop, block the inbox, unload the destination and remove one pet in transit. Verify reserves, independent cancellation, physical delivery and return reports. Check that reloading never duplicates held cargo.

The JVM order matrix sweeps 64 deficits, nine inbox counts and nine pending balances across nine worker keys. It exercises the shared allocator after first-order eligibility. The server also checks mailbox front selection in four directions at all eight snow depths with blocked headroom and water controls. Require MAD_QA_MAILBOX_SNOW_PASSED. This measures a destination, not an entire walk.

The mixed supplier fixture reserves 16 rack beef and 16 advertised chicken. It injects the partial receipt, consumes two groups of 16 and verifies the separate 32-unit paper merges only at the board. Require MAD_QA_MIXED_PARTIAL_PASSED. Actual coop production and courier walking remain separate tests.

## Warehouse trials

The Logistics GameTest server runs both real prefab plans in disposable terrain, starting at 500 day ticks. Each starts with one pack on the first hook and 0–3 extra packs on the remaining hooks, no speed upgrades. All 32 pairs are installed. Eight already signed orders each need four full stacks, one from each shelf of one rack. The fixture supplies workplace assignments and board intake to isolate fulfillment. It measures receipt in eight inboxes, not worker consumption or the final report trip.

Read MAD_BENCH lines in the server log. Fields are layout, couriers, round, completed orders, last receipt tick, sum of receipt ticks, idle courier ticks, mailbox queue ticks, observed courier ticks, navigation stuck transitions, elapsed microseconds and individual receipt ticks. Elapsed time includes server and fixture overhead. Run three rounds per configuration and compare medians. A timeout or misplaced cargo fails the suite. Use Workshop for visual review and installation checks.

WarehouseTrials adds four directional design pairings after the 24 single-site benchmarks. Each uses four home couriers with eight signed requests, 64 local and 192 remote units per item. Assert local and one-sided isolation, builder and power filtering, save/load, courier travel, exact receipts and empty racks. Fourth pairing cuts peer power for 120 ticks during travel. Signed fixtures isolate fulfillment from mailbox discovery.

Two additional stress cases run both boards simultaneously (four couriers per side, opposing shortages) and remove chunk tickets after a reservation at a Tower 240 blocks away. Require absence, no automatic reload during the gap, a fresh networked block entity, and exact receipts.
