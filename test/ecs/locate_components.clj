(ns utils.locate-components
  (:require
   [clojure.test :refer [deftest is testing]]
   [clojure.walk :refer :all]
   [utils.core :as u]
   [blobwar.components.fsm]
   [blobwar.components.common :as c]
   [euclidean.math.vector :as v]
   [clojure.spec.alpha :as s]
   ;; Entities (functions to apply to entities with specific set of components)
   [blobwar.entities.blob]
   [blobwar.entities.utils :as eu]
   ))


;;(s/valid? ::v/vector [12 123])
(def test-data {:root {:entities
                       [
                        {:name "apan"
                         :position 'i-buren}
                        {:name "heppas"
                         :bag [
                               ;; A bag with sub-vectors :D
                               [6.1 7]
                               [-1 12]
                               ]
                         :position [1 3] }
                        {:name "stollen"
                         :profession 'ninja
                         :position [2 4]
                         }
                        ]}})

(deftest should-be-able-to-find-nested-vectors
  (testing "S"
    (is
     (= (eu/recursively-find-matching-spec ::v/vector test-data)) [[6.1 7] [-1 12] [1 3] [2 4]])
    ))

