(ns telefunken.signed-request
  (:require
   [kryptos.core :as crypto]
   [ring.util
    [response :as util]])
  (:import [java.time Instant]))

;; To create a symmetric key: (crypto/new-telefunken-key)

(defn redirect [route {headers :headers session :session {email :email created_at :created_at signature :signature redirect :redirect} :path-params :as req}]
  (let [valid-signature? #(= signature (crypto/sign (crypto/decode-base64 (System/getProperty "telefunken.symmetric.key") :key) (str email "/" created_at)))
        session (assoc session (keyword route) (if (valid-signature?)
                                                 (cond-> {:email (crypto/decode-base64-url email) :created_at (crypto/decode-base64-url created_at)}
                                                   (some? redirect) (assoc :redirect (crypto/decode-base64-url redirect)))
                                                 {:error "Signature invalid."}))]
    (-> (util/redirect (str "http://" (get headers "host") "/" route))
        (assoc :session session))))

(defn signed-request-endpoint [route]
  [(str "/" route)
   ["/:email/:created_at/:signature" {:get (partial redirect route)}]
   ["/:email/:created_at/:signature/:redirect" {:get (partial redirect route)}]])

(defn generate-signed-request-link [host email route & {:keys [redirect]}]
  (let [created_at (crypto/encode-base64-url (str (Instant/now)))
        email (crypto/encode-base64-url email)
        signature (crypto/sign (crypto/decode-base64 (System/getProperty "telefunken.symmetric.key") :key) (str email "/" created_at))]
    (cond-> (str host "/" route "/" email "/" created_at "/" signature)
      (some? redirect) (str "/" (crypto/encode-base64-url redirect)))))

(defn generate-unsubscribe-link [host email]
  (generate-signed-request-link host email "unsubscribe"))
