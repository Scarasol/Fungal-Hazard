# Arachnid Execution Layer Design

Updated: 2026-03-24
Workspace: `D:\Workspace\Fungal-Hazard`
Related handoff: [arachnid-climb-handoff.md](D:/Workspace/Fungal-Hazard/docs/arachnid-climb-handoff.md)

## 1. Document Purpose

This document defines the runtime execution-layer design for arachnid all-terrain climbing.

The planner already answers:

- whether a destination is reachable
- which large-scale surface route to take
- which discrete `SurfacePathNode` sequence should be followed

The execution layer must answer:

- how the mob physically moves along that surface route
- how and when it switches attachment sides
- how it avoids clipping at corners
- how it recovers when ideal local motion is not physically valid

This design is intended to be durable architecture, not a disposable prototype.
The first implementation should already use the final structural model:

- explicit runtime attachment state
- collision-box-aware local validation
- local trajectory correction
- stable surface-switch rules

The initial implementation may deliberately limit scenario coverage, but it should not rely on throwaway architecture.

## 2. Design Goals

The execution layer should satisfy the following goals.

### 2.1 Correctness goals

- Follow a `List<SurfacePathNode>` across floor, wall, and ceiling surfaces.
- Preserve attachment continuity across edge and corner transitions.
- Reject local shortcuts that are topologically plausible but physically invalid.
- Use the real entity collision box during movement validation.
- Avoid rapid side-flipping when multiple surfaces are simultaneously available.
- Do not allow visible corner pauses caused by local planning or correction.

### 2.2 System goals

- Keep global path planning and local execution responsibilities separate.
- Keep the planner lightweight and conservative.
- Place most geometric refinement in runtime execution.
- Make debugging and future benchmarking practical.

### 2.3 Non-goals for the first implementation wave

- final visual smoothing
- final render-orientation polish
- comprehensive partial-block support
- highly optimized continuous-motion mathematics

These are future extensions, not reasons to weaken the core execution model.

## 3. Core Design Choice

The execution layer should use a **surface-path follower with collision-aware local transition planning**.

In plain terms, the system works like this:

1. The planner produces a discrete surface skeleton.
2. The runtime follower consumes that skeleton one edge at a time.
3. Each edge is converted into a small local transition plan.
4. That plan is validated using the entity's collision box.
5. If the ideal plan fails, the system tries a small number of nearby corrective plans.
6. The follower advances only when the current local plan has been completed safely.

This is preferred over:

- directly moving to each node center
- pushing all geometry complexity back into the global planner
- using a fully free-form local continuous field solver

## 3.1 Real-Time Constraint: No Visible Corner Pause

This system runs in a real-time interactive game.
Therefore "briefly stopping at corners while thinking" is not an acceptable tradeoff.

The execution layer must satisfy the following rule:

- local planning must never visibly stall the mob at a corner

This means:

- current motion must continue while future local plans are being prepared
- entering a corner must not block on on-demand plan generation
- fallback behavior must remain continuous rather than freezing in place

The correct design is therefore not "arrive at a corner, then compute what to do".
The correct design is "while executing the current local segment, prepare the next local segment early enough that the transition is seamless".

## 3.2 Pipelined Plan Model

The execution layer should use a pipelined local-plan model.

Recommended plan slots:

- `activePlan`: the local transition plan currently being executed
- `nextPlan`: the next transition plan prepared ahead of time
- `fallbackPlan`: a conservative backup plan for immediate use if the active or next plan becomes invalid

Rules:

- `activePlan` must always exist before the mob reaches the corresponding transition region
- `nextPlan` should be prepared while `activePlan` is still running
- the system should switch from `activePlan` to `nextPlan` without any visible stop
- if `nextPlan` is not ready or becomes invalid, the mob should use a continuous conservative fallback, not a stationary wait

This pipelined structure is required by the real-time nature of gameplay.

## 4. Why Collision Box Awareness Is Mandatory

Local execution must treat the mob's collision box as a first-class input.

