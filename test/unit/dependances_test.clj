(ns dependances-test
  "La mise à jour de specy, sur un dépôt d'essai, et le tri des failles."
  (:require
   [babashka.fs      :as fs]
   [babashka.process :as process]
   [clojure.string   :as str]
   [clojure.test     :refer [deftest is testing]]
   [dependances      :as sut])
  (:import (java.time Duration Instant)))

(defn- commit!
  "Ajoute à `depot` un commit vieux de `jours` ; rend son identifiant."
  [depot jours]
  (let [date (str (.minus (Instant/now) (Duration/ofDays jours)))
        git (fn [& args]
              (str/trim (:out (apply process/shell
                                     {:dir (str depot)
                                      :out :string
                                      :extra-env {"GIT_AUTHOR_DATE" date
                                                  "GIT_COMMITTER_DATE" date}}
                                     "git" "-c"
                                     "user.name=essai" "-c"
                                     "user.email=essai@example.org" "-c"
                                     "commit.gpgsign=false" args))))]
    (git "commit" "--quiet" "--allow-empty" "-m" (str jours))
    (git "rev-parse" "HEAD")))

(defn- apres-maj
  "Le commit de specy retenu en partant de `actuel`."
  [depot actuel sans-attendre?]
  (let [fichier (str (fs/create-temp-file))]
    (spit fichier (str "BB_VERSION=1.0.0\nSPECY_REF=" actuel "\n"))
    (with-out-str (sut/maj-specy fichier (str depot) (constantly sans-attendre?)))
    (is (str/starts-with? (slurp fichier) "BB_VERSION=1.0.0\n"))
    (second (re-find #"SPECY_REF=(\w+)" (slurp fichier)))))

(deftest maj-specy
  (let [depot (fs/create-temp-dir)
        _ (process/shell {:dir (str depot)} "git init --quiet -b main")
        [ancien admis recent] (mapv #(commit! depot %) [30 10 2])]
    (testing "REQ-MAJ-007 le dernier commit d'au moins 7 jours"
      (is (= admis (apres-maj depot ancien false))))
    (testing "REQ-MAJ-007 un correctif de sécurité n'attend pas"
      (is (= recent (apres-maj depot ancien true))))
    (testing "Jamais de retour en arrière" (is (= recent (apres-maj depot recent false))))))

(deftest retard-specy
  (let [depot (fs/create-temp-dir)
        fichier (str (fs/create-temp-file))
        retard (fn [url actuel]
                 (spit fichier (str "SPECY_REF=" actuel "\n"))
                 (sut/retard-specy fichier (str url)))
        _ (process/shell {:dir (str depot)} "git init --quiet -b main")
        [ancien admis recent] (mapv #(commit! depot %) [30 10 2])]
    (testing "Un specy en retard est signalé, avec le commit admis"
      (is (str/includes? (retard depot ancien) admis)))
    (testing "Rien à signaler avant 7 jours"
      (is (nil? (retard depot admis)))
      (is (nil? (retard depot recent))))
    (testing "Un dépôt qui ne répond pas est signalé, jamais une erreur"
      (is (str/includes? (retard (fs/path depot "absent") ancien) "n'a pas pu être vérifié")))))

(deftest a-corriger
  (testing "REQ-MAJ-004 critique ou haute, sans gravité comprise, et non écartée"
    (let [faille (fn [id gravite]
                   {:id id
                    :dep "x 1"
                    :advisory (if gravite {"database_specific" {"severity" gravite}} {})})]
      (is (= ["A" "B" "D"]
             (map :id
                  (sut/a-corriger [(faille "A" "CRITICAL")
                                   (faille "B" "high")
                                   (faille "C" "MODERATE")
                                   (faille "D" nil)
                                   (faille "E" "HIGH")]
                                  {"E" "Ne s'applique pas"})))))))

(deftest corrige?
  (testing "REQ-MAJ-003 moins de failles graves, et aucune nouvelle"
    (let [failles-de (fn [ids]
                       (map (fn [id]
                              {:id id
                               :advisory {}})
                            ids))]
      (is (sut/corrige? failles-de ["A" "B"] ["B"]))
      (is (not (sut/corrige? failles-de ["A" "B"] ["A" "B"])))
      (is (not (sut/corrige? failles-de ["A" "B"] ["C"])))
      (is (not (sut/corrige? failles-de [] []))))))
