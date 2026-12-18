(ns blobwar.components.blob
  (:require
   [blobwar.components.interaction.selection :as selection]
   [blobwar.components.render.appearance :as appearance]
   [clojure.spec.alpha :as s]))

(s/def ::blob
  (s/and ::selection/selectable
         (s/keys :req-un [::appearance/color ::appearance/size])))

(def default {:color [45 128 174 255] ; Color for the blobs should be all but red, reserve red color for blood spatter =)
              :selected false
              :size 10
              :min-move-distance 15})
