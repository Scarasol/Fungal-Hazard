# Arachnid Climb System Handoff

Updated: 2026-03-24
Workspace: `D:\Workspace\Fungal-Hazard`
Branch at handoff: `dev`

## 1. Goal

We are building a spider-style all-terrain climbing system for `AbstractArachnidFungalZombie`.

The intended end state is:

- The mob can plan routes across floor, walls, and ceiling.
- The mob can physically execute those routes without obviously clipping, stalling, or losing attachment.
- The mob visually appears to cling, turn, and traverse surfaces in a believable way.

We used Nyf's spider mod as a baseline reference, but our long-term architecture is intentionally different:

- Nyf pushes more intelligence into the global pathfinder.
- Our design keeps the global planner lighter, then shifts local geometric refinement into execution.

## 2. High-Level Feature Plan

This system is best understood as several modules, not a single `Navigation` class.

### 2.1 Pathfinding / Navigation Planning

Responsibility:

- Decide whether a destination is reachable.
- Decide the large-scale surface route.
- Produce a surface path skeleton such as `List<SurfacePathNode>`.

Current status:

- Implemented.
- Red path is our planner.
- Blue path is Nyf original pathfinding core adapted into the workspace for comparison.

Key files:

- [SurfaceAStarPathFinder.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceAStarPathFinder.java)
- [NyfSurfacePathFinder.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/reference/nyf/NyfSurfacePathFinder.java)
- [SurfacePathPlanner.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/SurfacePathPlanner.java)

### 2.2 Execution Layer

Responsibility:

- Consume the path skeleton.
- Advance the mob along the route each tick.
- Control attachment side transitions.
- Convert discrete surface nodes into actual world-space movement targets.
- Apply local corrections when the ideal next step is not physically clean.

Current status:

- Not implemented yet.
- This should be the next major development target.

Recommended v1 scope:

- `SurfacePathFollower`
- `AttachmentController`
- `TargetPointResolver`
- `LocalTransitionResolver`
- basic collision-aware edge validation

### 2.3 Local Collision and Geometric Validation

Responsibility:

- Validate whether the mob can really pass from node A to node B.
- Check attachment continuity across corners.
- Check occupancy for the mob's body size.
- Prevent obvious corner-cutting through blocked diagonals or internal volume.

Current status:

- Partially present in the planner via some edge restrictions.
- Not yet a full execution-time collision model.

Notes:

- This is where slabs, stairs, trapdoors, leaves, fences, and other partial shapes will matter.
- Final-quality climbing cannot ignore this layer.

### 2.4 Pose / Orientation State

Responsibility:

- Track which surface the mob is attached to.
- Track transitions between `DOWN`, wall sides, and `UP`.
- Provide orientation inputs for movement and rendering.

Current status:

- Only represented indirectly in path nodes today.
- A real runtime attachment state still needs to be introduced in execution.

### 2.5 Rendering / Visual Presentation

Responsibility:

- Rotate the model to match the attachment surface.
- Make wall and ceiling traversal look intentional.
- Later smooth movement around corners and edges.

Current status:

- Not started for the new system.
- Should come after execution v1 is stable.

Notes:

- "Smooth corners" should not be treated as the first execution milestone.
- First priority is "correct corner traversal", then "beautiful corner traversal".

### 2.6 Minecraft Navigation Integration

Responsibility:

- Wrap planner + execution into the game's `Navigation` lifecycle.
- Support `moveTo`, `createPath`, `tick`, `isDone`, and stuck handling.

Current status:

- Not implemented yet.
- Should happen after execution v1 is proven in isolation.

Recommended end-state class:

- `ArachnidClimberNavigation`

### 2.7 Debugging / Benchmark / Regression Infrastructure

Responsibility:

- Visualize routes in-world.
- Generate scenario suites.
- Compare our planner against Nyf.
- Track reachability correctness, path length, and timing.

Current status:

- Implemented and usable.

Key files:

- [SurfacePathDebugCommand.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/command/SurfacePathDebugCommand.java)
- [SurfacePathGameTests.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/gametest/SurfacePathGameTests.java)
- [SurfaceSyntheticBenchmarkTest.java](D:/Workspace/Fungal-Hazard/src/test/java/com/scarasol/fungalhazard/entity/ai/surface/SurfaceSyntheticBenchmarkTest.java)
- [SurfaceBenchmarkRunner.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceBenchmarkRunner.java)
- [SurfaceBenchmarkStats.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceBenchmarkStats.java)
- [SurfaceBenchmarkReportWriter.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceBenchmarkReportWriter.java)

