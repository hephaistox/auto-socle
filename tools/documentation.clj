(ns documentation
  "La documentation publiée du socle : le code de `tools/`, lu par codox, et les modèles, convertis en Markdown par specy.

  Chaque modèle est livré deux fois : en page de la documentation, et en fichier Markdown à côté d'elle. auto-build
  convertit ; ici, le Markdown est complété pour être lu sans connaître Specy : titres clairs, un champ par ligne, une
  ancre par identifiant, et un lien de chaque identifiant cité vers sa définition."
  (:require
   [auto-build.tasks.docs :as docs]
   [babashka.fs           :as fs]
   [babashka.process      :as process]
   [clojure.string        :as str]))

(def dossier "Le dossier publié, que git ignore." "target/site")

(def identifiant "Une exigence, une fonctionnalité, une story…" #"\b[A-Z]+(?:-[A-Z]+)?-\d+\b")

;; ********************************************************************************
;; *** Ordre et titres
;; ********************************************************************************

(def autres-titres
  "Les modèles qui accompagnent les exigences, avec leur titre."
  {"organisation.prd" "Pourquoi : politiques de l'organisation"
   "compte.domain" "Modèle de domaine des comptes"})

(defn niveaux
  "Les fichiers d'exigences dans l'ordre du premier tableau du README, chacun avec le niveau qu'il lui donne :
  `[[fichier niveau]]`."
  [readme]
  (for [[_ niveau fichier]
        (re-seq #"(?m)^\| *([^|`]+?) *\| *`(socle_[a-z_]+\.sysreq)` *\|[^|\n]+\|$" readme)]
    [fichier niveau]))

(defn titres
  "Le titre de chaque modèle, dans l'ordre de lecture : `[[fichier titre]]`."
  [readme]
  (concat (for [[fichier niveau] (niveaux readme)] [fichier (str "Exigences : " niveau)])
          autres-titres))

;; ********************************************************************************
;; *** Markdown
;; ********************************************************************************

(defn- hors-code
  "Applique `f` à chaque ligne de `md` hors des blocs de code."
  [f md]
  (->> (str/split-lines md)
       (reduce (fn [[lignes code?] ligne]
                 (let [borne? (str/starts-with? ligne "```")]
                   [(conj lignes (if (or code? borne?) ligne (f ligne)))
                    (if borne? (not code?) code?)]))
               [[] false])
       first
       (str/join "\n")))

(defn identifiants
  "Les identifiants que définissent les titres de `md`, publié comme `page` : `{identifiant page}`."
  [page md]
  (into {}
        (for [ligne (str/split-lines md)
              :when (re-find #"^#+ " ligne)
              :let [id (re-find identifiant ligne)]
              :when id]
          [id page])))

(defn- hors-code-en-ligne
  "Applique `f` à `ligne`, sauf entre accents graves."
  [f ligne]
  (str/replace ligne #"`[^`]*`|[^`]+" #(if (str/starts-with? % "`") % (f %))))

(defn- titre-clair
  "Un bloc d'exigences sous son seul nom, sans les mots-clés de Specy."
  [titre]
  (str/replace titre #"^requirements \"(.*)\" scoped-to \w+$" "$1"))

(defn sommaire
  "La liste des exigences que `md` définit, chacune menant à la sienne, sous le nom de son bloc ; vide pour un autre
  modèle."
  [md]
  (str/join (for [[_ bloc id titre] (re-seq #"(?m)^#+ (?:(requirements .*)|(REQ-[A-Z]+-\d+) (.*))$"
                                            md)]
              (if bloc
                (str "- " (titre-clair bloc) "\n")
                (str "    - [" id "](#" id ") " (str/replace titre "<" "&lt;") "\n")))))

(defn- completer-ligne
  [ids ligne]
  (let [texte #(str/replace % "<" "&lt;")]
    (if-let [[_ dieses titre] (re-matches #"(#+) (.*)" ligne)]
      ;; L'ancre précède le titre : l'adresse d'une exigence ne dépend pas de son texte
      (str (when-let [id (re-find identifiant titre)] (str "<a id=\"" id "\"></a>\n\n"))
           dieses
           "# "
           (texte (titre-clair titre)))
      (cond-> (hors-code-en-ligne (fn [s]
                                    (str/replace (texte s)
                                                 identifiant
                                                 (fn [id]
                                                   (if-let [page (ids id)]
                                                     (str "[" id "](" page "#" id ")")
                                                     id))))
                                  ligne)
        ;; Deux espaces : le champ suivant va à la ligne
        (re-find #"^\*\*[^*]+:\*\*" ligne) (str "  ")))))

(defn completer
  "Le Markdown `md` d'un modèle, sous le titre `titre`, avec ses liens vers les définitions `ids`."
  [ids titre fichier md]
  (str "# "
       titre
       "\n\nModèle `"
       fichier
       "`, à lire aussi [en Markdown]("
       (docs/specy-page-name fichier)
       ").\n\n"
       (sommaire md)
       "\n"
       (hors-code #(completer-ligne ids %) md)
       "\n"))

(defn accueil
  "Le README en page de la documentation : les modèles et le code y sont à côté, les fichiers du dépôt sur GitHub."
  [titres readme]
  (reduce (fn [texte [fichier _]]
            (str/replace texte
                         (str "`" fichier "`")
                         (str "[`" fichier "`](" (str/replace fichier "." "-") ".html)")))
          (str/replace readme #"^# .*" "# Présentation")
          titres))

;; ********************************************************************************
;; *** Tâche
;; ********************************************************************************

(defn- convertir
  "Convertit les modèles en Markdown dans `tmp`, en parallèle : specy met plus de temps à démarrer qu'à convertir. Sort
  en erreur si l'un d'eux ne se convertit pas. Rend `{fichier markdown}`."
  [tmp modeles]
  (let [convertis
        (doall (pmap
                (fn [modele]
                  (let [md (str (fs/path tmp (docs/specy-page-name modele)))
                        {:keys [exit]}
                        (apply process/shell {:continue true} (docs/specy-md-cmd modele md))]
                    [modele
                     (when (zero? exit)
                       ;; auto-build commence chaque page par son propre titre
                       (str/replace-first (docs/specy-page "" modele (slurp md)) #"^# .*\n+" ""))]))
                modeles))]
    (when-let [refuses (seq (keep (fn [[modele md]] (when-not md modele)) convertis))]
      (println "Modèles que specy ne convertit pas :" (str/join ", " refuses))
      (System/exit 1))
    (into {} convertis)))

(defn- codox
  "Lance codox sur les outils et les pages `pages`, avec les bibliothèques de babashka que ces outils utilisent."
  [pages]
  (let [{:keys [out]} (process/shell {:out :string} "bb print-deps --format deps")]
    (process/shell "clojure"
                   "-Sdeps"
                   (str/trim out) ; comme dans la chaîne, qui garde ce classpath en cache
                   "-X:codox"
                   ":output-path" (pr-str dossier)
                   ":doc-files" (pr-str (mapv str pages)))))

(defn publier
  "Écrit la documentation dans `target/site`, vidé d'abord ; la chaîne la met en ligne."
  []
  (let [readme (slurp "README.md")
        titres (titres readme)
        presents (map fs/file-name (fs/glob "." "*.{prd,sysreq,domain,arch}"))
        oublies (remove (set (map first titres)) presents)
        tmp (str (fs/create-temp-dir))
        textes (convertir tmp (map first titres))
        ids (into {}
                  (map (fn [[fichier md]]
                         (identifiants (str (str/replace fichier "." "-") ".html") md)))
                  textes)
        pages (into [["presentation.md" (accueil titres readme)]]
                    (for [[fichier titre] titres]
                      [(docs/specy-page-name fichier)
                       (completer ids titre fichier (textes fichier))]))]
    (when (seq oublies)
      (println "Modèles sans titre dans la documentation :" (str/join ", " oublies))
      (System/exit 1))
    (fs/delete-tree dossier)
    (doseq [[nom texte] pages] (spit (fs/file tmp nom) texte))
    (codox (map #(fs/path tmp (first %)) pages))
    (doseq [[nom _] pages] (fs/copy (fs/path tmp nom) dossier))
    (println (count textes) "modèles et le code de tools/ écrits dans" dossier)))