If execution only reasons about path nodes or center points, the system will frequently produce false positives:

- the path graph says a turn is valid
- the entity center can move through it
- the actual body volume cannot fit through it

That leads to:

- clipping into blocks
- oscillation at tight corners
- repeated failed local corrections
- "theoretical reachability" with no stable physical traversal

Therefore all local validation must be based on the mob's world-space AABB sampled along a candidate trajectory.

## 5. High-Level Architecture

The recommended runtime architecture consists of the following components.

### 5.1 `SurfacePathFollower`

Responsibilities:

- own the active planned path
- track the current path index
- request the current local transition plan
- advance nodes only when the current plan is completed
- detect lack of progress
- invoke recovery or failure handling

This is the orchestration layer.

### 5.2 `AttachmentController`

Responsibilities:

- track the current primary attached side
- track candidate available sides near the current body position
- control side-switch timing
- prevent unstable side-flipping in multi-surface corners
- expose attachment state to movement and rendering systems

This is the runtime surface-state layer.

### 5.3 `TargetPointResolver`

Responsibilities:

- convert a `SurfacePathNode` into a world-space target point appropriate for the entity body size
- apply side-normal offsets
- provide exit and entry points around corners
- produce geometry-aware anchor points for direct motion and transitions

This is the node-to-geometry translation layer.

### 5.4 `LocalTransitionResolver`

Responsibilities:

- examine the current path edge
- classify it as direct, corner, or complex transition
- build a `LocalTransitionPlan`
- generate corrective alternatives when the ideal plan is invalid

This is the local trajectory-planning layer.

### 5.5 `SurfaceEdgeValidator`

Responsibilities:

- validate candidate local plans against world geometry
- sample the entity AABB along the trajectory
- test collision occupancy
- test attachment continuity
- report whether a plan is valid, tight, or invalid

This is the local physical-validity layer.

### 5.6 `ArachnidClimberNavigation`

Responsibilities:

- bridge the planner and execution follower into Minecraft navigation lifecycle
- implement `createPath`, `moveTo`, `tick`, `isDone`, stop, and stuck semantics

This should be added after the execution-layer core is stable enough to trust.

## 6. Runtime Data Model

The following runtime types are recommended.

### 6.1 `AttachmentState`

Suggested fields:

- `Direction primarySide`
- `EnumSet<Direction> availableSides`
- `boolean transitioning`
- `Direction transitionFrom`
- `Direction transitionTo`
- `int sideLockTicks`
- `BlockPos lastStableAnchor`

Purpose:

- represent the current attachment decision
- distinguish "currently attached" from "currently evaluating"
- reduce thrashing in multi-surface zones

### 6.2 `LocalTransitionPlan`

Suggested fields:

- `TransitionKind kind`
- `SurfacePathNode fromNode`
- `SurfacePathNode toNode`
- `List<LocalWaypoint> waypoints`
- `Direction preferredStartSide`
- `Direction preferredEndSide`
- `double acceptanceRadius`

Purpose:

- represent the exact local movement plan for one path edge
- allow direct and corrective plans to share a common format

### 6.3 `LocalWaypoint`

Suggested fields:

- `Vec3 target`
- `WaypointRole role`
- `Direction expectedPrimarySide`
- `double radius`

Example roles:

- `DIRECT`
- `EXIT_FACE`
- `EDGE_MIDPOINT`
- `ENTER_FACE`
- `RECOVERY_POINT`

### 6.4 `ValidationResult`

Suggested fields:

- `boolean valid`
- `boolean tight`
- `double clearanceScore`
- `int firstFailedSample`
- `ValidationFailureReason failureReason`

Purpose:

- let the transition resolver distinguish "clearly impossible" from "barely passes"

### 6.5 `RecoveryState`

Suggested fields:

- `int failedPlanCount`
- `int failedTicks`
- `Vec3 lastProgressPos`
- `long lastProgressGameTime`
- `boolean recoveryActive`

