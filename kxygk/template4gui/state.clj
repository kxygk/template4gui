(ns kxygk.template4gui.state
  (:require kxygk.pathmore.cache
            [com.wsscode.pathom3.connect.operation :as pco]
            [com.wsscode.pathom3.interface.async.eql :as p.a.eql]
            [com.wsscode.pathom3.connect.planner :as pcp]
            [com.wsscode.pathom3.connect.indexes :as pci]
            [promesa.core :as p]))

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

(def *central
  (atom {::id 1}))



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
                 (get kxygk.template4gui.state/user-db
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
#_
@(p.a.eql/process env
                 {::id 2} ;; input map
                 [::id])
