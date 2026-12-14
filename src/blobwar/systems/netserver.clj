;; Responsibilities (server side): turn messages received from clients into
;; game events, tagged with the sending player, and keep track of players.
;; Messages are put in [:net :inbox] by the server IO loop.
(ns blobwar.systems.netserver
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.systems.events :as events]))

(def client-event-ids
  "Event ids clients are allowed to post on the server"
  #{:command :spawn-blob})

(def player-colors
  [[85 128 174 255]
   [214 96 77 255]
   [96 170 90 255]
   [230 190 60 255]
   [150 100 190 255]])

(defn owned-by?
  [state
   player-id
   entity-id]
  (= player-id (get-in state [:entity :entities entity-id :owner])))

(defn authorize-event
  "Returns the event as the server accepts it from sender, or nil when rejected"
  [state
   sender
   event]
  (when (client-event-ids (:id event))
    (let [tagged (assoc event :owner sender :sender sender)]
      (case (:id event)
        :command (let [owned (filterv #(owned-by? state sender %) (:entities event))]
                   (when (seq owned)
                     (assoc tagged :entities owned)))
        :spawn-blob (assoc tagged :color (get-in state [:players sender :color]))
        tagged))))

(defn- on-message
  [state
   {message-type :type player-id :player-id event :event}]
  (case message-type
    :joined (assoc-in state [:players player-id]
                      {:color (get player-colors (mod (count (:players state)) (count player-colors)))})
    :left (update state :players dissoc player-id)
    :event (if-some [accepted (authorize-event state player-id event)]
             (events/post-event state accepted)
             state)
    state))

(defn split-inbox
  "Splits messages into those handled this tick and those deferred, since
  only one event per id is handled each tick"
  [messages]
  (reduce (fn [{:keys [now later seen-ids]} message]
            (let [event-id (get-in message [:event :id])]
              (if (and event-id (seen-ids event-id))
                {:now now :later (conj later message) :seen-ids seen-ids}
                {:now (conj now message) :later later :seen-ids (cond-> seen-ids event-id (conj event-id))})))
          {:now [] :later [] :seen-ids #{}}
          messages))

(defn- system-fn
  [state]
  (let [{now :now later :later} (split-inbox (get-in state [:net :inbox]))]
    (-> (reduce on-message state now)
        (assoc-in [:net :inbox] later)
        (update :tick (fnil inc 0)))))


(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    state))
