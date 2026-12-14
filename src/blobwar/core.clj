(ns blobwar.core
  (:require
   [clojure.spec.alpha :as s]
   [clojure.string :as str]
   [clojure.data.json :as json]
   [clojure.data :as data]

   ;; https://landofquil.clojureverse.org/
   [quil.core :as q]
   [quil.applet :as qa]
   [quil.middleware :as m]

   [clj-time [core :as t]]
   [zprint.core :as zp]

   [euclidean.math.vector :as v]
   [euclidean.math.matrix :as mat]

   ;; Custom quil middlewares
   [blobwar.middlewares.navigation :as nav]

   ;; Components
   [blobwar.components.fsm]
   [blobwar.components.common :as c]

   ;; Entities (functions to apply to entities with specific set of components)
   [blobwar.entities.blob]
   [blobwar.entities.utils :as eu]

   ;; Systems
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.ecs.run :as run]

   ;; Networking
   [blobwar.network.wire :as wire]
   [blobwar.network.server :as server]
   [blobwar.network.client :as client]
   [blobwar.systems.netclient]
   [blobwar.systems.dbgview]
   [blobwar.systems.command]
   [blobwar.systems.events]
   [blobwar.systems.blobspawn]
   [blobwar.systems.drawing]
   [blobwar.systems.distance]
   [blobwar.systems.movement]
   [blobwar.systems.playercontrol]
   [blobwar.systems.selection]
   [blobwar.systems.time]
   [blobwar.systems.appstate]
   [blobwar.systems.menu]
   ))

;; TODO points
;; * Unit selection (via playercontrol)
;;   X :selected component for entities,
;;   X renderer (blob) for selected or not
;;   X spec for :selected and :translation -> ::blob
;;   X send event from playercontrol
;;     X include bounds (spec [x1 y1] [x2 y2])
;;   X selection system
;;     X check if inside bounds
;;   - Deselect (right mouse click)
;;
;; * Unit commands (via playersystem)
;; * Velocity system? (to move stuff around)
;; * Save state into JSON, load state...
;; *


(def main-sketch (atom nil)) ;; holds the main quil sketch (window)
(def sketches (atom {})) ;; title -> quil sketch, all client windows in this JVM
(def gamestate (atom {})) ;; Holds the gamestate of the main sketch (updated every game cycle)
(def sketch-states (atom {})) ;; title -> latest state of each sketch
;;(zp/zprint @gamestate)

;;(->> (json/read-str (slurp "c:\\tmp\\signals.json") :key-fn keyword)
;;     :Operations
;;     (map #(vector (:Index %)
;;                   (:ProcessValueName %)))
;;     (into (hash-map)))


;;(json/read-str "{\"a\":1,\"b\":2}"
;;               :key-fn keyword)

;;(let [gs @gamestate
;;      ;; TODO: need Joda.Time. parser stuff...
;;      json (json/write-str gs)]
;;  (spit "c://tmp//blobstate.json" json))



;;(filter #(= (:owner %) :player-1) 
;;        (eu/get-entities @gamestate ::c/selectable))

