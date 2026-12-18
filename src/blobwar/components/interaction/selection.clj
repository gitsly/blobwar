(ns blobwar.components.interaction.selection
  (:require
   [blobwar.components.spatial.translation :as translation]
   [clojure.spec.alpha :as s]))

(s/def ::selected boolean?)

(s/def ::selectable (s/keys :req-un [::selected ::translation/translation]))
