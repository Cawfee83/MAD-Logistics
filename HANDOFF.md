## Logistics 0.1.111
Storage tab defaults to Local only for both designs. Enable Networked at each participating controller. Same builder, same dimension, powered and loaded within 256 blocks. Home racks first for a selected item, then peers by distance and controller position. Requests stay on their collecting board. Physical rack pickup, transient reservations and persistent home cargo. No specialization or automatic rebalancing. Worker stock goals retain existing scope. Check both clients with matching jars.

# MAD Logistics live handoff

## Warehouse Tower · 0.1.110 · development

Cycle Distribution Hall and Warehouse Tower with [ or ] in the hologram. Same materials, redstone, chest and pack rules. Penny replaces the second courier's display name only. Tower has two storage decks of 16 double chests, one starter pack and three expansions. Existing halls and old previews default to the original design. The initial 4-rotation layout checks and three ordering GameTests passed at c748f939. At 9b4fa3e3 the hall completed all runs but Tower stalled at local z=4 on the upper flight. Extended the stair opening one block toward the entrance. 6a3a0949 completed all 24 runs. Added lower stair rails, floor labels, H cutaway levels and controller/preview save tests. 2f621475 passed four GameTests including all 24 trials. See [results](WAREHOUSE_BENCHMARK.md). Next in Workshop, check bracket selection, H cutaways, chest access and teardown. No player test yet.

## QA checkpoint · 2026-12-28 · development

Use QA.md for autonomous review and regression checks. 0.1.109 adds the worker ordering test suite. Server claim fixture passed at b00e9fd9. Added boundary sweep and snow stance regression. The server reproduced rejection at two snow layers on Core 0.1.50. Use Core 0.1.51. The 46,656 allocator cases passed. See QA.md for supplier and board checks. Next check — Deliver 32 of 64, consume 16 twice and reload. No first repeat, then exactly 32 extra, preserving other lines. See CI for the exact commit result. Live play pending.


## Resume here

2026-12-28 • development • 0.1.108

Worker papers now support independent line claims. One courier per line including every OR alternative. Other couriers can take sibling lines. Keep one mailbox slot, preserve manual papers and finish legacy active trips before splitting. Use the same Core, Farming and Guardians builds below.

Test two couriers with Hazel requesting meat, fish and a bucket. Check simultaneous routes, partial meat, fish cancellation, reload in transit, board reports and no duplicate pickup. Repeat with a Farming or Mining list. Gameplay pending.

## Previous checkpoint

2026-12-28 • development • b6394547 • 0.1.107

Workshop testing uses Farming 0.7.208, Guardians 0.1.26 and Core 0.1.50. The latest change covers all automatic papers. Compute the live shortage after local stock, count inbox goods once, then subtract outstanding quantities across matching papers. In-transit goods already belong to those balances. Only an additional full batch warrants a second trip for the same supply. First-order triggers still apply. Never edit a player paper or remotely grow a worker's order.

The worker physically posts a new shopping list. Merge compatible lines when the courier brings it to the board. Keep active tickets independent. Credit actual deliveries, leave partial balances open and preserve the board return trip. Respect producer reserves and output restrictions. Stackable alternatives share a trip minimum within their line. Keep fish, meat and reusable buckets separate. The mailbox tooltip pages through OR choices.

Next in game, order 64 meals for Hazel with 16 beef in the warehouse and 16 chicken available from the coop. Deliver 32, leave 32 outstanding, use 16 and expect no new order. Use the other 16 and expect a fresh 32 paper, then 64 outstanding after board consolidation. Check two couriers for duplicate claims. Also try four meats at 16 each.

Automated SupplyCheck covers mixed packing, weighted credits, repeat orders, inbox credit, partial reviews and merging. It does not simulate travel. The first review test failure was fixed by limiting shared balances to one snapshot.

GitHub build passed at the code commit above. Workshop installation and live gameplay remain unverified. The shared Gradle check validates directly referenced model textures during check and jar builds.

## Earlier checkpoints

0.1.107 • Reorder only a full uncovered batch after inbox and outstanding credit. Test 64 ordered, 32 delivered and consumed, then a separate 32 paper. Merge compatible lines at the board only.

0.1.106 • Combine stackable alternatives per request line for warehouse and producer routes. Test 16 of each of four meats, then split between racks and three animal handlers with two couriers. Check ticket, reserve and board credit after delivery.

0.1.105 • Mailbox tooltips page through actual alternatives, four per page. Verify mixed caretaker papers with separate fish, meat and bucket lines and partial delivery counts.

Validate model textures on check and jar builds. Verify with Workshop.

0.1.104 • Treat Hazel’s bucket as one reusable tool, including on mixed papers. Check exact delivery and independent cancellation without affecting food or manual orders.

0.1.103 • Support built caretaker cottages and yard mailboxes. Use independent multi-choice food papers with inbox credit. Test simultaneous meat and fish requests.

0.1.102 • Walk home after an empty shift, preserving fast work recalls. Check couriers at dusk.

0.1.101 • Share Core outdoor stops, visit pauses and walking pace. Check courier dispatch during a visit.

0.1.100 • Show live courier assignments alongside warehouse capacity. Check the overview at GUI scale 2 after CI.

0.1.100 • Use shared Cow Barn overview with dedicated job status and aligned stats. Check the overview at GUI scale 2 after CI.

0.1.99 • Use MAD Core 0.1.48 snow navigation for Logistics workers. Test in Workshop after CI.


0.1.98 • Line up before snowy jumps and route around diagonal or too-high snow climbs. Test in Workshop after CI.


0.1.97 • Show free warehouse slots and occupied shelf fractions without overlapping footer. Test in Workshop after CI.


Use `development` for ongoing changes and Workshop testing. Promote verified commits to `main`. Check the MAD build workflow before sending a build to Workshop.


Testing 0.1.96 • Restore the warehouse power flag used by the heading and Upgrades hint. Rebuild Logistics before continuing Workshop.

## Previous checkpoint

Testing 0.1.95 • Use Core dashboard in warehouse and summarize courier staffing on Overview. Java syntax verified. Run Workshop and check in game.

