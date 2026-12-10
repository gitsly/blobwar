;; Application (client) state machine: which phase the game is in,
;; e.g. main menu or an active game session.
;; state [command -> new-state]
(ns blobwar.components.appfsm)

(def app-fsm
  {:main-menu {:singleplayer :game
               :join-game :join-game
               :start-server :connecting
               :about :about
               :quit :quit}

   :game {:escape :main-menu}

   :online-game {:escape :main-menu}

   :about {:back :main-menu
           :escape :main-menu}

   :join-game {:connect :connecting
               :back :main-menu
               :escape :main-menu}

   :connecting {:connected :online-game
                :cancel :main-menu
                :escape :main-menu}

   :connection-lost {:back :main-menu
                     :escape :main-menu}

   :confirm-singleplayer {:confirm :game
                          :cancel :main-menu
                          :escape :main-menu}

   :confirm-join-game {:confirm :join-game
                       :cancel :main-menu
                       :escape :main-menu}

   :confirm-start-server {:confirm :connecting
                          :cancel :main-menu
                          :escape :main-menu}

   :quit {}})

(def abort-confirmations
  "Commands that would abort an ongoing session, and the state confirming it"
  {:singleplayer :confirm-singleplayer
   :join-game :confirm-join-game
   :start-server :confirm-start-server})

(def resume-commands #{:resume :escape})

(defn transition
  "Returns the next app state given current state, command and the ongoing
  session (the app state to resume, or nil)"
  [app-state
   command
   session]
  (cond
    (= command :failed) :connection-lost

    (and (= app-state :main-menu)
         (resume-commands command)) (or session app-state)

    (and session
         (= app-state :main-menu)
         (abort-confirmations command)) (abort-confirmations command)

    :else (get-in app-fsm [app-state command] app-state)))

(defn starts-new-game?
  "True when the transition begins a fresh singleplayer session"
  [from command to]
  (and (= to :game)
       (not= from :game)
       (not (resume-commands command))))

(defn hosts-server?
  "True when the transition starts a server in this application and joins it"
  [from command to]
  (and (= to :connecting)
       (or (and (= from :main-menu) (= command :start-server))
           (and (= from :confirm-start-server) (= command :confirm)))))

(defn aborts-game?
  "True when the transition ends the ongoing session"
  [from command to]
  (or (and (= command :confirm)
           (contains? (set (vals abort-confirmations)) from))
      (and (= from :connecting) (not= to :online-game) (not= to from))
      (= to :connection-lost)
      (= to :quit)))