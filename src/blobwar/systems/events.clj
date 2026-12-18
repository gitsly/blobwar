(ns blobwar.systems.events
  (:require
   [blobwar.components.event.event :as event]
   [blobwar.ecs.EcsSystem :as ecs]
   [clojure.spec.alpha :as s]))


(def sample-events [{:id :test1
                     :description "test event1"}
                    {:id :ev1
                     :description "processed event" :processed true }
                    {:id :ev2
                     :description "event2"}
                    {:id :spawn-blob, :x 136.0, :y 85.0}
                    ])

(def sample-state { :event {:events sample-events}})
;;(map #(s/valid? ::event/event %) sample-events)


(defn post-event
  "Adds the passed event to the list, checks event validity before adding"
  [state
   event]
  ;;  (println "Post event: " event)
  (if (s/valid? ::event/event event)
    (update-in state [:event :events] #(conj % event))
    state))

(defn- get-events
  "Returns the unprocessed events, that should be considered by listeners/handlers"
  [state]
  (filter #(not (:processed %)) (-> state :event :events)))


(defn- do-events
  "Do handling of events in respect to game-engine"
  [state]
  ;;  (Thread/sleep 500) ; To make events easier to see in dbgview.
  ;;
  (let [new-events (get-events state)
        mark-as-processed-fn (fn [events]
                               (map #(assoc % :processed true) events))]
    (-> state
        (assoc-in [:event :events] (mark-as-processed-fn new-events)))))

(defn handle
  "function that utilizes the get-events
  to make it easy to do if some event occured in state processing loop"
  [state
   event-id
   handler-fn]
  (let [first-matching-event (first (filter #(and (= (:id %) event-id)) (get-events state)))]
    (if (some? first-matching-event)
      (let [new-state (handler-fn first-matching-event)]
        (if (nil? new-state)
          state
          new-state))
      state)))

(defn handle-state
  "Like handle, but handler-fn receives both the current state and the event"
  [state
   event-id
   handler-fn]
  (handle state event-id #(handler-fn state %)))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (do-events
     state))
  (draw-sys [_ state]
    state))
