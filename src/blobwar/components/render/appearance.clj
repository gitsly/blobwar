(ns blobwar.components.render.appearance
  (:require
   [clojure.spec.alpha :as s]))

(s/def ::color (s/coll-of (s/int-in 0 256) :kind vector? :min-count 3 :max-count 4))

(s/def ::size number?)