## Previous checkpoint

Testing 0.1.94 • Update legacy SupplyCheck expectations for DeliveryReports, RackLoad and RackCredits. Verify nonempty reports and rack credits through reload and courier retirement. Isolated persistence section passed with stubs, full checkHall still requires Workshop.

## Previous checkpoint

Testing 0.1.93 • Correct SupplyCheck for exact compost orders, including partial mixed deliveries. Other automatic requests retain half-stack coverage. Isolated batch checks passed with item stubs. Run checkHall in Workshop.

## Previous checkpoint

Testing 0.1.92 • Product-aware supplier selection including outgoing boxes. Ordinary warehouse pickups preserved. Exact compost batches. Pair with Farming 0.7.188 and Mining 0.7.59. Isolated checks passed, Gradle blocked by unavailable ModDev 2.0.107.

## Previous checkpoint

Testing 0.1.91 • Courier route audit. One persisted UUID per paper, exclusive runner and pending-report lock. Only signed requests appear on the board. Take letters at supplier and delivery stops, one bounded return pickup, finish packed routes at dusk, salvage usable batches after supplier failure. Check four couriers, blocked supplier and full inbox in game. Java parsing, isolated ticket/receipt and Sightings checks passed. Gradle check blocked by missing ModDev 2.0.107.

## Previous checkpoint

Testing 0.1.90 • Rack loads credited on one outbound board visit. Supplier goods delivered directly before reporting actual receipts at the board. Failed rack quantities reopen, blocked board defers reporting. Verify mixed loads, reloads and board routing in game. Isolated Java checks passed, full Gradle blocked by missing ModDev plugin.

## Previous checkpoint

Testing 0.1.89 • Separate shopping lists per visit, skip outstanding lines. Merge idle tickets for the same worker on courier board arrival. Preserve in-flight reservations under a grouped wall listing. Preview and delivery retain distinct phases. Isolated Java routing tests passed. Next verify two couriers delivering to one site in game.

## Previous checkpoint

Testing 0.1.88 • WorkerMail.warehouseStock returns loaded rack totals for the nearest warehouse within 256 blocks, checking owner and excluding both halves of locally linked chests. Optional integration for Farming 0.7.183. Test rack transfers and unloaded chunks.

## Previous checkpoint

**Testing 0.1.87 • Shared worker portraits and live activity**

Overview shows equipped couriers. Couriers tab shows all four station cards. Build with Core 0.1.39. Java source parse and isolated card bounds checks passed. Full build and gameplay unverified. Next, open Overview during active work and check the name, activity and nearby controls.

## Previous checkpoint

**Testing 0.1.86 • Handle bracket selection in warehouse previews**

Warehouse reports one design on either bracket. Core supplies the shared kit HUD editor. Build with Core 0.1.38.

**Checks.** Java 21 syntax parse passed. Isolated layout tests covered dragging, pinning, reset, serialization and scaling. No NeoForge build or in-game test here.

**Next.** Try both brackets and open HUD Position from the warehouse kit.

### Prior release notes

**CurseForge preparation • NeoForge 1.21.1.** See RELEASE_NOTES.md. Core 0.1.36, Farming 0.7.162, Mining 0.7.51 and Logistics 0.1.84 (first public beta). Code snapshot 60fbd0cd63 on `main`. Utilities unchanged. No upload or publication.

**In game.** Player confirmed cyan guides through water, stopping above a tunnel and returning after a block was removed. Exact installed builds unverified.

**Checks.** Gradle versions and dependency declarations reviewed. No compiled release files or live end-to-end refund and delivery verification here.

**Next.** Build the four together in Workshop for Neo Testing and Release. Verify two remote teardowns leave a third kit intact and a courier combines 20 warehouse seeds with 12 farm seeds before publishing Core first.

### Previous candidate

**Neo Testing • direct prefab refunds.** Build Core 0.1.36 first, Farming 0.7.162, Logistics 0.1.84 and Mining 0.7.51. On successful dismantle, return one controller, three corners and deposited stacks directly to the player with vanilla inventory overflow handling. No replacement controller or corner writes at the staging square. Existing terrain records still apply to the footprint. Old Warehouse marker entries are excluded from restoration. Preserve pending kit pickup rules.

**Checks.** Java syntax parsed. Isolated kit test with stub inventory passed in both teardown orders with different capacities, mixed variants and an empty creative kit. Source checks passed. No full NeoForge build or in-game results yet.

**Next.** Reuse a 5×5 square for two remote builds. Place a third partial kit there. Dismantle the first two in reverse with a full inventory. Check overflow, original ground, upgrades, unchanged third kit and no second refund. Repeat on existing saves including Warehouse and the Fishing Lodge.

### Previous build

**Neo Testing • support guides and placement range.** Build Core 0.1.35 first, then Farming 0.7.161, Mining 0.7.50 and Logistics 0.1.83. Update both sides. The site packet changed. Use the shared 32-block radius for movement, saved plans and server acceptance. After saving, the kit shows a suggested count and an independent Supports toggle. Cyan columns scan down at most 16 blocks from foundation cells (Warehouse basement included, Fishing Lodge only below the eight planned pile ends). No changes to construction costs, terrain or existing required support checks.

**Checks.** Java syntax parsed. Isolated stub checks passed for terrain, shrinking gaps, depth cap, basement and fishing pile ends. No full NeoForge build or in-game report yet.

**Next.** In Workshop test saving and reopening at 32 blocks, rejection at 33, both overlay toggles, partial fill and a rotated Fishing Lodge in deep water.

### Previous build

**Project shopping lists • Neo Testing.** Build Core 0.1.29 first, then Farming 0.7.160, Mining 0.7.49 and Logistics 0.1.82. The kit paper button issues or refreshes one list in the player's inventory per project. Includes all eight Farming designs, the lodge, warehouse and elevator crate. Inventory checks use each recipe's predicates. The list retains its last site balance while away. Loaded sites refresh or invalidate carried lists every ten ticks. Right-click or drop discards the list. Keep new kits registered on both sides.

