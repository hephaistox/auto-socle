# Socle commun des applications

Politiques et exigences communes à toutes les applications, sans référence à aucune d'elles.

| Fichier                      | Contenu                                                                                                                                                                                                    | S'applique à              |
|------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------|
| `organisation.prd`           | politiques et fonctionnalités communes                                                                                                                                                                     | toute application         |
| `socle_commun.sysreq`        | affichage, traceurs, sécurité du serveur, testabilité, informations légales, compatibilité, accessibilité, livraison, code, journaux et mesure, exploitation, page « Performances », chaîne de déploiement, mises à jour des dépendances | toute application         |
| `socle_compte.sysreq`        | connexion sans mot de passe, données personnelles, consentement aux e-mails                                                                                                                                | applications avec comptes |
| `compte.domain`              | modèle de domaine des comptes : `socle_compte.sysreq` et REQ-LEG-007                                                                                                                                       | applications avec comptes |
| `socle_web.sysreq`           | impression, sobriété, déploiement, référencement, langues et adresses, sécurité, accessibilité et mesure web                                                                                                                    | applications web          |
| `socle_app_installee.sysreq` | mise à jour, sécurité et accessibilité                                                                                                                                                                     | applications installées   |

## Adopter le socle

Dans son propre `.sysreq`, l'application :

1. déclare une exigence de conformité à chaque socle qui la concerne ;
2. fixe ses paramètres : pages ou écrans principaux (REQ-SOB-005, REQ-CHD-004, REQ-CHD-005), outils de sa chaîne de déploiement (REQ-CHD), dans sa liaison technique, limites de taille, de durée, de débit et capacité par point d'entrée (REQ-SEC-006 à 008, 015, 016), seuils d'alerte de sécurité et durée entre deux alertes d'un même type (REQ-JRN-011) et des erreurs dans le navigateur (REQ-JRW-005), silence toléré du service de surveillance et ses limites de débit (REQ-EXP-010, REQ-EXP-011), liste des exploitants (REQ-SEC-020), limites de reprise des appels (REQ-EXP-006) et des envois de formulaire (REQ-SWB-018), durée entre deux accusés de réception à une même adresse (REQ-SWB-019), liste des ressources livrées avec leur licence (REQ-EXP-002), alertes de vulnérabilité écartées avec leur raison (REQ-SEC-014), fournisseurs d'identité et types d'e-mails facultatifs (REQ-CPT-012, REQ-CPT-023), langues proposées et langue par défaut (REQ-LAN-001), valeurs des informations légales ;
3. déclare chaque dérogation par une exigence qui nomme l'exigence du socle et en donne la raison.

Une bibliothèque n'adopte pas le socle. Si elle livre un composant que des applications web montent dans leurs
pages, elle reprend pour lui les exigences que REQ-SWB-020 lui impose, et les vérifie par ses tests sous la
politique de sécurité du contenu de ces applications.

## Évoluer

- Le socle n'a ni version ni étiquette : sa branche `main` fait foi.
- Il se modifie dans son propre dépôt, jamais depuis une application.
- Chaque application récupère `main` quand elle le décide, et relit ce qui a changé avant de l'accepter :
  une exigence ajoutée, durcie ou retirée peut la rendre non conforme.
- Un identifiant n'est jamais réutilisé. Ceux d'`organisation.prd` commencent à 901.

Une application intègre le socle en submodule dans son dossier `socle/` : elle pointe sur un commit précis du socle. La première fois :

```sh
git submodule add git@github.com:hephaistox/socle.git socle
```

Pour cloner une application avec son socle :

```sh
git clone --recurse-submodules <adresse de l'application>
# ou, après un clone simple :
git submodule update --init
```

Pour récupérer le dernier `main` du socle, relire ce qui a changé, puis enregistrer le nouveau pointeur :

```sh
git submodule update --remote socle
git diff --submodule=log socle
git commit -am "Socle : mise à jour"
```

Pour modifier le socle depuis une application, travailler dans son dépôt, sur `main` (après une mise à jour, `socle/` est sur un commit détaché) :

```sh
cd socle
git switch main
# modifier, committer
git push
cd ..
git commit -am "Socle : mise à jour"
```

## Vérifier

`specy validate` contrôle chaque fichier, mais pas les références d'un fichier à l'autre.
