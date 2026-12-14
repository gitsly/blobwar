;; TODO: further define how this clojure project separates components from entities, seems to be spec's both
;; Maybe: the entitity is just the unique ID, with it's associated data (that can match a component?)


(ns blobwar.entities.blob
  (:require [quil.core :as q]
            [quil.middleware :as m]
            [blobwar.components.common :as c]
            [clojure.spec.alpha :as s]))


(s/def ::blob
  (s/and ::c/selectable
         (s/keys :req-un [::color ::size]))) ;; Require unnamespaced keys

;; Test spec
(let [spec ::blob
      thing {:translation [220 123]
             :size 12
             :selected true
             :color [128 255 0 255]
             :fighting {:weapon "TopLaser"
                        :strength 12.0 }}]
  (if (s/valid? spec thing)
    thing
    (s/explain-str spec thing)))

(def default {:color [45 128 174 255] ; Color for the blobs should be all but red, reserve red color for blood spatter =)
              :selected false
              :size 10 })