## 3. Strategic Architecture

The agreed architecture is:

### 3.1 Global planner = strategic correctness

The planner should answer:

- Can the goal be reached?
- Which surface route should be taken?
- Should the mob go on the floor, climb, wrap around, or move onto a ceiling route?

The planner should stay lighter than Nyf's fully-loaded global model whenever possible.

### 3.2 Execution = tactical correctness and later tactical smoothness

Execution should answer:

- How does the mob physically move from this node to the next?
- When exactly does it switch surfaces?
- How should it locally correct around corners?
- Can it cut a local corner safely?
- Is a local jump/attachment correction needed?

### 3.3 Rendering = visual credibility

Rendering should answer:

- What orientation should the body use?
- How should turns, transitions, and adhesion look to the player?

## 4. Current Progress

### 4.1 Our planner

Implemented and tested.

Important properties:

- Uses a surface-state path model.
- Produces a discrete route skeleton.
- Has several bugfixes already applied for corner-cutting and false transitions.
- Is intentionally more conservative than Nyf in global planning.

### 4.2 Nyf comparison path

Blue path now uses Nyf original pathfinding core, not the old inspired approximation.

Current adapter:

- [NyfSurfacePathFinder.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/reference/nyf/NyfSurfacePathFinder.java)

Backed by Nyf source files:

- [AdvancedPathFinder.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedPathFinder.java)
- [AdvancedWalkNodeProcessor.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/AdvancedWalkNodeProcessor.java)
- [DirectionalPathPoint.java](D:/Workspace/Fungal-Hazard/NyfsSpiders-1.20.x/Common/src/main/java/com/nyfaria/nyfsspiders/common/entity/movement/DirectionalPathPoint.java)

Important caveat:

- This is Nyf pathfinding core only.
- Nyf's full execution stack is not yet integrated into our runtime.

### 4.3 In-world preview and benchmark commands

Implemented commands:

- `/fh path_test <pos1> <pos2>`
- `/fh path_benchmark [count] [seed]`

`/fh path_test`:

- shows our route in red
- shows Nyf route in blue
- keeps the preview alive for 120 seconds

`/fh path_benchmark`:

- generates scenarios
- materializes them into the current world temporarily
- runs our planner and Nyf
- writes a text report

### 4.4 Synthetic benchmark framework

Implemented:

- structured and composite virtual scenario generation
- oracle reachability solver
- timing and step-count reporting
- category breakdowns

Scenario generation files:

- [SurfaceSyntheticScenarioFactory.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceSyntheticScenarioFactory.java)
- [SurfaceTruthOracle.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceTruthOracle.java)
- [SurfaceScenarioMaterializer.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/entity/ai/surface/benchmark/SurfaceScenarioMaterializer.java)

### 4.5 GameTest integration

Implemented and run successfully.

GameTests:

- `structuredSurfaceScenarios`
- `compositeSurfaceScenarios`

Key file:

- [SurfacePathGameTests.java](D:/Workspace/Fungal-Hazard/src/main/java/com/scarasol/fungalhazard/gametest/SurfacePathGameTests.java)

## 5. Current Measured Results

### 5.1 Pure synthetic benchmark, our planner vs oracle

Report:

- [surface-synthetic-benchmark-20260324-113909.txt](D:/Workspace/Fungal-Hazard/logs/surface-synthetic-benchmark-20260324-113909.txt)

Summary:

- scenarios: `128`
- accuracy: `100.00%`
- avgSteps: `25.563`
- avgStretch: `1.000`
- medianMs: `0.465`
- meanMs: `0.438`

### 5.2 GameTest structured scenarios

Report:

- [surface-gametest-structured-20260324-113940.txt](D:/Workspace/Fungal-Hazard/run/logs/surface-gametest-structured-20260324-113940.txt)

Our planner:

- scenarios: `18`
- accuracy: `100.00%`
- avgSteps: `13.882`
- avgStretch: `1.000`
- medianMs: `0.495`
- meanMs: `0.454`

Nyf:

- scenarios: `18`
- accuracy: `77.78%`
- falseNeg: `4`
- avgSteps: `15.000`
- avgStretch: `1.214`
- medianMs: `6.140`
- meanMs: `5.657`

Nyf misses in this run:

- `overhang_6_5`
- `overhang_8_4`
- `overhang_8_6`
- `pillar_traverse_6_4`

### 5.3 GameTest composite scenarios

Report:

