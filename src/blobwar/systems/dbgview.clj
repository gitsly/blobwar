(ns blobwar.systems.dbgview
  (:require [quil.core :as q]
            [zprint.core :as zp]
            [blobwar.ecs.EcsSystem :as ecs]
            [blobwar.systems.events :as events]))

(def toggle-key-hint (str \u00A7 " toggles debug view"))

(defn summary
  "Minimal overview of the current state, for debugging"
  [state
   frame-rate]
  (let [entities (vals (get-in state [:entity :entities]))]
    {:app-state (get-in state [:app :state])
     :game-ongoing? (get-in state [:app :game-ongoing?])
     :entities (count entities)
     :selected (count (filter :selected entities))
     :events (count (get-in state [:event :events]))
     :dt (get-in state [:time :dt])
     :fps (Math/round (double frame-rate))
     :zoom (/ (Math/round (* 100.0 (get-in state [:navigation :zoom] 1))) 100.0)}))

(defn- draw-text
  [state]
  (let [text-formatting-width 64]
    (q/push-matrix)
    (q/push-style)
    (q/reset-matrix) ; Loads the identity matrix
    (q/text-align :left :top)
    (q/fill 128 128 128)
    (q/text (str toggle-key-hint "\n"
                 (zp/zprint-str (summary state (q/current-frame-rate)) text-formatting-width))
            4
            4)
    (when (some? (:debug state))
      (q/fill 255 0 0)
      (q/text (zp/zprint-str (:debug state) text-formatting-width) 10 240))
    (q/pop-style)
    (q/pop-matrix)))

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