Java parsing and isolated list checks with stand-ins passed for mixed stacks, full inventories, repeated clicks, deposits, unloads, replacement and completion. Workshop build and live testing pending. Test two half-supplied kits, then deposit mixed wood, reposition and refresh. Verify the second list survives completing the first and that dropping a list leaves no item.

### Previous build

**Construction sites • Neo Testing.** Build Core 0.1.28 first, then Farming 0.7.159, Mining 0.7.48 and Logistics 0.1.81 together. Accept a plan up to 16 blocks from its foundation despite obstructions. The owner's visible site shows blockers and a footprint after acceptance. Check entities at Build. Reposition keeps actual contributions and Esc leaves the previous plan in place. No Cancel button. Withdraw by stack, half or Shift-click a row. Only sneak-use an empty pending controller to pick it up. Existing standalone and completed building controls stay separate. The D.Y.E. machine has no corner kit.

Java source parsing and isolated stack transfer checks with stand-ins passed. Workshop compilation and in-game testing pending. In Survival save over a buried block, load mixed wood, toggle outlines, reposition, then check pickup refusal before emptying the kit and recovering the controller once.

### Earlier testing

**0.1.80 • Neo Testing.** Apply the half-stack minimum to the delivery across all automated buildings. Reserve matching rack fragments and up to four supplier shares together before sending a courier. Release the route on failure and return physical cargo normally. Keep 32/64 and 8/16 strict even after timeout, tools single and player papers exact. Core 0.1.27, Farming 0.7.158 and Mining 0.7.47 unchanged. Isolated Java 21 checks with stand-ins passed for split routes, missing stock, inbox capacity and delivery. Workshop build and live test pending. Test a chicken keeper with 20 warehouse seeds and 11 surplus at the farmer, then add one surplus seed and expect a single delivery of 32.

### Earlier build

**0.1.78 • Build alignment.** Default sibling Core build is now 0.1.27. No courier or runtime dependency change. Mining 0.7.46 and Farming 0.7.158 move workers away from mailbox stops. Confirm pickup of the existing Mining Lodge request during work hours. Workshop testing pending.

### Earlier candidate

**MAD: Logistics 0.1.78 • First public beta • Release candidate.** See RELEASE_NOTES.md. Workshop set: Core 0.1.26 first, Mining 0.7.44, Farming 0.7.156, Logistics 0.1.78. Added the controller recipe, enabled Survival planning and kit access, and made unbuilt controllers recoverable. Verify owner restrictions, partial kit cancellation and full teardown refunds before upload. Local installed versions unavailable. Full Workshop build and game tests pending. No upload.

### Previous development notes

**0.1.77 • Coop roof shortcut.** Neo Testing only. Couriers skip hay and barrel patrol targets and refuse uphill path steps onto either across all jobs. Level and downhill steps remain available. Stalled couriers on raised wood or supplies outside the warehouse can spend one route search on a reachable lower landing, at most once per ten seconds. No teleport. Isolated StrollCheck and Java syntax parse passed. Workshop compile and in-game test pending. Check the coop stack from both sides with an active delivery and a courier starting on the awning.

**Distinguish courier hook, spawn and bed exit blockers (0.1.76).** Neo Testing with Core 0.1.25. Station labels distinguish missing hooks, unloaded areas, duplicate packs, spawn space, power, bed and exit failures. Check a temporarily occupied bunk. Isolated Java checks passed. Workshop compile and in-game testing pending.

**0.1.75 • Mailbox-aware wandering.** Neo Testing with Core 0.1.24. Shared transient coverage by assigned mailbox across warehouses. New and overdue stops get priority with jitter, varied sight lines, road preference and ordinary wandering. Reservations expire independently of actual mail reports. Isolated coverage, sightings and stroll checks passed. Pending Workshop and in-game check with two couriers and a newly assigned greenhouse post. Verify separate routes and actual lamp visibility before pickup.

**0.1.74 • Share warehouse site checks and crop drops while keeping the basement dry.** Neo Testing, build Core 0.1.24 first. Pending Workshop and in-game checks for preview, placement, crop drops and dismantling on existing farms. Keep deep and flowing water blocked outside purpose-built fishing supports.

**0.1.73 • Reconcile automatic orders and protect player papers.** Neo Testing with Core 0.1.23, Logistics 0.1.73, Farming 0.7.142 and Mining 0.7.40. WorkerMail installs the Core reviewer. OrderReview handles stock already in the inbox once per paper, weighted options and Keep. Mining and sheep retain specialized row construction with common inbox accounting and guarded revision. Blank root keys and drafts are protected. Partial edits retain tickets, full cancellations invalidate them. Existing courier checks use the revised balance. SupplyCheck adds regression cases.

Java 21 syntax and isolated review checks with stand-ins passed. Gradle, Workshop and live gameplay unverified. Post identical manual and worker requests. Restock the worker during a multi-stop pickup and verify only the automatic balance shrinks and extra cargo returns.

**0.1.72 • Greenhouse seed rows.** Neo Testing with Core 0.1.22 and Farming 0.7.140. WorkerMail.trimFarmerBeds accepts independent deficits per seed and one shared bone meal deficit. Preserve single-seed trimFarmer for older Farming. Reuse the farmer note, incoming credit and revision path. Build defaults to the Core 0.1.22 jar.

Java syntax and isolated two-seed trimming, partial fulfillment, obsolete line removal and manual-note protection passed. No Gradle/Workshop run here. Test changing just one crop during an open two-bed request.

## Prior tests

**0.1.71 • Repeated small refills.** Neo Testing only with Core 0.1.20 and Farming 0.7.130. Automatic worker tickets share a per-mailbox history. After two completed small deliveries of the same need and component-matched source in 12,000 ticks, permit up to 1 then 2 then 3 spare units from the final rack pick. Cap combined units at min(4, stack/8). Never expand paper, supplier stops, manual orders, tools, weighted sources or Keep deficits. History resets on rebind/reload. Unapproved cargo returns normally.

