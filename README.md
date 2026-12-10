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
- `blobwar.core` - quil sketch, start state (incl. `:keyboard` bindings), game loop (`update-state` / `draw-state`) and input handlers.
- `blobwar.ecs.EcsSystem` - the system protocol: `update-sys` and `draw-sys`.
- `blobwar.components` - specs that define components (`::moving`, `::translated`, `::selectable`), a blob behaviour FSM, and `appfsm` (application phases: main menu, game, ...).
- `blobwar.entities` - `blob` spec and defaults; `utils` with entity query/update helpers (`get-entities`, `apply-fn-on`, `apply-fn-on-keys`, `add-entity`).
- `blobwar.systems` - one `Sys` record per system (see below).
- `blobwar.middlewares.navigation` - quil middleware for pan (right mouse) and zoom (wheel).
- `euclidean.math` - vector and matrix math; `utils.core` - generic helpers (`if-do`, `in?`, ...).

## ECS in blobwar
The whole game is one immutable state map. Entities live under `[:entity :entities]` as
`id -> map`. An entity is a plain map, and a component is a set of keys described by a
`clojure.spec`; systems select the entities they care about with `s/valid?`.

Systems are records realizing `EcsSystem`, grouped per application state in
`start-state :systems`. Each frame the group matching `[:app :state]` runs (`:game`, or
`:menu` for every other screen), followed by the always running `:app` group. Every
system gets the state and returns a new one:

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

### Application states
`blobwar.components.appfsm` maps `state -> {command -> new-state}`. The `menu` system
posts `:app-command` events, the `appstate` system applies them (and the `:escape` key
action) to `[:app :state]`. Starting a new session while a game is ongoing goes through a
`:confirm-*` state; ESC in game returns to the main menu with the game paused.

```mermaid
stateDiagram-v2
  [*] --> main_menu
  main_menu --> game: singleplayer / resume / escape
  main_menu --> confirm: singleplayer, join, server (game ongoing)
  confirm --> game: confirm
  confirm --> join_game: confirm
  confirm --> start_server: confirm
  confirm --> main_menu: cancel / escape
  main_menu --> join_game
  main_menu --> start_server
  main_menu --> about
  join_game --> main_menu: back / escape
  start_server --> main_menu: back / escape
  about --> main_menu: back / escape
  game --> main_menu: escape
  main_menu --> quit
```

Keys are bound to actions under `:keyboard` in the state: ESC (escape), Up/Down/Enter
(menu navigation), &sect; (toggle debug view).

### Systems
In execution order:

| Group | System | Responsibility |
|---|---|---|
| `:game` | `time` | Keeps frame delta in `[:time :dt]` and `:last-time` (cleared when entering a game, so pauses do not jump). |
| `:game` | `playercontrol` | Turns mouse events into game events: left click gives a move `:command` to selected entities, or `:spawn-blob` if none are selected; right click posts `:no-selection`; left drag posts `:box-selection`. |
| `:game` | `drawing` | Draws entities matching the blob spec, highlighting selected ones. |
| `:game` | `blobspawn` | Handles `:spawn-blob` by adding a blob entity. |
| `:game` | `selection` | Handles `:box-selection` / `:no-selection` by setting `:selected`; draws the drag rectangle. |
| `:game` | `movement` | For `::moving` entities: applies acceleration (capped by `:max-velocity`), then velocity. |
| `:game` | `distance` | For `::translated` entities: stores `:distance` as a set of `[id distance]` to all others. |
| `:game` | `command` | Handles `:command` by appending to the entity `:commands`; steers commanded entities toward the target and drops the command when within 5 units. |
| `:menu` | `menu` | Draws the screen for the app state (main menu, about, placeholders, confirmations); mouse and keyboard select items, posting `:app-command`. |
| `:app` | `appstate` | Applies `:app-command` / escape to the app FSM; starts, aborts and resumes games. |
| `:app` | `dbgview` | Draws a short state summary (app state, entity/selection counts, dt, fps, zoom) and `:debug`; toggled by &sect;. |
| `:app` | `events` | Marks all unprocessed events as processed. |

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

## Network support
 - Make a server -> client system where the server contains and updates the main state
 - Each client has a local interpolated state but the main state is driven by the server (update-state)
 - clinets would instead call update-interpolated-client-state.
 - Events are sent to the server to drive game-state changes globally 
 - Wire the placeholder `:join-game` / `:start-server` screens (`menu` system, `appfsm`)
 
> Plan Ready for Review
 - Approach: a dedicated headless server owns the game state and
   simulates at 60 Hz (movement is per tick). It sends full entity
   snapshots at 20 Hz over plain TCP, one EDN message per line, with
   no new dependencies.

 - Wire format: needs a #math/vector reader, since vectors print with
   that tag. Snapshots leave out :distance and :selected.

 - Server: a pure core turns client messages into events tagged with
   the sender. The server assigns player ids and rejects commands on
   blobs the sender doesn't own. Disconnected players are dropped but
   their blobs stay. Socket and tick-loop threads are kept in a
   registry so they can be stopped and restarted from the REPL.
 - CLI: lein run :server-headless [port] starts the server without
   opening any quil window.
 - Client: a new :online-game system group runs a netclient system. It
   buffers and interpolates snapshots, keeps selection local, and
   forwards :command / :spawn-blob to the server. Players can only
   select their own blobs.
 - New app states: :connecting, :online-game and :connection-lost.
  - Join game gets a host:port text field (default localhost:7777) and
    a backspace key binding.
  - Start server starts a server in this JVM and joins it
    automatically.
  - Resume returns to whichever session is running.
 - Multiple windows: several client sketches can run in one REPL so
   you can test locally.
 - Debug view: adds session mode, player id, snapshot age and server
   tick.
 - README: updated with the architecture and CLI usage.
 - 13 small commits, each evaluated in your nREPL, with no unit tests
   this session.
 
 
 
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
