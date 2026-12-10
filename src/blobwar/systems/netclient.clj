;; Responsibilities (client side): turn messages received from the server
;; into state and app commands, rebuild the (interpolated) entities from
;; snapshots and forward player events to the server.
;; Messages are put in [:net :inbox] and [:net :now] is set by the edge
;; (see blobwar.network.client/exchange!), which also sends [:net :outbox].
(ns blobwar.systems.netclient
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.systems.events :as events]
   [euclidean.math.vector :as v]
   [utils.core :as u]))

(def forwarded-event-ids
  "Events handled by the server instead of locally while online"
  #{:command :spawn-blob})

(def snapshot-buffer-size 4)

(defn- interpolation-delay-ms
  "Render this far behind the latest snapshots, so two are available to interpolate between"
  [net]
  (/ 1000.0 (:snapshot-rate net 20)))

(defn- lerp
  [from
   to
   alpha]
  (v/add from (v/scale (v/sub to from) alpha)))

(defn- interpolate-entities
  [{older :entities older-at :received-at}
   {newer :entities newer-at :received-at}
   at]
  (let [span (- newer-at older-at)
        alpha (if (pos? span) (-> (/ (- at older-at) span) (max 0.0) (min 1.0)) 1.0)]
    (into {}
          (map (fn [[id entity]]
                 [id (if-some [from (get-in older [id :translation])]
                       (assoc entity :translation (lerp from (:translation entity) alpha))
                       entity)]))
          newer)))

(defn entities-at
  "Entities as seen at time at (ms), interpolated between the buffered snapshots"
  [snapshots
   at]
  (let [newer-index (or (first (keep-indexed #(when (>= (:received-at %2) at) %1) snapshots))
                        (dec (count snapshots)))]
    (when (seq snapshots)
      (interpolate-entities (get snapshots (max 0 (dec newer-index)))
                            (get snapshots newer-index)
                            at))))

(defn- keep-client-local
  "Keeps the client local :selected of entities"
  [current
   entities]
  (into {}
        (map (fn [[id entity]]
               [id (assoc entity :selected (get-in current [id :selected] false))]))
        entities))

(defn- on-message
  [state
   {message :message received-at :received-at}]
  (case (:type message)
    :welcome (-> state
                 (update :net merge (select-keys message [:player-id :snapshot-rate]))
                 (events/post-event {:id :app-command :command :connected}))
    :snapshot (update-in state [:net :snapshots]
                         #(vec (take-last snapshot-buffer-size
                                          (conj (or % []) (assoc message :received-at received-at)))))
    :disconnected (events/post-event state {:id :app-command
                                            :command :failed
                                            :reason (:reason message)})
    state))

(defn- forward-events
  "Moves player events to the outbox, they are handled by the server"
  [state]
  (let [{forwarded true kept false} (group-by #(boolean (and (forwarded-event-ids (:id %))
                                                              (not (:processed %))))
                                              (get-in state [:event :events]))]
    (-> state
        (update-in [:net :outbox] (fnil into []) (map #(dissoc % :processed) forwarded))
        (assoc-in [:event :events] (vec kept)))))

(defn- rebuild-entities
  [state]
  (let [net (:net state)]
    (u/if-do state
             (seq (:snapshots net))
             #(update-in % [:entity :entities]
                         (fn [current]
                           (keep-client-local current
                                              (entities-at (:snapshots net)
                                                           (- (:now net) (interpolation-delay-ms net)))))))))

(defn- system-fn
  [state]
  (-> (reduce on-message state (get-in state [:net :inbox]))
      (assoc-in [:net :inbox] [])
      (u/if-do (= :online-game (get-in state [:app :session])) forward-events)
      (u/if-do (= :online-game (get-in state [:app :session])) rebuild-entities)))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    state))
