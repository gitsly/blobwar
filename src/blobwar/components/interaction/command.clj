(ns blobwar.components.interaction.command
  (:require
   [blobwar.components.spatial.translation :as translation]
   [blobwar.components.spatial.vector :as vector]
   [clojure.spec.alpha :as s]))

(s/def ::target ::vector/vector) ; could it be another entity as well?

(s/def ::command (s/keys :req-un [::target]))

(s/def ::commands (s/coll-of ::command :min-count 0))

(s/def ::commanded (s/keys :req-un [::commands ::translation/translation]))
