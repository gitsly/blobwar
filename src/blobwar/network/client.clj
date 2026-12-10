;; Client side network IO. Connections live in a registry and are referenced
;; from the (pure) state by id only. All side effects run in exchange!, which
;; is called at the edge of each frame.
(ns blobwar.network.client
  (:require
   [blobwar.network.wire :as wire]
   [blobwar.network.server :as server])
  (:import
   [java.net InetSocketAddress Socket]
   [java.util.concurrent ConcurrentLinkedQueue]))

(def connect-timeout-ms 3000)

(defonce connections (atom {})) ; id -> {:socket .. :writer .. :inbox ..}

(defn- log
  [& parts]
  (println (apply str "[client] " parts)))

(defn- received
  [message]
  {:message message
   :received-at (System/currentTimeMillis)})

(defn- read-loop!
  [{:keys [^ConcurrentLinkedQueue inbox]}
   reader]
  (loop []
    (when-some [message (wire/read-message reader)]
      (.offer inbox (received message))
      (recur))))

(defn- run-connection!
  "Connects, says hello and reads messages until the connection drops"
  [id
   {:keys [host port]}]
  (let [{:keys [^Socket socket ^ConcurrentLinkedQueue inbox] :as connection} (get @connections id)]
    (try
      (.connect socket (InetSocketAddress. ^String host (int port)) connect-timeout-ms)
      (let [writer (wire/socket-writer socket)
            connection (assoc connection :writer writer)]
        (swap! connections assoc-in [id :writer] writer)
        (wire/write-message! writer {:type :hello})
        (log "connected to " host ":" port)
        (read-loop! connection (wire/socket-reader socket)))
      (.offer inbox (received {:type :disconnected :reason "Server closed the connection"}))
      (catch Exception exception
        (.offer inbox (received {:type :disconnected
                                 :reason (or (.getMessage exception) (str exception))})))
      (finally
        (.close socket)))))

(defn connect!
  "Starts connecting to address (\"host:port\") in the background. Returns the connection id"
  [address]
  (let [id (str (gensym "connection-"))
        inbox (ConcurrentLinkedQueue.)]
    (swap! connections assoc id {:socket (Socket.) :inbox inbox})
    (if-some [parsed (wire/parse-address address)]
      (doto (Thread. ^Runnable #(run-connection! id parsed) "blobwar-client")
        (.setDaemon true)
        (.start))
      (.offer inbox (received {:type :disconnected :reason (str "Invalid address: " address)})))
    id))

(defn close!
  [id]
  (when-some [{:keys [^Socket socket]} (get @connections id)]
    (swap! connections dissoc id)
    (.close socket)))

(defn send!
  [id
   message]
  (when-some [writer (get-in @connections [id :writer])]
    (try (wire/write-message! writer message)
         (catch Exception _ nil))))

(defn- drain!
  [id]
  (let [^ConcurrentLinkedQueue inbox (get-in @connections [id :inbox])]
    (if inbox
      (vec (take-while some? (repeatedly #(.poll inbox))))
      [])))

(defn- perform-request
  "Performs a requested side effect, returns the new :net state"
  [net
   [request argument]]
  (case request
    :connect (do (some-> (:connection-id net) close!)
                 (assoc net :connection-id (connect! argument)))
    :disconnect (do (some-> (:connection-id net) close!)
                    (dissoc net :connection-id :player-id :snapshot-rate :snapshots))
    :host-server (if (server/running? argument)
                   net
                   (try (server/start-server! argument)
                        (assoc net :hosted-port argument)
                        (catch Exception exception
                          (log "could not start server: " (.getMessage exception))
                          net)))
    :stop-server (do (some-> (:hosted-port net) server/stop-server!)
                     (dissoc net :hosted-port))))

(defn exchange!
  "Edge of the client: performs [:net :requests], sends [:net :outbox] and
  drains received messages into [:net :inbox]"
  [state]
  (let [net (reduce perform-request (:net state) (get-in state [:net :requests]))
        id (:connection-id net)]
    (dorun (map #(send! id {:type :event :event %}) (:outbox net)))
    (assoc state :net (assoc net
                             :now (System/currentTimeMillis)
                             :requests []
                             :outbox []
                             :inbox (if id (drain! id) [])))))

(defn request
  "Queues a network side effect, performed at the edge of the next frame"
  [state
   & request]
  (update-in state [:net :requests] (fnil conj []) (vec request)))
