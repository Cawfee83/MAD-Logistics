# MAD Logistics live handoff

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

## Warehouse shortages • approved, pending implementation

- Agreed direction: a protected requisition board near the warehouse controller. Couriers post shortages, players can inspect and contribute, and incoming warehouse stock reduces shortages automatically. Track the original requester.
- For a worthwhile shortage, send the same order to one known producer by mailbox. Couriers know who can produce an item but cannot see remote inventory. Phil checks his own stock, protects his seed reserve, and holds the order until he can put a meaningful batch in outgoing mail for the chicken keeper. Avoid duplicate fulfillment if the warehouse gets stock meanwhile. Address producer shipments directly to the original requester. Keep one supplier per order, no recursive requests, and show workers reading letters. Exact thresholds and cancellation mechanics remain tunable.

## Resume here

**0.1.14 automatic Farming mailbox assignment.** Player confirmed the composter zone outlines in Farming 0.7.23. The mailbox uses its lower post position. Loaded Home and Work Zones qualify, including expanded homes, vats and detected pens. Pick the closest unclaimed controller by squared 3D distance. Save claims per dimension, reserve across unloads and release when broken. Read-only label includes a saved worker name when present. FarmSites uses public Farming methods dynamically. No Farming dependency for standalone warehouse use. MailDirectory checks loaded chunk block entity indexes within six chunks of active posts every 40 ticks and after placements/removals. Check performance with many posts. No Mining integration yet.

Next test the existing outdoor mailbox at Gary's. Add a second, reload, break the first and verify reassignment. Move the edge in and out and try overlapping zones. Java ownership and signal checks passed. Partial Java compilation with cached classes and dependency stubs passed. Full build and live pairing still pending.

**0.1.13 Village Mailbox pilot.** The blue soul torch supersedes the red flag in issue #1. Craft with five planks, one iron nugget and a stick. No fuel. Place on solid ground with two blocks clear. Six outgoing slots (shift-click destination) and four request samples call for pickup. Left-click a request slot with a stack to copy its type and count, right-click with empty cursor to clear. Six incoming slots show a letter independently. Warehouse distance is informational only.

Test in Neo Testing. Check all directions, open and close, leave one item, remove the last pickup and watch for smoke, check incoming alone, save and reload, then break either half in survival. Expect real contents once and no sample drops. Include the previously deferred seated knee check.

After pairing is verified, test the 20-block sighting and single courier claim before adding worker stock monitoring. No worker posting, spotting or transfers yet.

**0.1.12 seating and rendering.** Player liked the 0.1.11 couriers, especially individual hat colors and the hand holding a strap. Preserve both. Screenshot showed them sitting by the pillow facing the pack, with cap and arm flicker. Now approach the short foot end and face into the room. Sleep and pickup locations unchanged. Offset the cap from the forehead and enlarge sleeves slightly to separate elbow faces. Partial Java compile with stubs and standalone shift tests passed. Full Gradle, new HallCheck assertions and visuals pending.

Player likes the look, including distinct scarves. Minor seated knee/leg Z-fighting remains. Bundle the fix into the next feature build, no standalone build. Next milestone is the delivery network.

**0.1.11 courier appearance.** User wants relaxed, homey workers with Farming-style faces and a slight forward lean under load. Replaced the villager model, crossed arms, robe, nose and chest jewel with a custom articulated model. Each station syncs its own look. Caps, scarves, worn work shirts, boots, one arm bracing the load, separate tired, relaxed and sleeping faces. Pack model and recipe unchanged. No AI or hall changes.

Next inspect all four during work, seated snacking and sleep. Check strap, backpack and bread alignment, hat and shoulder clearance, and face expressions. All 13 UV regions checked for all four skins. ShiftCheck passed. Partial Java compilation used dependency stubs. Full Gradle and gameplay pending.

