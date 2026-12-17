;; Rendering helpers that work for both java2d and OpenGL (P3D) renderers
(ns blobwar.graphics
  (:require
   [quil.core :as q]
   [quil.applet :as qa])
  (:import
   [processing.opengl PGraphics3D]
   [com.jogamp.newt.opengl GLWindow]))

(defn renderer-3d?
  []
  (instance? PGraphics3D (q/current-graphics)))

(defn reset-surface-scale!
  "Undoes the OS display scaling NEWT applies to a new OpenGL window, which Processing 4
  mistakes for a resize (oversized window, partial rendering and offset mouse coordinates)"
  [[width height]]
  (let [surface (.getSurface (qa/current-applet))
        window (.getNative surface)]
    (when (instance? GLWindow window)
      (.setSurfaceScale ^GLWindow window (float-array [1 1]))
      (.setSize surface (int width) (int height)))))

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
