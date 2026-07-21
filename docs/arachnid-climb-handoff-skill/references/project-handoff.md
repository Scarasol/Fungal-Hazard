# Arachnid Climb System Handoff

Updated: 2026-04-09
Workspace: `D:\Workspace\Fungal-Hazard`
Branch at handoff: `dev`

## 1. Current Goal

We are building a spider-style all-terrain climbing system for `AbstractArachnidFungalZombie`.

The intended end state is still:

- The mob can plan routes across floor, walls, and ceiling.
- The mob can physically execute those routes without obvious clipping, thrashing, or attachment loss.
- Different body sizes can choose different valid routes.
- Runtime behavior should feel like a game creature chasing a target, not like an offline solver refusing to move because of a distant local handoff.

## 2. What Changed Since The Old Handoff

The old handoff assumed:

- execution layer v1 did not really exist yet
- planner-side conservatism was broadly helpful
- fixed top-level GameTests were a reliable truth source

Those assumptions are no longer safe.

Current reality:

- `SurfacePathFollower` and related execution-layer pieces do exist and are central now.
- User case files under `run/config/fh/case*.json` are the main truth source during current work.
- Several legacy fixed scenarios are still useful for observation, but their reference answers are not universally trusted.
- The active architecture question is no longer "planner first, execution later"; it is now "what belongs in planner, and what must stay in execution."
- Minecraft and Nyf should be used as architectural references, but Nyf should not be copied line-for-line into this codebase.

## 3. Current Architectural Direction

### 3.1 Planner

Planner should be closer to a `NodeEvaluator` / `WalkNodeEvaluator` style system:

- decide which large-scale route family to take
- keep body-aware node occupancy checks
- keep lightweight collision-based pruning
- keep body-aware cost and reachability decisions at the node / corridor level
- avoid simulating every local handoff inside A*
- use planner-owned occupancy anchors rather than execution target anchors
- represent ceiling-underpass primarily as corridor-level routing rather than dense per-cell underside branching

Planner should not:

- use fake pivot-based local motion proxies as if they were the real locomotion model
- repeatedly run heavy per-edge motion reconstruction during search
- declare a negative case casually when the topology may still be connected through floor, wall, or ceiling routes
- depend on execution-layer target resolution to decide whether a planner node exists

### 3.2 Execution

Execution is now the tactical correctness layer.

Execution should:

- resolve local transitions only when the route is actually being consumed
- validate progress incrementally
- recover or replan from real runtime failure
- own cross-surface handoff correctness

Execution should be the place for:

- floor/wall/ceiling handoff primitives
- ceiling-underpass entry / traverse / exit behavior
- runtime attachment continuity
- precise collision-driven failure and recovery

### 3.3 Rendering / Preview

Debug and rendering output must match the real local motion model.

Do not:

- draw fake straight node lines for complex handoffs
- then reason from that preview as if it were the true executed trajectory

## 4. Core Principles Confirmed In Recent Work

### 4.1 Full-terrain reachability principle

Unless collision and geometry truly forbid it, a topologically connected route should be treated as reachable.

This means:

- do not infer `0` just because one visible route looks too narrow
- consider alternative floor / wall / ceiling connectivity
- prefer positive observation cases when negative certainty is low

### 4.2 Failure analysis rule

If a case fails:

1. inspect logs first
2. if logs are insufficient, improve diagnostics
3. only then modify code

Do not guess from symptoms alone.

### 4.3 Performance rule

Minecraft gives only about `50ms` per tick for everything, not just pathfinding.

So pathfinding should be well below that in normal gameplay, especially under multiple entities.

Current optimization work should prefer:

- reducing repeated heavy planner work
- keeping planner cheap
- pushing expensive local motion reasoning later and only when needed

## 5. Required Source References

These are the references future threads should inspect before changing planner collision, execution collision, or sided traversal logic.

### 5.1 Minecraft sources

Local Gradle cache root:

- `D:\Library\.gradle`

Primary source archive currently used:

- `D:\Library\.gradle\caches\forge_gradle\minecraft_user_repo\net\minecraftforge\forge\1.20.1-47.3.0_mapped_official_1.20.1\forge-1.20.1-47.3.0_mapped_official_1.20.1-sources.jar`

Important classes:

- `net.minecraft.world.level.pathfinder.PathFinder`
  - vanilla A* stays lightweight
