;; Wire format: one EDN encoded message (a map with :type) per line
(ns blobwar.network.wire
  (:require
   [clojure.edn :as edn]
   [euclidean.math.vector :as v])
  (:import
   [java.io BufferedReader BufferedWriter InputStreamReader OutputStreamWriter]
   [java.net Socket]))

(def default-port 7777)

(def readers {'math/vector v/into-vector})

(def server-only-keys
  "Entity keys kept in server state only (e.g. input for blob behaviour decisions)"
  #{:distance})

(def client-local-keys
  "Entity keys owned by each client, never sent over the wire"
  #{:selected})

(defn encode
  [message]
  (binding [*print-length* nil
            *print-level* nil]
    (pr-str message)))

(defn decode
  [line]
  (edn/read-string {:readers readers} line))

(defn snapshot-entities
  "Projection of server entities as sent to clients"
  [entities]
  (update-vals entities #(apply dissoc % (concat server-only-keys client-local-keys))))

(defn socket-reader
  ^BufferedReader [^Socket socket]
  (BufferedReader. (InputStreamReader. (.getInputStream socket) "UTF-8")))

(defn socket-writer
  ^BufferedWriter [^Socket socket]
  (BufferedWriter. (OutputStreamWriter. (.getOutputStream socket) "UTF-8")))

(defn write-message!
  "Writes message as one line. Safe to call from several threads"
  [^BufferedWriter writer
   message]
  (locking writer
    (.write writer ^String (encode message))
    (.newLine writer)
    (.flush writer)))

(defn read-message
  "Blocks until a message is read, nil when the stream is closed"
  [^BufferedReader reader]
  (some-> (.readLine reader) decode))

(defn parse-address
  "Parses \"host:port\" into {:host .. :port ..}, nil when invalid"
  [address]
  (let [[_ host port] (re-matches #"\s*([^:\s]+)(?::(\d+))?\s*" (or address ""))]
    (when host
      {:host host
       :port (if port (parse-long port) default-port)})))