Purpose:

- separate local correction failure from true global-navigation failure

## 7. Main Algorithm

The recommended algorithm is:

**discrete surface-path following with short-horizon local trajectory planning and collision-box sampling validation**

This is intentionally conservative.
It favors reliable movement over visually smooth motion.

### 7.1 Path-following strategy

The follower should not simply target the center of the next node.

Instead it should:

1. take the current edge `node[i] -> node[i+1]`
2. ask the transition resolver for a local plan for that edge
3. execute the plan waypoint by waypoint
4. only then advance to the next edge

For straight same-side movement, the plan may contain a single direct waypoint.
For a side switch, the plan will usually contain multiple waypoints.

### 7.2 Short lookahead

The follower may optionally inspect `node[i+2]` to improve direct same-surface movement, but the decision boundary should stay local.

Recommended rule:

- allow small lookahead for same-side or same-plane continuation
- do not bypass explicit transition plans across side changes

This keeps motion stable and predictable.

### 7.3 Rolling horizon instead of stop-and-decide

The follower should operate with a rolling short horizon.

That means:

- execute the current edge plan now
- prepare the next edge plan before it is urgently needed
- treat local planning as a continuous pipeline rather than a blocking event

The design goal is not merely "small planning delay".
The goal is "no visible planning delay at all".

## 8. Transition Classification

Each path edge should be classified before generating a local plan.

### 8.1 `DIRECT`

Conditions:

- `from.side == to.side`
- movement is on the same attached surface

Plan shape:

- one direct waypoint
- optionally two if more stable for longer direct segments

### 8.2 `OUTER_CORNER`

Conditions:

- `from.side != to.side`
- the surfaces meet around a convex outer edge

Plan shape:

- exit point on current face
- edge midpoint near the shared support edge
- entry point on target face

This is the standard "wrap the corner" case.

### 8.3 `INNER_CORNER`

Conditions:

- `from.side != to.side`
- the movement passes through a concave local geometry pocket

Plan shape:

- more conservative than outer corners
- usually still edge-centered, but validated with stricter clearance expectations

Inner corners should be rejected earlier if clearance is too small.

### 8.4 `COMPLEX_CORNER`

Conditions:

- three candidate sides are locally available
- or local support geometry is ambiguous
- or the straightforward edge plan is invalid

Plan shape:

- still expressed as a small waypoint sequence
- but generated from corrective templates rather than the ideal direct template

This classification is useful even if the first implementation handles it conservatively.

## 9. Multi-Surface Corners and Three-Face Cases

Three-face inner and outer corners must be considered in the execution model.

This does **not** require true simultaneous three-face attachment.

The recommended rule is:

- one primary attached side at a time
- zero or more candidate secondary sides
- explicit side-switch intent driven by the path edge

### 9.1 Why this is necessary

At three-face corners, several surfaces may be close enough to appear valid at once.
Without explicit control, the entity can:

- flip between surfaces every tick
- attach to the wrong wall
- cut through the corner core

### 9.2 Recommended handling

Use the following rules.

#### Rule A: primary-side lock

When executing a transition, keep a short lock on the planned side transition.

Example:

- path says `DOWN -> NORTH`
- `WEST` is also available nearby
- the runtime must not spontaneously divert to `WEST`

#### Rule B: path-target side priority

If multiple sides are available, prefer the side implied by the current path edge, not the nearest face by raw geometry alone.

#### Rule C: no corner-core shortcut

The candidate trajectory must not pass through the geometric center of a three-face corner if doing so violates collision or attachment continuity.

## 10. Local Correction Strategy

The local correction algorithm should operate on **candidate trajectories**, not only on target points.

This is the recommended correction model:

1. generate the ideal local plan
2. validate it with AABB sampling
3. if invalid, generate a small set of corrective plans nearby
4. validate each corrective plan
5. choose the lowest-cost valid alternative
6. if none work, enter recovery