Next, repeat one missing magenta blend ingredient with the same lapis source. Empty the inbox and use up local stock each time. Expect 1, 1, 2 if unreserved stock and space allow. Change ingredient, edit in transit, fill inbox and repeat with a player paper. Java syntax and isolated history tests with stub items passed. Workshop checkHall and live routing pending.

## Feeder checkpoint

**0.1.70 • Feeders.** Neo Testing with Farming 0.7.129 and Core 0.1.20. Courier treats poultry feeders and feeding troughs as obstacles at feet and underneath, including corner steering. Optional registry IDs only. Check a mailbox route around a feeder in both directions and repeat with a dye booth. Java syntax checked, Workshop and live pathing pending.

The former small dye delivery exception was superseded in 0.1.79. Watch sheep_feed revision and inbox during delivery of a missing blend source.

## Previous checkpoint

**0.1.69 • SupplyCheck repair.** Neo Testing with Core 0.1.20, Farming 0.7.127 and Mining 0.7.38. Workshop reached checkHall and failed at SupplyCheck.java:57. The legacy fixture omitted PartialAt while save writes zero for an unstarted timer. Check the normalized record and round-trip two distinct active deadlines, including one beyond 32 bits. No runtime routing or save format changes.

Isolated Java 21 persistence section with simulated NBT and packs reproduced the old failure and passed the updated assertions through reassignment and legacy team migration. Next, rebuild Logistics in Workshop to run the full NeoForge checkHall suite. No release upload.

## Previous checkpoint

**0.1.68 • Worker voices.** Neo Testing only. Build Core 0.1.20 first, then Farming 0.7.127, Mining 0.7.38 and Logistics 0.1.68. Local Workshop versions unavailable. No release upload.

Separate base and alternate voices for Pip, Hazel, Jasper and Clover. Use station identity and appearance together. Check mixed roster replies without disturbing routes.

Sneak and use a brush to hear the new style. Three-second reply cooldown per worker. Previously quiet workers also acknowledge successful inventory opens. No new idle chatter. Java 21 syntax and isolated selection, registration, sleep, cooldown and puff timing checks passed. 35 mono Vorbis files decoded. Full build and live mix pending. Next, toggle the style twice at least three seconds apart, then mute Voice/Speech to confirm silence.

## Previous checkpoint

**0.1.67 • Worker appearance variants.** Neo Testing only. Build Core 0.1.19 first, then Farming 0.7.126, Mining 0.7.37 and Logistics 0.1.67. Installed JARs and local Workshop versions unavailable. No release upload.

Pip and Jasper have braided variants. Hazel and Clover have facial hair variants. Station identity, uniform, name and pack ownership are unchanged. LOOK uses bit 2 for appearance and bits 0–1 for uniform. Check a mixed crew at work, on break and asleep.

Current appearances remain the defaults. With controller permission and build rights, sneak and right-click a worker with a main-hand brush to toggle the alternate without consuming it. Saved per controller or warehouse station, independent of names, job state and entity UUID. Ordinary inventory interaction stays intact.

Java 21 syntax checks passed. Isolated controller data checks covered 16 station combinations, restoration and toggle guards. Offline model study used simplified uniforms. Full NeoForge build and game test pending. Next, brush one worker, verify the inventory opens normally without the brush gesture, reload and check the choice persists, then toggle back.

## Previous checkpoint

**0.1.66 • Courier and mailbox efficiency.** Neo Testing only. Build Core 0.1.18 first, then Farming 0.7.125, Mining 0.7.36 and Logistics 0.1.66. Local Workshop checkout and installed versions unavailable. No release upload.

Index saved claims by worker position for direct lookup. Check live mailbox identity and loaded state each time. Rebuild on load and changes. Only sort pending mail on patrol. Limit idle wandering searches across warehouses with Core while keeping physical delivery and active recall budgets independent.

Java 21 isolated checks passed for scheduling fairness (120 contenders), separate worlds, mixed worker queues and service order. Mail lookup simulation passed for unload, replacement, reassignment and release. Changed Java files parsed. Full NeoForge build and in-game behavior pending. Move a mailbox between assignments and reload. Verify only the new owner uses it, then repeat the 32 + 64 + 32 delivery.

## Previous checkpoint

**0.1.65 • Multi-stop orders.** Shared Logistics change for Neo Testing. Same module companions as 0.1.64. Local installed JARs unavailable. No release upload.

Reserve useful warehouse stock first. Plan up to four supplier mailboxes against remaining credits, pack and inbox capacity. Prefer larger loads in stacks, then proximity. Skip added sub-stack stops exceeding 48 estimated extra straight-line blocks. Send letters physically, then release the messenger until ready. The board lists matching suppliers. Any free courier can load reserved goods, visit ready stops and deliver once. After 2400 ticks from the last letter, use staged partials and drop missing portions. Replan idle reservations after another 2400 ticks. Player extraction and interrupted travel can still force replanning. Keep ordinary cargo recovery and transient claims on reload.

Java 21 isolated simulations passed 32 + 64 + 32, concurrent unrelated work, replacement courier, cancellation, unavailable donor, timeout with zero or 11 staged, prior single-supplier and 131 routing cases. Policy assertions and Java syntax checks passed. Full NeoForge build and live travel pending. Next, build Logistics in Workshop and request 128 wheat with 32 on racks and two farms offering 64 and 32. Delay one farm, verify another order runs and one final drop clears the paper.

## Previous checkpoint

**0.1.64 • Combined deliveries.** Neo Testing with Farming 0.7.124, Mining 0.7.34 and Core 0.1.17. Logistics-only change. Local profile not accessible. No CurseForge upload.

For an eligible rack batch plus supplier stock, project the rack allocation against remaining credits, inbox and backpack. Reserve it for the ticket on the racks and send only the residual demand. The messenger is free while the supplier prepares the load. Any free courier may fetch both portions for one destination stop. The board tooltip distinguishes reserved from packed. Reservations bind MAD couriers, not players or external extraction. Recheck stock at withdrawal. On reload, replan uncompleted joins from physical goods and return unfinished backpack cargo through the normal deposit path. This version supported one supplier per combined load. Preserve 0.1.63 handling of tiny rack balances.

