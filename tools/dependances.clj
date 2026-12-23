(ns dependances
  "Mise à jour et contrôle des dépendances du socle : auto-build, les outils de sa chaîne et specy.

  Les étapes tierces des workflows sont tenues à jour par Dependabot. Le socle ne livre aucune dépendance : toutes sont
  des outils, dont une faille est signalée sans faire échouer (REQ-MAJ-004)."
  (:require
   [auto-build.echo                :refer [level1-header]]
   [auto-build.tasks.cooldown      :as cooldown]
   [auto-build.tasks.maintenance   :as maintenance]
   [auto-build.tasks.tool-versions :as tool-versions]
   [auto-build.tasks.vulns         :as vulns]
   [babashka.fs                    :as fs]
   [babashka.process               :as process]
   [cheshire.core                  :as json]
   [clojure.edn                    :as edn]
   [clojure.set                    :as set]
   [clojure.string                 :as str])
  (:import (java.time Duration Instant)))

(def versions "Les versions fixées des outils de la chaîne." ".github/tool-versions.env")

(def specy-url "Le dépôt de specy." "https://github.com/specy-ai/specy.git")

(def specy-npm "Le paquet npm de specy, dans son dépôt." "metamodels/src/langium/specy-domain")

;; ********************************************************************************
;; *** Specy
;; ********************************************************************************

(defn- git
  "La sortie de git dans `dossier` ; une erreur si la commande échoue."
  [dossier & args]
  (str/trim (:out (apply process/shell
                         {:dir (str dossier)
                          :out :string}
                         "git"
                         args))))

(defn- avec-specy
  "Appelle `f` sur une copie du dépôt specy de `url`, historique seul, supprimée ensuite."
  [url f]
  (let [tmp (fs/create-temp-dir)
        copie (fs/path tmp "specy")]
    (try (git tmp "clone" "--quiet" "--filter=blob:none" "--no-checkout" url (str copie))
         (f copie)
         (finally (fs/delete-tree tmp)))))