Corrective planning must not introduce visible pauses.
Candidate generation and evaluation should therefore happen ahead of the moment where the mob needs to commit to the transition whenever possible.

### 10.1 Why trajectories instead of points

Many failures are not caused by the endpoint being wrong.
They are caused by the path into that endpoint being physically invalid.

Therefore the correction space should be:

- different edge-wrapping shapes
- different entry and exit offsets
- delayed or early side-switch timing

not only "move the target point slightly"

### 10.2 Recommended corrective templates

For the first implementation wave, the resolver should try a fixed small set of templates:

- the ideal plan
- a more conservative edge-wrap plan
- a delayed-switch plan
- an earlier-entry plan
- small tangential offsets on the exit side
- small tangential offsets on the entry side
- a fallback plan returning to the last stable attachment point before re-entering

This is intentionally a bounded search.
It is easier to debug and usually sufficient for Minecraft-style corner problems.

However, a bounded candidate set is only safe if the runtime behaves statefully.
It must not re-try the same small set from scratch every tick.

### 10.3 Candidate scoring

If multiple candidates validate, prefer the one with:

- least deviation from the ideal plan
- fewest side changes
- shortest path length
- best clearance score
- strongest attachment continuity

### 10.4 Anti-oscillation requirements

A bounded local candidate set can cause pacing or oscillation if it is treated as a stateless per-tick chooser.
That is not acceptable.

The runtime must therefore include all of the following:

- plan lock: once a candidate plan is selected, keep executing it for a short commitment window unless it clearly fails
- failed-candidate memory: do not immediately retry a candidate that has already failed for the same path edge
- progress checks: reject candidates that are technically collision-free but produce no meaningful geometric progress
- switch penalty: changing from one candidate to another should have a cost so that tiny score fluctuations do not cause plan thrashing
- escalation: if all bounded candidates fail or progress repeatedly stalls, enter recovery rather than pacing forever at the corner

The bounded candidate set is therefore only a candidate generator.
The actual runtime behavior is a stateful local attempt process.

### 10.5 Transition attempt state

The implementation should maintain explicit state for the current local attempt.

Suggested fields:

- current edge key
- active candidate id
- candidate start tick
- last progress tick
- last progress metric
- attempted candidate bitset or set
- failed candidate bitset or set
- retry count
- recovery level

This state is what prevents repeated corner pacing.

## 11. Collision Validation Algorithm

The validator should sample the entity AABB along a candidate trajectory.

### 11.1 Basic procedure

For each segment between consecutive waypoints:

1. compute segment length
2. choose a sample count from segment length and sample spacing
3. at each sample:
   - interpolate the entity center position
   - move the mob AABB to that position
   - test collision against the world
   - test attachment continuity
4. stop at first failure

### 11.2 Recommended sample spacing

The first implementation should use fixed spacing rather than adaptive complexity.

Recommended starting range:

- `0.1` to `0.125` blocks per sample for local transition validation

The exact number can be tuned later.

### 11.3 Safety margin

The validator should include a small conservative margin.

Reason:

- floating-point drift
- per-tick motion differences
- Minecraft collision quirks
- motion integration not exactly matching static sampling

The system should prefer rejecting borderline geometry over allowing unstable clipping.

### 11.4 Attachment continuity checks

A collision-free sample is not enough.

At each sample, also check:

- whether the expected primary side is still geometrically supportable
- whether the entity remains within allowed distance from the support face
- whether a planned side switch has legitimately progressed far enough to activate

This is what prevents "floating through the turn" behavior.

## 12. Target Point Resolution

`SurfacePathNode` is a topological anchor, not a literal body-center position.

The resolver should convert a node into a point by combining:

- the center of the empty traversal cell
- a normal offset toward the supporting face
- optional tangential bias for entry or exit stability

### 12.1 Direct same-surface point

For direct motion, the point should be:

- near the center of the traversable cell
- offset toward the support face by a body-size-aware amount

### 12.2 Transition points

For side changes, the resolver should produce:

