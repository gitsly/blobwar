# Blobwar guidelines

## REPL workflow
- A REPL is always running. Find its port in `.nrepl-port`; do not start a new REPL.
- Evaluate every change into the running REPL.
- Re-evaluate changed forms instead of reloading `blobwar.core`. A reload resets the
  `main-sketch`, `sketches`, `gamestate` and `sketch-states` atoms.
- Running sketches keep the old methods of a changed `defrecord` system. Restart with
  `(quit)` then `(-main)`.
- Never reload `blobwar.ecs.EcsSystem`. Doing so redefines the protocol and breaks
  existing records.
- Open extra client windows with `(open-client! "title")`.
- Run a server with `(server/start-server! port)` and stop it with
  `(server/stop-server! port)`.

## ECS conventions
- An entity is only its id. Every spec defines a component and lives under
  `blobwar.components.<category>` (`spatial`, `interaction`, `render`, `event`); no specs in
  systems, entities or `euclidean.math`.
- One immutable state map holds everything. Systems are `Sys` records realizing
  `EcsSystem`, grouped per app state under `:systems`; the `:app` group always runs last.
- Events posted during a frame are dropped at its end. A system that posts an event must
  therefore run before the system handling it.
- `events/handle` only sees the first matching unprocessed event per frame.
- Use `events/handle-state` for new handlers.
- Key bindings are data under `:keyboard` (`:key-codes` / `:raw-keys` -> action).
  Handlers react on the `:action` of `:key-pressed`.
- Side effects (quit, sockets, threads) happen at the edge, never inside systems:
  - Systems queue network work with `client/request`.
  - `client/exchange!` performs it at the start of `update-state`.
- Draw screen space overlays with `blobwar.graphics/with-screen-space`, never a bare
  `q/reset-matrix` (the renderer is P3D, where it also drops the camera).
- Shared and server systems (and `blobwar.ecs.run`, `blobwar.network.*`) must not call
  quil.
- The server is authoritative:
  - Clients never simulate in `:online-game`; they render snapshots.
  - `:distance` stays server side.
  - `:selected` stays client local.

## Docs
- `README.md` is Latin-1 encoded. Write non-ASCII characters as HTML entities
  (e.g. `&sect;`), never as UTF-8.
- Keep the README systems table and app state diagram in sync with the code.

## Commits
- Small Conventional Commits (`feat:`, `fix:`, `docs:`, ...), ASCII only.
