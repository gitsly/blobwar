(ns blobwar.components.spatial.movement
  (:require
   [blobwar.components.spatial.translation :as translation]
   [blobwar.components.spatial.vector :as vector]
   [clojure.spec.alpha :as s]))

(s/def ::velocity ::vector/vector)
(s/def ::accel ::vector/vector)
(s/def ::max-velocity number?)

(s/def ::movement (s/keys :req-un [::velocity
                                   ::accel
                                   ::max-velocity]))

;; A moving entity requires both a movement and a translation
(s/def ::moving (s/keys :req-un [::movement ::translation/translation]))