**0.1.10 evening rest.** At 12200 couriers return packs, sit facing out on their assigned beds, and occasionally lift cosmetic bread. Farming-style timing (80 of 360 ticks offset per entity). No inventory changes. Sleep at 15000. New builds include the two tested spruce fences at x6–7, z9. Older halls keep existing player rails and the earlier teardown rules.

Next watch all four at 12200 for at least 20 seconds, then 15000. Check seat height, leg and bread alignment and sleep transition. Standalone Java scheduling and snack tests passed. Partial compile used temporary API stubs. Full Gradle, HallCheck rotation tests and gameplay pending.

**0.1.9 idle behavior.** The player found the continuous patrol unnatural. Idle couriers independently choose reachable open destinations in the rack aisles, favor short walks, avoid other couriers and claimed spots, and pause for 6–20 seconds. No inventory handling or change to the evening return. Player likes the new idle behavior. Screenshot shows four couriers spread around the main floor with empty racks. Player added two fence blocks across the rear edge of the stair opening in-world. Player confirmed the two fences prevented the jam. Keep shift timing and stair AI unchanged. Standalone Java lane, timing and shift checks passed. Partial compilation used temporary dependency stubs. Full Gradle, HallCheck rotation assertions and gameplay pending.

**0.1.8 wake-up fix.** The mattress is above the pickup height tolerance. Recover locally to the assigned approach tile if standing on the bed and the landing is safe. ShiftCheck height and scheduling assertions passed, partial Java compile with dependency stubs passed. Player reported the morning retest went well. At relaxation time the four couriers converge on the central stairs, some jump from the ledge onto lower steps and they briefly jam before clearing on their own. Player considers the brief rush a test artifact. Keep existing stair navigation and shift timing.

**0.1.7 — evening follow-up.** In 0.1.6 Pip descended to the basement but stopped near his empty hook still wearing his pack. Likely cause is default pathfinding accepting a neighboring tile outside interaction reach. Now requests the exact approach tile with a short same-level finishing step. Standalone reach and shift tests passed, partial Java compile with temporary dependency stubs passed. Full build and gameplay unverified. Follow-up screenshot after 10000 → 12200 → 15000 shows Pip asleep in his assigned bed with the backpack on the hook. Exact return time and installed version unconfirmed. Player confirmed the morning restart and observed Pip patrolling the main floor around the central staircase. Follow-up screenshot shows four equipped couriers on the main floor. Player confirmed all four backpacks hanging and all four couriers in bed. Four-resident evening test passed. On the morning test three went upstairs and one stood on the bed with the backpack still hanging.

**0.1.6 resident pilot, milestone 1.** In-game report, Dec 20 — Pip reached the ground floor wearing the backpack, the assigned basement hook was empty and the front clasp was visible. Morning rounds subsequently confirmed. One starter courier (Pip), plus Hazel, Jasper and Clover from additional packs. Names and appearance are provisional. Controller NBT owns checked-out packs, recall and sleep claims. Unsaved bodies respawn at stations on reload. The rendered uniform uses a villager model, taiga coat, harness and the Logistics pack. Work 0–12199 with redstone, relax 12200–14999, sleep from 15000. Unpowered couriers stay home. No inventory transfers yet.

Right-click an active empty hook with an empty hand to recall. After return, click again to retrieve an extra pack or resume Pip. Check return navigation, sleep, reloading mid-shift and overnight, no duplicate recruitment, and dismantling after recall. Check the Couriers tab for live status. Survival protection testing remains outstanding.

ShiftCheck passed standalone with Java 21. Modified Java sources passed a partial compile using cached NeoForge artifacts and temporary API stubs for missing dependencies. Full Gradle, HallCheck (including new station geometry assertions) and in-game tests were not run in the development environment for 0.1.6. Earlier check results below apply to earlier versions only.

0.1.5 raises the final warehouse controller one block into the front brick and leaves its previous location open for power. The plan origin stays at ground level. Pick access positions separately per prefab with the player. No universal hatch. Already built warehouses retain their old position and teardown rules. Remove redstone before dismantling if it occupies the original controller or foundation marker. Physical access only, RS network support is still pending.

