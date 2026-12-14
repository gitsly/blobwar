(ns blobwar.systems.time
  (:require
   [clj-time [core :as t]]
   [blobwar.systems.events :as events]
   [blobwar.ecs.EcsSystem :as ecs]))

;; (events/post-event % {:id :app-command :command (:command item)})


(defn do-time
  "Takes the entire component needed for the time system and updates
  it, returns new time component"
  [state]
  (let [now (t/now)
        dt (if (:last-time state)
             (t/in-millis (t/interval (:last-time state) now))
             0)]
    (-> state
        (assoc :second (t/second now))
        (assoc :minute (t/minute now))
        (assoc :milli (t/milli now))
        (assoc :dt dt) ; set deltatime in milliseconds
        (assoc :now now)
        (assoc :last-time now))))

(defn update-time
  "Point out which time component in entire game-state to update with do-time"
  [state]
  (update-in state [:time] do-time))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [data state]
    (update-time state))
  (draw-sys [_ state]
    state))

