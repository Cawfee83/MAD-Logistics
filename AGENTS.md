# MAD Logistics continuity

Read [HANDOFF.md](HANDOFF.md) before starting project work. Check the active branch, recent commits and working changes against it. Treat current code and the user's latest decisions as authoritative.

Keep HANDOFF.md current during work. Record the agreed scope when a substantial new task begins. Update the checkpoint with each meaningful implementation commit, and after test feedback, design decisions or blockers that change what comes next. Save those updates to the active project branch when authorized. Don't wait for a final handoff request. If changes are local only, say so.

Keep it concise. Replace stale status, separate in-game reports from automated checks, and leave one concrete next action. Use commit references for older history. Never include credentials, personal details or private chat logs. Carry these notes forward when changing branches and correct branch references.

Preserve the working preferences and the reasons behind design decisions when refreshing the checkpoint. Add confirmed patterns as they emerge. Distinguish experiments from settled preferences. Scope exceptions to the relevant module. Record corrections when the user changes direction. For a new MAD module, start from Core's HANDOFF_TEMPLATE.md and adapt this AGENTS.md.

## NeoForge working agreement

Use `development` for ongoing changes and Workshop testing. Promote verified commits to `main`. Check the live head and installed Neo Testing version before changing code. Workshop version columns show local JARs. Keep tests small and give one concrete setup and expected result. Record isolated checks separately from the player's in-game observations.

Keep the request board independent of the controller. Identify the requester and supplier separately. Preserve one shared quantity for alternatives, warehouse priority and physical delivery through mailboxes. Check partial fulfillment and competing couriers before marking a route complete.

## Player-facing tooltips

Keep item tooltips and mouse-over help consistent across controllers, tabs, fields, icons, construction kits and other menus. Use yellow for purpose, aqua for the next action, gray for useful details and red for warnings. Include only the lines the player needs right now. Keep the item name and custom lore intact. Use short, plain language and the exact control names. Explain important defaults, limits and irreversible actions before the click. Skip repeated labels, translation keys, developer notes, redundant game-mode labels and unrelated upgrade instructions. Keep technical detail in Diagnostics.

Identify who needs the items, who supplies them when known, quantities in transit and whether alternatives can be mixed.

## MAD development and QA

Read HANDOFF.md and QA.md before changing behavior. Work on development. Treat the current request and current source as authoritative. Inspect the equivalent feature in the other MAD development branches and the Core contracts. State the outcome and observable acceptance criteria. Implement, challenge your implementation, run checks, repair failures and repeat. Use established behavior to decide routine details. Ask only when a meaningful gameplay or compatibility choice remains ambiguous, permission is needed or a concrete blocker cannot be resolved.

Leave a regression test for each reproducible defect. Review the final diff independently against the original goal, including related workers. Update HANDOFF.md with evidence, residual risks and the next useful check. Distinguish source review, JVM checks, server GameTests and player observations. Never claim a scenario passed solely because the JAR built.
