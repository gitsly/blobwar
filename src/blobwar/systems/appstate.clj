;; Responsibilities: drive the application phase (main menu, game session, ...)
;; through the app FSM. Reacts on :app-command events (posted by the menu and
;; the netclient system) and the :escape key action. Network side effects are
;; queued as requests, performed at the edge of the frame.
(ns blobwar.systems.appstate
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.systems.events :as events]
   [blobwar.components.appfsm :as fsm]
   [blobwar.network.client :as client]
   [blobwar.network.wire :as wire]
   [blobwar.entities.utils :as eu]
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


(defn- reset-world
  [state
   entities
   session]
  (let [{:keys [width height] :or {width 640 height 480}} (get-in state [:actors (:owner state)])]

    (let [
          cross-vec1 {:name "CrossHair1, world center"
                      :start [-10 0]
                      :end [10 0]
                      :color [0 128 255 100]}
          cross-vec2 {:start [0 -10]
                      :end [0 10]
                      :color [0 128 255 100]}
          ]
      
      (-> state
          (assoc-in [:entity :entities] entities)

          (eu/add-entity cross-vec1)
          (eu/add-entity cross-vec2)

          (assoc-in [:navigation :position] [(/ width 2.0) (/ height 2.0)])
          (assoc-in [:navigation :zoom] 1)
          (assoc-in [:app :session] session)))))

(defn new-game
  "Resets the world to a fresh singleplayer session"
  [state]
  (reset-world state initial-entities :game))

(defn start-online-session
  "Resets the world, entities arrive with the server snapshots"
  [state]
  (reset-world state {} :online-game))

(defn abort-game
  "Drops the ongoing session, closing any connection and hosted server"
  [state]
  (-> state
      (assoc-in [:entity :entities] {})
      (assoc-in [:app :session] nil)
      (client/request :disconnect)
      (client/request :stop-server)))

(defn join
  "Starts connecting to the server at address"
  [state
   address]
  (-> state
      (assoc-in [:app :join :target] address)
      (client/request :connect address)))

(defn host-and-join
  "Starts a server in this application and joins it"
  [state]
  (-> state
      (client/request :host-server wire/default-port)
      (join (str "localhost:" wire/default-port))))

(defn apply-command
  "Transitions the app state by command, with the side effects on the world it implies"
  [state
   command]
  (let [from (get-in state [:app :state])
        to (fsm/transition from command (get-in state [:app :session]))]
    (-> state
        (u/if-do (fsm/aborts-game? from command to) abort-game)
        (u/if-do (fsm/starts-new-game? from command to) new-game)
        (u/if-do (fsm/hosts-server? from command to) host-and-join)
        (u/if-do (and (= from :join-game) (= to :connecting)) #(join % (get-in % [:app :join :address])))
        (u/if-do (and (= from :connecting) (= to :online-game)) start-online-session)
        (u/if-do (and (= to :game) (not= from :game)) #(update % :time dissoc :last-time))
        (u/if-do (not= from to) #(assoc-in % [:app :menu :focus] 0))
        (assoc-in [:app :state] to))))

(defn- on-app-command
  [state
   {command :command reason :reason}]
  (-> state
      (u/if-do (some? reason) #(assoc-in % [:app :lost-reason] reason))
      (apply-command command)))

(defn- system-fn
  [state]
  (-> state
      (events/handle-state :app-command on-app-command)
      (events/handle-state :key-pressed #(when (= :escape (:action %2))
                                           (apply-command %1 :escape)))))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    state))
