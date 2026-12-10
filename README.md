# Blobwar
A minimalistic game written in clojure using quil for graphics.

## Developement
LightTable - open `core.clj` and press `Ctrl+Shift+Enter` to evaluate the file.

Emacs - run cider, open `core.clj` and press `C-c C-k` to evaluate the file.
 or `C-c M-j` to attach with CIDER to a REPL.

  Currently the jack in screws with the namespaces / state of defrecords in
  clojure
  and yields

Exception in  :draw  function:  #error {
 :cause No implementation of method: :update-sys of protocol: #'blobwar.ecs.EcsSystem/EcsSystem found for class: blobwar.systems.drawing.Sys
 :via


I suspect the current version of cider nREPL is causing issue.
I had no problems while running:
 refactor-nrepl 3.6.0
 cider-nrepl 0.29.0

Altough, currently the program runs nice with 'lein run'
To develop, (workaround to get cider joy)
One can start the repl in headless mode
> lein repl :headless

Then connect to it in emacs using: cider-connect
Once in REPL, manually call -main method to start the app.

### Unit-testing
These params can be adjusted  (by sliders etc)
and units should spawn accordingly.
> Use C-c C-t p in CIDER, which runs cider-test-run-project-tests. It runs every test namespace your REPL can find on its classpath.

For it to find your tests, the REPL has to include the test/ folder:
  * lein repl or cider-jack-in: includes it by default.


## Project layout
- `blobwar.core` - quil sketch, start state, game loop (`update-state` / `draw-state`) and mouse handlers.
- `blobwar.ecs.EcsSystem` - the system protocol: `update-sys` and `draw-sys`, both `state -> state`.
- `blobwar.components` - specs that define components (`::moving`, `::translated`, `::selectable`), plus a blob behaviour FSM (`fsm`, not wired in yet).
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


## TODO:

## 

## 


## License
Copyright © 2023 Martin Collberg
Distributed under the Eclipse Public License version 2.0
