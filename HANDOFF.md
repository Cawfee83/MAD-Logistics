# MAD Logistics live handoff

## Resume here

**Next milestone — warehouse construction kit before courier AI.** Read the [Core kit plan](https://github.com/Cawfee83/MAD-Core/blob/fix/corner-foundation-occlusion/HANDOFF.md). This is an approved design awaiting implementation. Pilot the shared Core system here using Mining's elevator deposit UI. Preserve the current preview, racks, controller UI and old hall teardown. Check power access, protected fixtures including planned item frames, player-owned chests, refundable deposits and repeated build/demolition with the included backpack. Keep Survival gated until safe. Check backpack Z-fighting in game. The player has not confirmed the 0.1.2 fixes yet. Use Git and local PowerShell builds, no jar downloads.

Cawfee83/MAD-Logistics on main. Standalone version 0.1.2 for NeoForge 21.1.268, Minecraft 1.21.1 and MAD Core. Build here with Java 21 and `.\gradlew.bat clean build`. Original source checkpoint is Cawfee83/MAD-Farming at 3af681c in logistics/. All future Logistics work belongs here.

Build note — checkHall must use the Java 21 project toolchain even when Gradle starts on Java 17. Both launcher configurations passed clean builds here. Distinguish GitHub repositories from confirmed local checkouts when giving Windows instructions.

First milestone is warehouse setup. Clean Gradle build and isolated HallCheck passed all four rotations, including paired chest direction, stair headroom and station counts. In 0.1.1 the player liked the racks and controller UI. Preserve both. A broken hook blocked dismantling, stairs were one block too low, the mail icon used a missing sprite and the windows needed panes. The 0.1.2 blueprint raises the stairs and connects panes. Previously built halls keep their original layout for dismantling. Keep the legacy plan. Air at a hook is allowed, replacement blocks and chests are still protected. Test dismantling a 0.1.1 hall with a missing hook, then building and walking through 0.1.2. Check the white envelope with its wax seal on both power states. Test a flat, clear patch with five layers of ordinary ground. Place a Warehouse Controller at one corner of a 5×5 square and three MAD Core foundation markers at the other corners. In Creative, sneak and right-click the controller empty-handed for the keyboard preview. Arrows move relative to view, PgUp/PgDn change height, Shift steps five, R/Shift+R turn, H hides roof, -/= change opacity, Home resets position, Enter builds and Esc cancels. Place redstone directly under the final controller. Two sneak clicks dismantle after chests are removed and packs reset. The 14×17 footprint includes a one-block entrance canopy. The 10×12 basement starts two blocks inside the hall. Check all rotations, corner restoration, double door swing, staircase access, chest lid clipping, hook interaction, world reload and obstruction refusal before expanding the layout.

After the kit pilot and warehouse feedback, resume work on the backpack-wearing courier resident, station ownership, sleep and recall. Current hooks track equipment only. No delivery jobs, courier power consumption, upgrades, RS integration, rolling ladders or second design yet. Preserve the existing direct RS paths in other modules. Don't overwrite the layout used to restore old prefabs when introducing variants.

## MAD Logistics design

- A required warehouse prefab combines courier quarters, workstation and racks. Offer selectable designs with equivalent function. Players supply the double chests. No separate courier huts or building growth tiers.
- Keep direct Refined Storage transfers for networked controllers. Couriers serve linked redstone-powered sites so remote farms and lodges need no long cable runs. Support optional warehouse integration with Refined Storage and reserved supplies. Batch collections and combine deliveries with return pickups.
- Recruitment design agreed. Four basement stations with beds, named hooks and one included Courier’s Backpack. Each additional equipped stand recruits a courier. Workers take packs on shift and hang them up at night. Recall an active worker to finish the delivery before removing the pack. No player inventory in the pack.
- Current shaped recipe for one pack, top to bottom — leather / Ender Pearl / leather, leather / regular chest / leather, iron ingot / diamond / iron ingot. The pearl replaces gold. No Ender Chest or Nether trip required. The recipe and stand interaction are implemented.

## Later design notes

Start with two carrying slots and one extra per speed upgrade. The tall and single-level layouts should have equivalent capacity. Plan rolling ladders for upper racks. Keep a brass-framed pearl clasp on the chest straps. Prioritize needed deliveries, collect on return trips, coordinate reservations across couriers and respect Keep thresholds. Consider reserved, shared and deposit-only rack access via one warehouse interface. Confirm details before implementing.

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


