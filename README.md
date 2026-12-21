# Socle commun des projets

Politiques et exigences communes à tous les projets de l'organisation, applications et bibliothèques, sans
référence à aucun d'eux.

| Fichier                      | Contenu                                                                                                                                                                                                    | S'applique à              |
|------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------|
| `organisation.prd`           | politiques et fonctionnalités communes                                                                                                                                                                     | tout projet               |
| `socle_depot.sysreq`         | chaîne d'intégration, mises à jour des dépendances, code et dépôt | tout projet |
| `socle_commun.sysreq`        | affichage, traceurs, sécurité du serveur, testabilité, informations légales, compatibilité, accessibilité, livraison, journaux et mesure, exploitation, page « Performances », chaîne de déploiement, fusion des mises à jour sur la | toute application         |
| `socle_compte.sysreq`        | connexion sans mot de passe, données personnelles, consentement aux e-mails                                                                                                                                | applications avec comptes |
| `compte.domain`              | modèle de domaine des comptes : `socle_compte.sysreq` et REQ-LEG-007                                                                                                                                       | applications avec comptes |
| `socle_web.sysreq`           | impression, sobriété, déploiement, référencement, langues et adresses, sécurité, accessibilité et mesure web                                                                                                                    | applications web          |
| `socle_app_installee.sysreq` | mise à jour, sécurité et accessibilité                                                                                                                                                                     | applications installées   |
| `socle_bibliotheque.sysreq`  | conception, consommateurs et versions | bibliothèques |

## Adopter le socle

Une application adopte `socle_depot.sysreq` et `socle_commun.sysreq`, puis ceux de sa technologie et, si elle a des
comptes, `socle_compte.sysreq`. Une bibliothèque adopte `socle_depot.sysreq` et `socle_bibliotheque.sysreq`.

Dans son propre `.sysreq`, le projet :

1. déclare une exigence de conformité à chaque socle qui le concerne ;
2. fixe ses paramètres : pages ou écrans principaux (REQ-SOB-005, REQ-CHD-004, REQ-CHD-005), outils de sa chaîne de déploiement (REQ-CHD), dans sa liaison technique, limites de taille, de durée, de débit et capacité par point d'entrée (REQ-SEC-006 à 008, 015, 016), seuils d'alerte de sécurité et durée entre deux alertes d'un même type (REQ-JRN-011) et des erreurs dans le navigateur (REQ-JRW-005), silence toléré du service de surveillance et ses limites de débit (REQ-EXP-010, REQ-EXP-011), liste des exploitants (REQ-SEC-020), limites de reprise des appels (REQ-EXP-006) et des envois de formulaire (REQ-SWB-018), durée entre deux accusés de réception à une même adresse (REQ-SWB-019), liste des ressources livrées avec leur licence (REQ-EXP-002), alertes de vulnérabilité écartées avec leur raison (REQ-SEC-014), fournisseurs d'identité et types d'e-mails facultatifs (REQ-CPT-012, REQ-CPT-023), langues proposées et langue par défaut (REQ-LAN-001), valeurs des informations légales ;
3. déclare chaque dérogation par une exigence qui nomme l'exigence du socle et en donne la raison.

Une bibliothèque fixe ses paramètres de la même façon : outils de sa chaîne d'intégration (REQ-CHD-012), plateformes
qu'elle cible (REQ-BIB-001). Si elle livre un composant que des applications web montent dans leurs pages, elle
reprend pour lui les exigences que REQ-SWB-020 lui impose, et les vérifie par ses tests sous la politique de sécurité
du contenu de ces applications.

## Évoluer

- Le socle n'a ni version ni étiquette : sa branche `main` fait foi.
- Il se modifie dans son propre dépôt, jamais depuis un projet.
- Aucun projet n'embarque le socle, ni en sous-module ni en copie : ses specs citent les exigences sous la forme
  `socle:REQ-…`, et le contrôle des dépendances de chaque projet vérifie que chacune
  est définie dans le `main` du socle.
- Une exigence ajoutée, durcie ou retirée s'applique donc à chaque projet dès qu'elle arrive sur `main`. Un changement
  qui rend un projet non conforme s'accompagne d'une issue dans ce projet.
- Un identifiant n'est jamais réutilisé, même quand une exigence change de fichier. Ceux d'`organisation.prd`
  commencent à 901.

## Vérifier

`specy validate` contrôle chaque fichier, mais pas les références d'un fichier à l'autre.
