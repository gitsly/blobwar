;; File for scratching and REPL testing
(ns blobwar.sandbox)


;; Learn some some? and if-some
(let [some-integers [1 2 3]
      some-booleans [true false true]
      oddp (fn[_] true)]
  {
   :every? (every? oddp some-integers)
   :some (some oddp  some-integers)
   :some? (some? some-booleans)
   }
  )

