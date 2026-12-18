(ns blobwar.components.event.event
  (:require
   [clojure.spec.alpha :as s]))

(s/def ::id keyword?)

(s/def ::event
  (s/keys
   ;; Required unnamespaced keys
   :req-un [::id ; Unique ID of event
            ]
   ;; Optional keys
   :req-opt [
             ;; Human readable description of the event (for logs etc)
             ::description

             ;; Set true when event has been processsed  (one loop)
             ::processed

             ;; Optionally set true whenever someone has handled the event, Note:
             ;; many can handle the event, this is only an indication
             ;; that the event is actually seen by someone. Event
             ;; handling is performed in an undetermined but
             ;; deterministic order, dictated by the set of systems
             ;; and entities existing in the engine.
             ::handled
             ]))