- an exit point on the current face
- an edge midpoint near the shared support edge
- an entry point on the target face

This aligns with how the path preview already conceptualizes shared support corners.

## 13. Attachment Switching Rules

Attachment switching should be driven by geometric progress, not by simple node arrival.

### 13.1 Do not switch only because the next node has a different side

If the follower flips attachment immediately on edge entry, motion will often become unstable.

### 13.2 Switch when both conditions are met

Recommended conditions:

- the transition plan has advanced close enough to the edge or entry region
- the target side is currently supportable for the entity body position

This should be managed by the `AttachmentController`.

### 13.3 Side-lock window

Once a transition is underway, hold a short side-lock window so incidental nearby surfaces do not hijack the decision.

This is especially important at three-face corners.

## 14. Recovery and Failure Handling

The execution layer should distinguish between:

- temporary local plan failure
- true no-progress condition
- path invalidation requiring replan

### 14.1 Local recovery steps

Recommended sequence:

1. retry with corrective transition plans
2. reduce lookahead and use stricter local plan
3. return to last stable anchor and re-enter the transition
4. if repeated failures persist, request higher-level path refresh or stop

### 14.2 Stuck detection

Track:

- last position of meaningful progress
- time since progress
- repeated plan-validation failure count

Do not call the mob truly stuck after one rejected local plan.

### 14.3 Recovery design principle

Recovery should remain local as long as possible.
Do not immediately recompute the entire path for what may be only a corner-entry offset problem.

Recovery must also respect the real-time no-pause rule.
If immediate recovery is needed during motion, the first response should be a continuous conservative fallback rather than standing still to await a new plan.

## 15. Integration Strategy

The recommended integration order is:

1. implement the execution-layer core in isolation
2. expose debug hooks for runtime trajectory visualization
3. test execution on representative geometric scenarios
4. only then wrap it in final `Navigation`

### 15.1 Suggested implementation units

- `SurfacePathFollower`
- `AttachmentController`
- `TargetPointResolver`
- `LocalTransitionResolver`
- `SurfaceEdgeValidator`
- `LocalTransitionPlan`
- `AttachmentState`
- `ValidationResult`

### 15.2 Navigation wrapper timing

`ArachnidClimberNavigation` should remain thin.
It should coordinate planning and path ownership, not absorb the geometry logic.

## 15.3 Current-tick guarantee vs future-plan preparation

The runtime should distinguish two categories of plan work.

### Current-tick guarantee

The system must always be able to produce an immediately usable conservative motion decision on the main thread for the current tick.

This is what guarantees:

- no visible pause
- no hard dependency on asynchronous completion
- safe immediate fallback if the world changed

### Future-plan preparation

Higher-quality next-step plans and more expensive fallback alternatives may be prepared ahead of time.

These improve motion quality and robustness but must not be required for the current tick to remain responsive.

This distinction is mandatory for a real-time game.

## 15.4 Concurrency model

Concurrency is allowed only under a strict division of responsibilities.

### Main-thread responsibilities

These must remain on the main thread:

- reading live world state
- reading live entity state
- updating attachment state
- updating movement control
- validating that the currently executed plan is still safe enough to continue
- deciding immediate fallback when the current plan becomes invalid

### Worker-thread responsibilities

Worker threads may be used only for pure computation on immutable inputs, such as:

- preparing `nextPlan`
- preparing complex fallback plans
- evaluating and ranking corrective candidate plans
- running heavier local geometric analysis on snapshots

### Required pattern

The recommended concurrency pattern is:

- main thread builds an immutable local snapshot
- worker thread computes a plan from that snapshot
- main thread validates snapshot freshness before accepting the result

Worker threads must not directly access or mutate live `Level`, `ServerLevel`, navigation, or entity runtime objects.

## 15.5 Threading strategy for many entities

Do not use one computation thread per entity.

For scenarios with many entities, including worst-case situations with one hundred or more mobs, use:

- a small shared worker pool
- short tasks
- priority scheduling

Recommended priorities:

