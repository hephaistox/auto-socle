# Socle des projets

[![Commit validation](https://github.com/hephaistox/auto-socle/actions/workflows/commit_validation.yml/badge.svg?branch=main)](https://github.com/hephaistox/auto-socle/actions/workflows/commit_validation.yml)
[![Vulnerabilities](https://github.com/hephaistox/auto-socle/actions/workflows/vulnerabilities.yml/badge.svg?branch=main)](https://github.com/hephaistox/auto-socle/actions/workflows/vulnerabilities.yml)
[![Release](https://github.com/hephaistox/auto-socle/actions/workflows/release.yml/badge.svg?branch=main)](https://github.com/hephaistox/auto-socle/actions/workflows/release.yml)
[![Dependencies](https://github.com/hephaistox/auto-socle/actions/workflows/dependencies.yml/badge.svg?branch=main)](https://github.com/hephaistox/auto-socle/actions/workflows/dependencies.yml)
[![Documentation](https://github.com/hephaistox/auto-socle/actions/workflows/documentation.yml/badge.svg?branch=main)](https://github.com/hephaistox/auto-socle/actions/workflows/documentation.yml)

[![Documentation](https://img.shields.io/badge/documentation-blue.svg)](https://hephaistox.github.io/auto-socle/)
[![Wiki Hephaistox](https://img.shields.io/badge/wiki-hephaistox-blue.svg)](https://github.com/hephaistox/hephaistox/wiki)
[![Discussions](https://img.shields.io/badge/discussions-blue.svg)](https://github.com/hephaistox/hephaistox/discussions)

Politiques et exigences communes aux projets de l'organisation, applications et bibliothèques, sans référence à aucun
d'eux. Elles se lisent sans outil sur <https://hephaistox.github.io/auto-socle/>, à jour de `main`.

Les exigences sont rangées par niveau, du plus général au plus particulier :

| Niveau                                        | Fichier                              | Contenu                                                                                                                                                                                                                                       |
|-----------------------------------------------|--------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| tout projet                                   | `socle_depot.sysreq`                 | chaîne d'intégration, chaîne de livraison et spécifications publiées, mises à jour des dépendances, code et dépôt, stratégie de test                                                                                                          |
| toute bibliothèque                            | `socle_bibliotheque.sysreq`          | conception, catalogue des fonctionnalités, consommateurs et versions                                                                                                                                                                          |
| toute application                             | `socle_application.sysreq`           | choix du mode d'affichage, traceurs, sécurité du serveur, testabilité, informations légales, compatibilité, e-mails et déclaration d'accessibilité, livraison, journaux et mesure, exploitation, page « Performances », chaîne de déploiement |
| tout projet qui livre une interface           | `socle_interface.sysreq`             | affichage (contraste, écrans, clavier, cibles, stabilité), accessibilité                                                                                                                                                                      |
| tout projet qui livre du code web             | `socle_web.sysreq`                   | données affichées comme du texte, scripts et styles servis par l'application, jetons, code utile, accessibilité web                                                                                                                           |
| toute bibliothèque web                        | `socle_bibliotheque_web.sysreq`      | composants livrés à des applications                                                                                                                                                                                                          |
| toute application web                         | `socle_application_web.sysreq`       | impression, sobriété des pages, déploiement, référencement, langues et adresses, en-têtes et formulaires, accessibilité et mesure web                                                                                                         |
| tout projet qui livre une interface installée | `socle_installee.sysreq`             | accessibilité des interfaces installées                                                                                                                                                                                                       |
| toute application installée                   | `socle_application_installee.sysreq` | mise à jour, sécurité                                                                                                                                                                                                                         |
| applications avec comptes                     | `socle_comptes.sysreq`               | connexion, données personnelles, consentement aux e-mails                                                                                                                                                                   |

Deux fichiers accompagnent ces exigences sans s'appliquer par eux-mêmes :

- `organisation.prd` dit pourquoi : les politiques de l'organisation (contraintes) et les fonctionnalités communes,
  d'où découle chaque exigence du socle. Un projet n'en applique rien directement ; il y renvoie en texte, comme à
  toute justification ;
- `compte.domain` est le modèle de domaine des comptes, que décrivent `socle_comptes.sysreq` et REQ-LEG-007.

Chaque fichier commence par la liste de ceux qu'il inclut directement (`// Inclut : …`) : un projet n'adopte que les
fichiers les plus précis qui le concernent, les autres en découlent. Ce qu'adopter un fichier applique en tout :

| Fichier                              | Applique aussi                                                                                       |
|--------------------------------------|------------------------------------------------------------------------------------------------------|
| `socle_depot.sysreq`                 | —                                                                                                    |
| `socle_bibliotheque.sysreq`          | `socle_depot.sysreq`                                                                                 |
| `socle_application.sysreq`           | `socle_depot.sysreq`                                                                                 |
| `socle_interface.sysreq`             | `socle_depot.sysreq`                                                                                 |
| `socle_web.sysreq`                   | `socle_depot.sysreq`, `socle_interface.sysreq`                                                       |
| `socle_installee.sysreq`             | `socle_depot.sysreq`, `socle_interface.sysreq`                                                       |
| `socle_bibliotheque_web.sysreq`      | `socle_depot.sysreq`, `socle_bibliotheque.sysreq`, `socle_interface.sysreq`, `socle_web.sysreq`      |
| `socle_application_web.sysreq`       | `socle_depot.sysreq`, `socle_interface.sysreq`, `socle_web.sysreq`, `socle_application.sysreq`       |
| `socle_application_installee.sysreq` | `socle_depot.sysreq`, `socle_interface.sysreq`, `socle_installee.sysreq`, `socle_application.sysreq` |
| `socle_comptes.sysreq`               | `socle_depot.sysreq`, `socle_application.sysreq`                                                     |

Par exemple :

- une bibliothèque sans interface adopte `socle_bibliotheque.sysreq` ;
- une bibliothèque qui livre des composants web adopte `socle_bibliotheque_web.sysreq` ;
- une application web avec comptes adopte `socle_application_web.sysreq` et `socle_comptes.sysreq` ;
- un projet qui s'utilise depuis son dépôt, comme un outillage, adopte `socle_depot.sysreq` seul ;
- un service interne, qui tourne pour les seuls exploitants, adopte `socle_depot.sysreq` seul.

`socle_depot.sysreq` emploie trois termes que chaque nature de projet précise (REQ-DPT-010) :

| Terme                    | Application                      | Bibliothèque                                     | Projet utilisé depuis son dépôt (outillage, spécifications, ce socle) | Service interne                                |
|--------------------------|----------------------------------|--------------------------------------------------|-----------------------------------------------------------------------|------------------------------------------------|
| livrer                   | déployer en production           | faire arriver un commit vérifié sur `main`       | faire arriver un commit vérifié sur `main`                            | le mettre à jour là où il tourne               |
| sa branche d'intégration | `la`                             | `main`                                           | `main`                                                                | `main`                                         |
| son étape d'essai        | l'environnement la (REQ-CHD-007) | la branche du changement, vérifiée par sa chaîne | la branche du changement, vérifiée par sa chaîne                      | un lancement sans effet de la version à livrer |

Un projet qui s'utilise depuis son dépôt n'est ni déployé ni publié en versions, mais il est livré : il ne classe pas une
exigence de livraison sans objet pour cette raison.

Le parcours d'un commit, pour chaque nature de projet, est décrit par la page
[Du commit local à la production](https://hephaistox.github.io/monorepo/livraison.html). Elle fait foi (REQ-LIV-010) : une
exigence du socle qui la contredirait serait à corriger.

Le socle s'applique à lui-même : il adopte `socle_depot.sysreq`, seul, car il ne livre ni code ni version. Son registre
est `specs/socle.edn`.

## Adopter le socle

Un projet n'adopte que les fichiers du socle qui le concernent, et ceux qu'ils incluent. Chaque
exigence de ces fichiers, présente ou à venir, s'applique à lui dès qu'elle arrive sur `main`, sans qu'il la cite.

Il tient un registre de conformité, `specs/socle.edn` (REQ-DPT-004) : les fichiers qu'il adopte (`:adopte`), puis chaque
exigence qui s'applique à lui, classée `:tenue` (avec sa preuve, `:preuve`, REQ-DPT-012, et ce qu'elle garantit, `:raison`, le même texte dans chaque projet), `:ecart` (avec l'issue qui le suit, `:raison`, la cible commune, et `:detail`, l'état du projet), `:derogation` (avec sa raison,
`:raison`, et l'exigence du projet qui la pose, `:par`) ou `:sans-objet` (avec sa raison, `:raison`) : le registre liste ainsi les dérogations et leurs raisons. Une exigence qu'il ne tient pas encore est un écart, pas une dérogation ; une exigence qui porte sur ce que
le projet n'a pas est sans objet, sauf si elle interdit la chose elle-même : son absence la tient alors (REQ-DPT-004). Le contrôle du
registre signale, une par une, chaque exigence nouvelle, modifiée ou déplacée jusqu'à ce qu'elle soit
classée.

Dans son propre `.sysreq`, le projet n'écrit que :

1. ses paramètres :
   - tout projet : outils de sa chaîne, dans sa liaison technique (REQ-CHD-012), ressources livrées avec leur licence
     (REQ-EXP-002), alertes de vulnérabilité écartées avec leur raison (REQ-SEC-014) ;
   - bibliothèque : plateformes qu'elle cible (REQ-BIB-001) ;
   - application : pages ou écrans principaux (REQ-CHD-004, REQ-CHD-005), sources de données avec leur licence
     (REQ-EXP-012), limites de taille, de durée, de débit et capacité par point d'entrée (REQ-SEC-006 à 008, 015,
     016), seuils d'alerte de sécurité et durée entre deux alertes d'un même type (REQ-JRN-011), services
     qui la surveillent, avec ce qu'ils vérifient (REQ-EXP-013), silence toléré du
     service de surveillance et ses limites de débit (REQ-EXP-010, REQ-EXP-011), liste des exploitants
     (REQ-SEC-020), limites de reprise des appels (REQ-EXP-006), durée de conservation de chaque type de donnée reçue
     sans compte (REQ-EXP-014) ;
   - application web : pages principales (REQ-SOB-005), seuils des erreurs dans le navigateur (REQ-JRW-005), limites
     des envois de formulaire (REQ-SWB-018), durée entre deux accusés de réception à une même adresse (REQ-SWB-019),
     langues proposées et langue par défaut (REQ-LAN-001) ;
   - application avec comptes : fournisseurs d'identité et types d'e-mails facultatifs (REQ-CPT-012, REQ-CPT-023) ;
2. ses dérogations, chacune par une exigence qui nomme l'exigence du socle et en donne la raison.

Les valeurs des informations légales (identité de l'éditeur, hébergeur…) n'y figurent pas : c'est du contenu propre à
chaque application, pas des exigences (`socle_application.sysreq`, REQ-LEG-002).

Une bibliothèque qui livre du code web adopte `socle_bibliotheque_web.sysreq` : elle reçoit ainsi les exigences des
bibliothèques, de toute interface et de tout code web, et REQ-SWB-021 pour un composant monté par une application.

## Évoluer

- La branche `main` du socle fait foi : les projets en prennent toujours la dernière version. Une étiquette, posée par
  `bb prod 1.2.3`, n'est qu'un repère.
- Il se modifie dans son propre dépôt, jamais depuis un projet, et `main` n'accepte qu'un commit à jour et
  vérifié par la chaîne, administrateurs compris. `bb la -m "…"` le pousse sur une branche, attend sa
  vérification, puis avance `main` sur ce même commit, sans pull request.
- Aucun projet n'embarque le socle, ni en sous-module ni en copie : ses specs citent les exigences sous la forme
  `socle:REQ-…`, et le contrôle des dépendances de chaque projet vérifie que chacune
  est définie dans le `main` du socle.
- Une exigence ajoutée, durcie ou retirée s'applique donc à chaque projet dès qu'elle arrive sur `main`.  Le contrôle des
  dépendances de chaque projet refuse tout nouveau commit tant que son registre ne la classe pas, et en tient une
  issue à jour.
- Une exigence se range au niveau le plus général où elle est vraie. Quand seul un paramètre diffère d'une nature de
  projet à l'autre, elle monte quand même, et le niveau inférieur précise ce paramètre (les trois termes ci-dessus).
- Un identifiant n'est jamais réutilisé, et une exigence qui change de fichier garde le sien. Ceux d'`organisation.prd`
  commencent à 901.

## Vérifier

`bb verifier` contrôle chaque fichier avec `specy validate`, puis ce qui relie un fichier à l'autre :

- chaque identifiant n'est défini qu'une fois, et n'est ni réservé ni retiré ;
- chaque fichier commence par sa ligne `// Inclut : …`, vers des fichiers qui existent, sans cycle ;
- chaque exigence, critère, story, fonctionnalité, contrainte, risque et fichier nommé existe, et « REQ-… de
  `socle_….sysreq` » nomme le bon fichier ;
- les tableaux de ce README listent chaque fichier, et « Applique aussi » suit les lignes `// Inclut : …`.

Il signale, sans échouer, une exigence qui dépend (`depends-on`) d'une autre que son fichier n'inclut pas.

`bb deps-check` contrôle aussi le registre du socle, par rapport au socle de ce dépôt et non à son `main` : une exigence modifiée
se voit dès sa branche. `bb socle` donne les entrées à y écrire.

`bb test` teste ces outils, écrits dans `tools/`, par les tests de `test/unit/`. `bb gha` les lance tous, avec le lint,
le formatage et la documentation : c'est exactement ce que fait la chaîne d'intégration à chaque changement poussé,
avec des outils aux versions fixées dans `.github/tool-versions.env`. `bb bp` n'en lance que les rapides : `bb format`,
`bb lint` et `bb test`. `bb local` ouvre la documentation telle qu'elle sera publiée.

`bb resources`, lancé par `bb gha`, refuse une image, une icône, une police ou un son qui n'est pas dans la liste de ce README,
par son chemin, avec sa provenance et sa licence (REQ-EXP-015). Le dépôt n'en livre aucun : la liste est vide.

## Publier

À chaque changement de `main`, le workflow « Documentation » met la documentation en ligne, sur
<https://hephaistox.github.io/auto-socle/>. `bb docs` écrit la même dans `target/site`. On y trouve :

- **Topics** : cette présentation, puis chaque modèle, converti en Markdown et rangé par niveau. Une exigence citée mène à
  sa définition ;
- **Namespaces** : le code des contrôles, dans `tools/`, lu par codox, avec un lien vers chaque source.

L'adresse d'une exigence ne dépend que de son fichier et de son identifiant :
<https://hephaistox.github.io/auto-socle/socle_depot-sysreq.html#REQ-LIV-005>. Le Markdown de chaque modèle est livré à
côté de sa page : <https://hephaistox.github.io/auto-socle/socle_depot-sysreq.md>.

## Tenir à jour

La chaîne du socle tient ses outils à jour sans intervention :

- `bb deps` met à jour auto-build, codox (`deps.edn`), les outils de `.github/tool-versions.env` et specy, chaque lundi ; Dependabot, les
  étapes tierces des workflows. Une version externe est adoptée une fois publiée depuis 7 jours ;
- `bb vulns` cherche les failles publiées des outils, de leurs dépendances et des étapes tierces des workflows, à chaque
  push et chaque matin, et nomme les outils qu'aucune base publique ne suit. Une faille est signalée sans faire échouer,
  sauf celle de Clojure lui-même, qu'auto-build compte comme livré. Écartée après examen, elle se déclare avec sa raison
  dans `vulns-ignore.edn` ;
- chaque matin, une faille dont le correctif est publié lance `bb deps --security`, qui adopte la version corrigée sans
  attendre 7 jours. Celle d'une étape tierce, qu'aucun robot ne peut changer, ouvre l'issue « Étapes tierces de la
  chaîne à corriger », avec la ligne à écrire ;
- `bb deps-check` signale un auto-build en retard, et le refuse vers `main` s'il lui manque un commit arrivé depuis plus
  de 7 jours, ou un commit imposé (REQ-MAJ-009, REQ-MAJ-011) : `bb deps` le remet sur le dernier.
  Un specy en retard n'est qu'un avertissement ;
- `main` avance sur une mise à jour une fois ses contrôles réussis, par les workflows « Dependencies » et
  « Dependabot merge ».
