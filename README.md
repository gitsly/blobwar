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

Dedicated server without any window: `lein run :server-headless [port]` (default port 7777).
From the REPL: `(future (-main ":server-headless" "7777"))`, and `(open-client! "Blob war 2")`
opens another client window in the same JVM to test networking locally.

### Unit-testing
`C-c C-t p` in CIDER (`cider-test-run-project-tests`) runs every test namespace on the
REPL classpath; `lein repl` / `cider-jack-in` include `test/` by default.
Without a REPL: `lein test`.
## Project layout
- `blobwar.core` - quil sketch, start state (incl. `:keyboard` bindings), game loop (`update-state` / `draw-state`) and input handlers.
- `blobwar.ecs.EcsSystem` - the system protocol: `update-sys` and `draw-sys`.
- `blobwar.ecs.run` - quil free system runner (`do-systems`, `active-systems`), shared by client and server.
- `blobwar.network` - `wire` (EDN line format, snapshot projection), `server` (dedicated server: sockets, tick loop) and `client` (connections, edge `exchange!`).
- `blobwar.components` - every spec, each one defining a component, grouped in category folders: `spatial` (`vector`, `translation`, `movement`), `interaction` (`selection`, `command`), `render` (`appearance`, `debug-vector`) and `event` (`event`, `box-selection`). `blob` composes components into a blob and holds its defaults. Also a blob behaviour FSM and `appfsm` (application phases: main menu, game, ...).
- `blobwar.entities` - `utils` with entity query/update helpers (`get-entities`, `apply-fn-on`, `apply-fn-on-keys`, `add-entity`). An entity is only an id, so there are no entity specs.
- `blobwar.systems` - one `Sys` record per system (see below).
- `blobwar.graphics` - `with-screen-space` for overlays (menu, debug view, selection box), and `reset-surface-scale!` which undoes the Windows display scaling NEWT applies to new OpenGL windows. The sketch renders with `:opengl` (P3D), where a bare `q/reset-matrix` also drops the camera and hides everything drawn after it.
- `blobwar.middlewares.navigation` - quil middleware for pan (right mouse) and zoom (wheel).
- `euclidean.math` - vector and matrix math (spec free); `utils.core` - generic helpers (`if-do`, `in?`, ...).

### ECS

The game is written trying to leverage the Entity Component System game design. 
In Clojure, where most data is already immutable, an entity is dictated by its unique ID mapped to a collection of data / namespaced keys.
`clojure.spec` acts as the contract defining the valid shape of each component.

How Entities Work in a Clojure + Spec Setup
• The Entity ID: unique (in game-state) identifier assigned to each entity, 

• Components as Namespaced Keys: Instead of classes or structs, a
  component is typically a namespaced keyword (like :component/position
  or :physics/velocity) paired with its data.
     <-- TODO: further define...

• clojure.spec as the Schema: spec
  dictates what makes a component valid (e.g., (s/def
  :component/position (s/keys :req-un [::x ::y]))). It ensures systems
  don't crash on malformed data and lets you validate state transitions
  during development or testing. Also, systems will automatically pick-up 
  entities with the proper data that the system needs to operate on the 
  entity, which makes the design of the game fun and simple 

• Systems as Pure Functions: Systems take the entire game-state map, query for
  filters out the entities that are relevant (using spec), and return a
  new, updated game-state.


### ECS in blobwar
The whole game is one immutable state map. Entities live under `[:entity :entities]` as
`id -> map`. The entity itself is just the id; the map holds its component data. Every
spec in `blobwar.components` defines a component (a set of keys), and systems select the
entities they care about with `s/valid?`.

Systems are records realizing `EcsSystem`, grouped per application state in
`start-state :systems`. Each frame the group matching `[:app :state]` runs (`:game`,
`:online-game`, or `:menu` for every other screen), followed by the always running `:app`
group. Every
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
  main_menu --> game: singleplayer
  main_menu --> game: resume / escape (session game)
  main_menu --> online_game: resume / escape (session online)
  main_menu --> confirm: singleplayer, join, server (session ongoing)
  confirm --> game: confirm
  confirm --> join_game: confirm
  confirm --> connecting: confirm (start server)
  confirm --> main_menu: cancel / escape
  main_menu --> join_game
  main_menu --> connecting: start server
  main_menu --> about
  join_game --> connecting: connect
  join_game --> main_menu: back / escape
  connecting --> online_game: connected
  connecting --> main_menu: cancel / escape
  connecting --> connection_lost: failed
  online_game --> connection_lost: failed
  online_game --> main_menu: escape
  connection_lost --> main_menu: back / escape
  about --> main_menu: back / escape
  game --> main_menu: escape
  main_menu --> quit
