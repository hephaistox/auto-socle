(ns registre
  "Le registre de conformité du socle à lui-même, `specs/socle.edn`.

  Dans un projet, auto-build compare le registre au `main` du socle. Ici, il le compare au socle de ce dépôt : une
  exigence modifiée se voit dès sa branche, pas après sa fusion."
  (:require
   [auto-build.echo                 :refer [level1-header]]
   [auto-build.tasks.socle-registry :as socle-registry])
  (:import (java.time LocalDate)))

(defn controler
  "Contrôle le registre par rapport au dernier commit ; sort en erreur s'il est mal formé."
  []
  (System/exit (or (socle-registry/check level1-header "." ".") 0)))

(defn a-classer
  "Affiche les exigences à classer de la copie de travail, avec leur texte et l'entrée à écrire. Avec des options, comme
  `--opinions <fichier>` qui inscrit les avis d'une relecture, c'est la tâche d'auto-build."
  []
  (when (seq *command-line-args*)
    (System/exit (or (socle-registry/pending level1-header "." {:name "socle"}) 0)))
  (let [{:keys [adopte]
         :as registre}
        (socle-registry/read-registry ".")
        {:keys [files]} (socle-registry/applicable-files "." adopte)]
    (println (or (socle-registry/pending-markdown "."
                                                  (str (LocalDate/now))
                                                  (socle-registry/review
                                                   (socle-registry/socle-requirements "." files)
                                                   registre
                                                   (socle-registry/project-requirements ".")))
                 "Toutes les exigences du socle sont classées."))))