Java 21 isolated checks with simulated inventories, travel and save tags passed for delayed handoff, competition, replacement courier, cancellation, missing rack stock, reload, full packs, weighted alternatives and the prior 131 routing scenarios. Full build and in-world test pending. Next, request 128 wheat with 32 on racks and 640 spare at the farmer. Delay supplier preparation, verify 32 reserved and a second job runs, then check a single 128-wheat drop.

## Previous checkpoint

**0.1.63 • Warehouse priority by useful load.** Neo Testing with Farming 0.7.124, Mining 0.7.34 and Core 0.1.17. Shared Logistics change only. No release upload. Local profile and Workshop builds unavailable here.

Check racks for a normal batch first, then suppliers. Do not undercut half a stack after a timeout. Manual papers remain exact. Tools remain immediate. Preserve exact quantities, Keep and RS boundaries. Recheck at supplier arrival. Include matching outbox stock in producer loads and request only the difference. A small rack balance must not override a normal supplier load even after timeout.

Java 21 policy checks and 131 isolated routing scenarios with simulated inventories and travel passed. Full NeoForge compilation and live testing pending. Next, request 128 wheat with two on racks and 640 usable at a farmer. Expect 128 from the farmer and two left on racks. With 32 on racks, expect 32 first then 96 on the same ticket.

## Previous checkpoint

**0.1.62 • Warehouse-first batches.** Neo Testing with Logistics 0.1.62, Mining 0.7.34, Farming 0.7.124, Core 0.1.17. No release upload. Installed profile and local working copies unavailable here.

Keep one ticket per need and prefer racks. Always require half a native stack for automated stackable deliveries. Player-written quantities and individual tools stay exact. Any participating outbox may supply component-matched items. Producers offer protected surplus. Rank eligible loads in stacks then by distance. Avoid arbitrary chest pulls.

Java 21 isolated checks with simulated inventories passed for rack priority, component matches, partial deadlines, alternatives, supplier contention, cancellation, mine reserves and ring geometry. All changed Java sources parsed. Full NeoForge build and live test pending. Next, use an empty warehouse and an existing large wheat ticket. Verify 10 surplus waits, 32 dispatches before timeout, and a second courier cannot claim the same supplier.

## Previous checkpoint

**0.1.61 • Shared supplier routing.** Pair Farming 0.7.124 with Logistics 0.1.61. Direct letters respect Keep and operating reserves while production goals still protect passive overflow. Farmers check letters between crops. Warehouse rotates claims and can source plain items for posted player orders too. Preserve manual papers and cancellation rules. Hover the board row during a live assignment to see supplier and coordinates.

Isolated Java checks passed for competing wheat orders, exclusive claims, reserves and egg routing. Full build and live test pending. In Neo Testing try several wheat orders with local wheat below production goal, verify alternating service, Keep and seed protection, then retest eggs for Gary.

## Previous build

**0.1.60 • On-demand surplus.** Paired Farming 0.7.123 and Logistics 0.1.60. Warehouse first, then an explicit supplier letter for an automatic ticket. Producer snapshots exclude protected stock. Test an existing compost ticket with only eggs enabled, an idle automatic chicken keeper with an assigned mailbox, 41 stacks in local linked storage below overflow, and no warehouse eggs. Check supplier visit, keeper collection, 4 stacks per base courier or up to 6 with upgrades, partial final load, cancellation and no second courier debit. Isolated stub tests passed 40 inventory and 9 routing cases. Full build and world verification pending.

**0.1.59 • Shared supply choices.** Mining 0.7.33 groups suitable iron and diamond picks. Board rows show the primary quantity outstanding and alternatives, with actual option counts on hover. Check one gold order with sticks and no iron, then deliver either a pick or three ingots. Also verify torches, planks, partial deliveries, and a separate player ticket. Isolated order checks passed. Workshop build and live verification pending.

**0.1.58 • Dynamic warehouse exits.** Supersedes fixed front lanes. Scan loaded ground-floor perimeter for doors and open passages per outbound leg. Rank by estimated trip via landing, retry failed routes within the existing search budget. Current Hall is a rectangular 14×16 plan. Test rear and side entrances on a suitable layout, blocked nearest door, standard prefab, and loaded departure from a rear rack. Four rotation simulation passed. Full build and game checks pending.

**0.1.57 • Warehouse departure.** Test an order for a mailbox far behind the rear wall, starting near the end rack. Require an exact path to an exterior front door landing before long-distance partial paths. Check both lanes, return, a second delivery and all rotations. Isolated navigation simulation passed. Workshop compile and live test pending.

**0.1.56 • Raised Mining Lodge.** Prefab post coverage now reaches three blocks below Home, one above and four horizontally. Test the lower yard beside the entrance stairs, then confirm assignment and miner access from the loft. Storage and standalone bounds unchanged.

Player-written root papers have a blank key, including after acceptance. Child lines alone do not identify ownership. Leave manual tickets alone through reassignment, settings changes, save/reload and stock changes. Test a manual and automatic bone meal request together, including with Jasper already carrying goods. Check the board, cargo return, mixed lists, a second delivery stop and overlapping couriers. SupplyBook checks live quantities at handoff. Delivered inbox goods stay put.

Jasper appeared suspended beside a fence near the dye ledger. A fence perch is plausible but unconfirmed. Retest 0.1.54 recovery with water and a pit nearby, then verify he resumes deliveries. Keep the normal one-block drop guard and avoid automatic recall. Test mining post assignment at four and five blocks horizontally beyond the prefab, with a neighboring workplace.

Use the existing NeoForge 1.21.1 Workshop test save. Build the following together from GitHub. These references identify the code before this documentation update.

- MAD-Farming 0.7.118 on `feature/composter-cottage` at a5ee1a1
- MAD-Logistics 0.1.55 on `main` at ca3ae9a
- MAD-Mining 0.7.32 on `feature/snow-layer-placement` at fbba51b

Worker order review passed isolated Java checks with stub inventories for mixed lists, partial credit, manual paper preservation and reduced mine/compost demand. Changed Java sources parsed. Full NeoForge compilation and live delivery tests remain unverified.

