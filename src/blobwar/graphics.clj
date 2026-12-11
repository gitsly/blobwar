;; Rendering helpers that work for both java2d and OpenGL (P3D) renderers
(ns blobwar.graphics
  (:require
   [quil.core :as q])
  (:import
   [processing.opengl PGraphics3D]))

(defn renderer-3d?
  []
  (instance? PGraphics3D (q/current-graphics)))

(defn screen-space*
  "Calls draw-fn with a transform in screen pixels, drawn on top of the scene"
  [draw-fn]
  (let [three-d? (renderer-3d?)]
    (q/push-matrix)
    (q/push-style)
    (q/reset-matrix)
    (when three-d?
      ;; In P3D reset-matrix also drops the camera, which maps z=0 to pixels
      (q/camera)
      (q/hint :disable-depth-test))
    (try
      (draw-fn)
      (finally
        (when three-d?
          (q/hint :enable-depth-test))
        (q/pop-style)
        (q/pop-matrix)))))

(defmacro with-screen-space
  "Draws body in screen pixel coordinates on top of the scene. Use instead of q/reset-matrix"
  [& body]
  `(screen-space* (fn [] ~@body)))
