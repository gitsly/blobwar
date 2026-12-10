;; Dedicated (headless) game server. Owns the main game state and runs the
;; simulation; clients send events and receive entity snapshots.
;; IO lives here, game logic in the systems (see blobwar.systems.netserver).
(ns blobwar.network.server
  (:require
   [blobwar.ecs.EcsSystem :as ecs]
   [blobwar.ecs.run :as run]
   [blobwar.network.wire :as wire]
   [blobwar.systems.netserver]
   [blobwar.systems.blobspawn]
   [blobwar.systems.movement]
   [blobwar.systems.distance]
   [blobwar.systems.command]
   [blobwar.systems.events])
  (:import
   [java.net ServerSocket Socket]
   [java.util.concurrent ConcurrentLinkedQueue]))

(def tick-rate 60)
(def snapshot-every-ticks 3)
(def snapshot-rate (/ tick-rate snapshot-every-ticks))

(defn initial-state
  []
  {:tick 0
   :players {}
   :entity {:entities {}}
   :event {:events []}
   :net {:inbox []}
   :systems [(blobwar.systems.netserver/->Sys "Network server system")
             (blobwar.systems.blobspawn/->Sys "Blob spawning system")
             (blobwar.systems.movement/->Sys "Movement system")
             (blobwar.systems.distance/->Sys "Distance system")
             (blobwar.systems.command/->Sys "Command system")
             (blobwar.systems.events/->Sys "Event system")]})

(defn snapshot
  [state]
  {:type :snapshot
   :tick (:tick state)
   :players (set (keys (:players state)))
   :entities (wire/snapshot-entities (get-in state [:entity :entities]))})

(defonce servers (atom {})) ; port -> running server

(defn- log
  [& parts]
  (println (apply str "[server] " parts)))

(defn- start-thread!
  ^Thread [thread-name body-fn]
  (doto (Thread. ^Runnable body-fn ^String thread-name)
    (.setDaemon true)
    (.start)))

(defn- drain!
  [^ConcurrentLinkedQueue queue]
  (vec (take-while some? (repeatedly #(.poll queue)))))

(defn- broadcast!
  [clients
   message]
  (dorun (map (fn [{writer :writer}]
                (try (wire/write-message! writer message)
                     (catch Exception _ nil)))
              (vals clients))))

(defn- serve-client!
  [{:keys [^ConcurrentLinkedQueue inbox clients player-counter]}
   ^Socket socket]
  (let [reader (wire/socket-reader socket)
        writer (wire/socket-writer socket)]
    (try
      (when (= :hello (:type (wire/read-message reader)))
        (let [player-id (keyword (str "player-" (swap! player-counter inc)))]
          (swap! clients assoc player-id {:socket socket :writer writer})
          (wire/write-message! writer {:type :welcome
                                       :player-id player-id
                                       :snapshot-rate snapshot-rate})
          (.offer inbox {:type :joined :player-id player-id})
          (log player-id " joined from " (.getRemoteSocketAddress socket))
          (try
            (loop []
              (when-some [message (wire/read-message reader)]
                (when (= :event (:type message))
                  (.offer inbox {:type :event :player-id player-id :event (:event message)}))
                (recur)))
            (finally
              (swap! clients dissoc player-id)
              (.offer inbox {:type :left :player-id player-id})
              (log player-id " left")))))
      (catch Exception _ nil)
      (finally
        (.close socket)))))

(defn- tick!
  [{:keys [state inbox clients]}]
  (let [new-state (swap! state
                         #(-> %
                              (update-in [:net :inbox] into (drain! inbox))
                              (run/do-systems (:systems %) ecs/update-sys)))]
    (when (zero? (mod (:tick new-state) snapshot-every-ticks))
      (broadcast! @clients (snapshot new-state)))))

(defn- tick-loop!
  [{:keys [running] :as server}]
  (let [tick-ms (/ 1000.0 tick-rate)]
    (loop []
      (when @running
        (let [started (System/nanoTime)]
          (try (tick! server)
               (catch Exception exception
                 (log "tick failed: " (.getMessage exception))))
          (Thread/sleep (long (max 0 (- tick-ms (/ (- (System/nanoTime) started) 1e6))))))
        (recur)))))

(defn- accept-loop!
  [{:keys [^ServerSocket server-socket running] :as server}]
  (try
    (loop []
      (when @running
        (let [socket (.accept server-socket)]
          (start-thread! "blobwar-server-client" #(serve-client! server socket)))
        (recur)))
    (catch Exception _ nil)))

(defn running?
  [port]
  (contains? @servers port))

(defn start-server!
  "Starts a server on port (unless already running). Returns the server"
  ([] (start-server! wire/default-port))
  ([port]
   (or (get @servers port)
       (let [server {:port port
                     :server-socket (ServerSocket. port)
                     :state (atom (initial-state))
                     :inbox (ConcurrentLinkedQueue.)
                     :clients (atom {})
                     :player-counter (atom 0)
                     :running (atom true)}
             server (assoc server
                           :tick-thread (start-thread! "blobwar-server-tick" #(tick-loop! server))
                           :accept-thread (start-thread! "blobwar-server-accept" #(accept-loop! server)))]
         (log "listening on port " port)
         (swap! servers assoc port server)
         server))))

(defn stop-server!
  ([] (stop-server! wire/default-port))
  ([port]
   (when-some [{:keys [running ^ServerSocket server-socket clients]} (get @servers port)]
     (reset! running false)
     (.close server-socket)
     (dorun (map #(.close ^Socket (:socket %)) (vals @clients)))
     (swap! servers dissoc port)
     (log "stopped on port " port))))