## Recent changes

**0.1.55 • Worker order review.** Pair with Farming 0.7.118 and Mining 0.7.32. Preserve blank-key player papers through workplace changes. Recheck mixed tickets, loaded couriers, partial deliveries and reloads. Prefab mining posts can stand up to four blocks beyond Home with one block of vertical tolerance. Keep access clear. Standalone bounds unchanged.

**0.1.54 • Fence recovery.** Test a courier balanced on a post or rail beside a booth. After one second he should walk off toward nearby dry solid ground, favoring the approach side. Check a two-block pit, water, an occupied landing and normal stair travel. With no safe exit he should stay put. Verify cargo and route resumption.

**0.1.53 • Mining Lodge integration.** Pair with Mining 0.7.31. No Farming required for mining mail. Standalone Home Zone or compact lodge plus a one-block horizontal border. Test a single mining ticket, partial delivery with cargo already reserved, local surplus, disabled mine and full inbox.

**0.1.52 • Multi-stop delivery.** One owner per ticket. Saved slot masks separate deliveries from return freight. Couriers load more recorded orders while room remains, visit nearest stops, and collect exports at delivery stops plus one claimed nearby export per leg (six blocks extra straight-line travel). Test three six-stack tickets, same-item orders, concurrent couriers, reload, cancellation, recall and blocked inboxes. Farmer sourcing remains separate. Patrol destinations reject elevated or hollow roofs, drops limited to one block, booth entry guarded, stalled navigation avoids a failed step for 60 ticks under the existing shared search budget. Test stairs and dirt paths. No automatic teleport.

**0.1.51 • Courier packs.** Speed levels 0–4 allow 4/6/9/12/18 stacks per courier. Test mixed orders, outbound pickups, view-only slots and removing upgrades in transit. Loaded overflow stays visible and unloads normally.

**0.1.50 • Cross-color alternatives.** Match sheep_feed lines by their primary item. A pink substitute for magenta must not create a separate pink request on refresh. Use Farming 0.7.116. Test one delivery, ticket retention and wheat in the same order.

**0.1.49 • Pigment labels.** Show the alternative name for a single substitute and list all choices on hover. Farming 0.7.113 sends six more pigment options through the existing mixed-order API. Check green dye or cactus, lime dye or sea pickle and the three blue options.

**0.1.48 • D.Y.E. booth routing.** Avoid idle goals within two cells of a Farming booth. Keep the footprint out of courier paths and finish turns beside glass. Replan stalled deliveries or abandon stalled patrol stops without dropping cargo. Test beside the booth with sheep, then verify an actual mailbox run and warehouse return. Farming remains optional.

**0.1.47 • Dye or flowers.** Use Farming 0.7.88 and Logistics 0.1.47. With a linked D.Y.E. booth, each applicable dye line accepts matching flowers. Large flowers cover two batches. Unlinked remains dye only. Test in Neo Testing with no RS, missing red, no red dye, poppies in warehouse. Check one combined paper, courier delivery, collection, Bo Peep loading and cranking the poppy, and no repeat order. Older Logistics uses exact dye orders. Isolated Java tests passed, live build and trip still pending.

**0.1.46 • Sheep shopping list.** Bo Peep carries one sheep_feed paper for wheat and needed dye colors. Logistics 0.1.46 required for mixed lists. Older versions keep wheat-only behavior. Test in Neo Testing with Farming 0.7.87 and Logistics 0.1.46. No RS, active sheep barn, assigned mailbox, empty trough, two breedable adults, Auto Colors and shearing enabled. Choose unlimited wool with a missing color, clear that dye and wheat. Verify a single paper, then deliver only wheat and verify dye remains. Disable breeding to check dye-only ordering. Check partial deliveries, changed color selection and save/reload. Isolated tests passed. Full build and live courier trip still pending.

**0.1.45 • UI hover help.** Check request quantities, scrolling alternatives, rack shelves and upgrades. Yellow purpose, aqua action, gray details, red warnings. Java syntax and isolated hover geometry checked. Workshop build and in-game verification pending.

