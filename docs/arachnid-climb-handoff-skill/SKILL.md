---
name: arachnid-climb-handoff
description: Continue or hand off development of the arachnid climbing system in the Fungal Hazard workspace. Use when the task involves the current v2 work on body-aware planning, ceiling-underpass routing, execution-layer recovery, case-driven GameTest analysis, runtime diagnostics, or onboarding a new thread to the current architecture and priorities.
---

# Arachnid Climb Handoff

Read [references/project-handoff.md](references/project-handoff.md) only as historical background. It is stale in several places. Current code, current `run/config/fh/case*.json`, current `run/logs/`, and the user's latest instructions take priority over the handoff reference.

## Core Expectations

- Never add fields, config flags, branches, collectors, DTOs, or public API to production code solely for tests or test diagnostics.
- Test harnesses must drive and observe existing production behavior from the test side. A new production capability requires an independent gameplay need and explicit user approval.
- Treat every `TEST-ONLY TEMPORARY` marker as removal debt for the current test campaign, never as precedent for further test injection.
- Treat the red path as our planner.
- Treat the blue path as the Nyf original pathfinding-core baseline, not an inspired approximation.
- Use Minecraft and Nyf as architectural references, not as copy-paste sources.
- Do not directly port Nyf logic line-for-line; preserve our own codebase structure and only borrow the layering ideas that fit.
- Keep the architecture split:
  - planner for strategic routing plus lightweight collision pruning
  - execution layer for local correctness, progressive validation, recovery, and replan
- Do not collapse future work back into a monolithic heavy global navigator unless there is strong evidence it is necessary.
- Follow the full-terrain reachability principle:
  - if the topology is connected and the body truly fits, the route should be considered reachable
  - do not declare negative cases casually
  - if you are not sure a negative case is truly impossible, prefer a positive observation case or ask for user validation

## Current Architectural Rules

- Planner responsibilities:
  - node occupancy as local AABB configuration-space regions on real `VoxelShape` contact patches
  - body-AABB collision pruning through Minecraft collision APIs
  - body-aware route choice
  - explicit corridor-level clearance constraints when a single node cannot express the topology
- A surface node may contain multiple continuous occupiable regions. Its deterministic anchor is only a stable representative for ordering, diagnostics, and simulation startup; it is not the node's reachability definition.
- Derive occupiable regions from actual support-face patches, body extents, and obstacle AABBs. Adjacent same-surface nodes connect only when their regions share a collision-free portal at the cell boundary.
- Execution selects the nearest valid point from those regions when consuming an edge. Do not use fixed offset tables, body-profile branches, or collision projection as an implicit rescue mechanism.
- Planner must not do edge-by-edge movement validation or consume execution-failed edge blacklists during A*.
- Planner should model ceiling-underpass as corridor-level routing, not as a dense per-cell `UP` graph with eager exits.
- Execution responsibilities:
  - resolve local transitions only when the route is actually being consumed
  - validate progress incrementally
  - if a local step fails, recover or replan from runtime state
- If a failure is unclear, do not guess:
  - inspect current logs first
  - if logs are insufficient, add finer diagnostics
  - only after the failure edge and reason are explicit should code be changed

## Collision Guidance

- Avoid using anchor-to-anchor straight-line interpolation as if it were the real local motion model.
- For planner-side collision pruning, use geometrically honest node/body occupancy checks.
- Planner-side collision pruning is limited to node/body occupancy and explicit corridor clearance; movement sweeps belong to execution.
- For runtime movement and debugging, prefer Minecraft-native collision semantics when possible, rather than hand-written proxy geometry that can drift from actual block collision behavior.
- Use `CollisionGetter.noCollision(...)` as final occupancy truth and `Entity.collideBoundingBox(...)` for an actual requested movement delta. `VoxelShape.toAabbs()` is appropriate for deriving contact patches and local configuration-space boundaries, but not as a replacement for the final Minecraft collision query.
- Corner handoff geometry matters:
  - even with AABB, corner transitions are not just single-axis width/height checks
  - center motion through a handoff must respect the actual turn progress around the corner
