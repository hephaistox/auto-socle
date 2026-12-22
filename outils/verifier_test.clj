(ns verifier-test
  "Chaque contrôle accepte un petit socle correct, et voit l'erreur qu'on y met."
  (:require
   [clojure.string                :as str]
   [clojure.test                  :as    t
                                  :refer [deftest is testing]]
   [clojure.test.check            :as tc]
   [clojure.test.check.generators :as gen]
   [clojure.test.check.properties :as prop]
   [verifier                      :as sut]))

(defn- exigence
  [id & lignes]
  (str "  " id " \"Titre\" : ubiquitous\n" (str/join (map #(str "    " % "\n") lignes))))

(def correct
  {"organisation.prd"
   "  constraint \"Sécurité\" {\n  risk \"Lien perdu\" {\n  feature FEAT-901 \"F\" {\n  US-901 \"S\" {\n  AC-901-01 \"C\"\n"
   "socle_a.sysreq" (str
                     "// Inclut : aucun autre fichier\n"
                     "// Identifiants réservés, à ne pas attribuer : REQ-AAA-004 à 006.\n"
                     (exigence "REQ-AAA-001" "source \"Constraint: Sécurité ; AC-901-01\"")
                     (exigence "REQ-AAA-002" "depends-on REQ-AAA-001" "source \"Risk: Lien perdu\"")
                     (exigence "REQ-AAA-003"))
   "socle_b.sysreq"
   (str
    "// Inclut : socle_a.sysreq\n"
    "// Identifiant retiré, à ne pas réutiliser : REQ-BBB-007, devenue REQ-AAA-001 de socle_a.sysreq.\n"
    "// REQ-AAA-001 à 003 de socle_a.sysreq\n" (exigence "REQ-BBB-001" "depends-on REQ-AAA-001"))
   "README.md" (str "| tout | `socle_a.sysreq` | x |\n| b | `socle_b.sysreq` | x |\n\n"
                    "| `socle_a.sysreq` | — |\n| `socle_b.sysreq` | `socle_a.sysreq` |\n")})

(defn- ajoute [nom texte] (update correct nom str texte))

(defn- remplace [nom avant apres] (update correct nom str/replace avant apres))

(deftest socle-correct (is (empty? (sut/erreurs correct))) (is (empty? (sut/dependances correct))))

(deftest listes-abregees
  (is (= ["REQ-SEC-006" "REQ-SEC-007" "REQ-SEC-008" "REQ-SEC-015" "REQ-SEC-016"]
         (vec (sut/exigences-citees "REQ-SEC-006 à 008, 015,\n//     016"))))
  (is (= ["REQ-SOB-002" "REQ-SOB-005"]
         (vec (sut/exigences-citees "REQ-SOB-002 et 005, 90 jours")))))

(defn- abregee
  "La liste abrégée des `numeros` croissants : « 001 à 003, 007 et 009 »."
  [numeros]
  (let [suites (reduce (fn [acc n]
                         (if (= n
                                (some-> (peek acc)
                                        peek
                                        inc))
                           (conj (pop acc) (conj (peek acc) n))
                           (conj acc [n])))
                       []
                       numeros)
        ecrites (map (fn [suite]
                       (if (next suite)
                         (format "%03d à %03d" (first suite) (peek suite))
                         (format "%03d" (first suite))))
                     suites)]
    (str "REQ-ABC-" (str/join ", " (butlast ecrites)) (when (next ecrites) " et ") (last ecrites))))

(defn- exigences-abc [numeros] (map #(format "REQ-ABC-%03d" %) numeros))

(defn- vraie?
  [propriete]
  (let [resultat (tc/quick-check 200 propriete)]
    (is (:pass? resultat) (pr-str (:shrunk resultat)))))

(def ^:private numeros (gen/fmap sort (gen/not-empty (gen/set (gen/choose 1 40)))))

(deftest toute-liste-ecrite-puis-lue
  (vraie? (prop/for-all [ns numeros]
                        (= (exigences-abc ns) (seq (sut/exigences-citees (abregee ns)))))))

(deftest toute-exigence-inconnue-est-vue
  (vraie? (prop/for-all [ns numeros]
                        (= (count ns)
                           (count (sut/references (ajoute "socle_a.sysreq"
                                                          (str "// " (abregee ns) "\n"))))))))

(deftest tout-identifiant-repete-est-vu
  (vraie? (prop/for-all [ns numeros]
                        (let [definies (str/join (map exigence (exigences-abc ns)))]
                          (= (count ns)
                             (count (sut/identifiants-uniques
                                     (-> correct
                                         (update "socle_a.sysreq" str definies)
                                         (update "socle_b.sysreq" str definies)))))))))

(deftest identifiants-uniques
  (testing "Défini deux fois"
    (is (= ["REQ-AAA-001 est défini plusieurs fois : socle_a.sysreq, socle_b.sysreq"]
           (sut/identifiants-uniques (ajoute "socle_b.sysreq" (exigence "REQ-AAA-001"))))))
  (testing "Réservé, au milieu d'un intervalle, ou retiré"
    (is (= 1 (count (sut/identifiants-uniques (ajoute "socle_a.sysreq" (exigence "REQ-AAA-005"))))))
    (is (= 1
           (count (sut/identifiants-uniques (ajoute "socle_b.sysreq" (exigence "REQ-BBB-007"))))))))

(deftest inclusions
  (testing "Ligne absente"
    (is (= 1 (count (sut/inclusions (remplace "socle_a.sysreq" "// Inclut" "// Contient"))))))
  (testing "Fichier inconnu"
    (is (= ["socle_b.sysreq : inclut socle_z.sysreq, qui n'existe pas"]
           (sut/inclusions (remplace "socle_b.sysreq"
                                     "Inclut : socle_a.sysreq"
                                     "Inclut : socle_a.sysreq, socle_z.sysreq")))))
  (testing "Cycle"
    (is (= 2
           (count (sut/inclusions
                   (remplace "socle_a.sysreq" "aucun autre fichier" "socle_b.sysreq")))))))

(deftest references
  (doseq [inconnu ["REQ-AAA-099" "REQ-CCC-001" "AC-901-02" "US-902" "FEAT-902" "socle_z.sysreq"]
          fichier ["socle_b.sysreq" "README.md"]]
    (is (= [(str fichier " : " inconnu " n'existe pas")]
           (sut/references (ajoute fichier (str "// voir " inconnu "\n")))))))

(deftest fichiers-des-references
  (is (= ["socle_a.sysreq : REQ-AAA-001 est dans socle_a.sysreq, pas dans socle_b.sysreq"]
         (sut/fichiers-des-references (ajoute "socle_a.sysreq"
                                              "// REQ-AAA-001 de socle_b.sysreq\n")))))

(deftest dependances
  (is
   (=
    ["socle_a.sysreq : depends-on REQ-BBB-001, défini dans socle_b.sysreq, que ce fichier n'inclut pas"]
    (sut/dependances (ajoute "socle_a.sysreq" "    depends-on REQ-AAA-001, REQ-BBB-001\n")))))

(deftest sources
  (doseq [source ["Constraint: Inconnue" "Risk: Inconnu" "AC-901-01 ; Constraint: Lien perdu"]]
    (is (= 1 (count (sut/sources (ajoute "socle_a.sysreq" (str "    source \"" source "\"\n"))))))))

(deftest readme
  (testing "Fichier absent des deux tableaux"
    (is (= 2
           (count (sut/readme
                   (assoc correct "socle_c.sysreq" "// Inclut : aucun autre fichier\n"))))))
  (testing "« Applique aussi » qui ne suit pas les inclusions"
    (is (=
         ["README.md : adopter socle_b.sysreq applique socle_a.sysreq, le tableau dit autre chose"]
         (sut/readme (remplace "README.md"
                               "| `socle_b.sysreq` | `socle_a.sysreq` |"
                               "| `socle_b.sysreq` | — |"))))))

(defn lancer
  "Lance les tests ; sort en erreur si un échoue."
  []
  (let [{:keys [fail error]} (t/run-tests 'verifier-test)]
    (when (pos? (+ fail error)) (System/exit 1))))