0.1.5 historical checks. Direct Java 21 compilation and HallCheck passed all four rotations including both older layout variants, current power gap and protection persistence. No full Gradle build or gameplay check here.

Player liked the kit UI, requested a Close button, reported Survival harvesting and used /fill on the old hall. Exact teardown blocker unknown. Close now uses normal screen close, retaining deposits. Next test the new Close button and switch to Survival to try harvesting a wall, lantern, door and bed while verifying player chests remain removable. Use Creative for construction and sneak twice with an empty hand for teardown. Keep test builds out of Releases. Provide one concise complete PowerShell block with backup.

0.1.4 indexes generated parts per dimension for Survival break, tool, piston and explosion checks. Both layouts register on controller load. Tracked replacements and player storage must be removed before teardown. Air gaps no longer block removal. New builds leave the power space below open. Starter pack locked for old halls too. Direct Java 21 compilation and HallCheck passed both layouts in four rotations, protection save/load and exclusions. Events, legacy saves and UI still need gameplay verification. 

**Build order.** Build [Core 0.1.8](https://github.com/Cawfee83/MAD-Core/blob/fix/corner-foundation-occlusion/HANDOFF.md) first. Logistics expects ../MAD-Core/build/libs/mad_core-0.1.8.jar or pass -PmadCoreJar=<absolute path>. Use Git and local PowerShell builds, no jar downloads.

Keep the 5×5 foundation setup. Enter saves the hall location and rotation and opens the kit. Right-click the original controller to resume. Test mixed wood and named stacks, reload, Reposition then Esc, confirm a move, obstruct and clear the site, cancel with a full inventory and collect later. Breaking a planned controller should drop the controller and contributions. Build explicitly and dismantle twice across two cycles. Collect the original stacks once per cycle at the original controller. Try two players, old halls, missing hooks, player chests and power access. Starter pack stays on its hook for paid halls. Costs are provisional per design, larger designs should cost more. Only one layout available.

Java 21 direct compilation of new Core classes and Logistics against NeoForge 21.1.268 passed. Isolated HallCheck passed deposit limits, NBT with components, refund overflow, repeated collection, drops and four rotations. Gradle blocked here by uncached NeoForm runtime, no in-game confirmation. Keep Survival gated pending protection of generated parts and decorations, power access review and planned item frames. Check backpack Z-fighting and outstanding 0.1.2 fixes.

Cawfee83/MAD-Logistics on main. Standalone version 0.1.14 for NeoForge 21.1.268, Minecraft 1.21.1 and MAD Core. Build here with Java 21 and `.\gradlew.bat clean build`. Original source checkpoint is Cawfee83/MAD-Farming at 3af681c in logistics/. All future Logistics work belongs here.

Build note — checkHall must use the Java 21 project toolchain even when Gradle starts on Java 17. Both launcher configurations passed clean builds here. Distinguish GitHub repositories from confirmed local checkouts when giving Windows instructions.

Previous warehouse 0.1.2 checkpoint. Clean Gradle build and isolated HallCheck passed all four rotations, including paired chest direction, stair headroom and station counts. In 0.1.1 the player liked the racks and controller UI. Preserve both. A broken hook blocked dismantling, stairs were one block too low, the mail icon used a missing sprite and the windows needed panes. The 0.1.2 blueprint raises the stairs and connects panes. Previously built halls keep their original layout for dismantling. Keep the legacy plan. Air at a hook is allowed, replacement blocks and chests are still protected. Test dismantling a 0.1.1 hall with a missing hook, then building and walking through 0.1.2. Check the white envelope with its wax seal on both power states. Test a flat, clear patch with five layers of ordinary ground. Place a Warehouse Controller at one corner of a 5×5 square and three MAD Core foundation markers at the other corners. In Creative, sneak and right-click the controller empty-handed for the keyboard preview. Arrows move relative to view, PgUp/PgDn change height, Shift steps five, R/Shift+R turn, H hides roof, -/= change opacity, Home resets position, Enter saves the plan and Esc exits editing. Place redstone directly under the final controller. Two sneak clicks dismantle after chests are removed and packs reset. The 14×17 footprint includes a one-block entrance canopy. The 10×12 basement starts two blocks inside the hall. Check all rotations, corner restoration, double door swing, staircase access, chest lid clipping, hook interaction, world reload and obstruction refusal before expanding the layout.

No delivery jobs, courier power consumption, upgrades, RS integration, rolling ladders or second design yet. Preserve the existing direct RS paths in other modules. Don't overwrite the layout used to restore old prefabs when introducing variants.

## MAD Logistics design

- A required warehouse prefab combines courier quarters, workstation and racks. Offer selectable designs with equivalent function. Players supply the double chests. No separate courier huts or building growth tiers.
- Keep direct Refined Storage transfers for networked controllers. Couriers serve linked redstone-powered sites so remote farms and lodges need no long cable runs. Support optional warehouse integration with Refined Storage and reserved supplies. Collect letters and goods at a single stop. Flag other pickups for teammates.
- Recruitment design agreed. Four basement stations with beds, named hooks and one included Courier’s Backpack. Each additional equipped stand recruits a courier. Workers take packs on shift and hang them up at night. Recall an active worker to finish the delivery before removing the pack. No player inventory in the pack.
- Current shaped recipe for one pack, top to bottom — leather / Ender Pearl / leather, leather / regular chest / leather, iron ingot / diamond / iron ingot. The pearl replaces gold. No Ender Chest or Nether trip required. The recipe and stand interaction are implemented.

## Later design notes

Start with two carrying slots and one extra per speed upgrade. The tall and single-level layouts should have equivalent capacity. Plan rolling ladders for upper racks. Keep the pearl on the backpack only. No chest ornament. Prioritize needed deliveries, mark sightings on return trips without detours, coordinate reservations across couriers and respect Keep thresholds. Consider reserved, shared and deposit-only rack access via one warehouse interface. Confirm details before implementing.

## How we work together

- Use GitHub and a single copyable PowerShell update block for testing. No JAR downloads unless specifically requested. Pull main, build, verify the exact new artifact, back up previous Logistics JARs outside the mods directory and install only Logistics.
- Use panes for prefab windows unless a pane would meet a door. Keep MAD controller casings and on/off lights identical across modules. Only change the central icon.

- Be direct, warm and conversational. A little humor fits. Explain mechanics in plain language using what the player sees. When asked why something happened, trace the actual behavior before guessing or changing it.
- Treat brainstorming as design discussion. When asked for concepts, stay at that stage. Generate images only on explicit request. Once the direction is approved, take initiative on details and deliver a meaningful, testable milestone. Ask only when a decision affects the result and existing work doesn't answer it.
- Review the screenshots, previous decisions and related implementations first. If the user says “like the others,” find the working example. Don't make them teach the same behavior again.
- Keep the testing loop simple. Give one copyable PowerShell block when needed, with verified branch, dependencies and filenames. Stop on errors, back up outside the mods folder, and replace only the intended module after a successful build. Explain where backups land. Distinguish isolated checks, builds and actual gameplay.
- Preserve what the user already likes. A request to fix the direction of an animation shouldn't change movement, timing or balance. Treat existing worlds and player-built structures as valuable.

## MAD design preferences

- Use the established family of controller faces, tabs, upgrade slots, icons, labels, tooltips and interactions. Check a sibling controller before designing a new one. Keep settings relevant and defaults useful.
- Make work understandable from across the yard. Workers face the object, reach the right part and take long enough to see what happened. Align the animation, visible contents and actual transfer. Check clearance and sight lines from player height.
- Favor practical mechanisms, restrained materials and small functional details. Use vanilla items where they fit. Introduce custom parts when they earn their place. Keep manual interaction convenient alongside automation.
- Automate repetitive errands. Batch trips, account for stack limits and different outputs, respect stock reserves, and let workers continue useful tasks when one input is unavailable.