```

`[:app :session]` holds the app state of the ongoing session (`:game` or `:online-game`),
which resume returns to. Aborting a session (confirm, cancel, connection lost, quit or
closing the window) closes the connection and stops a server hosted by this client.

Keys are bound to actions under `:keyboard` in the state: ESC (escape), Up/Down/Enter
(menu navigation), Backspace, &sect; (toggle debug view). Unbound printable keys are typed
into the Join game address field.

### Systems
In execution order:

| Group | System | Responsibility |
|---|---|---|
| `:game` | `time` | Keeps frame delta in `[:time :dt]` and `:last-time` (cleared when entering a game, so pauses do not jump). |
| `:game` | `playercontrol` | Turns mouse events into game events: left click gives a move `:command` to selected entities, or `:spawn-blob` if none are selected; right click posts `:no-selection`; left drag posts `:box-selection`. |
| `:game` | `drawing` | Draws entities matching the blob spec, highlighting selected ones. |
| `:game` | `blobspawn` | Handles `:spawn-blob` by adding a blob entity. |
| `:game` | `selection` | Handles `:box-selection` / `:no-selection` by setting `:selected` (own entities only); draws the drag rectangle. |
| `:game` | `movement` | For `::moving` entities: applies acceleration (capped by `:max-velocity`), then velocity. |
| `:game` | `distance` | For `::translated` entities: stores `:distance` as a set of `[id distance]` to all others. |
| `:game` | `command` | Handles `:command` by appending to the entity `:commands`; steers commanded entities toward the target and drops the command when within 5 units. |
| `:online-game` | `playercontrol`, `drawing`, `selection` | As in `:game`; `:command` / `:spawn-blob` are forwarded to the server instead of handled locally. |
| `:menu` | `menu` | Draws the screen for the app state (main menu, about, join address field, connecting, connection lost, confirmations); mouse and keyboard select items, posting `:app-command`. |
| `:app` | `netclient` | Handles server messages (welcome, snapshots, disconnect), rebuilds interpolated entities from snapshots and forwards player events to `[:net :outbox]`. |
| `:app` | `appstate` | Applies `:app-command` / escape to the app FSM; starts, aborts and resumes sessions, queues network requests (connect, host server, disconnect). |
| `:app` | `dbgview` | Draws a short state summary (app state, session, entity/selection counts, dt, fps, zoom, network) and `:debug`; toggled by &sect;. |
| `:app` | `events` | Marks all unprocessed events as processed. |

## Networking
A dedicated server owns the game state; clients render an interpolated copy of it and
send player events. Plain TCP, one EDN message (a map with `:type`) per line.

```mermaid
sequenceDiagram
  participant C as client (sketch)
  participant S as server
  C->>S: {:type :hello}
  S->>C: {:type :welcome :player-id :player-1 :snapshot-rate 20}
  loop every 3rd tick (20 Hz)
    S->>C: {:type :snapshot :tick n :players #{..} :entities {..}}
  end
  C->>S: {:type :event :event {:id :command ..}}
```

- Server: ticks at 60 Hz (movement is per tick) running `netserver blobspawn movement
  distance command events`. `netserver` turns client messages into events tagged with the
  sender, forces the owner of spawned blobs and drops commands on entities the sender does
  not own. Players get ids in join order; a leaving player is dropped, its blobs stay.
- Snapshots leave out `:distance` (server only, input for blob behaviour) and `:selected`
  (client local).
- Client: the pure systems never do IO. `client/exchange!` runs at the edge of each frame:
  it performs `[:net :requests]`, sends `[:net :outbox]` and drains received messages into
  `[:net :inbox]`. Connections live in a registry, the state only holds the connection id.
  Entities are interpolated one snapshot interval (50 ms) behind the latest snapshot.
- Start server (menu) starts a server in the same JVM and joins it.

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
 - Delta snapshots instead of full entity maps
 - Client side prediction for own blobs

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