(defn- ref-specy [texte] (second (re-find #"(?m)^SPECY_REF=([0-9a-f]{40})$" texte)))

;; ********************************************************************************
;; *** Failles
;; ********************************************************************************

(defn- dependances-maven
  "Les dépendances Maven et git de l'outillage bb et des alias de `deps.edn`, transitives comprises."
  []
  (let [tmp (fs/create-temp-dir)
        {:keys [aliases]
         :as deps-edn}
        (edn/read-string (slurp "deps.edn"))]
    (try (spit (str (fs/path tmp "deps.edn"))
               (-> (edn/read-string (:out (process/shell {:out :string}
                                                         "bb print-deps --format deps")))
                   (merge (select-keys deps-edn [:mvn/repos]))
                   (update :deps merge (into {} (mapcat (juxt :deps :extra-deps)) (vals aliases)))))
         (vulns/listed-deps (:out (process/shell {:dir (str tmp)
                                                  :out :string}
                                                 "bb clojure -X:deps list :format :edn")))
         (finally (fs/delete-tree tmp)))))

(defn- outils-de-la-chaine
  "Les outils de `versions` : `:covered`, à chercher dans OSV.dev, et `:not-covered`, ceux qu'il ne suit pas."
  []
  (vulns/chain-tools (tool-versions/occurrences (slurp versions))))

(defn- failles-osv
  "Les failles des dépendances Maven et git, et des `outils` de la chaîne."
  [outils]
  (for [[[nom version] ids] (vulns/osv-ids (sort (into (dependances-maven) outils)))
        id ids]
    {:dep (str nom " " version)
     :id id
     :advisory (vulns/advisory id)}))

(defn- failles-specy
  "Les failles des paquets npm de specy, au commit `ref`."
  [ref]
  (let [tmp (fs/create-temp-dir)]
    (try (avec-specy specy-url
                     (fn [copie]
                       (doseq [f ["package.json" "package-lock.json"]]
                         (spit (str (fs/path tmp f))
                               (git copie "show" (str ref ":" specy-npm "/" f))))))
         (or (vulns/npm-found (json/parse-string (:out (process/shell
                                                        {:dir (str tmp)
                                                         :out :string
                                                         :continue true}
                                                        "npm audit --json --package-lock-only"))))
             (throw (ex-info "npm audit n'a pas répondu" {})))
         (finally (fs/delete-tree tmp)))))

(defn a-corriger
  "Parmi les failles `trouvees`, celles de gravité critique ou haute que `ecartees`, `{id raison}`, n'écarte pas."
  [trouvees ecartees]
  (filter (fn [{:keys [id advisory]}]
            (and (vulns/blocking? advisory) (not (contains? ecartees id))))
          trouvees))

(defn failles
  "Signale les failles critiques ou hautes des dépendances et des outils de la chaîne, et nomme les outils qu'OSV.dev ne
  suit pas (REQ-MAJ-004). Dans GitHub Actions, la sortie `trouvees` dit s'il y en a :
  la chaîne lance alors la mise à jour (REQ-MAJ-003)."
  []
  (let [ecartees
        (if (fs/exists? "vulns-ignore.edn") (edn/read-string (slurp "vulns-ignore.edn")) {})
        {:keys [covered not-covered]} (outils-de-la-chaine)
        osv (future (doall (failles-osv covered)))
        npm (failles-specy (ref-specy (slurp versions)))
        graves (a-corriger (concat @osv npm) ecartees)
        prefixe (if (= "true" (System/getenv "GITHUB_ACTIONS")) "::warning::" "Faille - ")]
    (doseq [{:keys [dep id advisory]} graves]
      (println
       (str prefixe
            (str/join " " [id (vulns/severity advisory) "dans" dep ":" (get advisory "summary")]))))
    (when (seq not-covered)
      (println "Non suivis par OSV.dev, protégés par leurs seules mises à jour :"
               (str/join ", " (map #(str/join " " %) not-covered))))
    (println (count graves) "faille(s) critique(s) ou haute(s) dans les outils")
    (when-let [sortie (System/getenv "GITHUB_OUTPUT")]
      (spit sortie (str "trouvees=" (boolean (seq graves)) "\n") :append true))
    (shutdown-agents)))

;; ********************************************************************************
;; *** Mise à jour
;; ********************************************************************************

(defn commit-a-adopter
  "Le dernier commit de la branche principale de `copie` antérieur à `limite`, s'il vient après `actuel` ; `nil` sinon."
  [copie actuel limite]
  (let [candidat (git copie
                      "log" "-1"
                      "--first-parent" (str "--before=" limite)
                      "--format=%H" "origin/HEAD")]
    (when (and (seq candidat)
               (not= actuel candidat)
               (zero? (:exit (process/shell {:dir (str copie)
                                             :continue true}
                                            "git"
                                            "merge-base"
                                            "--is-ancestor"
                                            actuel
                                            candidat))))
      candidat)))

(defn corrige?
  "Le commit de specy `nouveau` a-t-il moins de failles critiques ou hautes que `actuel`, et aucune nouvelle ?
  `failles-de` donne celles d'un commit."
  [failles-de actuel nouveau]
  (let [ids #(into #{} (map :id) (a-corriger (failles-de %) {}))
        avant (ids actuel)
        apres (ids nouveau)]
    (and (not= avant apres) (set/subset? apres avant))))

(defn- commits-specy
  "Les commits de specy à adopter après `actuel`, dans le dépôt `url` : le tout dernier, puis celui d'au moins 7 jours ;
  `nil` s'il n'y en a pas."
  [url actuel]
  (let [maintenant (Instant/now)]
    (avec-specy url
                (fn [copie]
                  (mapv #(commit-a-adopter copie actuel %)
                        [maintenant (.minus maintenant (Duration/ofDays cooldown/days))])))))

(defn maj-specy
  "Passe `SPECY_REF`, dans `fichier`, au dernier commit de specy arrivé depuis au moins 7 jours, ou au tout dernier si
  `sans-attendre?`, appelé avec le commit actuel et celui-ci, l'accepte (REQ-MAJ-007)."
  [fichier url sans-attendre?]
  (let [texte (slurp fichier)
        actuel (ref-specy texte)
        [dernier admis] (commits-specy url actuel)
        nouveau (if (and dernier (sans-attendre? actuel dernier)) dernier admis)]
    (if nouveau
      (do (spit fichier (str/replace texte actuel nouveau))
          (println "specy passe à" nouveau "au lieu de" actuel))
      (println "specy reste à" actuel))))

(defn mettre-a-jour
  "Met à jour auto-build, les bibliothèques de `deps.edn`, les outils de la chaîne et specy. Avec `--security`, le tout dernier commit de specy n'attend
  pas les 7 jours s'il corrige une faille ; les autres outils attendent : une faille de l'un ne dispense pas les autres."
  [args]
  (when-let [echec (maintenance/update-pins level1-header ".")] (System/exit echec))
  (when-let [echec (maintenance/upgrade-clojure-deps level1-header "." false)] (System/exit echec))
  (tool-versions/update-tool-versions level1-header ".")
  (maj-specy versions
             specy-url
             (if (some #{"--security"} args) (partial corrige? failles-specy) (constantly false))))

;; ********************************************************************************
;; *** Contrôle
;; ********************************************************************************

(defn retard-specy
  "L'avertissement à afficher quand le specy fixé dans `fichier` est en retard sur le dernier commit admis de `url`,
  sinon `nil`. Un specy en retard, ou un dépôt qui ne répond pas, n'est jamais une erreur."
  [fichier url]
  (try (let [[_ admis] (commits-specy url (ref-specy (slurp fichier)))]
         (when admis
           (str "specy est en retard, " admis " est disponible : `bb deps` le met à jour")))
       (catch Exception e
         (str/trim (str "Le retard de specy n'a pas pu être vérifié. " (ex-message e))))))

(defn- avertir
  "Affiche `message` sans échouer, en évidence dans la chaîne."
  [message]
  (println (str (if (System/getenv "GITHUB_ACTIONS") "::warning::" "Avertissement : ")
                (str/replace message "\n" " "))))

(defn controler
  "auto-build est épinglé sur le dernier commit de son `main`, et pas pris en local : sort en erreur vers `main`, le
  signale sans échouer vers une autre branche (REQ-MAJ-009). La branche visée est le premier des `args`, sinon celle
  que donne auto-build. Un specy en retard est toujours signalé sans échouer."
  [args]
  (some-> (retard-specy versions specy-url)
          avertir)
  (let [echecs (doall (keep #(% level1-header ".")
                            [maintenance/check-pins maintenance/check-local-deps]))
        cible (or (first args) (maintenance/target-branch "."))]
    (when (seq echecs)
      (if (= maintenance/enforced-branch cible)
        (System/exit 1)
        (println "Signalé sans échouer : la branche visée est" cible)))))
