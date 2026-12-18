(ns blobwar.systems.movement
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.entities.utils :as eu]
   [blobwar.components.spatial.collision :as collision]
   [blobwar.components.spatial.movement :as movement]
   [euclidean.math.vector :as v]
   [euclidean.math.matrix :as m]
   [clojure.spec.alpha :as s]
   ))

(def ^:private boundary-epsilon 1e-9)
(def ^:private max-slide-passes 3)

(defn check-and-apply-moving-component
  [entity]
  (assoc entity :movement {:velocity (v/vector 0.02 0)
                           :accel (v/vector 0.005 0)
                           :max-velocity 1.2 }))

(defn move-entity
[entity]
(let [{{velocity :velocity
        max-velocity :max-velocity } :movement
       translation :translation } entity]
  (assoc entity :translation (v/add* translation velocity))))

(defn apply-accel
  [velocity
   accel
   max-velocity]
  (let [new-velocity (v/add* velocity accel)
        magnitude (v/magnitude new-velocity)]
    (if (< magnitude max-velocity)
      new-velocity
      (v/scale (v/normalize new-velocity) max-velocity))))
;;(apply-accel (v/vector 1 2) (v/vector 0 1.995) 3)

(defn accel-entity
  "Apply acceleration on moving entity, adheres to max-velocity"
  [entity]
  (let [{{velocity :velocity
          accel :accel
          max-velocity :max-velocity } :movement} entity]
    (update-in entity [:movement :velocity] #(apply-accel % accel max-velocity))))

(defn- outward-normal
  [pos
   blocker-pos
   candidate]
  (let [to-self (v/sub* pos blocker-pos)
        dist (v/magnitude to-self)]
    (if (> dist 0.0)
      (v/normalize to-self)
      (let [cand-offset (v/sub* candidate blocker-pos)
            cand-dist (v/magnitude cand-offset)]
        (if (> cand-dist 0.0)
          (v/normalize cand-offset)
          (v/vector 1.0 0.0))))))

(defn- slide-velocity-for-blocker
  [pos
   velocity
   {blocker-pos :pos
    min-dist :min-dist}]
  (let [candidate (v/add* pos velocity)
        cand-dist (v/magnitude (v/sub* candidate blocker-pos))]
    (if (< cand-dist min-dist)
      (let [dist (v/magnitude (v/sub* pos blocker-pos))
            normal (outward-normal pos blocker-pos candidate)
            v-dot-n (v/dot velocity normal)]
        (if (< v-dot-n 0.0)
          (let [allowed-inward (max 0.0 (- (- dist min-dist) boundary-epsilon))
                clamped-radial (max v-dot-n (- allowed-inward))
                excess (- v-dot-n clamped-radial)]
            (v/sub* velocity (v/scale normal excess)))
          velocity))
      velocity)))

(defn- slide-velocity
  [pos
   velocity
   blockers]
  (reduce (fn [vel _]
            (let [next-vel (reduce #(slide-velocity-for-blocker pos %1 %2) vel blockers)]
              (if (= next-vel vel)
                (reduced next-vel)
                next-vel)))
          velocity
          (range max-slide-passes)))

(defn- valid-position?
  [pos
   candidate
   blockers]
  (every? (fn [{blocker-pos :pos
                min-dist :min-dist}]
            (let [curr-dist (v/magnitude (v/sub* pos blocker-pos))
                  cand-dist (v/magnitude (v/sub* candidate blocker-pos))]
              (if (>= curr-dist min-dist)
                (>= cand-dist min-dist)
                (>= cand-dist curr-dist))))
          blockers))

(defn- collidable-blockers
  [entities
   self-id
   self-min-dist]
  (for [[other-id other] entities
        :when (and (not= other-id self-id)
                   (s/valid? ::collision/collidable other))]
    {:pos (:translation other)
     :min-dist (max self-min-dist (:min-move-distance other))}))

(defn- move-collidable-entity
  [entities
   id
   entity]
  (let [pos (:translation entity)
        velocity (get-in entity [:movement :velocity])
        blockers (collidable-blockers entities id (:min-move-distance entity))
        adjusted-velocity (slide-velocity pos velocity blockers)
        candidate (v/add* pos adjusted-velocity)]
    (if (valid-position? pos candidate blockers)
      (-> entity
          (assoc :translation candidate)
          (assoc-in [:movement :velocity] adjusted-velocity))
      (assoc-in entity [:movement :velocity] (v/vector 0 0)))))

(defn- update-entity
  [entities
   id
   entity]
  (let [accelerated (accel-entity entity)]
    (if (s/valid? ::collision/collidable accelerated)
      (move-collidable-entity entities id accelerated)
      (move-entity accelerated))))

(defn- system-fn
  [state]
  (let [entities (get-in state [:entity :entities])
        moving-ids (keep (fn [[id entity]]
                           (when (s/valid? ::movement/moving entity)
                             id))
                         entities)
        updated-entities (reduce (fn [current-entities id]
                                   (assoc current-entities
                                          id
                                          (update-entity current-entities id (get current-entities id))))
                                 entities
                                 moving-ids)]
    (assoc-in state [:entity :entities] updated-entities)))

(defrecord Sys[definition]
ecs/EcsSystem
(update-sys [data state]
            (system-fn state))
(draw-sys [_ state]
          state))