- entities near players
- entities approaching complex transitions
- entities whose `nextPlan` is about to be consumed
- entities currently in recovery

Entities moving along simple direct surfaces should be deprioritized or handled entirely on the main thread.

## 15.6 World change response

The execution layer must assume blocks may change at any time.

This affects both synchronous execution and asynchronous plan preparation.

### Immediate response requirement

If the currently executed plan is invalidated by a world change, the main thread must respond immediately.

It must not wait for a worker thread to notice or finish.

### Recommended handling

- perform lightweight revalidation of `activePlan` on the main thread every tick
- invalidate `nextPlan` and `fallbackPlan` when their supporting geometry changes
- switch to a conservative continuous fallback when current execution becomes unsafe
- request replacement plans asynchronously only after immediate safety has been handled

## 15.7 Geometry revision tracking

Minecraft has internal "dirty" concepts for chunk saving and other subsystems, but those should not be treated as the execution layer's plan-validity model.

Reasons:

- the semantics are not specifically "local traversal geometry revision"
- the granularity may be too coarse
- the lifecycle is not defined for AI plan freshness

Instead, the execution layer should maintain its own lightweight geometry revision tracking built from block-change events or equivalent main-thread update hooks.

Recommended model:

- track revision counters for local geometry regions appropriate for traversal planning
- record the relevant region revisions in plan snapshots and results
- reject asynchronous results whose geometry revisions no longer match

Existing Minecraft dirty-style signals may still be used as change-entry points, but not as the sole source of plan freshness truth.

## 15.8 Performance and profiling rule

Multithreading is not assumed to be automatically faster.

It can become slower than a single-threaded path if:

- snapshot construction is expensive
- many results become stale and are discarded
- most entities only need trivial local planning
- thread scheduling overhead exceeds plan-computation cost

Therefore the architecture should be written to support both:

- a synchronous execution path
- an asynchronous enhancement path

The default decision on whether to enable worker-thread planning should be guided by profiling, not by assumption.

## 16. Testing and Debugging Recommendations

Execution-layer debugging needs more than path preview lines.

Recommended debug outputs:

- current primary attachment side
- candidate available sides
- current path edge index
- current transition kind
- current waypoint target
- active plan id and state
- next plan readiness
- fallback plan state
- candidate retry history
- validation failure reason
- recovery state
- geometry revision mismatch count
- async result discard count

Recommended visualizations:

- ideal transition plan
- selected corrective plan
- rejected sample point or failed segment
- current attachment normal

This should be added before deep tuning begins.

## 17. Coverage Strategy for the First Implementation Wave

The first implementation wave should aim for full correctness on a deliberately bounded geometry set.

Recommended guaranteed support:

- full cubes
- floor-to-wall transitions
- wall-to-wall outer corners
- wall-to-ceiling transitions
- basic three-face corner stability

Recommended deferred support:

- slabs
- stairs
- trapdoors
- fences and walls
- leaves
- complex voxel-shape overhang edge cases

This is a scope boundary, not a quality compromise.

## 18. Final Recommendation

The execution layer should be implemented as:

**a surface-path follower that consumes discrete planner output, builds short-horizon local transition plans, validates those plans with collision-box sampling, and applies bounded local corrective trajectory search when ideal motion is invalid**

This design is recommended because it:

- fits the current planner architecture
- keeps global and local responsibilities cleanly separated
- handles corners more reliably than direct node-center movement
- treats the entity collision box as a correctness requirement
- can be extended later for smoothing, partial blocks, and rendering polish without replacing the core architecture

## 19. One-Paragraph Summary

The correct long-term execution architecture is not "move to the next node" and not "rebuild a second pathfinder at runtime". It is a layered runtime system that follows the planner's surface skeleton edge by edge, maintains explicit attachment state, converts edges into local waypoint trajectories, validates those trajectories using the real entity AABB, and uses a small bounded set of corrective trajectory alternatives when corners or local geometry make the ideal path physically invalid.