(def start-state
  {:_INFO "Right mouse to PAN view, mouse wheel to zoom. Left mouse to select"

   ;; Key bindings: key-code (or raw character) -> action
   :keyboard {:key-codes {27 :escape
                          38 :up
                          40 :down
                          10 :select
                          8 :backspace}
              :raw-keys {\u00A7 :toggle-debug}}

   ;; Application phase, driven by the appstate system via the app fsm.
   ;; :session is the app state of the ongoing session (resumable), or nil
   :app {:state :main-menu
         :session nil
         :debug-visible? true
         :menu {:focus 0}
         :join {:address (str "localhost:" wire/default-port)}}

   ;; Client network state, see blobwar.network.client and the netclient system
   :net {}

   ;; Systems grouped per app state. The group matching [:app :state] runs
   ;; (falling back to :menu), followed by the :app group which always runs.
   ;; See: `ecs/run.clj`
   :systems {:game [(blobwar.systems.time/->Sys "Time system")
                    (blobwar.systems.playercontrol/->Sys {:id :player-1 :description "Player control system"})
                    (blobwar.systems.drawing/->Sys "Drawing system")
                    (blobwar.systems.blobspawn/->Sys "Blob spawning system")
                    (blobwar.systems.selection/->Sys {:id :player-1 :description "Selection system"})
                    (blobwar.systems.movement/->Sys "Movement system")
                    (blobwar.systems.distance/->Sys "Distance system")
                    (blobwar.systems.command/->Sys "Command system")]

             ;; Simulation runs on the server, entities arrive via the netclient system
             :online-game [(blobwar.systems.playercontrol/->Sys {:id :player-1 :description "Player control system"})
                           (blobwar.systems.drawing/->Sys "Drawing system")
                           (blobwar.systems.selection/->Sys {:id :player-1 :description "Selection system"})]

             :menu [(blobwar.systems.menu/->Sys "Menu system")]

             :app [(blobwar.systems.netclient/->Sys "Network client system")
                   (blobwar.systems.appstate/->Sys "App state system")
                   (blobwar.systems.dbgview/->Sys "Debug text drawing system")
                   (blobwar.systems.events/->Sys "Event system")]}

   ;;:mouse {   
   ;;        ;; Hash set of buttons pressed
   ;;        :button #{}}

   ;;
   ;; Hash map of entities composing the game-world, populated when a game starts
   :entity {:entities {}}

   :circle-anim {:color 0
                 :angle 0 }})

(defn setup
  [setup-parameters]
  (q/frame-rate 60)
  (q/color-mode :rgb)
  (q/text-font (q/create-font "Hack" 12 true))
  (merge 
   start-state
   setup-parameters))


(defn update-circle
  [state]
  {:color (mod (+ (:color state) 0.7) 255)
   :angle (+ (:angle state) 0.01) })

;; could this be implemented as a system in the ECS domain instead... perhaps...

(defn get-actor-data
  [nav]
  (let [root :actors
        width (q/width)
        height (q/height)
        {zoom :zoom
         pos :position } nav
        scale (mat/scale (mat/mat3) zoom)
        [px py] pos 
        trans (v/vector
               (- (/ width 2 zoom) px)
               (- (/ height 2 zoom) py))
        translation (mat/translate (mat/mat3) trans)
        view-matrix (mat/mult* scale translation)
        res {:view view-matrix
             :view-inv (mat/invert view-matrix)
             :width width
             :height height
             }]
    res))


(declare quit)

(defn update-state
  [state]
  (when (identical? (qa/current-applet) @main-sketch)
    (reset! gamestate state))
  (swap! sketch-states assoc (:title state) state)
  (let [new-state (-> state
                      client/exchange!
                      (run/do-systems (run/active-systems state) ecs/update-sys)

                      (update-in [:actors (:owner state)] #(merge % (get-actor-data (:navigation state))))
                      (assoc-in [:actors (:owner state) :mouse :x] (q/mouse-x))
                      (assoc-in [:actors (:owner state) :mouse :y] (q/mouse-y))

                      ;; to get some visual representation in scene... until rendering of entities is complete
                      (update-in  [:circle-anim] update-circle))]
    (when (= :quit (get-in new-state [:app :state]))
      (client/exchange! new-state)
      (quit))
    new-state))


(defn draw-circle
  [state]
  (q/fill (:color state) 255 255 128)
  (q/stroke 0 0 0 128)
  (q/stroke-weight 2)
                                        ; Calculate x and y coordinates of the circle.
  (let [angle (:angle state)
        x (* 150 (q/cos angle))
        y (* 150 (q/sin angle))
        sz (* 200 (q/sin angle))]
                                        ; Move origin point to the center of the sketch.

    (q/with-translation [(/ (q/width) 2)
                         (/ (q/height) 2)]
                                        ; Draw the circle.
      (q/ellipse x y 100 100))

    (q/with-translation [(+ 120 (/ (q/width) 2))
                         (/ (q/height) 2)]
                                        ; Draw the circle.
      (q/ellipse x y sz 200))))

(defn draw-state [state]
  (q/background 240)
  (run/do-systems state (run/active-systems state) ecs/draw-sys)
  ;;  (draw-circle (:circle-anim state))
  )


(defn- mouse-dragged
  [state event]
  ;;  (assoc-in state [:mouse :dragged] event)
  state)

(defn- mouse-pressed
  [state event]
  (let [button-id (q/mouse-button)
        path [:actors (:owner state) :mouse]] 
    ;;(println "pressed: " path)
    (-> state
        (assoc-in (conj path :pressed) event)
        (update-in (conj path :button) #(into (hash-set) (conj % button-id))))))


(defn- mouse-clicked
  "Fires an event in the event system"
  [state event]
  (let [ev (merge {:id :mouse-click} event)]
    (blobwar.systems.events/post-event state ev)))

(defn- mouse-released
  [state event]
  (let [button-id (q/mouse-button)
        path [:actors (:owner state) :mouse :button]
        ev (merge {:id :mouse-released} event)] 
    ;;(println "released: " path)
    (-> state
        (blobwar.systems.events/post-event ev)      
        (update-in path #(into (hash-set) (disj % button-id))))))

(def escape-key-code 27)

(defn key-action
  "Resolves the action bound to a key event via the :keyboard bindings in state"
  [keyboard event]
  (or (get-in keyboard [:key-codes (:key-code event)])
      (get-in keyboard [:raw-keys (:raw-key event)])))

(defn- key-pressed
  "Posts a :key-pressed event with the bound :action. Swallows ESC so it does not close the sketch"
  [state event]
  (when (= escape-key-code (:key-code event))
    (set! (.key (qa/current-applet)) (char 0)))
  (blobwar.systems.events/post-event
   state
   (merge {:id :key-pressed
           :action (key-action (:keyboard state) event)}
          event)))

(defn create-sketch
  [title
   setup-parameters]
  (q/sketch  
   :size [1024 768]
   :title title
   ;; :opengl is P3D, draw screen space overlays with blobwar.graphics/with-screen-space
   :renderer :opengl
   ;;:renderer :java2d ; a little blurrier

   ;; setup function called only once, during sketch initialization.
   :setup (fn [] (setup (merge {:title title} setup-parameters)))

   :update (fn [state] (update-state state))
   :draw (fn[state] (draw-state state))
   :features [:keep-on-top]

   ;; Note: the mouse 'system' is fed this info 
   :mouse-pressed mouse-pressed
   :mouse-released mouse-released
   :mouse-dragged mouse-dragged
   :mouse-clicked mouse-clicked
   :key-pressed key-pressed
   ;; Closing the window ends any online session (connection and hosted server)
   :on-close (fn [state] (client/exchange! (blobwar.systems.appstate/abort-game state)))

   ;; navigation options. Note: this data is also passed along in the state!, nice...
   :navigation {:zoom 1 ; when zoom is less than 1.0, we're zoomed out, and > 1.0 is zoomed in
                :position [320 240]}

   :middleware [;; This sketch uses functional-mode middleware.
                ;; Check quil wiki for more info about middlewares and particularly
                ;; fun-mode.
                m/fun-mode

                ;; For zooming and mouse control
                nav/navigation
                ]))



(defn quit
  "Closes the current sketch (when called from within one), otherwise the main sketch"
  []
  (when-let [applet (or (qa/current-applet) @main-sketch)]
    (swap! sketches #(into {} (remove (comp #{applet} val)) %))
    (.exit applet)))

(defn open-client!
  "Opens another client window in this JVM, e.g. to test networking locally"
  [title]
  (let [sketch (create-sketch title {:owner :player-1})]
    (swap! sketches assoc title sketch)
    sketch))

(defn run-headless-server
  "Runs the dedicated server without any quil window, blocks while it runs"
  [port]
  (.join ^Thread (:tick-thread (server/start-server! port))))

(defn -main
  "Main entry point. Pass :server-headless [port] to only run a dedicated server"
  [& args]
  (println "In the absence of parantheses, chaos prevails")
  (if (= ":server-headless" (first args))
    (run-headless-server (or (some-> (second args) parse-long) wire/default-port))
    (reset! main-sketch (open-client! "Blob war"))))

(comment
  ;; Test
  ;; Evaluate the below inner form (C-M-x) to start the sketch from the REPL
  (-main)
  ;; Dedicated server only, same as `lein run :server-headless 7777`
  (future (-main ":server-headless" "7777"))
  ;; A second client window in the same JVM
  (open-client! "Blob war 2")
  ) 



(comment
  (let [a {:array [1, 2]}
        b {:array [1, 3]}
        common (let [[_ common _] (data/diff a b)]
                 common)
        ]

    {:merge (merge a b)
     :common common  
     :fin (merge a common)
     }
    )


  (let [a {:array [nil 1 2]}
        b {:array [2, 3]} ] 
    (merge a b))

  (let [a [1 2]
        b [1 3]
        [_ _ _] (data/diff a b )]))
