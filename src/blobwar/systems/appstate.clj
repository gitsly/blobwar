;; Responsibilities: drive the application phase (main menu, game session, ...)
;; through the app FSM. Reacts on :app-command events (posted by the menu)
;; and the :escape key action.
(ns blobwar.systems.appstate
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.systems.events :as events]
   [blobwar.components.appfsm :as fsm]
   [euclidean.math.vector :as v]
   [utils.core :as u]))

(def initial-entities
  (hash-map 0 {:name "Entity1"
               :owner :player-1
               :translation (v/vector 200 100)
               :color [85 128 174 255]
               :selected true
               :size 10}
            1 {:name "Unselected"
               :owner :player-1
               :translation (v/vector 20 110)
               :color [85 72 174 255]
               :selected false
               :size 8}))

(defn new-game
  "Resets the world to a fresh game session"
  [state]
  (let [{:keys [width height] :or {width 640 height 480}} (get-in state [:actors (:owner state)])]
    (-> state
        (assoc-in [:entity :entities] initial-entities)
        (assoc-in [:navigation :position] [(/ width 2.0) (/ height 2.0)])
        (assoc-in [:navigation :zoom] 1)
        (assoc-in [:app :game-ongoing?] true))))

(defn abort-game
  "Drops the ongoing game session"
  [state]
  (-> state
      (assoc-in [:entity :entities] {})
      (assoc-in [:app :game-ongoing?] false)))

(defn apply-command
  "Transitions the app state by command, with the side effects on the world it implies"
  [state
   command]
  (let [from (get-in state [:app :state])
        to (fsm/transition from command (get-in state [:app :game-ongoing?]))]
    (-> state
        (u/if-do (fsm/aborts-game? from command) abort-game)
        (u/if-do (fsm/starts-new-game? from command to) new-game)
        (u/if-do (and (= to :game) (not= from :game)) #(update % :time dissoc :last-time))
        (u/if-do (not= from to) #(assoc-in % [:app :menu :focus] 0))
        (assoc-in [:app :state] to))))

(defn- system-fn
  [state]
  (-> state
      (events/handle-state :app-command #(apply-command %1 (:command %2)))
      (events/handle-state :key-pressed #(when (= :escape (:action %2))
                                           (apply-command %1 :escape)))))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    state))
