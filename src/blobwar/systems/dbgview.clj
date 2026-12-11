(ns blobwar.systems.dbgview
  (:require [quil.core :as q]
            [blobwar.graphics :as gfx]
            [zprint.core :as zp]
            [blobwar.ecs.EcsSystem :as ecs]
            [blobwar.systems.events :as events]))

(def toggle-key-hint (str \u00A7 " toggles debug view"))

(defn- network-summary
  [net]
  (when (:connection-id net)
    (let [latest (peek (:snapshots net))]
      {:player-id (:player-id net)
       :hosting (:hosted-port net)
       :tick (:tick latest)
       :snapshot-age-ms (some->> (:received-at latest) (- (:now net)))
       :players (count (:players latest))})))

(defn summary
  "Minimal overview of the current state, for debugging"
  [state
   frame-rate]
  (let [entities (vals (get-in state [:entity :entities]))]
    (merge
     {:app-state (get-in state [:app :state])
      :session (get-in state [:app :session])
      :entities (count entities)
      :selected (count (filter :selected entities))
      :events (count (get-in state [:event :events]))
      :dt (get-in state [:time :dt])
      :fps (Math/round (double frame-rate))
      :zoom (/ (Math/round (* 100.0 (get-in state [:navigation :zoom] 1))) 100.0)}
     (some->> (network-summary (:net state)) (hash-map :net)))))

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


(defn select-paths
  "Like select-keys, but entries may also be paths (vectors) into nested maps"
  [data
   keys-or-paths]
  (reduce (fn [selected key-or-path]
            (let [path (if (vector? key-or-path) key-or-path [key-or-path])
                  value (get-in data path ::missing)]
              (if (= ::missing value)
                selected
                (assoc-in selected path value))))
          {}
          keys-or-paths))

(let [data {:name "heppas"
            :strength 23
            :weapon {
                     :name "Death mace"
                     :type 'cqb
                     :damage 213
                     }}]

  (select-paths
   data
   [:name [:weapon :damage]])
  ;; => {:name "heppas"
  ;;     :weapon {:damage 213}}
  )
