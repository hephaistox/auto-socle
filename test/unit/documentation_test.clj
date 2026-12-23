(ns documentation-test
  "Le Markdown des modèles, tel qu'il est livré."
  (:require
   [clojure.string :as str]
   [clojure.test   :refer [deftest is testing]]
   [documentation  :as sut]))

(def modele
  (str "# requirements \"Bloc\" scoped-to Portee\n\n## REQ-A-001 Un <titre>\n\n"
       "**Priority:** must\n**Rationale:** dans test/<sorte>/, voir REQ-B-002 et REQ-X-009\n\n"
       "Garde `REQ-B-002` et `a<b`\n\n```specy\nREQ-B-002 <x>\n```\n"))

(deftest titres
  (testing "L'ordre et les niveaux sont ceux du premier tableau du README"
    (is (= [["socle_depot.sysreq" "tout projet"] ["socle_web.sysreq" "tout code web"]]
           (sut/niveaux (str "| Niveau | Fichier | Contenu |\n|---|---|---|\n"
                             "| tout projet   | `socle_depot.sysreq` | chaîne |\n"
                             "| tout code web | `socle_web.sysreq`   | jetons |\n\n"
                             "| `socle_web.sysreq` | `socle_depot.sysreq` |\n"))))))

(deftest identifiants
  (testing "Ce qu'un titre définit, pas ce qu'un texte cite"
    (is (= {"REQ-A-001" "a.html"} (sut/identifiants "a.html" modele)))))

(deftest completer
  (let [md (sut/completer {"REQ-A-001" "a.html"
                           "REQ-B-002" "b.html"}
                          "Exigences : tout projet"
                          "a.sysreq"
                          modele)]
    (testing "REQ-LIV-005 lisible sans connaître Specy : titre, nom de bloc, un champ par ligne"
      (is (str/starts-with? md "# Exigences : tout projet\n"))
      (is (str/includes? md "\n## Bloc\n"))
      (is (str/includes? md "**Priority:** must  \n")))
    (testing "Une exigence a une adresse stable, et le sommaire y mène"
      (is (str/includes? md "<a id=\"REQ-A-001\"></a>\n\n### REQ-A-001 Un &lt;titre>"))
      (is (str/includes? md "- [REQ-A-001](#REQ-A-001) Un &lt;titre>")))
    (testing "Un identifiant défini mène à sa définition, un autre reste un texte"
      (is (str/includes? md "voir [REQ-B-002](b.html#REQ-B-002) et REQ-X-009")))
    (testing "Le texte n'est jamais lu comme du HTML" (is (str/includes? md "test/&lt;sorte>/")))
    (testing "Le code reste tel quel"
      (is (str/includes? md "Garde `REQ-B-002` et `a<b`"))
      (is (str/includes? md "```specy\nREQ-B-002 <x>\n```")))))
