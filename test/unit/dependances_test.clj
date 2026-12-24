(ns dependances-test
  "L'avertissement d'un specy en retard."
  (:require
   [clojure.string :as str]
   [clojure.test   :refer [deftest is testing]]
   [dependances    :as sut]))

(deftest retard-specy
  (let [actuel (str/join (repeat 40 "a"))
        admis (str/join (repeat 40 "b"))
        retard (fn [dernier]
                 (sut/retard-specy
                  (str "BB_VERSION=1.0.0\nSPECY_REF=" actuel "\n")
                  (fn [outil version] (is (= [:specy actuel] [outil version])) dernier)))]
    (testing "Un specy en retard est signalé, avec le commit admis"
      (is (str/includes? (retard admis) admis)))
    (testing "Rien à signaler quand il est au commit admis" (is (nil? (retard actuel))))
    (testing "Un dépôt qui ne répond pas est signalé, jamais une erreur"
      (is (str/includes? (retard nil) "n'a pas pu être vérifié")))))
