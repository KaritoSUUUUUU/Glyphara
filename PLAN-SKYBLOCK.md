# Plan : Glyphara, serveur Skyblock

Version 3, 2026-12-18 : résultats du Lot 0 sur Paper jetable (section 2.6). **Rien n'est installé sur le vrai serveur.**

Légende : **[vérifié]** = lu à la source (code, jar, API publique). **[à tester]** = à confirmer sur un Paper jetable ou en jeu. **[proposition]** = mon choix, modifiable.

## 1. En bref

- **Socle recommandé : SuperiorSkyblock2 2026.3.** Sa dernière version tourne sur Java 21. Celle de BentoBox exige Java 25.
- **Un plugin maison** par-dessus, pour ce qui fera la différence : interface, boutique, quêtes, golems-minions, forge, événements.
- **13 lots, de 0 à 12.** Une bêta fermée est possible dès la fin du Lot 5.
- **Deux styles de menus :** pages MC GUI pour les menus « vitrine », coffres pour les actions rapides.
- **Paper 1.21.11 pour démarrer**, migration en 26.x avant l'ouverture si ModelEngine et MC GUI suivent. Cette version n'est plus maintenue depuis le 2026-06-15 **[vérifié]**.

## 2. Le socle

### 2.1 Paper : 1.21.11 puis 26.x (décidé)

| | Rester en 1.21.11 | Passer en 26.x |
|---|---|---|
| Maintenance Paper | Arrêtée, donc plus de correctifs de sécurité **[vérifié]** | Active, dernière version 26.4.1 **[vérifié]** |
| Java | 21 | 25 minimum **[vérifié pour 26.4.1]** |
| Nexo | 1.26 installé, compatible **[vérifié]** | 1.26 va jusqu'à 26.2, il faut 1.29+ pour 26.3 et 1.31+ pour 26.4 **[vérifié]** |
| ModelEngine | 4.0.9 installé, fonctionne | **Non prouvée.** R4.2.0 publiée le 2026-12-15 **[vérifié]**, mais son API publique ne dit pas quelles versions elle accepte. À lire dans ton espace client |
| MC GUI | 1.21.11 est sa version minimale **[vérifié]** | Prise en charge annoncée jusqu'à 26.3 **[vérifié dans sa doc]** |
| Nos générateurs de textures et modèles | Calés sur le client 1.21.11 | À recaler et à revérifier |

**Décision : démarrer en 1.21.11, sans code lié à une version précise du serveur (NMS), et vérifier ModelEngine pendant le Lot 0.** S'il est compatible, migrer avant l'ouverture : changer de version coûte peu sur des îles vides, beaucoup sur des îles habitées.

### 2.2 BentoBox + BSkyBlock ou SuperiorSkyblock2

| Critère | BentoBox + BSkyBlock | SuperiorSkyblock2 |
|---|---|---|
| Licence | EPL-2.0 **[vérifié]** | GPL-3.0 **[vérifié]** |
| Prix | Gratuit | Gratuit |
| Dernière version | BentoBox 3.26.0 et BSkyBlock 1.21.0, 2026-12-12 **[vérifié]** | 2026.3, 2026-10-04 ; code modifié le 2026-12-17 **[vérifié]** |
| Paper 1.21.11 | Déclaré compatible **[vérifié]** | Module compilé pour 1.21.11 **[vérifié]** |
| **Sur Java 21** | **Bloqué à BentoBox 3.16.2 (mai 2026) et BSkyBlock 1.20.0** : Java 25 exigé à partir de 3.18 et 1.21 **[vérifié dans les jars]** | **Dernière version utilisable** **[vérifié sur Paper jetable]** |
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

**Décision : SuperiorSkyblock2.** Trois raisons :

1. La version à jour tourne sur ton Java actuel. Avec BentoBox, tu partirais sur une version déjà abandonnée, ou tu passerais d'abord en Java 25.
2. Générateurs, améliorations, valeur, missions et banque partagent la même île et les mêmes menus. Avec BentoBox, il faudrait assembler et suivre au moins 6 modules.
3. Son API couvre tout ce que notre plugin doit brancher.

**Ses limites, à connaître :**

