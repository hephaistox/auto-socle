(ns chaine-test
  "Ce que la chaîne d'intégration télécharge et exécute, lu dans ses fichiers."
  (:require
   [auto-build.tasks.steps :as steps]
   [babashka.fs            :as fs]
   [clj-yaml.core          :as yaml]
   [clojure.edn            :as edn]
   [clojure.test           :refer [deftest is testing]]))

(defn- etapes
  "Les étapes des workflows et des actions du dépôt, `[fichier étape]` chacune."
  []
  (for [fichier (concat (fs/glob "." ".github/workflows/*.yml")
                        (fs/glob "." ".github/actions/*/action.yml"))
        :let [{:keys [jobs runs]} (yaml/parse-string (slurp (str fichier)))]
        etape (mapcat :steps (conj (vals jobs) runs))]
    [(str fichier) etape]))

(def commit "Un commit écrit en entier." #"[0-9a-f]{40}")

(deftest versions-fixees
  (testing "REQ-CHD-012 chaque étape tierce est fixée par son commit, et sa version est lisible"
    (let [tierces (steps/project-steps ".")]
      (is (seq tierces))
      (doseq [{:keys [uses version]} tierces]
        (is (re-find #"@[0-9a-f]{40}$" uses))
        (is (some? version) uses))))
  (testing "REQ-CHD-012 la chaîne n'exécute le code d'un autre dépôt qu'à un commit fixé"
    (doseq [[fichier {:keys [with]}] (etapes)
            :when (:repository with)]
      (is (re-matches commit (str (:ref with))) fichier))))

(deftest miroir-de-maven-central
  (testing
    "REQ-CHD-011 un miroir d'abord, Maven Central en secours, pour babashka comme pour Clojure"
    (let [depots #(:mvn/repos (edn/read-string (slurp %)))]
      (is (= (depots "bb.edn") (depots "deps.edn")))
      (is (not= "https://repo1.maven.org/maven2/" (get-in (depots "bb.edn") ["central" :url])))
      (is (= "https://repo1.maven.org/maven2/"
             (get-in (depots "bb.edn") ["maven-central" :url]))))))

(deftest ressources-listees
  (testing "REQ-EXP-015 la chaîne refuse un média absent de la liste des provenances et licences"
    (let [{:syms [gha resources]} (:tasks (edn/read-string (slurp "bb.edn")))]
      (is (some #{"bb resources"} (flatten (:task gha))))
      (is (some #{{:lists ["README.md"]}} (tree-seq coll? seq (:task resources)))))))