- Debug previews should match the real local motion model:
  - do not draw fake straight node lines and then reason from the preview as if it were ground truth

## Required Source References

When changing planner collision, execution collision, or sided traversal logic, inspect these references first.

### Minecraft references

- Local Gradle cache root:
  - `D:\Library\.gradle`
- Main Forge source jar currently used for lookup:
  - `D:\Library\.gradle\caches\forge_gradle\minecraft_user_repo\net\minecraftforge\forge\1.20.1-47.3.0_mapped_official_1.20.1\forge-1.20.1-47.3.0_mapped_official_1.20.1-sources.jar`
- Key classes and why they matter:
  - `net.minecraft.world.level.pathfinder.PathFinder`
    - vanilla A* stays lightweight and does not simulate full local motion on every edge
  - `net.minecraft.world.level.pathfinder.NodeEvaluator`
    - planner-side responsibility is node and neighbor generation, not full locomotion
  - `net.minecraft.world.level.pathfinder.WalkNodeEvaluator`
    - shows the intended balance: cheap neighbor tests plus limited collision checks such as `canReachWithoutCollision(...)`
  - `net.minecraft.world.level.CollisionGetter`
    - the central collision interface; planner and execution helpers should align with this mental model
  - `net.minecraft.world.level.BlockCollisions`
    - the block collision iterator used by Minecraft's collision pipeline
  - `net.minecraft.world.entity.Entity`
    - useful when matching real entity movement and collision behavior

### Nyf references

- [AdvancedWalkNodeProcessor.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedWalkNodeProcessor.java)
  - Nyf keeps path node generation and cheap AABB collision checks in the node processor
  - look at `checkAabbCollision(...)`, `getNeighbors(...)`, and the pathable facing setup
- [AdvancedPathFinder.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedPathFinder.java)
- Nyf finds a path first, then retraces sided transitions afterward
- look at `retraceSidedPath(...)` as evidence that sided handoff reconstruction does not need to live inside core A*
- Do not directly reproduce Nyf method bodies; use it to validate layering and responsibility boundaries only.

### Current project files to compare against

- [ExecutionAwareSurfacePathPlanner.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/ExecutionAwareSurfacePathPlanner.java)
- [SurfaceAStarSearch.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceAStarSearch.java)
- [SurfaceNodeEvaluator.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/SurfaceNodeEvaluator.java)
- [SurfacePlannerDiagnostics.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/SurfacePlannerDiagnostics.java)
- [SurfacePathFollower.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/SurfacePathFollower.java)
- [LocalTransitionResolver.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/LocalTransitionResolver.java)
- [SurfaceShapeGeometry.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceShapeGeometry.java)
- [SurfaceWorldView.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceWorldView.java)
- [LevelSurfaceWorldView.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/LevelSurfaceWorldView.java)

### Architectural conclusion from these sources

- Planner should behave more like `NodeEvaluator` / `WalkNodeEvaluator`:
  - cheap node occupancy checks
  - cheap neighbor generation
  - limited collision pruning
- Planner occupancy represents each contact face as connected body-center configuration-space regions. `SurfacePathNode.region` identifies the selected region; it is not a sampled center point.
- Planner corridors are portals formed by the geometric intersection of two free regions. A portal is allowed in planning because it proves topology and occupancy, but it must not simulate an entity sweep.
- Ceiling-underpass should be treated as a corridor or macro-edge problem wherever practical, rather than expanding every underside cell as an equal planner state.
- Planner should not use fake pivot-based local motion proxies to simulate cross-surface handoffs inside A*.
- Execution should behave more like a dedicated locomotion layer:
  - reconstruct the local handoff through the planner portal
  - clip each requested tick with `SurfaceWorldView.clipMovement`, whose level implementation calls `Entity.collideBoundingBox(...)`
  - fail a static route instead of hiding it with recovery
  - replan only after explicit world-change invalidation
