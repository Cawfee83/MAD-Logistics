# MAD Logistics live handoff

## Resume here

**Next test.** Farming 0.7.45 + Logistics 0.1.40. Sheep breeding requests wheat to 64 usable at ≤10, respecting Keep, trough coverage and color planning. Warehouse first, then direct Farmer for ≥32 outstanding. Test with two sheep, cap 8, colors and culling off, empty trough and warehouse, surplus Farmer wheat. No dye orders. Isolated routing and demand checks passed. NeoForge build and gameplay pending.\n\n**Previous test.** Player reported inventory and rack changes looked good.

**Previous test.** Player reported Farming 0.7.43 and Logistics 0.1.38 looked good.

**Logistics 0.1.38** on `main` • NeoForge 1.21.1 • Java 21 • gameplay baseline `8c41ab9c`. No release or merge requested.

**Confirmed in game.** Player reported the Farmer test passed on Farming 0.7.33 and Logistics 0.1.31. The 62-wheat partial stayed local, a full stack went to the warehouse, and the small seed trips stopped.

**Chicken Keeper passed** on 0.7.34 / 0.1.32. The 8-seed ration caused small orders. Farming 0.7.35 now replenishes usable feed to 64 at 10 or less during breeding demand. Existing orders keep their remaining balance above 10. Feeding allocations unchanged. Logistics 0.1.33 adapts the farmhand uphill stair controller, two-block path drop limit and grounded edge guard. Java parsing and stub mail/batching tests passed. No full NeoForge build or movement test here.

**Confirmed in game.** Farmer-to-coop seed delivery passed on Farming 0.7.36 and Logistics 0.1.34. The warehouse gets first chance, then an automatic chicken_feed shortage of at least 32 goes to one wheat farmer. Temporary supplier letters expire or reset on reload. Original orders and physical cargo persist. No social simulation.

**Cow pass.** Player confirmed direct delivery after toggling Breeding to reset a manually emptied batch. Keep trough recovery on backlog.

**Gameplay pass.** Mixed pig feed test worked as planned on Farming 0.7.42 / Logistics 0.1.37.



pig_feed shares one count, honors per-food Keep, refills at 10 or fewer usable during breeding demand. Warehouse first, then one matching crop supplier for 32+ missing. Java parsing and isolated tests passed for mixed credit, duplicate prevention, crop selection, two runners, cow/coop and overflow. Full builds and gameplay pending.

Player reports things flowing after diagnosing wheat stock goal. No confirmed speed bug. Overflow uses free cargo slots and nine outgoing slots, begins at 90% occupied Home slots and stops at half. Direct letters bypass thresholds.

Work in small chunks with one specific test per build.

**Chest-first exports.** SurplusTrip handles ordinary stackable harvests, composter bone meal, livestock stock outputs, kept stackable catches and selected logs at mailbox-linked resident sites. Require one full standard stack from a single reached storage unit above protected needs. Recheck on arrival. Use persisted cargo on interruption. Keep direct RS separate. WorkerMail trims only automatic farmer seed lines and limits worker outbound deposits to whole stacks. Cargo leaves full stacks if the warehouse lacks room. Manual partial offers and inbound requests can still be small. Java 21 parsing and isolated simulated batching, seed revision and capacity checks passed. Full builds and gameplay pending.

**Prior test still relevant.** Check the board from inside the existing hall. It should turn inward on its next loaded refresh. Right-click for an independent parchment list. Follow a courier indoors and verify writing at the post. Test reload, a blocked writing spot and teardown.

**0.1.30 correction.** The player liked the 0.1.29 model, pencil and writing but the board was on the wrong face. Keep the artwork, place the board inside and use a dedicated menu and screen. Identify the requester explicitly, distinguish manual player papers and show total and outstanding quantities. The controller retains Overview, Storage and Couriers only. Hall.boardFace() and writingSpot() align the interaction and courier for each rotation. Java 21 source parsing, isolated geometry checks and request simulation passed. Full build and gameplay still pending.

**Active requests.** The player chose the front spruce post at Hall.at(5,1,0). Only the original protected upright post is upgraded. Board opens its own RequestMenu and RequestScreen. Pending pickup previews are for player testing only. Dispatch still requires physical pickup. Collected papers show couriers, delivered and packed counts, remaining demand, and approved compost alternatives in points. Loaded assigned sites in range supply previews. Unloaded ticket destinations show coordinates. Board marking follows recorded orders. A timed fallback allows indoor registration if the writing spot is blocked. No contributions, priority editing or supplier letters yet.

For 0.1.29, Java 21 parsed 14 changed Java files. A temporary stub simulation passed for two sites, multiline orders, packed stock, unloaded destinations, pagination and completion. Checked board JSON layers in all four rotations. Added HallCheck assertions. Player screenshot confirmed the 0.1.29 board appeared in game.

**Confirmed in game.** Gary empties the whole mailbox in one visit. Two couriers worked together on a delivery.

**Shared seed demand.** Phil’s first 128-seed paper appeared fulfilled and he requested 32 more. Gary received seeds after the player unchecked them and restocked the warehouse. The previous input save did not invalidate an existing ticket.

**Also verify the prior seed fix.** Leave wheat seeds unchecked at the composter, inspect its existing paper and restock seeds. Verify no new seeds arrive there. Check packed cargo returns and approved alternatives remain. Farming filters saved papers on input save and every second while loaded. Logistics replaces affected tickets, preserving remaining points and Keep credit, or clears empty papers. Player papers and delivered inventory stay untouched. Phil now orders the uncovered planting demand independently of carry capacity. Java 21 stub checks passed for seven ticket phases and the 160-plot case. Full build and in-game checks pending.

**Later check.** Watch a third visitor approach a busy mailbox. Verify the workers take turns at the envelope and resume their routes without getting stuck.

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

- Use the established family of controller faces, tabs, upgrade slots, icons, labels, tooltips and interactions. Check a sibling controller before designing a new one. Keep settings relevant and defaults useful.
- Make work understandable from across the yard. Workers face the object, reach the right part and take long enough to see what happened. Align the animation, visible contents and actual transfer. Check clearance and sight lines from player height.
- Favor practical mechanisms, restrained materials and small functional details. Use vanilla items where they fit. Introduce custom parts when they earn their place. Keep manual interaction convenient alongside automation.
- Automate repetitive errands. Batch trips, account for stack limits and different outputs, respect stock reserves, and let workers continue useful tasks when one input is unavailable.
