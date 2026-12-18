(ns blobwar.components.spatial.vector
  (:require
   [clojure.spec.alpha :as s]
   [clojure.spec.gen.alpha :as gen]))

(defn vector2d-data?
  [data]
  (let [[x y] data]
    (and (number? x) (number? y))))

(s/def ::vector
  (s/with-gen vector2d-data?
    #(let [coordinate (gen/double* {:infinite? false :NaN? false})]
       (gen/tuple coordinate coordinate))))
