(ns verifier
  "Contrôles du socle que `specy validate` ne fait pas : ce qui relie un fichier à l'autre.

  Chaque contrôle est une fonction pure de `fichiers`, `{nom texte}`, qui rend les erreurs trouvées, en texte. Les
  formes lues (définition d'un identifiant, ligne `// Inclut : …`) sont celles que lit auto-build dans chaque projet."
  (:require
   [babashka.fs      :as fs]
   [babashka.process :as process]
   [clojure.set      :as set]
   [clojure.string   :as str]))

(def aucun-inclus
  "La première ligne d'un fichier qui n'en inclut aucun."
  "// Inclut : aucun autre fichier")

;; ********************************************************************************
;; *** Lecture
;; ********************************************************************************

(defn- sysreq? [nom] (str/ends-with? nom ".sysreq"))

(defn- exigences-par-fichier [fichiers] (into (sorted-map) (filter (comp sysreq? key)) fichiers))

(defn definitions
  "Les identifiants que `texte` définit, dans l'ordre, répétitions comprises."
  [texte]
  (map second
       (re-seq #"(?m)^[ \t]*(?:[a-z-]+[ \t]+)?([A-Z]+-\d+(?:-\d+)?|REQ-[A-Z]+-\d+)[ \t]+\"" texte)))

(defn- numeros
  "Les numéros de la liste `premier` puis `suite` (« , 005 et 007 à 009 »), intervalles développés."
  [premier suite]
  (reduce (fn [acc [_ lien n]]
            (let [n (parse-long n)]
              (if (= "à" lien) (into acc (range (inc (peek acc)) (inc n))) (conj acc n))))
          [(parse-long premier)]
          (re-seq #"(,|et|à)[\s/]+(\d{3})" suite)))

(def ^:private liste "REQ-([A-Z]+)-(\\d{3})((?:(?:,|\\s+et|\\s+à)[\\s/]+\\d{3}\\b)*)")

(defn- identifiants
  [[_ domaine premier suite]]
  (map #(format "REQ-%s-%03d" domaine %) (numeros premier suite)))

(defn exigences-citees
  "Les exigences que `texte` nomme, listes abrégées comprises (« REQ-SEC-006 à 008, 015 »)."
  [texte]
  (into (sorted-set) (mapcat identifiants) (re-seq (re-pattern liste) texte)))

(defn- lignes-reservees
  "Les lignes d'identifiants réservés ou retirés, sans ce que ceux-ci sont devenus."
  [texte]
  (re-seq
   #"(?m)^// Identifiants? (?:réservés?|retirés?), à ne pas (?:attribuer|réutiliser) : (?:(?!, devenue?s? ).)*"
   texte))

(defn reservees
  "Les identifiants que `texte` réserve ou retire, à ne pas attribuer."
  [texte]
  (into (sorted-set) (mapcat exigences-citees) (lignes-reservees texte)))

(defn inclus
  "Les fichiers que `texte` inclut directement, d'après sa première ligne ; `nil` si elle ne le dit pas."
  [texte]
  (let [ligne (first (str/split-lines texte))]
    (cond
      (= aucun-inclus ligne) #{}
      (re-matches #"// Inclut : socle_[a-z0-9_]+\.sysreq(, socle_[a-z0-9_]+\.sysreq)*" (str ligne))
      (into (sorted-set) (re-seq #"socle_[a-z0-9_]+\.sysreq" ligne)))))

(defn fermeture
  "Tous les fichiers qu'adopter `nom` applique aussi, sans `nom` sauf s'il s'inclut par un cycle."
  [fichiers nom]
  (loop [vus (sorted-set)
         a-voir (inclus (get fichiers nom ""))]
    (if-let [f (first a-voir)]
      (recur (conj vus f)
             (set/difference (set/union (set (rest a-voir)) (inclus (get fichiers f "")))
                             (conj vus f)))
      vus)))

(defn- definie-dans
  "Le fichier `.sysreq` qui définit chaque exigence."
  [fichiers]
  (into {} (for [[nom texte] (exigences-par-fichier fichiers) id (definitions texte)] [id nom])))

;; ********************************************************************************
;; *** Contrôles
;; ********************************************************************************

(defn identifiants-uniques
  "Un identifiant n'est défini qu'une fois dans tout le socle, et jamais s'il est réservé."
  [fichiers]
  (let [par-id (reduce (fn [acc [id nom]] (update acc id (fnil conj []) nom))
                       (sorted-map)
                       (for [[nom texte] fichiers
                             :when (not (str/ends-with? nom ".md"))
                             id (definitions texte)]
                         [id nom]))
        reserves (into #{} (mapcat reservees) (vals fichiers))]
    (concat (for [[id noms] par-id
                  :when (next noms)]
              (str id " est défini plusieurs fois : " (str/join ", " noms)))
            (for [[id noms] par-id
                  :when (reserves id)]
              (str (first noms) " : " id " est réservé ou retiré, à ne pas attribuer")))))

(defn inclusions
  "Chaque `.sysreq` dit en première ligne ceux qu'il inclut, qui existent, sans cycle."
  [fichiers]
  (mapcat (fn [[nom texte]]
            (if-let [directs (inclus texte)]
              (concat (for [f directs
                            :when (not (contains? fichiers f))]
                        (str nom " : inclut " f ", qui n'existe pas"))
                      (when (contains? (fermeture fichiers nom) nom)
                        [(str nom " : s'inclut lui-même, par un cycle d'inclusions")]))
              [(str nom " : la première ligne n'est pas de la forme « // Inclut : … »")]))
   (exigences-par-fichier fichiers)))

(defn references
  "Chaque exigence, critère, story, fonctionnalité et fichier nommés existent."
  [fichiers]
  (let [definis (into #{} (mapcat definitions) (vals fichiers))]
    (for [[nom texte] (sort fichiers)
          :let [texte (reduce #(str/replace %1 %2 "") texte (lignes-reservees texte))]
          id (concat (exigences-citees texte)
                     (sort (set (re-seq #"\b(?:AC|US|FEAT)-\d+(?:-\d+)?\b" texte)))
                     (sort (set (re-seq #"\bsocle_[a-z0-9_]+\.sysreq\b" texte))))
          :when (not (or (definis id) (contains? fichiers id)))]
      (str nom " : " id " n'existe pas"))))

(defn fichiers-des-references
  "« REQ-… de socle_x.sysreq » nomme le fichier qui définit l'exigence."
  [fichiers]
  (let [ou (definie-dans fichiers)
        re (re-pattern (str liste "\\s+(?://\\s*)?de\\s+(?://\\s*)?(socle_[a-z0-9_]+\\.sysreq)"))]
    (for [[nom texte] (sort fichiers)
          correspondance (re-seq re texte)
          :let [annonce (peek correspondance)]
          id (identifiants correspondance)
          :let [reel (ou id)]
          :when (and reel (not= reel annonce))]
      (str nom " : " id " est dans " reel ", pas dans " annonce))))

(defn dependances
  "Les `depends-on` vers une exigence qui ne s'applique pas avec celle qui la nomme : ni dans son fichier, ni dans un
  fichier inclus. Signalé sans faire échouer : le socle ne l'interdit pas."
  [fichiers]
  (let [ou (definie-dans fichiers)]
    (for [[nom texte] (exigences-par-fichier fichiers)
          :let [portee (conj (fermeture fichiers nom) nom)]
          [_ cibles] (re-seq #"(?m)^\s*depends-on\s+(REQ-[A-Z]+-\d+(?:,\s*REQ-[A-Z]+-\d+)*)" texte)
          id (re-seq #"REQ-[A-Z]+-\d+" cibles)
          :let [reel (ou id)]
          :when (and reel (not (portee reel)))]
      (str nom " : depends-on " id ", défini dans " reel ", que ce fichier n'inclut pas"))))

(defn sources
  "Chaque « Constraint: … » et « Risk: … » d'une source est le titre d'une contrainte ou d'un risque du PRD."
  [fichiers]
  (let [titres (fn [mot]
                 (into #{}
                       (map second)
                       (re-seq (re-pattern (str "(?m)^\\s*" mot "\\s+\"([^\"]+)\""))
                               (get fichiers "organisation.prd" ""))))
        connus {"Constraint" (titres "constraint")
                "Risk" (titres "risk")}]
    (for [[nom texte] (exigences-par-fichier fichiers)
          [_ source] (re-seq #"(?m)^\s*source\s+\"([^\"]*)\"" texte)
          partie (str/split source #"\s*;\s*")
          :let [[_ genre titre] (re-matches #"(?s)(Constraint|Risk): (.*)" partie)]
          :when (and genre (not (contains? (connus genre) (str/replace titre #"\s+" " "))))]
      (str nom " : la source « " partie " » n'est pas dans organisation.prd"))))

(defn readme
  "Les deux tableaux du README listent chaque `.sysreq` ; « Applique aussi » suit les lignes « // Inclut : … »."
  [fichiers]
  (let [texte (get fichiers "README.md" "")
        lignes (for [ligne (str/split-lines texte)
                     :when (str/starts-with? ligne "|")]
                 (mapv str/trim (rest (str/split ligne #"\|"))))
        noms #(re-seq #"socle_[a-z0-9_]+\.sysreq" (str %))
        niveaux (into #{} (mapcat (comp noms second)) (filter #(= 3 (count %)) lignes))
        applique (into {}
                       (for [[fichier aussi :as cellules] lignes
                             :when (and (= 2 (count cellules)) (seq (noms fichier)))]
                         [(first (noms fichier)) (set (noms aussi))]))]
    (mapcat (fn [nom]
              (concat (when-not (niveaux nom)
                        [(str "README.md : " nom " manque au tableau des niveaux")])
                      (if-let [annonces (applique nom)]
                        (let [reels (fermeture fichiers nom)]
                          (when (not= annonces reels)
                            [(str "README.md : adopter "
                                  nom
                                  " applique "
                                  (if (seq reels) (str/join ", " reels) "ce seul fichier")
                                  ", le tableau dit autre chose")]))
                        [(str "README.md : " nom " manque au tableau « Applique aussi »")])))
     (keys (exigences-par-fichier fichiers)))))

(defn erreurs
  "Toutes les erreurs de `fichiers`."
  [fichiers]
  (mapcat #(% fichiers)
   [identifiants-uniques inclusions references fichiers-des-references sources readme]))

;; ********************************************************************************
;; *** Commande
;; ********************************************************************************

(defn lire
  "Les modèles et le README de `dossier`."
  [dossier]
  (into (sorted-map)
        (map (fn [f] [(str (fs/file-name f)) (slurp (str f))]))
        (concat (fs/glob dossier "*.{prd,sysreq,domain,arch,synth}")
                [(fs/path dossier "README.md")])))

(defn- refuses-par-specy
  "Ceux des `noms` de `dossier` que specy refuse. Ils sont lus en parallèle, car specy met plus de temps à démarrer qu'à
  lire un fichier, et ce qu'il en dit est affiché fichier par fichier, dans l'ordre."
  [dossier noms]
  (->> noms
       (pmap (fn [nom]
               (assoc (process/shell {:continue true
                                      :dir dossier
                                      :err :out
                                      :out :string}
                                     "specy"
                                     "validate"
                                     nom)
                      :nom
                      nom)))
       (keep (fn [{:keys [exit nom out]}] (print out) (flush) (when-not (zero? exit) nom)))
       doall))

(defn lancer
  "Contrôle le socle de `dossier` ; sort en erreur si un contrôle échoue."
  [dossier]
  (let [fichiers (lire dossier)
        refuses (refuses-par-specy dossier (remove #{"README.md"} (keys fichiers)))
        trouvees (erreurs fichiers)
        signalees (dependances fichiers)
        prefixe (if (= "true" (System/getenv "GITHUB_ACTIONS")) "::warning::" "À revoir - ")]
    (run! println trouvees)
    (run! #(println (str prefixe %)) signalees)
    (println (count refuses)
             "fichier(s) refusé(s) par specy,"
             (count trouvees)
             "erreur(s) entre fichiers,"
             (count signalees)
             "point(s) à revoir")
    (when (or (seq refuses) (seq trouvees)) (System/exit 1))))
