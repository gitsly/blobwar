;; Quil-free helpers for running systems over the state, shared by client and server
(ns blobwar.ecs.run)

(defn do-systems
  "Calls system-fn over a set of systems, threading the state. Assumes EcsSystem realizing"
  [state
   systems
   system-fn]
  (reduce #(system-fn %2 %1) state systems))

(defn active-systems
  "Systems for the current app state, followed by the always running :app group"
  [state]
  (let [systems (:systems state)]
    (concat (get systems (get-in state [:app :state]) (:menu systems))
            (:app systems))))
