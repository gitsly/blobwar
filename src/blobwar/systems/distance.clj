(ns blobwar.systems.distance
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.entities.utils :as eu]
   [blobwar.components.spatial.translation :as translation]
   [euclidean.math.vector :as v]
   [euclidean.math.matrix :as m]
   [utils.core :as uc]
   [clojure.spec.alpha :as s]))

(uc/except [{:a 1 :ex "hep"} {:a 2}]
           {:a 1})


(defn- get-distance
  [entity-a
   entity-b]
  (let [translation-a (:translation entity-a)
        translation-b (:translation entity-b)]
    {:length (v/magnitude (v/sub* translation-a translation-b))
     :vector {:start translation-a
              :end translation-b
              :color [0 0 0 10]}}))

(defn- reverse-distance
  [distance]
  (update distance :vector #(assoc % :start (:end %) :end (:start %))))

(defn- distances-by-id
  "Map of entity id -> set of [other-id distance], each unordered pair computed once"
  [entities]
  (->> (for [[entity-a & remaining] (take-while seq (iterate rest entities))
             entity-b remaining
             :let [distance (get-distance entity-a entity-b)]
             entry [[(:id entity-a) [(:id entity-b) distance]]
                    [(:id entity-b) [(:id entity-a) (reverse-distance distance)]]]]
         entry)
       (reduce (fn [result [id other-entry]]
                 (update result id (fnil conj #{}) other-entry))
               {})))

(defn- system-fn
  [state]
  (let [entities (eu/get-entities state ::translation/translated)
        distances (distances-by-id entities)]
    (reduce (fn [result {:keys [id]}]
              (assoc-in result [:entity :entities id :distance] (get distances id #{})))
            state
            entities)))

(defrecord Sys[definition]
ecs/EcsSystem
(update-sys [data state]
            (system-fn state))
(draw-sys [_ state]
          state))