- `net.minecraft.world.level.pathfinder.NodeEvaluator`
  - node generation is the main responsibility
- `net.minecraft.world.level.pathfinder.WalkNodeEvaluator`
  - cheap neighbor expansion plus limited collision checks such as `canReachWithoutCollision(...)`
- `net.minecraft.world.level.CollisionGetter`
  - central collision interface
- `net.minecraft.world.level.BlockCollisions`
  - actual block collision iterator
- `net.minecraft.world.entity.Entity`
  - useful when matching runtime movement and collision semantics

### 5.2 Nyf sources

- [AdvancedWalkNodeProcessor.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedWalkNodeProcessor.java)
  - cheap AABB collision checks live in the node processor
  - sided pathability is decided there
- [AdvancedPathFinder.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedPathFinder.java)
  - finds a path first, then retraces sided transitions
  - sided handoff reconstruction is not embedded in core A*
  - use this as a layering reference only, not as code to transcribe

### 5.3 Project files to compare against

- [ExecutionAwareSurfacePathPlanner.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/ExecutionAwareSurfacePathPlanner.java)
- [SurfacePathFollower.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/SurfacePathFollower.java)
- [LocalTransitionResolver.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/LocalTransitionResolver.java)
- [SurfaceEdgeValidator.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/execution/SurfaceEdgeValidator.java)
- [SurfaceWorldView.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceWorldView.java)
- [LevelSurfaceWorldView.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/LevelSurfaceWorldView.java)

## 6. Current Collision Model Guidance

### 6.1 What planner-side collision should do

Planner-side collision should stay lightweight.

Keep:

- node occupancy checks
- same-surface cheap movement checks
- corridor-level body-aware constraints
- planner-owned occupancy geometry

Avoid:

- fake pivot-based edge simulation inside A*
- anchor-to-anchor straight-line proxies for cross-surface handoffs
- expensive per-edge local motion validation during search

### 6.2 What execution-side collision should do

Execution should own the real local movement problem.

That includes:

- cross-surface handoff motion
- ceiling-underpass entry and exit
- progressive validation of actual runtime steps
- recovery and replan once local motion truly fails

### 6.3 Corner geometry reminder

Even if the body stays AABB, corner motion is not just "pick width or height and lerp."

The center path through a handoff must respect turn progress around the corner.

This is exactly why planner-side fake pivot motion has been problematic.

## 7. Current Testing Strategy

### 7.1 Main truth source

User cases:

- `run/config/fh/case*.json`

These are the primary truth source during current work.

### 7.2 Secondary observation sources

Legacy fixed top-level cases:

- useful for observation
- not all reference answers are trusted
- do not let them dominate design decisions without user confirmation

### 7.3 Reports

Main reports:

- `run/logs/surface-execution-cases-gametest-our_v2-small.json`
- `run/logs/surface-execution-cases-gametest-our_v2-default.json`
- `run/logs/surface-execution-cases-gametest-our_v2-large.json`

Planner traces:

- `run/logs/planner-trace-*.json`

## 8. Current High-Value Cases

These cases have been central to recent design decisions:

- `case2`, `case3`, `case4`
  - body-aware route choice and ceiling route misuse
- `case9`
  - body-size-specific reachability
- `case10`
  - trapdoor corridor semantics
- `case11`, `case15`, `case17`, `case18`, `case19`, `case20`, `case21`
  - ceiling-underpass planning and execution

Important note:

- `case17` is a key must-understand ceiling-underpass reference
- `case11` and `case15` may legitimately become more permissive for `large` as ceiling-underpass improves

## 9. Current Commands

Compile and run:

```powershell
.\gradlew compileJava
.\gradlew runGameTestServer
```

In game:

```mcfunction
/fh execute <pos1> <pos2> <speed> <box>
/fh case <pos1> <pos2> <name>
/fh case load <name> <pos>
```

## 10. Workspace Notes

- `GameTest` still depends on `build.gradle` keeping `forge.enabledGameTestNamespaces` set to `${mod_id},minecraft`
- `oculus` is intentionally commented out in `build.gradle`
- fixed top-level GameTests are intentionally skipped by default during current case-driven work
- do not assume old benchmark-centric conclusions still define current architecture

## 11. One-Line Summary

The current project is no longer "planner first, execution later." The active architecture is: lightweight body-aware planner plus runtime execution-layer local motion, with user case reports and source-backed collision reasoning driving every change.
