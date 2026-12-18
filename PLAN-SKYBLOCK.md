# Plan : serveur Skyblock

Version 1, 2026-12-18. **Rien n'est codé ni installé.** Les décisions à prendre sont en section 9.

Légende : **[vérifié]** = lu à la source (code, jar, API publique). **[à tester]** = à confirmer sur un Paper jetable ou en jeu. **[proposition]** = mon choix, modifiable.

## 1. En bref

- **Socle recommandé : SuperiorSkyblock2 2026.3.** Sa dernière version tourne sur Java 21. Celle de BentoBox exige Java 25.
- **Un plugin maison** par-dessus, pour ce qui fera la différence : interface, boutique, quêtes, golems-minions, forge, événements.
- **13 lots, de 0 à 12.** Une bêta fermée est possible dès la fin du Lot 5.
- **À trancher en premier : la version de Paper.** 1.21.11 n'est plus maintenue depuis le 2026-06-15 **[vérifié]**.

## 2. Le socle

### 2.1 Paper 1.21.11 : le point à trancher avant tout

| | Rester en 1.21.11 | Passer en 26.x |
|---|---|---|
| Maintenance Paper | Arrêtée, donc plus de correctifs de sécurité **[vérifié]** | Active, dernière version 26.4.1 **[vérifié]** |
| Java | 21 | 25 minimum **[vérifié pour 26.4.1]** |
| Nexo | 1.26 installé, compatible **[vérifié]** | 1.26 va jusqu'à 26.2, il faut 1.29+ pour 26.3 et 1.31+ pour 26.4 **[vérifié]** |
| ModelEngine | 4.0.9 installé, fonctionne | Compatibilité non trouvée, **à vérifier** auprès de l'éditeur |
| Nos générateurs de textures et modèles | Calés sur le client 1.21.11 | À recaler et à revérifier |

**Recommandation : démarrer en 1.21.11, sans code lié à une version précise du serveur (NMS), et vérifier ModelEngine pendant le Lot 0.** S'il est compatible, migrer avant l'ouverture : changer de version coûte peu sur des îles vides, beaucoup sur des îles habitées.

### 2.2 BentoBox + BSkyBlock ou SuperiorSkyblock2

| Critère | BentoBox + BSkyBlock | SuperiorSkyblock2 |
|---|---|---|
| Licence | EPL-2.0 **[vérifié]** | GPL-3.0 **[vérifié]** |
| Prix | Gratuit | Gratuit |
| Dernière version | BentoBox 3.26.0 et BSkyBlock 1.21.0, 2026-12-12 **[vérifié]** | 2026.3, 2026-10-04 ; code modifié le 2026-12-17 **[vérifié]** |
| Paper 1.21.11 | Déclaré compatible **[vérifié]** | Module compilé pour 1.21.11 **[vérifié]** |
| **Sur Java 21** | **Bloqué à BentoBox 3.16.2 (mai 2026) et BSkyBlock 1.20.0** : Java 25 exigé à partir de 3.18 et 1.21 **[vérifié dans les jars]** | **Dernière version utilisable** **[à tester au Lot 0]** |
| Rythme | Plusieurs versions par mois | 3 versions en 2026 |
| Architecture | Un noyau et un module par fonction | Un seul plugin |
| Générateurs par île | Module MagicCobblestoneGenerator | Intégré, taux par île |
| Améliorations d'île | Module Upgrades | Intégré : taille, membres, limites, générateur, cultures, spawners, butin |
| Niveau et classement | Module Level | Intégré : valeur et niveau |
| Défis | Module Challenges | Intégré, 10 types de missions |
| Banque d'île | Module Bank | Intégrée |
| Blocs empilés | Non trouvé | Intégré |
| Nexo | Connecteur présent | Connecteur présent : blocs et meubles Nexo comptés dans la valeur de l'île |
| API | Riche, événements et modules maison | Riche, plus de 100 événements, dont génération de bloc, amélioration et mission |
| Stockage | Fichiers ou base SQL | SQLite, MySQL ou MariaDB |

**Recommandation : SuperiorSkyblock2.** Trois raisons :