- [surface-gametest-composite-20260324-113940.txt](D:/Workspace/Fungal-Hazard/run/logs/surface-gametest-composite-20260324-113940.txt)

Our planner:

- scenarios: `12`
- accuracy: `100.00%`
- avgSteps: `43.833`
- avgStretch: `1.000`
- medianMs: `0.566`
- meanMs: `0.545`

Nyf:

- scenarios: `12`
- accuracy: `100.00%`
- avgSteps: `20.583`
- avgStretch: `0.473`
- medianMs: `7.668`
- meanMs: `7.051`

Important interpretation note:

- Reachability and time are directly comparable.
- Step count is only partially comparable.
- Stretch is currently measured against our discrete oracle model, so cross-algorithm stretch is not yet a fully fair quality metric.

## 6. Known Constraints and Important Notes

### 6.1 Execution layer does not exist yet

This is the biggest remaining gap.

What exists today:

- a validated path skeleton planner
- testing and benchmarking
- Nyf comparison path

What does not exist yet:

- runtime path follower
- runtime surface attachment controller
- runtime target interpolation
- runtime collision-aware edge resolution

### 6.2 Smooth corners are not the first execution milestone

Reason:

- smooth corner motion depends on correct collision and attachment continuity
- therefore execution v1 should focus on correctness first
- execution v2 should improve smoothness and visual quality

### 6.3 Partial blocks are not solved yet

Examples:

- slabs
- stairs
- trapdoors
- fences
- walls
- leaves

These will matter, but they should probably be introduced first through execution/local validation rather than exploding the global planner into full voxel-shape complexity too early.

### 6.4 Build configuration note

For `GameTest` to run cleanly:

- `forge.enabledGameTestNamespaces` was expanded to include `minecraft`
- Oculus is currently commented out in `build.gradle`

Relevant file:

- [build.gradle](D:/Workspace/Fungal-Hazard/build.gradle)

Reason:

- Oculus caused dedicated `gameTestServer` startup failure by loading client-side classes on the server path.

## 7. Recommended Next Work

The next thread should begin execution layer v1.

### 7.1 Recommended implementation order

1. `SurfacePathFollower`
2. `AttachmentController`
3. `TargetPointResolver`
4. `LocalTransitionResolver`
5. basic collision validator
6. debugging for actual runtime trajectory
7. only after that, `ArachnidClimberNavigation`

### 7.2 Execution v1 goals

- Consume `List<SurfacePathNode>`
- Advance correctly on floor, walls, and ceiling
- Switch surfaces at the right time
- Avoid obvious clipping and illegal transitions
- Recover from basic local obstruction without thrashing

### 7.3 Execution v2 goals

- smooth corners
- local straightening
- better surface handoff timing
- nicer visual motion
- integration with rendering orientation and final pose polish

## 8. What Still Needs To Be Built

Core missing features:

- runtime path execution
- attachment state model
- runtime collision validation
- body-size aware traversal
- partial block handling
- final navigation wrapper
- final rendering orientation system

Likely future classes:

- `SurfacePathFollower`
- `AttachmentController`
- `TargetPointResolver`
- `LocalTransitionResolver`
- `SurfaceEdgeValidator`
- `ArachnidClimberNavigation`
- render/orientation bridge classes once execution stabilizes

## 9. Useful Commands

```powershell
.\gradlew compileJava
.\gradlew test --tests com.scarasol.fungalhazard.entity.ai.surface.SurfaceSyntheticBenchmarkTest
.\gradlew runGameTestServer
```

In-game:

```mcfunction
/fh path_test <pos1> <pos2>
/fh path_benchmark
/fh path_benchmark 128
/fh path_benchmark 128 20260324
```

## 10. Workspace State Notes

Current branch:

- `dev`

Current workspace is dirty.

Notable status:

- `build.gradle` modified
- `SurfacePathDebugCommand.java` modified
- `docs/arachnid-climb-handoff.md` added
- benchmark and GameTest packages are present
- Nyf source reference tree is unpacked in the workspace
- root `logs/` contains generated reports

Also note:

- `src/main/resources/NyfsSpiders-1.20.x.zip` is currently deleted
- root `NyfsSpiders-1.20.x.zip` exists as an untracked file

So the next thread should treat the workspace as a mixed development/reference state and avoid accidentally deleting reference assets.

## 11. One-Line Summary

The navigation and benchmark foundation is now strong enough; the next major milestone should be execution layer v1 that turns red-path surface plans into real cling-capable movement, while preserving the current testing and Nyf comparison framework.
