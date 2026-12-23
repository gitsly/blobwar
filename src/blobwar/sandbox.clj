;; File for scratching and REPL testing
(ns blobwar.sandbox)

;; ---------------------------------------------------------------------------
;; some, some?, any?, every? (and friends)
;; https://clojureverse.org/t/every-every-vs-some-some/5712/3
;;
;; Naming convention: a trailing '?' means the fn is a predicate that returns
;; a strict boolean (true/false). 'some' (no '?') is NOT a predicate: it
;; returns the first truthy VALUE produced by pred, or nil.
;;
;; Truthiness: only nil and false are falsey. 0, "", [] and {} are truthy
;; (unlike C# where only bool exists, and unlike JS/Python).
;; ---------------------------------------------------------------------------

;; some : (some pred coll)
;; Returns the first truthy result of (pred x) over coll, else nil.
;; Short-circuits on the first hit.
;; C#: closest is coll.Select(pred).FirstOrDefault(r => r != null && r != false)
;;     When pred returns bool it behaves like coll.Any(pred), but returns
;;     true/nil instead of true/false.
(some odd? [0 2 4])                 ;; => nil   (no odd number found)
(some odd? [0 1 2])                 ;; => true
(some #(when (odd? %) %) [0 3 5])   ;; => 3     (returns the value, not a bool)
(some {:b 2} [:a :b :c])            ;; => 2     (maps/sets as pred: lookup)
(some #{:x :y} [:a :y :z])          ;; => :y    (idiomatic "contains any of")

;; some? : (some? x)
;; True if x is not nil. Has NOTHING to do with collections or 'some'.
;; C#: x != null  (or 'x is not null')
(some? nil)                         ;; => false
(some? false)                       ;; => true  (false is not nil!)
(some? [])                          ;; => true  (empty coll is not nil)
;; Pair: nil? is the opposite.  C#: x == null
;; Related: if-some / when-some bind and branch on non-nil (not truthiness).
;; C#: if (GetValue() is { } value) { ... }
(if-some [value false] [:bound value] :was-nil)  ;; => [:bound false]
(if-let  [value false] [:bound value] :falsey)   ;; => :falsey

;; any? : (any? x)
;; GOTCHA: always returns true, for ANY single argument (even nil).
;; It is NOT C# Any(). It exists mainly for clojure.spec (a "match anything"
;; predicate). C#: _ => true
(any? nil)                          ;; => true
(any? [])                           ;; => true
;; For C# coll.Any(pred) use 'some'. For C# coll.Any() (non-empty) use 'seq':
(seq [])                            ;; => nil   (falsey: empty)
(seq [1 2])                         ;; => (1 2) (truthy: non-empty)
;; or (not-empty coll) which returns coll itself, or nil when empty.

;; every? : (every? pred coll)
;; True if (pred x) is truthy for every x in coll. Strict boolean.
;; Short-circuits on the first miss. Empty coll => true (vacuous truth).
;; C#: coll.All(pred)   (also true for empty sequences)
(every? odd? [1 3 5])               ;; => true
(every? odd? [1 2 3])               ;; => false
(every? odd? [])                    ;; => true

;; Negated variants (strict booleans)
;; not-any?   : C# !coll.Any(pred)   (the boolean twin of 'some')
;; not-every? : C# !coll.All(pred)
(not-any? odd? [2 4])               ;; => true
(not-every? odd? [1 2])             ;; => true

;; Combinators that build predicates
;; some-fn    : (some-fn p1 p2 ..) => pred true if ANY pi matches.  C#: x => p1(x) || p2(x)
;; every-pred : (every-pred p1 p2 ..) => pred true if ALL pi match. C#: x => p1(x) && p2(x)
((some-fn neg? zero?) 0)            ;; => true
((every-pred pos? even?) 4)         ;; => true

;; Summary
;; | Clojure          | Returns          | C# equivalent                     |
;; |------------------+------------------+-----------------------------------|
;; | (some p coll)    | first truthy/nil | coll.Any(p) (but returns value)   |
;; | (not-any? p coll)| boolean          | !coll.Any(p)                      |
;; | (every? p coll)  | boolean          | coll.All(p)                       |
;; | (not-every? p c) | boolean          | !coll.All(p)                      |
;; | (some? x)        | boolean          | x != null                         |
;; | (nil? x)         | boolean          | x == null                         |
;; | (any? x)         | always true      | _ => true  (NOT Any()!)           |
;; | (seq coll)       | seq/nil          | coll.Any()  (non-empty check)     |

(let [some-integers [1 2 3]
      some-booleans [true false true]
      always-true (fn [_] true)]
  {:every?   (every? always-true some-integers) ;; => true
   :some     (some always-true some-integers)   ;; => true
   :some?    (some? some-booleans)              ;; => true (vector is not nil)
   :some-2   (some nil? [1 nil 2])              ;; => true, like C# Any(x => x == null)
   :every?-2 (every? nil? [nil nil])            ;; => true, like C# All(x => x == null)
   :any?     (any? nil)})                       ;; => true, always
