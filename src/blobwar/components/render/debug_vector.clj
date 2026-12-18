;; Used when troubleshooting vectors (will be visible) assuming world coordinates (not screen space)
(ns blobwar.components.render.debug-vector
  (:require
   [blobwar.components.render.appearance :as appearance]
   [blobwar.components.spatial.vector :as vector]
   [clojure.spec.alpha :as s]
   [clojure.spec.gen.alpha :as gen]))

(s/def ::start ::vector/vector)
(s/def ::end ::vector/vector)
(s/def ::color ::appearance/color)

(s/def ::debug-vector (s/keys :req-un [::start
                                       ::end
                                       ::color]))

(comment
  ;; Generates a single debug vector
  (gen/generate (s/gen ::debug-vector))

  ;; Generate a number of
  (gen/sample (s/gen ::debug-vector))
  )
