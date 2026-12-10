# Blobwar
A minimalistic game written in clojure using quil for graphics.

## Development
Emacs/CIDER:
1. `cider-jack-in-clj` (`C-c M-j`) from the project.
2. In `core.clj`, evaluate `(-main)` inside the `(comment ...)` block at the bottom
   (`C-M-x`) to open the game window. Close the window to get the REPL back.
3. Change code and re-evaluate forms (`C-M-x`) or the buffer (`C-c C-k`); the running
   game picks up the changes instantly (fun part of ECS + clojure).

Standalone: `lein run`. This will start the game.

### Unit-testing
`C-c C-t p` in CIDER (`cider-test-run-project-tests`) runs every test namespace on the
REPL classpath; `lein repl` / `cider-jack-in` include `test/` by default.
Without a REPL: `lein test`.
## Project layout
- `blobwar.core` - quil sketch, start state, game loop (`update-state` / `draw-state`) and control handlers.
- `blobwar.ecs.EcsSystem` - the system protocol: `update-sys` and `draw-sys`.
- `blobwar.components` - specs that define components (`::moving`, `::translated`, `::selectable`), plus a blob behaviour FSM .
- `blobwar.entities` - `blob` spec and defaults; `utils` with entity query/update helpers (`get-entities`, `apply-fn-on`, `apply-fn-on-keys`, `add-entity`).
- `blobwar.systems` - one `Sys` record per system (see below).
- `blobwar.middlewares.navigation` - quil middleware for pan (right mouse) and zoom (wheel).
- `euclidean.math` - vector and matrix math; `utils.core` - generic helpers (`if-do`, `in?`, ...).

## ECS in blobwar
The whole game is one immutable state map. Entities live under `[:entity :entities]` as
`id -> map`. An entity is a plain map, and a component is a set of keys described by a
`clojure.spec`; systems select the entities they care about with `s/valid?`.

Systems are records realizing `EcsSystem`, listed in order in `start-state :systems`.
Every frame each system gets the state and returns a new one:

```mermaid
flowchart LR
  Q[quil fun-mode] --> U[update-state]
  U --> US["reduce update-sys over systems"]
  US --> V["actor view and mouse data"]
  V --> D[draw-state]
  D --> DS["reduce draw-sys over systems"]
  DS --> Q
```

Systems talk to each other through events in `[:event :events]`. `post-event` adds an
event, `events/handle` runs a handler for the first unprocessed event with a given id, and
the events system (last in the list) marks everything processed so it is dropped next frame.

```mermaid
flowchart LR
  M["mouse click / release"] --> PC[playercontrol]
  PC -- ":spawn-blob" --> BS[blobspawn]
  PC -- ":command" --> CMD[command]
  PC -- ":box-selection / :no-selection" --> SEL[selection]
  BS & CMD & SEL --> EV["events: mark processed"]
```

### Systems
In execution order:

| System | Responsibility |
|---|---|
| `dbgview` | Draws debug text (first entity and `:debug`). |
| `time` | Keeps frame delta in `[:time :dt]` and `:last-time`. |
| `playercontrol` | Turns mouse events into game events: left click gives a move `:command` to selected entities, or `:spawn-blob` if none are selected; right click posts `:no-selection`; left drag posts `:box-selection`. |
| `drawing` | Draws entities matching the blob spec, highlighting selected ones. |
| `blobspawn` | Handles `:spawn-blob` by adding a blob entity. |
| `selection` | Handles `:box-selection` / `:no-selection` by setting `:selected`; draws the drag rectangle. |
| `movement` | For `::moving` entities: applies acceleration (capped by `:max-velocity`), then velocity. |
| `distance` | For `::translated` entities: stores `:distance` as a set of `[id distance]` to all others. |
| `command` | Handles `:command` by appending to the entity `:commands`; steers commanded entities toward the target and drops the command when within 5 units. |
| `events` | Marks all unprocessed events as processed. |

## Game play ideas
### how to get units
Mobilization:
  specify params for mobilization
  - Frequency
  - Quantity
  - Training time

  Outputs:
  - Skill of units
  - Morale
  - Quantity

  These params can be adjusted (by sliders etc) and units should spawn accordingly.


## Troubleshooting
### `No implementation of method: :update-sys of protocol: #'blobwar.ecs.EcsSystem/EcsSystem`
Seen in the quil `:draw` function after `cider-jack-in`, while `lein run` works fine.
clj-refactor eagerly builds ASTs on startup, which re-evaluates namespaces and redefines
the `EcsSystem` protocol, so existing `Sys` records no longer implement it. Fix in your
Emacs config:

```elisp
(setq cljr-eagerly-build-asts-on-startup nil
      cljr-warn-on-eval t)
```


## TODO:

## Local client state
 - A minimial client GUI that is presented before actually starting a game.
 - Use `fsm` to control which state the game is currently in:
### Main menu
  * Start singleplayer game -> takes fsm into the active game state
  * About (shows some general information about the game, + credits
  * Join game
  * Start server

### Game session active (whats currently implemented now)

## Network support
 - Make a server -> client system where the server contains and updates the main state
 - Each client has a local interpolated state but the main state is driven by the server (update-state)
 - clinets would instead call update-interpolated-client-state.
 - Events are sent to the server to drive game-state changes globally 
 
## Complete the blob behavior 
 - (`fsm`, not wired in yet)
 - Blobs should try to not collide with other blobs (check the distance system)

## Squad feature
 - Device a squad system
 - Squads should be selectable via shortcut keys (ALT+(1-10))
 - Blobs in squads should move as one unit, but keep distance to each squad member

## License
Copyright ©2023 Martin Collberg
Distributed under the Eclipse Public License version 2.0