1. La version à jour tourne sur ton Java actuel. Avec BentoBox, tu partirais sur une version déjà abandonnée, ou tu passerais d'abord en Java 25.
2. Générateurs, améliorations, valeur, missions et banque partagent la même île et les mêmes menus. Avec BentoBox, il faudrait assembler et suivre au moins 6 modules.
3. Son API couvre tout ce que notre plugin doit brancher.

**Ses limites, à connaître :**

- Les auteurs ne garantissent aucune mise à jour (c'est écrit dans leur README). Parade : licence libre, et toutes nos règles de jeu dans notre plugin, derrière une interface `Iles`.
- Son connecteur Nexo est compilé avec Nexo 0.9, alors que tu as la 1.26 **[à tester au Lot 0]**.
- Les jars viennent du site de l'éditeur, pas de GitHub. Je noterai la somme SHA-256 de chaque jar installé.

**Quand changer d'avis :** si tu passes tout de suite en Java 25, l'avantage n° 1 disparaît. BentoBox redevient alors un vrai concurrent, avec un suivi plus régulier.

### 2.3 Plugins de base

Versions lues sur Modrinth et déclarées compatibles 1.21.11 **[vérifié]**. Leur cohabitation se teste au Lot 0.

| Besoin | Plugin | Version | Avis |
|---|---|---|---|
| Grades et permissions | LuckPerms | 5.5.95 | Indispensable |
| Passerelle économie | VaultUnlocked | 2.21.0 | Indispensable, remplace Vault. À tester avec EssentialsX |
| Économie et commandes de base | EssentialsX | 2.22.0 | Pratique pour démarrer. Son support de 1.21.11 peut s'arrêter |
| Édition du spawn | WorldEdit | 7.4.6 | Indispensable |
| Protection du spawn | WorldGuard | 7.0.17 | Indispensable. Les îles, elles, sont protégées par SuperiorSkyblock2 |
| Variables dans les menus | PlaceholderAPI | 2.12.3 | Indispensable |
| Historique et annulation des vols | CoreProtect | 25.0 | Fortement conseillé |
| Empilement des mobs et spawners | RoseStacker | 1.5.42 | Lot 7, connecteur SuperiorSkyblock2 présent |
| Anti-triche | GrimAC | 2.3.74 | Lot 12, réglage long |
| Mesure des performances | spark | fourni par Paper | Déjà là : aucun jar spark dans `plugins/` |

**Pas retenus au départ :**

- **Hologrammes et PNJ :** SAONPC et les entités d'affichage suffisent.
- **EconomyShopGUI (7.4.0) et AxMinions (1.0.21) :** compatibles et gratuits. Ce sont les plans B des Lots 4 et 8.

**Déjà installés :**

- **Nexo et ModelEngine** restent au centre.
- **Chunky et ChunkyBorder** n'ont plus d'usage : monde vide, bordures gérées par île.
- **BlueMap** peut rester pour le spawn seul. La carte Aincrad pesait 1,1 Go.

### 2.4 Architecture

```
Paper ─ SuperiorSkyblock2 (îles, membres, protection, valeur, générateur)
      ├ LuckPerms, VaultUnlocked, EssentialsX, WorldGuard, PlaceholderAPI
      ├ Nexo (items, menus, HUD) et ModelEngine (golems, boss)
      └ Notre plugin, un seul jar, un module activable par fonction
          noyau (config, menus, textes) · interface · boutique · quetes
          golems · forge · marche · evenements · pnj
```

**Un seul jar [proposition].** SAO en avait quatre, avec du code recopié de l'un à l'autre et des versions à synchroniser à chaque lot. Trois interfaces isolent l'extérieur : `Iles`, `Economie`, `Objets`. Changer de socle ou d'économie ne touchera qu'elles.

**Trois mondes :** `spawn` (vide, construit à la main), celui des îles (créé par SuperiorSkyblock2) et `evenements` (arènes). Le monde principal doit être un monde vide : aujourd'hui `server.properties` demande un monde vanilla `world`.

## 3. Gameplay

Tous les chiffres sont une **première base**, à régler en bêta.

### 3.1 Île de départ

- **3 îles au choix**, même difficulté, décor différent : Prairie, Désert, Champignons.
- **Contenu :** un arbre, 1 seau de lave, 2 glaces, de quoi planter, un coffre et un PNJ guide.
- **Taille :** 50 × 50 blocs au départ, jusqu'à 200 × 200 par améliorations.
- **Nether :** débloqué par quête. **End :** plus tard, avec un événement.
- **Objectif :** premier générateur en route en moins de 5 minutes, sans lire de wiki.

### 3.2 Générateurs de minerai

Un niveau par île. Taux en % :

| Niv. | Pierre | Charbon | Cuivre | Fer | Redstone | Lapis | Or | Diamant | Émeraude | Coût | Valeur moyenne par bloc |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 95 | 5 | | | | | | | | gratuit | 0,57 |
| 2 | 84 | 10 | 6 | | | | | | | 500 | 0,74 |
| 3 | 74 | 11 | 7 | 8 | | | | | | 1 500 | 1,13 |
| 4 | 64 | 11 | 6 | 12 | 4 | 3 | | | | 4 500 | 1,47 |
| 5 | 54 | 11 | 5 | 16 | 5 | 4 | 5 | | | 9 000 | 2,06 |
| 6 | 45 | 10 | 4 | 19 | 6 | 5 | 9 | 2 | | 20 000 | 3,00 |
| 7 | 37 | 9 | 3 | 21 | 7 | 6 | 12 | 4 | 1 | 50 000 | 4,22 |
| 8 | 30 | 8 | 2 | 22 | 8 | 7 | 14 | 6 | 3 | 100 000 | 5,72 |

- **Prix supposés :** pierre 0,5, charbon et cuivre 2, redstone et lapis 3, fer 5, or 8, diamant 25, émeraude 40.
- **Rythme visé :** niveau 8 après environ 30 heures de minage seul, à 2 000 blocs par heure. Moins à plusieurs.
- **Condition en plus du prix :** un niveau d'île minimal, pour ne pas sauter d'étape.
- **Plus tard :** un minerai maison Nexo au niveau 8, matière première de la forge. Le connecteur reconnaît les blocs Nexo, leur génération reste **[à tester]**.

### 3.3 Niveau d'île et classement

- **Niveau = valeur des blocs posés.** Seuls comptent les blocs listés, avec un rendement décroissant pour éviter le mur de 10 000 blocs identiques.
- **Les blocs empilés comptent**, ce qui évite les tours géantes et garde le serveur fluide.
- **Classements :** niveau, valeur, et un classement de la semaine remis à zéro, pour laisser une chance aux nouveaux.
- **Récompenses :** cosmétiques et titres, pas de puissance.

### 3.4 Quêtes et défis

| Type | Exemple | Rôle |
|---|---|---|
| Tutoriel, 12 étapes | Premier générateur, première vente, premier ami | Apprendre en jouant |
| Progression, 5 branches | Mineur, Fermier, Pêcheur, Chasseur, Bâtisseur | Objectif des 30 premières heures |
| Défis du jour, 3 par jour | Vendre 500 blés | Raison de revenir |
| Défi d'île de la semaine | 20 000 blocs minés ensemble | Jouer en équipe |

Le tutoriel et les branches passent par les missions de SuperiorSkyblock2. Les défis du jour et de la semaine sont à nous.

### 3.5 Économie et boutique

Une seule monnaie. La règle : **tout ce qui crée de l'argent doit avoir en face de quoi le dépenser.**

| Entrées | Sorties |
|---|---|
| Vente de minerais et récoltes | Générateurs et améliorations d'île |
| Quêtes et défis | Boutique : blocs de décoration, graines, spawners |
| Minions | Minions, niveaux et carburant |
| Événements | Forge, taxe du marché (5 %) |

- **Boutique par catégories**, `/vendre` pour l'objet en main, `/vendre tout`, et coffre de vente automatique plus tard.
- **Garde-fou automatique :** un test refuse tout objet achetable moins cher que son prix de vente, recettes comprises. C'est la faille la plus courante des Skyblocks.
- **Prix dans un seul fichier**, lu par la boutique, les minions et la valeur d'île.

### 3.6 Minions : des golems

**Le point fort visuel du serveur.** Les golems de pierre, fer, cristal et magma existent déjà, animations comprises.

| Golem | Travail |
|---|---|
| Pierre | Mine le générateur |
| Fer | Récolte et replante |
| Cristal | Ramasse et range dans un coffre |
| Magma | Combat les mobs des spawners |

- **5 niveaux :** vitesse et stockage. **Limite par île :** 3 au départ, 12 au maximum.
- **Hors ligne :** production réduite à 25 %, plafonnée à 8 heures, calculée au retour. Rien ne tourne sans joueur.
- **Coût d'affichage :** 13 os par golem **[vérifié]**, donc environ 156 éléments animés pour une île pleine. Un essai de charge décide avant de coder le reste **[à tester]**. Plan B : modèles simplifiés sans animation, ou AxMinions.

### 3.7 Spawners, coopération, marché, événements

| Sujet | Proposition |
|---|---|
| **Spawners** | Vache, mouton, poulet, zombie, squelette, blaze. Achetés ou gagnés en quête, empilables, limite par île |
| **Équipe** | 4 membres au départ, 8 au maximum. Rôles et permissions par rôle |
| **Coop** | Invité temporaire avec accès limité, retiré à la déconnexion |
| **Visites** | Île publique ou privée, points d'arrivée, notes |
| **Marché** | `/marche` : prix fixe, 48 heures, 5 % de taxe, objets maison compris. Enchères plus tard |
| **Événements** | Toutes les 2 heures, 10 minutes : course au minerai, pêche, golem géant. Un boss par semaine dans l'arène |
| **PvP** | Aucun sur les îles. Éventuellement une arène |

## 4. Ce qu'on reprend de SAO

Le code reste lu dans `/home/karito/archives/aincrad/sao-plugins-old/` et **copié**, jamais déplacé.

| Élément | Verdict | Pourquoi |
|---|---|---|
| Scripts de déploiement (`deploy-etape.sh`, `deploy-commun.sh`) | **Reprendre** | Sauvegarde, journal, contrôles éprouvés. À adapter : ils cherchent SAOCore pour reconnaître le serveur |
| `outils/fusion_yaml.py` | **Reprendre tel quel** | Met à jour un YAML sans écraser tes réglages, avec ses tests |
| Génération de modèles et rendus (`design/modeles/`) | **Reprendre** | Golems, décors d'île, boss |
| Génération de textures et fonds de menus (`design/assets/`, `nexo-pack/`) | **Reprendre la chaîne, refaire le style** | Calage des cases déjà résolu en x2 |
| Menus à fond Nexo (`FondMenu`) | **Reprendre** | Petit, testé, repli automatique sans Nexo |
| HUD (`ComposeurHud`, `MiseEnPageHud`, `LigneHud`) | **Reprendre le moteur, changer le contenu** | Afficher argent, niveau d'île et quête, pas Attaque et Défense |
| Forge (`SAOStuff`) | **Reprendre, Lot 9** | Configurable, déjà isolée de l'économie. Recettes et prix à refaire |
| Armures 3D (`design/armures3d/`) | **Reprendre l'outil** | Bon support de cosmétiques. Dessins à refaire |
| PNJ (`SAONPC`) | **Reprendre, Lot 4** | Marchand, guide, forgeron. Quêtes à rebrancher |
| Golems (`SAOMobs`) | **Reprendre les modèles** | L'intelligence de combat ne sert que pour les événements |
| Boss et arènes (`SAOMobs/boss`) | **Reprendre, Lot 11** | Combats instanciés dans un monde vide : pile le besoin |
| Système de stats Attaque, Défense, Vitesse | **À décider** (question 6) | Un Skyblock simple n'en a pas besoin, un Skyblock RPG si |
| Stats dans la grille de craft 2×2 | **Écarter** | Le joueur a besoin de cette grille au début |
| Protection « ni casse ni pose » | **Écarter** | L'inverse du Skyblock |
| Faim et régénération maison (`Survie`) | **Écarter** | La nourriture vanilla fait partie du jeu |
| Classes, Link Start, packs d'inventaire par classe | **Écarter** | Pas de classes |
| Zones d'apparition et analyse de carte | **Écarter** | Pas de monde ouvert |
| `SAOCore.java` | **Écarter** | Un fichier de 92 Ko qui mélange tout : on réécrit un noyau propre |

**Attention au nom :** les textures et textes qui citent Sword Art Online ou Aincrad ne doivent pas passer dans le Skyblock. C'est la marque d'un tiers, et ce serait confus avec un projet en pause.

## 5. Les lots

Même méthode que SAO : aperçus, ton accord, code et tests, répétition sur faux serveur, puis **tu déploies**.

| Lot | Contenu | Ce que tu valides | Dépend de |
|---|---|---|---|
| **0. Socle** | Essai sur Paper jetable, spawn vide, plugins de base, scripts adaptés. Vérification ModelEngine pour 26.x | Démarrage sans erreur, une île créée | Archivage SAO fait |
| **1. Style et île de départ** | Charte graphique, 3 îles, menu de création, textes français | Planche de style, vues 3D des îles | 0 |
| **2. Générateurs** | 8 niveaux, menu d'amélioration, effets | Table de la section 3.2, menu | 1 |
| **3. Niveau d'île** | Valeurs des blocs, classements, panneau au spawn | Tableau des valeurs | 2 |
| **4. Boutique** | Prix, `/vendre`, menus, PNJ marchand et guide | Prix et simulation d'économie | 1 |
| **5. Quêtes** | Tutoriel, 5 branches, défis du jour | Liste complète des quêtes | 2, 3, 4 |
| **→ Bêta fermée** | 5 à 10 joueurs, une à deux semaines | Réglage des chiffres | 5 |
| **6. Interface** | HUD, menu principal, tous les fonds | Aperçus « Comme en jeu » | 1, bêta |
| **7. Spawners** | Empilement, limites, boutique | Essai de charge | 4 |
| **8. Golems-minions** | Essai de charge d'abord, puis 4 golems | Aperçus, résultat de charge | 4 |
| **9. Forge** | Outils et armures par paliers, minerai maison | Aperçus et recettes | 4 |
| **10. Marché** | Ventes entre joueurs, taxe, historique | Menus, tests anti-duplication | 4 |
| **11. Événements** | 3 événements, boss hebdomadaire | Aperçus du boss | 6, 9 |
| **12. Ouverture** | Anti-triche, sauvegardes automatiques, règles, charge finale | Liste de contrôle d'ouverture | tout |

La charte graphique passe **en premier** : sur SAO, l'interface a été refaite après coup et a coûté plusieurs lots de reprise.

### Contenu d'un lot

```
livraisons/<lot>/    jars, YAML, Nexo/, SHA256SUMS, lot.sh, A-FAIRE.txt
apercus/<lot>/       images « Comme en jeu » et tableaux
deploy-<lot>.sh      serveur arrêté, sauvegarde, contrôles, journal, retour arrière
```

### Tests

| Niveau | Quand | Quoi |
|---|---|---|
| Unitaires | À chaque compilation | Taux qui font 100 %, prix cohérents, calculs, YAML valides |
| Paper jetable | Chaque lot | Démarrage, commandes, création d'île, redémarrage sans perte |
| Simulation d'économie | Lots 2, 4, 7, 8 | Heures de jeu nécessaires par palier, recherche de boucles d'argent |
| Répétition du déploiement | Chaque lot | Faux serveur : refus, cas normal, relance, retour arrière |
| En jeu | Chaque lot | Ta liste `A-FAIRE.txt` |

## 6. Dépôt

```
skyblock/
  PLAN-SKYBLOCK.md   ce fichier
  plugin/            code Java (Maven, Java 21)
  config/            réglages de SuperiorSkyblock2 et des plugins de base
  design/            générateurs de textures, modèles, îles
  outils/            fusion_yaml.py, simulation d'économie
  livraisons/  apercus/
```

Les jars tiers ne vont pas dans git : seulement leur nom, leur version et leur SHA-256.

## 7. Risques

| Risque | Parade |
|---|---|
| Paper 1.21.11 sans correctifs | Question 1. Pas de code NMS, pour pouvoir migrer |
| Connecteur Nexo de SuperiorSkyblock2 trop ancien | Testé au Lot 0. Sinon, on déclare nos blocs par l'API |
| Golems trop lourds à afficher | Essai de charge avant le code, deux plans B |
| Économie qui s'emballe | Simulation, test anti-boucle, bêta avant l'ouverture |
| Duplication d'objets | Tests dédiés au marché et aux minions, CoreProtect |
| Mémoire : 11 Go pour toute la machine, panel et base compris | Mesure avec spark à chaque lot, plafonds par île |
| Perte de données | Sauvegarde automatique hors du disque du serveur (Lot 12, plus tôt si possible) |

## 8. Avant le Lot 0

1. Lancer l'archivage d'Aincrad (`archiver-aincrad.sh --executer`).
2. **Laisser le serveur arrêté** ensuite, sinon Paper crée un monde vanilla `world`.
3. Répondre au moins aux questions 1 à 6.

## 9. Questions à trancher

**Bloquantes pour le Lot 0 ou 1 :**

| N° | Question | Ma recommandation |
|---|---|---|
| 1 | Paper 1.21.11, ou 26.x avec Java 25 ? | 1.21.11 pour démarrer, migration avant l'ouverture si ModelEngine suit |
| 2 | SuperiorSkyblock2 ou BentoBox ? | SuperiorSkyblock2 |
| 3 | M'autorises-tu un Paper jetable dans mon dossier temporaire, avec ces plugins ? | Oui, jamais sur le vrai serveur |
| 4 | Nom du serveur et du plugin ? | À toi de choisir, sans référence à SAO |
| 5 | Univers visuel : îles célestes, ruines et golems, pastel, autre ? | Ruines et golems : les modèles existent déjà |
| 6 | Skyblock classique, ou RPG avec stats et forge poussée ? | Classique d'abord, forge au Lot 9, pas de stats au départ |

**À décider avant le lot concerné :**

| N° | Question | Lot | Ma recommandation |
|---|---|---|---|
| 7 | Nombre d'îles de départ : 1 ou 3 ? | 1 | 3 |
| 8 | Taille d'équipe maximale ? | 1 | 8 |
| 9 | Rythme : niveau 8 en 30 heures, plus court, plus long ? | 2 | 30 heures, à confirmer en bêta |
| 10 | Une seule monnaie, ou une seconde pour les événements ? | 4 | Une seule au départ |
| 11 | Boutique maison ou EconomyShopGUI ? | 4 | Maison : objets Nexo, notre interface, prix partagés |
| 12 | Golems maison ou AxMinions ? | 8 | Maison, si l'essai de charge passe |
| 13 | Les minions produisent-ils hors ligne ? | 8 | Oui, 25 %, 8 heures au plus |
| 14 | Remises à zéro par saisons ? | 12 | Non au début, classement hebdomadaire à la place |
| 15 | PvP ? | 11 | Aucun sur les îles |
| 16 | Combien de joueurs vises-tu en même temps ? | 0 | Dis-moi un chiffre : il fixe les plafonds |
| 17 | Joueurs Bedrock (mobile, console) ? | 1 | Non : nos menus et modèles reposent sur le pack Java |
| 18 | Boutique en argent réel ? | 12 | Cosmétiques seulement, après lecture des règles de Mojang : leur page n'a pas répondu, je n'ai pas pu les vérifier |
| 19 | Dépôt git distant privé, pour avoir une copie hors de cette machine ? | 0 | Oui, créé par toi |

## 10. Sources

Consultées le 2026-12-18 :

- Paper : [versions et support](https://fill-ui.papermc.io/projects/paper/version/1.21.11)
- SuperiorSkyblock2 : [code source](https://github.com/BG-Software-LLC/SuperiorSkyblock2), [jars](https://hub.bg-software.com/), [page Spigot](https://www.spigotmc.org/resources/87411/)
- BentoBox : [code source](https://github.com/BentoBoxWorld/BentoBox), [BSkyBlock](https://github.com/BentoBoxWorld/BSkyBlock/releases), [modules](https://docs.bentobox.world/en/latest/BentoBox/About/Addons/)
- Nexo : [versions prises en charge](https://docs.nexomc.com/version-support)
- Plugins de base : API de [Modrinth](https://modrinth.com), jars BentoBox compris (version de Java lue dans les fichiers)