- Les auteurs ne garantissent aucune mise à jour (c'est écrit dans leur README). Parade : licence libre, et toutes nos règles de jeu dans notre plugin, derrière une interface `Iles`.
- Son connecteur Nexo est compilé avec Nexo 0.9, alors que tu as la 1.26. Les deux démarrent ensemble sans erreur **[vérifié]**. Le comptage des blocs Nexo dans la valeur de l'île se teste au Lot 3, avec nos premiers blocs.
- Les jars viennent du site de l'éditeur, pas de GitHub. Je noterai la somme SHA-256 de chaque jar installé.

**Quand changer d'avis :** si tu passes tout de suite en Java 25, l'avantage n° 1 disparaît. BentoBox redevient alors un vrai concurrent, avec un suivi plus régulier.

### 2.3 Plugins de base

Versions testées ensemble sur Paper 1.21.11 et Java 21 **[vérifié]**, sauf RoseStacker et GrimAC.

**Attention aux mises à jour :** « compatible 1.21.11 » ne veut pas dire « compatible Java 21 ». WorldEdit 7.4.3 et suivants exigent Java 25 et ne démarrent pas ici. Tout nouveau jar passe donc d'abord par le Paper jetable.

| Besoin | Plugin | Version | Avis |
|---|---|---|---|
| Grades et permissions | LuckPerms | 5.5.95 | Indispensable |
| Passerelle économie | VaultUnlocked | 2.21.0 | Indispensable, remplace Vault. Fonctionne avec EssentialsX et SuperiorSkyblock2 |
| Économie et commandes de base | EssentialsX | 2.22.0 | Pratique pour démarrer. Son support de 1.21.11 peut s'arrêter |
| Édition du spawn | WorldEdit | **7.4.2** | Indispensable. Dernière version pour Java 21 |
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
      ├ Nexo (items, fonds de coffres, HUD) et ModelEngine (golems, boss)
      ├ MC GUI (pages « vitrine », murs de classement), facultatif
      └ Glyphara, un seul jar, un module activable par fonction
          noyau (config, menus à deux afficheurs, textes) · interface · boutique · quetes
          golems · forge · marche · evenements · pnj
```

**Un seul jar [proposition].** SAO en avait quatre, avec du code recopié de l'un à l'autre et des versions à synchroniser à chaque lot. Quatre interfaces isolent l'extérieur : `Iles`, `Economie`, `Objets`, `Pages`. Changer de socle, d'économie ou de système de pages ne touchera qu'elles.

**Trois mondes :** `spawn` (vide, construit à la main), celui des îles (créé par SuperiorSkyblock2) et `evenements` (arènes). Le monde principal doit être un monde vide : aujourd'hui `server.properties` demande un monde vanilla `world`.

### 2.5 MC GUI : les menus « vitrine »

[MC GUI](https://github.com/resourcepack-ai/mcgui) 0.9.1 affiche des pages HTML et CSS en plein écran ou sur des murs, sans mod côté joueur. Licence AGPL-3.0. Faits lus dans son code et sa documentation le 2026-12-18 **[vérifié]**, sauf mention.

**Qui affiche quoi :**

| Page MC GUI | Menu en coffre |
|---|---|
| Boutique (achat), quêtes et défis, améliorations d'île, profil, tutoriel, règles | Vente, tri, générateurs, coffres des golems, forge |
| Murs de classement des îles au spawn | Marché : il faut y déposer de vrais objets |

**Chaque page a aussi sa version coffre.** Notre plugin décrit un menu une seule fois (titre, entrées, prix, action), puis deux afficheurs le dessinent. Sans cela, il faudrait écrire et corriger chaque menu deux fois.

**Le repli en coffre :**

| Cas | Le serveur le sait ? | Ce qui se passe |
|---|---|---|
| Pack refusé ou en échec | **Oui** (`hasPack`) | Coffre, automatiquement |
| MC GUI absent ou en panne | **Oui** | Coffre, automatiquement |
| Joueur Bedrock | **Oui** | Coffre, automatiquement |
| **Shader actif (Iris, OptiFine)** | **Non** | Voir ci-dessous |

Un client ne dit jamais au serveur qu'un shader est actif. MC GUI affiche seulement un avertissement au joueur, dessiné par son propre client. Le repli **ne peut donc pas être entièrement automatique** pour les shaders. Solution retenue :

1. À sa première page, le joueur doit cliquer sur « Je vois bien cette page ».
2. S'il ferme sans cliquer, un message lui propose les menus en coffre, en un clic, et son choix est mémorisé.
3. `/menus page` et `/menus coffre` changent ce choix à tout moment.
4. L'avertissement de MC GUI est traduit et cite `/menus coffre`.

**Limites à respecter dans nos pages :**

- **Pas de saisie de texte.** Quantités par boutons, nom d'île par le chat.
- **Le joueur est assis pendant la lecture.** Son comportement face aux mobs et au vide est **[à tester]**.
- **Le flou est l'effet le plus coûteux**, et les animations doivent rester petites.

**Réglages imposés :**

| Réglage | Valeur | Raison |
|---|---|---|
| `resource-pack.mode` | `external` | Le pack ne part pas chez leur hébergeur |
| `telemetry` | `false` | Par défaut, envoie toutes les 30 minutes un identifiant, le nombre de joueurs et les noms des plugins qui l'utilisent |
| `import-url` | vide | L'import envoie le port, le MOTD et le nom du joueur à mcgui.dev |
| `allow-web` | `false` | Nos pages n'utilisent que des fichiers locaux |

**Pack : choix B, le pack séparé** (résultats en section 2.6). Comparaison de départ :

| | A. Fusionné dans le pack Nexo | B. Pack séparé |
|---|---|---|
| Téléchargement | Un seul pack, envoyé par Nexo | Deux packs, le second depuis `packs.karito.fr` |
| Mise à jour de MC GUI | À refaire à chaque fois | À republier à chaque fois |
| Conflit possible | Nexo doit garder les shaders de MC GUI | Le pack MC GUI doit rester au-dessus |

**Conflit de shader de texte :** peu probable. Le pack Nexo sauvegardé le 2026-11-04 ne remplace que des shaders d'entités, et notre HUD n'en utilise aucun, seulement des polices **[vérifié]**. Le rendu final demande un vrai client **[à tester par toi]**.

**Licence :** on ne modifie **jamais** MC GUI. Notre plugin reste séparé : il compile contre son API sans rien en copier, et sa documentation cite MC GUI avec un lien. C'est la condition écrite dans leur `NOTICE.md`.

**Maturité :** dépôt ouvert le 2026-11-13, version 0.9, deux auteurs. C'est pourquoi aucun menu ne doit dépendre de lui seul.

### 2.6 Résultats du Lot 0 (Paper jetable, 2026-12-18)

Paper 1.21.11 build 133, Java 21, joueurs simulés. Un joueur simulé parle le vrai protocole, mais **n'affiche rien** : le rendu reste à voir par toi.

**Le socle fonctionne :**

- Les 8 plugins démarrent avec Nexo 1.26, sans erreur bloquante.
- Une île se crée en 0,2 seconde. Île, équipe et argent survivent au redémarrage.
- Un joueur arrive sur la plateforme du spawn et ne peut rien y casser.
- Une seule ligne d'erreur, sans effet constaté : `No key layers in MapLike[{}]`, à la création du monde vide des îles.

**MC GUI et le pack :**

| Façon d'envoyer le pack | Pack accepté | Pack refusé |
|---|---|---|
| Fusionné dans Nexo, envoyé avant l'entrée en jeu (réglage par défaut de Nexo) | Page ouverte | **Page ouverte quand même : le repli en coffre ne marche pas** |
| Fusionné, envoyé après l'entrée en jeu | Page ouverte | Refus vu, aucune page |
| **Séparé, envoyé par MC GUI** | Page ouverte | Refus vu, pack proposé une seconde fois |

La fusion elle-même est correcte pour toutes les versions, d'après le contrôle de MC GUI. Mais Paper ne transmet pas la réponse d'un joueur qui n'est pas encore entré. MC GUI suppose alors que le pack est là. **D'où le choix du pack séparé.** Il pèse 164 Ko et reste identique d'un démarrage à l'autre.

**Coût de MC GUI avec 30 joueurs :**

| Situation | Durée d'un tick (moyenne sur 10 s) | Processeur du serveur |
|---|---|---|
| Aucune page | 0,9 ms | 0,2 cœur |
| 30 pages ouvertes, pointeur immobile | 1,2 ms | 0,25 cœur |
| 30 pages ouvertes, pointeurs toujours en mouvement | 2,5 ms | **2,9 cœurs** |

Un tick dispose de 50 ms : le jeu n'est pas menacé. Le dernier cas est volontairement extrême, mais il occupe la moitié de la machine. MC GUI est donc limité à 3 threads de calcul (`cpu-threads: 3`). L'effet de cette limite sur la fluidité des pages n'est pas mesuré.

**Pas encore vérifié :**

- Le rendu des pages, le HUD à côté et l'avertissement sous shader : il faut un vrai client (Lot 0b).
- Le joueur assis face aux mobs et au vide.
- ModelEngine, BlueMap, Chunky et ChunkyBorder avec le reste : leurs jars n'étaient pas sur le Paper jetable.
- La charge réelle : les îles d'essai étaient presque vides.

**Décision MC GUI : oui sous réserve.** Rien ne bloque côté serveur. L'essai avec ton client (Lot 0b) tranche son entrée au Lot 1.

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
| Système de stats Attaque, Défense, Vitesse | **Écarter pour l'instant** | Skyblock classique : pas de stats au départ. À revoir au Lot 9 |
| Stats dans la grille de craft 2×2 | **Écarter** | Le joueur a besoin de cette grille au début |
| Protection « ni casse ni pose » | **Écarter** | L'inverse du Skyblock |
| Faim et régénération maison (`Survie`) | **Écarter** | La nourriture vanilla fait partie du jeu |
| Classes, Link Start, packs d'inventaire par classe | **Écarter** | Pas de classes |
| Zones d'apparition et analyse de carte | **Écarter** | Pas de monde ouvert |
| `SAOCore.java` | **Écarter** | Un fichier de 92 Ko qui mélange tout : on réécrit un noyau propre |

**Attention au nom :** les textures et textes qui citent Sword Art Online ou Aincrad ne doivent pas passer dans le Skyblock. C'est la marque d'un tiers, et ce serait confus avec un projet en pause.

## 5. Les lots

Même méthode que SAO : aperçus, ton accord, code et tests, répétition sur faux serveur, puis **tu déploies**.

| Lot | Contenu | MC GUI | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **0. Socle** (prêt à déployer) | Essai sur Paper jetable, spawn vide, plugins de base, scripts adaptés. Compatibilité 26.x | **Lot 0b** : MC GUI seul, pour l'essai avec ton client | Démarrage sans erreur, une île créée | Archivage SAO, pour le déploiement seulement |
| **1. Style et île de départ** | Charte graphique, 3 îles, menu de création, textes français | **Menus à deux afficheurs, `/menus`, pages tutoriel et règles** | Planche de style, vues 3D des îles, les 2 pages | 0 |
| **2. Générateurs** | 8 niveaux, menu d'amélioration, effets. Plafonner l'équipe à 8 (le module d'améliorations monte plus haut) | Page améliorations d'île | Table de la section 3.2, menu | 1 |
| **3. Niveau d'île** | Valeurs des blocs, classements | Murs de classement au spawn | Tableau des valeurs | 2 |
| **4. Boutique** | Prix, `/vendre`, PNJ marchand et guide | Page boutique (achat) | Prix et simulation d'économie | 1 |
| **5. Quêtes** | Tutoriel, 5 branches, défis du jour | Page quêtes et défis | Liste complète des quêtes | 2, 3, 4 |
| **→ Bêta fermée** | 5 à 10 joueurs, une à deux semaines | Qui utilise quoi, coût réel | Réglage des chiffres | 5 |
| **6. Interface** | HUD, menu principal, tous les fonds de coffres | Page profil | Aperçus « Comme en jeu » | 1, bêta |
| **7. Spawners** | Empilement, limites, boutique | | Essai de charge | 4 |
| **8. Golems-minions** | Essai de charge d'abord, puis 4 golems | | Aperçus, résultat de charge | 4 |
| **9. Forge** | Outils et armures par paliers, minerai maison | | Aperçus et recettes | 4 |
| **10. Marché** | Ventes entre joueurs, taxe, historique | | Menus, tests anti-duplication | 4 |
| **11. Événements** | 3 événements, boss hebdomadaire | Murs d'annonce | Aperçus du boss | 6, 9 |
| **12. Ouverture** | Anti-triche, sauvegardes automatiques, règles, charge finale, **migration 26.x** | Charge avec pages ouvertes | Liste de contrôle d'ouverture | tout |

**MC GUI entre donc au Lot 1**, après la décision du Lot 0. Ensuite, chaque page arrive avec sa fonction.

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
| Paper 1.21.11 sans correctifs | Pas de code NMS, migration prévue au Lot 12 au plus tard |
| Connecteur Nexo de SuperiorSkyblock2 trop ancien | Démarre sans erreur (Lot 0). Comptage des blocs testé au Lot 3, sinon on les déclare par l'API |
| MC GUI abandonné, cassé par une mise à jour ou trop lourd | Version coffre de chaque menu, interface `Pages`, version figée par SHA-256 |
| Joueur sous shader bloqué devant une page vide | Page de vérification, `/menus coffre`, avertissement traduit |
| Golems trop lourds à afficher | Essai de charge avant le code, deux plans B |
| Économie qui s'emballe | Simulation, test anti-boucle, bêta avant l'ouverture |
| Duplication d'objets | Tests dédiés au marché et aux minions, CoreProtect |
| Mémoire : 11 Go pour toute la machine, panel et base compris | Mesure avec spark à chaque lot, plafonds par île |
| Perte de données | Sauvegarde automatique hors du disque du serveur (Lot 12, plus tôt si possible) |

## 8. Avant de déployer le Lot 0

1. Lancer l'archivage d'Aincrad (`archiver-aincrad.sh --executer`).
2. **Laisser le serveur arrêté** ensuite, sinon Paper crée un monde vanilla `world`.
3. ~~Répondre aux questions 1 à 6.~~ Fait le 2026-12-18.
4. Aperçu, sans rien modifier : `sudo bash /home/karito/skyblock/deploy.sh lot0-socle`
5. Si la liste convient, serveur arrêté : la même commande avec `--executer`.
6. Suivre les étapes affichées à la fin, puis faire de même avec `lot0b-mcgui`.

Le retour arrière se lance avec la commande affichée à la fin du déploiement.

## 9. Décisions

**Prises le 2026-12-18 :**

| N° | Sujet | Décision |
|---|---|---|
| 1 | Version | Paper 1.21.11, migration avant l'ouverture si ModelEngine et MC GUI suivent |
| 2 | Socle | SuperiorSkyblock2 |
| 3 | Essais | Paper jetable dans le dossier temporaire, jamais sur le vrai serveur |
| 4 | Nom du serveur et du plugin | **Glyphara** |
| 5 | Univers | Ruines, golems et magie |
| 6 | Genre | Skyblock classique, forge au Lot 9, pas de stats au départ |
| 7 | Îles de départ | 3 |
| 8 | Équipe | 8 membres au plus |
| 9 | Rythme | Niveau 8 en 30 heures, à confirmer en bêta |
| 10 | Monnaie | Une seule au départ |
| 11 | Boutique | Maison, page MC GUI et version coffre |
| 12 | Golems | Maison si l'essai de charge passe, sinon AxMinions |
| 13 | Production hors ligne | 25 %, 8 heures au plus |
| 15 | PvP | Aucun sur les îles |
| 17 | Bedrock | Non |
| 19 | Copie du dépôt | Dépôt distant privé, à créer par toi |

**Où j'hésite encore :**

| N° | Question | Pourquoi | En attendant |
|---|---|---|---|
| 16 | Combien de joueurs en même temps ? | Toi seul le sais. Le chiffre fixe les limites par île et la mémoire | Je dimensionne pour 30 |
| 14 | Des saisons avec remise à zéro ? | Elles relancent l'intérêt mais effacent le travail des joueurs. À annoncer avant l'ouverture, pas après | Pas de saison, classement hebdomadaire |
| 18 | Boutique en argent réel ? | Je n'ai pas pu lire les règles de Mojang : leur page n'a pas répondu | Aucune boutique |

## 10. Sources

Consultées le 2026-12-18 :

- Paper : [versions et support](https://fill-ui.papermc.io/projects/paper/version/1.21.11)
- SuperiorSkyblock2 : [code source](https://github.com/BG-Software-LLC/SuperiorSkyblock2), [jars](https://hub.bg-software.com/), [page Spigot](https://www.spigotmc.org/resources/87411/)
- BentoBox : [code source](https://github.com/BentoBoxWorld/BentoBox), [BSkyBlock](https://github.com/BentoBoxWorld/BSkyBlock/releases), [modules](https://docs.bentobox.world/en/latest/BentoBox/About/Addons/)
- Nexo : [versions prises en charge](https://docs.nexomc.com/version-support)
- MC GUI : [code et documentation](https://github.com/resourcepack-ai/mcgui), version 0.9.1
- ModelEngine : [versions publiées](https://mvn.lumine.io/repository/maven-public/com/ticxo/modelengine/ModelEngine/maven-metadata.xml)
- Plugins de base : API de [Modrinth](https://modrinth.com), jars BentoBox compris (version de Java lue dans les fichiers)
