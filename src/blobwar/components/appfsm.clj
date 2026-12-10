;; Application (client) state machine: which phase the game is in,
;; e.g. main menu or an active game session.
;; state [command -> new-state]
(ns blobwar.components.appfsm)

(def app-fsm
  {:main-menu {:resume :game
               :escape :game
               :singleplayer :game
               :join-game :join-game
               :start-server :start-server
               :about :about
               :quit :quit}

   :game {:escape :main-menu}

   :about {:back :main-menu
           :escape :main-menu}

   :join-game {:back :main-menu
               :escape :main-menu}

   :start-server {:back :main-menu
                  :escape :main-menu}

   :confirm-singleplayer {:confirm :game
                          :cancel :main-menu
                          :escape :main-menu}

   :confirm-join-game {:confirm :join-game
                       :cancel :main-menu
                       :escape :main-menu}

   :confirm-start-server {:confirm :start-server
                          :cancel :main-menu
                          :escape :main-menu}

   :quit {}})

(def abort-confirmations
  "Commands that would abort an ongoing game, and the state confirming it"
  {:singleplayer :confirm-singleplayer
   :join-game :confirm-join-game
   :start-server :confirm-start-server})

(def requires-ongoing-game
  "[state command] pairs only valid while a game is ongoing"
  #{[:main-menu :resume]
    [:main-menu :escape]})

(defn transition
  "Returns the next app state given current state, command and if a game is ongoing"
  [app-state
   command
   game-ongoing?]
  (cond
    (and (requires-ongoing-game [app-state command])
         (not game-ongoing?)) app-state

    (and game-ongoing?
         (= app-state :main-menu)
         (abort-confirmations command)) (abort-confirmations command)

    :else (get-in app-fsm [app-state command] app-state)))

(defn starts-new-game?
  "True when the transition begins a fresh game session"
  [from command to]
  (and (= to :game)
       (not= from :game)
       (not (#{:resume :escape} command))))

(defn aborts-game?
  "True when the transition aborts an ongoing game in favour of another session"
  [from command]
  (and (= command :confirm)
       (contains? (set (vals abort-confirmations)) from)))
