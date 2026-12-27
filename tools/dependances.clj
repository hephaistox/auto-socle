(ns dependances
  "Contrôle des dépendances du socle.

  auto-build les met à jour et en cherche les failles, celles de specy et des étapes tierces comprises : `bb deps` et
  `bb vulns` lancent ses fonctions. Il ne reste ici que ce qui est propre au socle : chaque branche vise `main`, et un
  specy en retard est signalé."
  (:require
   [auto-build.echo                :refer [level1-header]]
   [auto-build.tasks.maintenance   :as maintenance]
   [auto-build.tasks.tool-versions :as tool-versions]
   [clojure.string                 :as str]))

(def versions "Les versions fixées des outils de la chaîne." ".github/tool-versions.env")

(defn retard-specy
  "L'avertissement à afficher quand le specy fixé dans `texte`, les versions des outils, est en retard sur le commit à
  adopter, que donne `(dernier :specy commit)` ; `nil` sinon. Un specy en retard, ou un dépôt qui ne répond pas, n'est
  jamais une erreur."
  [texte dernier]
  (let [actuel (some #(when (= :specy (:tool %)) (:version %)) (tool-versions/occurrences texte))
        admis (dernier :specy actuel)]
    (cond
      (nil? admis) "Le retard de specy n'a pas pu être vérifié"
      (not= actuel admis)
      (str "specy est en retard, " admis " est disponible : `bb deps` le met à jour"))))

(defn- avertir
  "Affiche `message` sans échouer, en évidence dans la chaîne."
  [message]
  (println (str (if (maintenance/in-ci?) "::warning::" "Avertissement : ")
                (str/replace message "\n" " "))))

(defn controler
  "auto-build n'est pas pris en local, et il ne lui manque ni un commit arrivé sur son `main` depuis plus de 7 jours, ni
  un commit imposé : sort en erreur vers `main`, le signale sans échouer vers une autre branche (REQ-MAJ-009,
  REQ-MAJ-011). Un retard plus court est toujours signalé sans échouer. La branche visée est le premier des `args`, sinon celle
  que donne auto-build. Un specy en retard est toujours signalé sans échouer."
  [args]
  (some-> (retard-specy (slurp versions) (tool-versions/latest-fetcher))
          avertir)
  (let [echecs (doall (keep #(% level1-header ".")
                            [maintenance/check-pins maintenance/check-local-deps]))
        cible (or (first args) (maintenance/target-branch "."))]
    (when (seq echecs)
      (if (= maintenance/enforced-branch cible)
        (System/exit 1)
        (println "Signalé sans échouer : la branche visée est" cible)))))