- Whole-edge sampling and whole-plan validation are forbidden. Planner collision work stops at body-center regions and portals; execution collision work is incremental.
- Keep the core class set compact: `SurfaceNodeEvaluator` owns node and neighbor semantics, `SurfaceAStarSearch` owns generic A*, `ExecutionAwareSurfacePathPlanner` owns orchestration, and `LocalTransitionResolver` owns local execution primitives. Do not recreate one resolver or geometry helper class per transition shape.

## Workflow

1. Read [references/project-handoff.md](references/project-handoff.md) for historical context, then immediately verify against current repo state.
2. Inspect current workspace state before changing anything:
   - `git status --short`
   - note whether case reports, benchmark reports, or Nyf reference files are untracked
3. If the task touches pathfinding behavior:
   - keep `/fh execute`, `/fh case`, and `/fh case load` working
   - preserve case GameTest coverage
   - rerun the relevant tests
4. If the task changes planner or execution behavior:
   - use the user case suite under `run/config/fh/case*.json` as the primary truth source unless the user says otherwise
   - fixed top-level or inspection cases are useful for observation, but do not assume every legacy reference answer is trustworthy
5. If a case fails:
   - extract the failure edge, failure kind, and runtime trace from the current JSON reports first
   - if that still does not identify the exact cause, improve diagnostics before changing geometry or cost rules
6. If the task changes performance-sensitive logic:
   - measure by body profile (`small/default/large`)
   - record average, minimum, maximum, and the hottest cases
   - remember the game target: pathfinding should be well below a 50ms tick budget
7. If the task changes benchmark or report logic:
   - keep structured output in `run/logs/`
   - keep timing and diagnostic fields machine-readable
   - prefer additions over replacing existing fields so regressions can still be compared

## Current Testing Entry Points

- `.\gradlew compileJava`
- `.\gradlew runGameTestServer`

In game:

- `/fh execute <pos1> <pos2> <speed> <box>`
- `/fh case <pos1> <pos2> <name>`
- `/fh case load <name> <pos>`

## Current Focus Cases

- User cases under `run/config/fh/case*.json` are the main source of truth.
- Cases that have been especially useful for current architecture work:
  - `case2`, `case3`, `case4` for body-aware route choice
  - `case9` for body-size-specific reachability
  - `case10` for trapdoor corridor semantics
  - `case11`, `case15`, `case17`, `case18`, `case19`, `case20`, `case21` for ceiling-underpass planning and execution
- Important current expectation:
  - `case17` is a key must-understand ceiling-underpass reference
  - `case11` and `case15` may legitimately become more permissive for `large` as ceiling-underpass improves

## Performance Guidance

- Do not accept second-scale planning in normal gameplay.
- If `runGameTestServer` shows high timings, separate:
  - planner time
  - execution time
  - recovery or replan counts
- When timing is bad, identify the hottest exact cases before changing architecture.
- Prefer architectural reductions in repeated work over heuristic tuning:
  - stronger cheap node pruning
  - fewer speculative expensive transitions
  - better logging of why branches were rejected

## Notes

- `GameTest` currently depends on `build.gradle` keeping `forge.enabledGameTestNamespaces` set to `${mod_id},minecraft`.
- `oculus` is intentionally commented out in `build.gradle` because it breaks dedicated `gameTestServer` startup.
- Fixed top-level GameTests are intentionally skipped by default during current case-driven work; do not re-enable them unless the task explicitly needs them.
- The current direction is not "grow the planner until it simulates everything".
- The intended direction is:
  - planner decides where to chase
  - execution decides how to physically traverse the next local step
  - if traversal fails after a runtime world change, execution recovers locally or requests a fresh plan from actual runtime state
