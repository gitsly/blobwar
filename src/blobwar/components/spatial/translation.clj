(ns blobwar.components.spatial.translation
  (:require
   [blobwar.components.spatial.vector :as vector]
   [clojure.spec.alpha :as s]))

(s/def ::translation ::vector/vector)

(s/def ::translated (s/keys :req-un [::translation]))
