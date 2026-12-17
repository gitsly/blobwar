(ns blobwar.systems.dbgview
  (:require [quil.core :as q]
            [blobwar.graphics :as gfx]
            [zprint.core :as zp]
            [blobwar.ecs.EcsSystem :as ecs]
            [blobwar.systems.events :as events]
            [utils.core :as u]))

(def toggle-key-hint (str \u00A7 " toggles debug view"))

(defn- network-summary
  [net]
  (when (:connection-id net)
    (let [latest (peek (:snapshots net))]
      (merge (u/select-paths net [:player-id :hosted-port])
             {:tick (:tick latest)
              :snapshot-age-ms (some->> (:received-at latest) (- (:now net)))
              :players (count (:players latest))}))))

(defn- entity-distance
  [distance])

(defn- round-2-decimals
  [number]
  (/ (Math/round (* 100.0 number)) 100.0))

(defn summary
  "Minimal overview of the current state, for debugging"
  [state
   frame-rate]
  (let [entities  (vals (get-in state [:entity :entities]))]
    (merge
     (u/if-do (u/select-paths
               state
               [[:app :state]
                [:app :session]
                [:time :second ]
                [:navigation :zoom]])

              (some? (get-in state [:navigation :zoom]))
              #(update-in % [:navigation :zoom] round-2-decimals))
     {
      :entities (count entities)
      :sample-entity (first entities )
      :selected (count (filter :selected entities))
      :events (count (get-in state [:event :events]))
      :fps (Math/round (double frame-rate)) }

     (some->> (network-summary (:net state)) (hash-map :net))

     ;; select paths for debuggin
     )
    ))


  (defn- draw-text
    [state]
    (let [text-formatting-width 64]
      (gfx/with-screen-space
        (q/text-align :left :top)
        (q/fill 128 128 128)
        (q/text (str toggle-key-hint "\n"
                     (zp/zprint-str (summary state (q/current-frame-rate)) text-formatting-width))
                4
                4)
        (when (some? (:debug state))
          (q/fill 255 0 0)
          (q/text (zp/zprint-str (:debug state) text-formatting-width) 10 240)))))

(defn- system-fn
  [state]
  (events/handle-state state
                       :key-pressed
                       #(when (= :toggle-debug (:action %2))
                          (update-in %1 [:app :debug-visible?] not))))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    (when (get-in state [:app :debug-visible?])
      (draw-text state))
    state))
