(ns kxygk.template4gui.core
  "A GUI template using `cljfx` for the GUI,
  and Pathom for the state managment"
  (:require #_[promesa.core :as promesa]
            [clojure.core.cache.wrapped :as cc]
            kxygk.pathmore.cache
            kxygk.pathomfx.core
            [com.wsscode.pathom3.cache :as p.cache]
            [com.wsscode.pathom3.connect.indexes :as pci]
            [com.wsscode.pathom3.connect.operation :as pco]
            [com.wsscode.pathom3.interface.async.eql :as p.a.eql]
            [com.wsscode.pathom3.connect.planner :as pcp]
            [promesa.core :as p]
            [cljfx.api :as fx]))


;; # Core State
;; We start off with some "core" state map
(def *state
  (atom {::id 1}))

;; This is assumed static
(def user-db
  {1 {::name     "Alice"
      ::email    "alice@example.com"
      ::birthday "1989-10-25"}
   2 {::name     "Bob"
      ::email    "bob@example.com"
      ::birthday "1975-09-11"}
   3 {::name     "Bill"
      ::email    "bill@example.com"
      ::birthday "1969-07-12"}})


(pco/defresolver user-by-id
  [{::keys [id]}]        ; INPUTS
  {::pco/input  [::id]
   ::pco/output [::name  ; OUTPUTS
                 ::email
                 ::birthday]}
  ;; we'll run this on a thread in the background
  (p/vthread (do (println (str "Going in to the DB and getting user: "
                               id))
                 (Thread/sleep 2345)
                 (get user-db
                      id))))

;; Resolvers can be executed like a function.
;; However,
;; this is effectively only useful during testing
;; (normal, non-threaded resolvers can be chained in pipelines as well)
#_@(user-by-id {::id 1})
;; {:name "Alice", :email "alice@example.com", :birthday "1989-10-25"}


(pco/defresolver birth-year
  [{::keys [birthday]}]
  {::pco/input  [::birthday]
   ;; ::pco/cache-store ::my-cache   ; you can also designate a cache (memoization)
   ::pco/output [::birth-year]}
  (p/vthread (do (println (str "Extracting a Birth Year from the BDay: "
                               birthday))
                 (Thread/sleep 3141)
                 {::birth-year (-> birthday
                                   (clojure.string/split #"-")
                                   first)})))
#_
@(birth-year {::birthday "2012-12-12"})

(defonce plan-cache*
  (atom {}))

(def env
  (-> (pci/register {::p.a.eql/parallel? true}
                    [user-by-id
                     birth-year])
      (pcp/with-plan-cache plan-cache*)
      kxygk.pathmore.cache/inject-for-all-resolvers))
#_
@(p.a.eql/process env
                 {::id 2} ;; input map
                 [::birth-year])

(defn ui-root
  [{:keys [value]}]
  {:fx/type :stage
   :showing true
   :scene   {:fx/type :scene
             :root    {:fx/type  :v-box
                       :children [{:fx/type        kxygk.pathomfx.core/pathprom
                                   :env            env
                                   :inputmap         value
                                   :tx             [::birth-year]
                                   :loading-ui     {:fx/type :label
                                                    :text    "Loading..."}
                                   :realized-ui-fn (fn [pathom-map]
                                                     {:fx/type :label
                                                      :text    (str "Born: "
                                                                    (-> pathom-map
                                                                        ::birth-year))})}
                                  {:fx/type   :button
                                   :text      "Next User"
                                   :on-action (fn [_]
                                                (swap! *state
                                                       update
                                                       ::id
                                                       #(if (= % 3)
                                                          1
                                                          (inc %))))}]}}})

(defn root-state-watcher
  "This `fx/ext-watcher` is an element that just watches an IRef.
  In this case it's watching our core state.
  This setup obviates the need for a renderer.
  You could have parts of the UI tree have their own states/`fx/ext-watcher`"
  [{:keys [state]}]
  {:fx/type fx/ext-watcher
   :ref     state
   :desc    {:fx/type ui-root}})

(def app
  (-> {:fx/type root-state-watcher
       :state   *state}
      fx/create-component
      fx/on-fx-thread))
