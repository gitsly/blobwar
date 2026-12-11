(ns utils.core-test
  (:require
   [clojure.test :refer [deftest is testing]]
   [utils.core :as u]))

(deftest should-be-able-to-conditionally-apply-fn
  (testing "Applies fn when pred is truthy, otherwise returns state unchanged"
    (is (= 2 (u/if-do 1 true inc)))
    (is (= 1 (u/if-do 1 false inc)))))

(deftest should-be-able-to-keep-state-when-fn-returns-nil
  (testing "Returns supplied state when fn returns nil"
    (is (= 1 (u/if-do 1 true (constantly nil))))))

(deftest should-be-able-to-thread-if-do
  (testing "Chained if-do calls only apply fns with truthy preds"
    (is (= 0 (-> 1
                 (u/if-do false inc)
                 (u/if-do true (constantly nil))
                 (u/if-do false #(* % 5))
                 (u/if-do true dec))))))

(deftest should-be-able-to-select-keys-and-nested-paths
  (testing "Selects plain keys and vector paths, keeping the nesting"
    (is (= {:name "heppas"
            :weapon {:damage 213}}
           (u/select-paths {:name "heppas"
                            :strength 23
                            :weapon {:name "Death mace"
                                     :type 'cqb
                                     :damage 213}}
                           [:name [:weapon :damage]])))))
