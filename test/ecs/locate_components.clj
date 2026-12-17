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


(s/valid? ::v/vector [12 123])


(let [data {:root {:entities
                   [
                    {:name "apan"
                     :position 'i-buren}
                    {:name "heppas"
                     :position [1 3] }
                    {:name "stollen"
                     :profession 'ninja
                     :position [1 3]
                     }
                    ]}}
      
      num-entities (count (-> data :root :entities ))

      is-valid? (fn [spec data ] (try 
                                   (when (s/valid? spec data)
                                     data)
                                   (catch Exception e ;; silently catch exceptions encountering when trying out spec
                                     )))

      find-entities-matching-spec  (fn [spec data]
                                     (walk print #(is-valid? spec %) data)
                                     )
      ]

  (find-entities-matching-spec ::v/vector data)  

  )

(try
  (/ 1 0)
  (catch Exception e (str "caught exception: " (.getMessage e))))

;; (deftest should-be-able-to-find-nested-vector
;;   (testing "Applies fn when pred is truthy, otherwise returns state unchanged"
;;     (is (= 2 (u/if-do 1 true inc)))
;;     (is (= 1 (u/if-do 1 false inc)))))

