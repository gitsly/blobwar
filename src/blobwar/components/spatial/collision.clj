(ns blobwar.components.spatial.collision
  (:require
   [blobwar.components.spatial.translation :as translation]
   [clojure.spec.alpha :as s]))

(s/def ::min-move-distance (s/and number? #(not (neg? %))))

(s/def ::collidable (s/keys :req-un [::min-move-distance ::translation/translation]))