**0.1.44 • Entrance frames.** Chest and paper over the Warehouse double doors (#2). New builds only. Check rotated placement, reload and dismantle alongside a player frame. Java syntax and coordinate checks only. Workshop build and game test pending.

**0.1.43 • Test pending.** Yellow explains the item, aqua shows setup or use, gray adds a short detail. Check the warehouse and mailbox separately from the release profile.

**0.1.42 • Workshop test pending.** Preserve user lore. Check Warehouse Controller, courier backpack and mailbox separately from the three-module Survival release.

**0.1.41 • Placement test pending.** Grass plants, ferns, flowers, vines, moss carpet and thin snow should clear in preview and placement. Keep crops, fluids, block entities and solid obstacles. Dropped items do not block placement. Test with a flower and loose dirt in the footprint, then check that a chest still blocks it. Java syntax checked. Full build and gameplay unverified.

**Logistics 0.1.40** on `main` at `b11001f0` (last code change). NeoForge 1.21.1, Java 21. No release or merge requested.

**Next session — sheep wheat delivery.** Workshop 1.1 → Pull from GitHub first → Farming 0.7.45 and Logistics 0.1.40 → Neo Testing only. Core 0.1.10 and Mining 0.7.15 can stay installed. Sheep code is pushed. Java parsing and isolated demand and routing checks passed. Workshop build and in-game result are unconfirmed.

1. During work hours, use a powered standalone Sheep Barn with an assigned mailbox and no RS connection. Set two adult sheep, cap 8, Breeding on, Culling and Color Management off.
2. Set wheat Keep to 0. Clear wheat from the herder, barn storage, inbox, trough and warehouse. Leave the wheat Farmer at least 128 surplus wheat above reserves with an assigned mailbox.
3. Expect one 64-wheat request, a courier taking the order to the Farmer, direct delivery to the Sheep Barn, then feeding and breeding. Confirm the request clears. Record the player's result before moving on to dye.

**Previous checkpoint.** Player reported the worker inventory and empty rack update looked good on Core 0.1.10, Farming 0.7.44, Logistics 0.1.39 and Mining 0.7.15. Shared view-only cargo screens retain 2, 9 or 27 slots. Couriers avoid empty chest bays without preventing chest placement.

## Autonomous logistics checkpoint

- Sheep use `sheep_feed` for wheat. At 10 or fewer usable, top up to 64 while breeding needs feed. Respect Keep, carried wheat, existing deliveries, trough coverage and wool birth planning. Dyes share the wheat note from Logistics 0.1.46. Warehouse stock takes priority. Direct Farmer dispatch requires at least 32 outstanding.
- Player confirmed direct chicken, cow and mixed pig feed routes. Pig feed accepts carrots OR potatoes OR beetroot toward one total. Manually emptying a cow trough mid-batch required cycling Breeding off and on. Recovery remains open.
- Gary emptied the mailbox and two couriers cooperated. Keep disabled compost inputs out of outstanding demand. Retest cancellation and a third visitor queue when changing mail handling.
- Workers retain production locally. SurplusTrip starts at 90% occupied Home slots and drains toward 50% using free cargo and outgoing slots. Protect local needs, use full stacks for normal overflow and let explicit supplier letters bypass overflow thresholds. A met wheat stock goal explained the Farmer stopping. No confirmed speed bug.
- Player reported the population and warehouse changes looked good on Farming 0.7.43 and Logistics 0.1.38. Population supports direct entry and Shift ±5. Warehouse has four upgrade slots, up to 300% work and 150% travel. Inventory scans are silent. Rack sounds require courier proximity.
- The interior board has a separate UI, writing and pencil. Preserve the approach through the doorway before turning toward the board. Check rotation, blocked writing positions and reload when changing it.

## MAD Workshop • Windows

For updates, give the player the **mod checkboxes, destination and one focused test**. Skip PowerShell unless requested or needed for troubleshooting. Default to **Neo Testing** only. Local means Neo Play. Release is for explicit release preparation. Check the installed version columns before diagnosing a missed update. Keep backups outside mods.

MAD Workshop is a standalone Java 21 desktop app delivered as MAD-Workshop.zip. Its JAR stays outside mods. Git sync uses configured branches, with Mining and Utilities following the local checkout by default. Launch test save optionally installs a Testing-only helper for MAD_Testing. Workshop passed simulated install and rollback checks. The player confirmed Workshop 1.1 works on Windows and MAD_Testing loads automatically after clicking Play in CurseForge.

## Courier and mailbox checkpoint

- The player confirmed automatic Composter assignment, a 9,344-point paper with ingredient equivalents, working deliveries and the courier inventory view.
- `82e49cd` introduced four independent paper slots. Show scribbled paper only. Click samples on the same paper to add required items or quantity, close to post, right-click empty-handed to cancel. A shopping list needs every line. Gary's compost note accepts any mix by organic value. Hover for requested, delivered, outstanding and in-transit quantities. Scroll four options at a time with “+N more”.
- `464ae98` exposes the whole assigned inbox. Farming `fee78c8` consumes it. Only accepted goods reduce the order. Check space before packing, return excess to the warehouse if the inbox fills en route, and let returning workers discover restocks naturally.
- `5f22e8a` caps each paper at **two couriers**. Once the first departs, one available patroller can run home to help if stock and unreserved inbox space remain. No literal shout. Each two-slot pack reserves its actual cargo. Pickup and delivery share a short-lived queue at the envelope side. Respect the resident and retry after a bounded wait.
- The two-per-paper cap under contention and third-visitor queue still need gameplay verification. Targeted compilation with stubs and simulated 1,200-carrot, reload, full-inbox and queue checks passed. These do not establish in-game behavior.

## Courier roadmap

The player approved the warehouse appearance in 0.1.5. Survival protection and decorative frames still need review. The [approved village logistics plan and implementation checklist](https://github.com/Cawfee83/MAD-Logistics/issues/1) covers milestones 2 and 3. Read it before delivery work. The seed example, supplier orders, paper-reading animation and player contributions are all in scope. No delivery implementation in this documentation change.

1. Resident couriers. Recruit the first from the included pack and up to three more from equipped hooks. Bind each resident to a station and bed, wear the custom backpack on shift, return it after work, relax and sleep. Keep ownership stable through reloads and teardown.
2. Delivery network. Discover sites through mailboxes, dispatch one active task per courier, respect stock goals and capacity, and prevent duplicate Refined Storage transfers.
3. Management. Show status and assignments, recall individual couriers, add speed upgrades and carrying capacity, refine warehouse inventory controls.

## Mailbox design for milestone 2 • automatic Farming association

- Use a fixed 256-block warehouse service radius, separate from torch spotting (~20 blocks). Use registered mailbox positions for coverage, no full-area block scans. Service eligibility does not guarantee a currently loaded route.
- Outdoor travel design: aim toward the destination, pathfind to safe intermediate points in loaded terrain and request the next leg while still moving. Start around 16–24 blocks per leg with 5–8 blocks of lookahead. Use remaining path length, not literal chunk crossings. Keep following the current path until a replacement is ready. Approach the actual interaction point directly once close.
- Budget route searches across couriers. Remember failed legs, allow sideways or temporary backward detours and widen the search within limits if progress stalls. Do not force-load chunks. Defer unreachable tasks with backoff, preserve cargo and prevent duplicate claims. Test four simultaneous routes across chunk edges, a long fence with an offset gate, a river crossing and an unloaded destination. Distances are tuning suggestions. Existing indoor behavior stays separate.

- Approved placement rule: use existing Show Zones to guide placement. One mailbox per controller. Among controllers whose Home or Work Zone contains the mailbox, exclude those with an assigned mailbox first, then choose the closest remaining controller. Read-only assignment. No switching, dropdowns or manual pairing, including overlaps. Never displace an existing mailbox.

- A cheap player-placed mailbox in a controller's Home or Work Zone supplies the link. Automatic discovery, no manual rod pairing. Workers leave requests and outgoing goods there. A lit blue torch advertises pickup, not contents. The visiting courier learns the details at the mailbox and brings goods and requests back to the warehouse.
- During work hours idle couriers walk casually between village sites and pause to socialize. Run on every active task, including going to a lit mailbox and returning with the pickup. Start with roughly 20 blocks for spotting blue flames.
- One task per courier, no multi-stop detours. If a busy courier spots another lit mailbox, mark that mailbox for pickup. An idle colleague can take the call. Keep only one outstanding pickup per mailbox and retain unclaimed sightings until someone is available. A sighting does not transmit a worker's supply request. Shouting is the rationale, no literal chat or sound required.

## Warehouse shortages • contributions and shortages pending

- Extend the existing request board. Couriers post shortages, players can inspect and contribute, and incoming warehouse stock reduces shortages automatically. Track the original requester.

## Preserve the working warehouse

- Work starts at 0, relaxation at 12200, sleep at 15000. Keep varied hats and scarves, the strap grip, and natural rack-side wandering. Residents hang packs, sit at the foot of their beds and snack. The player added two fences behind the stair opening in the test world and reported smoother bedtime traffic.
- Right-click to inspect cargo. Use an empty hand on the empty hook to recall a courier. Preserve chest animations, open-door guidance and exact front-of-mailbox alignment via Core MailboxAccess.
- 0.1.5 raises the final warehouse controller one block into the front brick and leaves its previous location open for power. The plan origin stays at ground level. Pick access positions separately per prefab with the player. No universal hatch. Already built warehouses retain their old position and teardown rules. Remove redstone before dismantling if it occupies the original controller or foundation marker. Physical access only, RS network support is still pending.
- 0.1.4 indexes generated parts per dimension for Survival break, tool, piston and explosion checks. Both layouts register on controller load. Tracked replacements and player storage must be removed before teardown. Air gaps no longer block removal. New builds leave the power space below open. Starter pack locked for old halls too. Survival protection and legacy teardown still need gameplay checks.
- Keep the 5×5 foundation setup. Enter saves the hall location and rotation and opens the kit. Right-click the original controller to resume. Test mixed wood and named stacks, reload, Reposition then Esc, confirm a move, obstruct and clear the site, cancel with a full inventory and collect later. Breaking a planned controller should drop the controller and contributions. Build explicitly and dismantle twice across two cycles. Collect the original stacks once per cycle at the original controller. Try two players, old halls, missing hooks, player chests and power access. Starter pack stays on its hook for paid halls. Costs are provisional per design, larger designs should cost more. Only one layout available.
- Build note — checkHall must use the Java 21 project toolchain even when Gradle starts on Java 17. Both launcher configurations passed clean builds here. Distinguish GitHub repositories from confirmed local checkouts when giving Windows instructions.

## MAD Logistics design

- A required warehouse prefab combines courier quarters, workstation and racks. Offer selectable designs with equivalent function. Players supply the double chests. No separate courier huts or building growth tiers.
- Keep direct Refined Storage transfers for networked controllers. Couriers serve linked redstone-powered sites so remote farms and lodges need no long cable runs. Support optional warehouse integration with Refined Storage and reserved supplies. Collect letters and goods at a single stop. Flag other pickups for teammates.
- Recruitment design agreed. Four basement stations with beds, named hooks and one included Courier’s Backpack. Each additional equipped stand recruits a courier. Workers take packs on shift and hang them up at night. Recall an active worker to finish the delivery before removing the pack. No player inventory in the pack.
- Current shaped recipe for one pack, top to bottom — leather / Ender Pearl / leather, leather / regular chest / leather, iron ingot / diamond / iron ingot. The pearl replaces gold. No Ender Chest or Nether trip required. The recipe and stand interaction are implemented.

## Later design notes

Current packs have two slots. Extra capacity per speed upgrade is a future idea. The tall and single-level layouts should have equivalent capacity. Plan rolling ladders for upper racks. Keep the pearl on the backpack only. No chest ornament. Prioritize needed deliveries, mark sightings on return trips without detours, coordinate reservations across couriers and respect Keep thresholds. Consider reserved, shared and deposit-only rack access via one warehouse interface. Confirm details before implementing.

## How we work together

- Use panes for prefab windows unless a pane would meet a door. Keep MAD controller casings and on/off lights identical across modules. Only change the central icon.

- Be direct, warm and conversational. A little humor fits. Explain mechanics in plain language using what the player sees. When asked why something happened, trace the actual behavior before guessing or changing it.
- Treat brainstorming as design discussion. When asked for concepts, stay at that stage. Generate images only on explicit request. Once the direction is approved, take initiative on details and deliver a meaningful, testable milestone. Ask only when a decision affects the result and existing work doesn't answer it.
- Review the screenshots, previous decisions and related implementations first. If the user says “like the others,” find the working example. Don't make them teach the same behavior again.
- Preserve what the user already likes. A request to fix the direction of an animation shouldn't change movement, timing or balance. Treat existing worlds and player-built structures as valuable.

## MAD design preferences

- Keep item tooltips and mouse-over help consistent across controllers, tabs, fields, icons, construction kits and other menus. Use yellow for purpose, aqua for the next action, gray for useful details and red for warnings. Include only the lines the player needs right now. Keep the item name and custom lore intact. Use short, plain language and the exact control names. Explain important defaults, limits and irreversible actions before the click. Skip repeated labels, translation keys, developer notes, redundant game-mode labels and unrelated upgrade instructions. Keep technical detail in Diagnostics. Identify who needs the items, who supplies them when known, quantities in transit and whether alternatives can be mixed.

- Use the established family of controller faces, tabs, upgrade slots, icons, labels, tooltips and interactions. Check a sibling controller before designing a new one. Keep settings relevant and defaults useful.
- Make work understandable from across the yard. Workers face the object, reach the right part and take long enough to see what happened. Align the animation, visible contents and actual transfer. Check clearance and sight lines from player height.
- Favor practical mechanisms, restrained materials and small functional details. Use vanilla items where they fit. Introduce custom parts when they earn their place. Keep manual interaction convenient alongside automation.
- Automate repetitive errands. Batch trips, account for stack limits and different outputs, respect stock reserves, and let workers continue useful tasks when one input is unavailable.
