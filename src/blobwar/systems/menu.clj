;; Responsibilities: present the client screens that are not the game itself
;; (main menu, about, placeholders and confirmations). Selection via mouse or
;; keyboard results in :app-command events, handled by the appstate system.
(ns blobwar.systems.menu
  (:require
   [quil.core :as q]
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.systems.events :as events]
   [utils.core :as u]))

(def item-width 200)
(def item-height 32)
(def item-spacing 8)
(def line-height 18)

(def back-item {:label "Back" :command :back})

(defn- confirm-abort-screen
  [title]
  {:title title
   :text ["This will abort the ongoing game."
          "Continue?"]
   :items [{:label "Yes" :command :confirm}
           {:label "No" :command :cancel}]})

(defn- not-implemented-screen
  [title]
  {:title title
   :text ["Not implemented yet."]
   :items [back-item]})

(defn screen
  "Derives the screen (title, text and items) to present for the app state"
  [app]
  (case (:state app)
    :main-menu {:title "Blob war"
                :items (filterv #(or (:game-ongoing? app)
                                     (not (:requires-ongoing-game %)))
                                [{:label "Resume game" :command :resume :requires-ongoing-game true}
                                 {:label "Singleplayer" :command :singleplayer}
                                 {:label "Join game" :command :join-game}
                                 {:label "Start server" :command :start-server}
                                 {:label "About" :command :about}
                                 {:label "Quit" :command :quit}])}
    :about {:title "About"
            :text ["A minimalistic game written in Clojure"
                   "using quil for graphics."
                   ""
                   "Credits: Martin Collberg"]
            :items [back-item]}
    :join-game (not-implemented-screen "Join game")
    :start-server (not-implemented-screen "Start server")
    :confirm-singleplayer (confirm-abort-screen "Start singleplayer game")
    :confirm-join-game (confirm-abort-screen "Join game")
    :confirm-start-server (confirm-abort-screen "Start server")
    {:title (name (:state app)) :items []}))

(defn layout
  "Returns the screen items with an [x y width height] :rect in screen coordinates"
  [width
   height
   screen]
  (let [items-top (+ (* height 0.3) (* line-height (count (:text screen))) 20)]
    (vec (map-indexed (fn [index item]
                        (assoc item :rect [(/ (- width item-width) 2)
                                           (+ items-top (* index (+ item-height item-spacing)))
                                           item-width
                                           item-height]))
                      (:items screen)))))

(defn item-index-at
  "Index of the laid out item at screen position, or nil"
  [items
   x
   y]
  (when (and x y)
    (first (keep-indexed (fn [index {[rect-x rect-y rect-width rect-height] :rect}]
                           (when (and (<= rect-x x (+ rect-x rect-width))
                                      (<= rect-y y (+ rect-y rect-height)))
                             index))
                         items))))

(defn- focus
  [state
   items]
  (min (get-in state [:app :menu :focus] 0)
       (max 0 (dec (count items)))))

(defn- select-item
  [state
   item]
  (u/if-do state
           (some? item)
           #(events/post-event % {:id :app-command :command (:command item)})))

(defn- on-key
  [items
   state
   event]
  (let [item-count (max 1 (count items))
        move-focus (fn [delta]
                     (assoc-in state [:app :menu :focus]
                               (mod (+ (focus state items) delta) item-count)))]
    (case (:action event)
      :up (move-focus -1)
      :down (move-focus 1)
      :select (select-item state (get items (focus state items)))
      nil)))

(defn- on-mouse-click
  [items
   state
   event]
  (when (= :left (:button event))
    (some->> (item-index-at items (:x event) (:y event))
             (get items)
             (select-item state))))

(defn- system-fn
  [state]
  (let [items (layout (q/width) (q/height) (screen (:app state)))
        {mouse-x :x mouse-y :y} (get-in state [:actors (:owner state) :mouse])
        hovered (item-index-at items mouse-x mouse-y)
        mouse-moved? (not= [mouse-x mouse-y] (get-in state [:app :menu :mouse]))]
    (-> state
        (assoc-in [:app :menu :mouse] [mouse-x mouse-y])
        (u/if-do (and mouse-moved? hovered) #(assoc-in % [:app :menu :focus] hovered))
        (events/handle-state :key-pressed (partial on-key items))
        (events/handle-state :mouse-click (partial on-mouse-click items)))))

(defn- draw-item
  [focused?
   {[x y width height] :rect label :label}]
  (q/stroke 60)
  (q/stroke-weight 2)
  (apply q/fill (if focused? [85 128 174] [220 220 220]))
  (q/rect x y width height 6)
  (q/fill (if focused? 255 40))
  (q/text label (+ x (/ width 2)) (+ y (/ height 2))))

(defn- draw-menu
  [state]
  (let [width (q/width)
        height (q/height)
        current-screen (screen (:app state))
        items (layout width height current-screen)
        focused (focus state items)]
    (q/push-matrix)
    (q/push-style)
    (q/reset-matrix)
    (q/text-align :center :center)
    (q/fill 40)
    (q/text-size 32)
    (q/text (:title current-screen) (/ width 2) (* height 0.2))
    (q/text-size 14)
    (dorun (map-indexed #(q/text %2 (/ width 2) (+ (* height 0.3) (* %1 line-height)))
                        (:text current-screen)))
    (dorun (map-indexed #(draw-item (= %1 focused) %2) items))
    (q/pop-style)
    (q/pop-matrix)))

(defrecord Sys[definition]
  ecs/EcsSystem ; Realizes the EcsSystem protocol
  (update-sys [_ state]
    (system-fn state))
  (draw-sys [_ state]
    (draw-menu state)
    state))
