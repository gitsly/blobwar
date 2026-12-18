(ns blobwar.components.event.box-selection
  (:require
   [blobwar.components.spatial.vector :as vector]
   [clojure.spec.alpha :as s]))

(s/def ::start ::vector/vector)
(s/def ::end ::vector/vector)

(s/def ::box-selection (s/keys :req-un [::start ::end]))
