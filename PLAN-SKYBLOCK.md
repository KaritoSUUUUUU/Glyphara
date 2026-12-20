# Plan : Glyphara, serveur Skyblock

Version 4, **validée le 2026-12-18** : contenu longue durée (sections 3.8 à 3.17) et nouvel ordre des lots (section 5). Modifiée le 2026-12-18 : première version du wiki avancée au Lot 2.

État du serveur : Lots 0, 0b et 1 **déployés** le 2026-12-18 d'après leurs journaux, **Lot 2 en jeu** le 2026-12-19 d'après l'utilisateur. Essai de MC GUI avec un vrai client : bon, avec et sans shader.

Légende : **[vérifié]** = lu à la source (code, jar, API publique). **[à tester]** = à confirmer sur un Paper jetable ou en jeu. **[proposition]** = mon choix, modifiable.

## 1. En bref

- **Socle recommandé : SuperiorSkyblock2 2026.3.** Sa dernière version tourne sur Java 21. Celle de BentoBox exige Java 25.
- **Un plugin maison** par-dessus, pour ce qui fera la différence : interface, boutique, quêtes, golems-minions, forge, événements.
- **19 lots, de 0 à 18, en trois étapes :** bêta fermée après le Lot 6, ouverture après le Lot 14, puis une mise à jour toutes les 3 à 4 semaines.
- **Contenu longue durée :** paliers d'île, métiers, collections, runes, grimoire, boss, donjons, et un wiki en jeu qui s'écrit tout seul.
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
| Empilement des mobs et spawners | RoseStacker | 1.5.42 | Lot 8, connecteur SuperiorSkyblock2 présent |
| Anti-triche | GrimAC | 2.3.74 | Lot 14, réglage long |
| Mesure des performances | spark | fourni par Paper | Déjà là : aucun jar spark dans `plugins/` |

**Pas retenus au départ :**

- **Hologrammes et PNJ :** SAONPC et les entités d'affichage suffisent.
- **EconomyShopGUI (7.4.0) et AxMinions (1.0.21) :** compatibles et gratuits. Ce sont les plans B des Lots 4 et 10.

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
          noyau (config, menus à deux afficheurs, textes, compteurs, données, bonus)
          interface · boutique · quetes · paliers · metiers · collections · wiki · advancements
          golems · forge · runes · marche · evenements · social · pnj
          grimoire · boss · sets · donjons
```

**Un seul jar [proposition].** SAO en avait quatre, avec du code recopié de l'un à l'autre et des versions à synchroniser à chaque lot. Cinq interfaces isolent l'extérieur : `Iles`, `Economie`, `Objets`, `Pages`, `Donnees`. Changer de socle, d'économie ou de système de pages ne touchera qu'elles.

**Trois mondes :** `spawn` (vide, construit à la main, monde principal depuis le Lot 0), celui des îles (créé par SuperiorSkyblock2) et `evenements` (arènes et donjons).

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

**Le joueur sait pourquoi il a le coffre (Lot 2).** Un message du chat donne la raison, une fois par raison et par connexion, et à chaque `/menus page` : choix mémorisé, pack refusé, pack en échec, pack pas encore chargé, page impossible à cet endroit, MC GUI absent. Textes dans `textes/messages.yml`, clés `coffre-…`.

**Pack refusé : `/mcgui pack` ne suffit pas.** Le réglage « Packs de ressources : Désactivés » est gardé par le jeu, sur chaque PC et pour chaque serveur : le client refuse alors tout seul, sans rien demander. Répondre « Non » à la proposition du pack le met aussi sur Désactivés. Seul remède : Multijoueur, Modifier, Packs de ressources : Activés, puis se reconnecter.

**Sortir d'une page (plugin 1.1.1).** Échap ouvre le menu pause par-dessus la page, et le client n'en dit rien au serveur : **ni l'ouverture ni le retour du menu pause ne sont détectables**. `PagesHtml.toutes` ajoute donc les mêmes sorties à toutes les pages, sans exception **[vérifié]** sur Paper jetable :

| Sortie | Détail |
|---|---|
| Bouton « Fermer », en haut à droite | `data-action="close"` |
| Touche Q | Le serveur reçoit des actions, pas des lettres. « Jeter » (Q en QWERTY, A en AZERTY) passe par `data-key="q"` ; « aller à gauche » (A en QWERTY, Q en AZERTY) est lu par notre plugin, car MC GUI ignore toujours le premier appui de déplacement après l'ouverture. La touche marquée Q ferme donc sur les deux claviers. Le jeu jette aussi l'objet tenu : le plugin annule ce jet pendant 5 ticks |
| Shift | Ferme toujours, MC GUI le fait lui-même. Rappel en bas de chaque page |
| Inventaire ouvert (E) puis refermé (E ou Échap) | Le client prévient quand l'inventaire se referme : le plugin ferme la page à ce moment-là |

MC GUI ne peut pas capter E. F ferme aussi la page, sans que nous l'ayons demandé.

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

**Décision MC GUI : oui, il entre au Lot 1.** Rien ne bloque côté serveur, et l'essai avec un vrai client est bon, sans shader comme avec un shader sous Lunar (2026-12-18).

## 3. Gameplay

Tous les chiffres sont une **première base**, à régler en bêta.

### 3.1 Île de départ

- **3 îles au choix**, même difficulté, décor différent : Prairie, Désert, Mycélium. Surface, terre, bois et coffre sont égaux, contrôlés par `design/iles/iles.py`.
- **Biomes proposés :** plaines, savane, forêt sombre. Les vrais biomes désert et champignon priveraient ces îles de bétail ou de monstres. Sable et mycélium ne se labourent pas : ces deux îles ont un potager d'herbe.
- **Décor commun :** un golem endormi, une arche brisée et une rigole prête pour le premier générateur.
- **Contenu :** un arbre, 1 seau de lave, 2 glaces, de quoi planter et un coffre. Le PNJ guide arrive avec les autres PNJ, au Lot 4.
- **Taille :** 50 × 50 blocs au départ, jusqu'à 200 × 200 par améliorations.
- **Nether :** débloqué par quête, au palier d'île 5 (section 3.13). **End :** plus tard, avec un événement.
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
- **Départ (Lot 2) :** finir le tutoriel donne **$500**, une seule fois par joueur : exactement le prix du niveau 2. Le niveau 3 coûte $1 500 de plus et attend la boutique. Réglable dans `config.yml`, `tutoriel.recompense`.
- **Une seule source :** les taux et les prix vivent dans `SuperiorSkyblock2/modules/upgrades/config.yml`. Le menu et le wiki les relisent.
- **Autres améliorations de SuperiorSkyblock2** (entonnoirs, cultures, spawners, butin, membres, taille, wagonnets) : retirées au Lot 2, leurs prix par défaut n'ont jamais été validés. Elles reviendront avec les paliers d'île (Lot 3). D'ici là : 4 membres par île.
- **Plus tard :** un minerai maison Nexo au niveau 8, matière première de la forge. Le connecteur reconnaît les blocs Nexo, leur génération reste **[à tester]**.

### 3.3 Niveau d'île et classement

- **Niveau = valeur des blocs posés.** Seuls comptent les blocs listés, avec un rendement décroissant pour éviter le mur de 10 000 blocs identiques.
- **Les blocs empilés comptent**, ce qui évite les tours géantes et garde le serveur fluide.
- **Classements :** niveau, valeur, et un classement de la semaine remis à zéro, pour laisser une chance aux nouveaux.
- **Récompenses :** cosmétiques et titres, pas de puissance.

**Réglages du Lot 3** (`valeurs.yml` et `paliers.yml` du plugin, images dans `apercus/lot3/`) **[validé le 2026-12-20]** :

- **100 points font un niveau.** Les blocs de l'île de départ ne comptent pas : tout le monde commence à 0.
- **Rendement décroissant :** un même bloc compte plein jusqu'à 1 000, à moitié jusqu'à 5 000, puis plus du tout. SuperiorSkyblock2 ne sait pas le faire, notre plugin calcule le niveau à partir de son comptage des blocs.
- **Valeurs alignées sur la vente :** environ 2 points par $1 de minerai, quel que soit le minerai. Minerais bruts, dalles et blocs absents de la liste valent 0.
- **Deux classements au lieu de trois :** niveau d'île, et niveaux gagnés depuis lundi. « Valeur » donnerait le même ordre que « niveau ».
- **La semaine se compte depuis le plus haut niveau déjà atteint :** casser ses blocs le dimanche et les reposer le lundi ne fait rien gagner.
- **SuperiorSkyblock2 ne compte que les blocs de `block-values/worth.yml`**, écrit par `outils/valeurs_superior.py` à partir de `valeurs.yml`. Si la liste change, chaque île est recomptée une fois, l'une après l'autre.

### 3.4 Quêtes et défis

| Type | Exemple | Rôle |
|---|---|---|
| Tutoriel, 12 étapes | Premier générateur, première vente, premier ami | Apprendre en jouant |
| Progression, 5 branches | Mineur, Fermier, Pêcheur, Chasseur, Bâtisseur | Objectif des 30 premières heures |
| Défis du jour, 3 par jour | Vendre 500 blés | Raison de revenir |
| Défi d'île de la semaine | 20 000 blocs minés ensemble | Jouer en équipe |

Le tutoriel et les branches passent par les missions de SuperiorSkyblock2. Les défis du jour et de la semaine sont à nous. Leur détail est en section 3.14.

### 3.5 Économie et boutique

Une seule monnaie. La règle : **tout ce qui crée de l'argent doit avoir en face de quoi le dépenser.**

| Entrées | Sorties |
|---|---|
| Vente de minerais et récoltes | Générateurs et améliorations d'île |
| Quêtes et défis | Boutique : blocs de décoration, graines, spawners |
| Minions | Minions, niveaux et carburant |
| Événements | Forge, taxe du marché (5 %) |
| | Gravure de runes, respec du grimoire, paliers d'île, Grand Glyphe |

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

- **5 niveaux :** vitesse et stockage. **Limite par île :** 3 à partir du palier d'île 4, 12 au maximum.
- **Hors ligne :** production réduite à 25 %, plafonnée à 8 heures, calculée au retour. Rien ne tourne sans joueur.
- **Coût d'affichage :** 13 os par golem **[vérifié]**, donc environ 156 éléments animés pour une île pleine. Un essai de charge décide avant de coder le reste **[à tester]**. Plan B : modèles simplifiés sans animation, ou AxMinions.

### 3.7 Spawners, coopération, marché, événements

| Sujet | Proposition |
|---|---|
| **Spawners** | Vache, mouton, poulet, zombie, squelette, blaze. Achetés ou gagnés en quête, empilables, limite par île |
| **Équipe** | 4 membres au départ, 8 au maximum. Rôles et permissions par rôle |
| **Coop** | Invité temporaire avec accès limité, retiré à la déconnexion |
| **Visites** | Île publique ou privée, points d'arrivée, notes |
| **Marché** | `/marche` : prix fixe, 48 heures, 5 % de taxe, objets maison compris. Devient l'hôtel des ventes, section 3.14 |
| **Événements** | Toutes les 2 heures, 10 minutes. Détail en section 3.14 |
| **PvP** | Aucun sur les îles. Éventuellement une arène |

### 3.8 Contenu longue durée : vue d'ensemble **[validé]**

Les sections 3.8 à 3.17 datent de la version 4, validée le 2026-12-18.

**Comment lire le tableau :**

- **Rétention :** mon jugement, pas une mesure. La mesure viendra de nos propres chiffres (section 3.17).
- **Effort :** voir l'échelle sous le tableau.
- **Lot :** nouvelle numérotation, section 5.

| Système | Intérêt pour la rétention | Effort | Dépend de | Lot |
|---|---|---|---|---|
| **Compteurs et données joueur** (socle commun) | Aucun seul, mais tout le reste s'y branche | M | Rien | 1 |
| **Paliers d'île** | **Fort**, dès le 1er jour : toujours un prochain but visible | S | Générateurs, niveau d'île | 3 |
| **Quêtes du jour et de la semaine, série** | **Fort**, chaque jour : la raison de se reconnecter | M | Compteurs, boutique | 5 |
| **Wiki en jeu** | Moyen : il évite surtout les départs par incompréhension | M | Menus à deux afficheurs | 2, puis 6 |
| **Advancements** | Moyen : guide au début, chasse aux secrets ensuite | M | Compteurs, quêtes | 6, puis chaque lot |
| **Métiers** | **Fort**, sur des mois | M | Compteurs, spawners | 9, 11, 15 |
| **Collections** | **Fort**, sur des mois, pour peu de code | S | Compteurs, boutique, spawners | 9 |
| **Runes et outils évolutifs** | **Fort** : un objet à soi, qu'on ne veut pas abandonner | L | Forge, métiers | 11 |
| **Hôtel des ventes** | **Fort** s'il y a du monde, faible à moins de 10 joueurs | L | Boutique, base de données | 12 |
| **Marchand ambulant** | Moyen : deux minutes par jour, très rentable | S | Boutique, PNJ | 12 |
| **Événements planifiés** | Moyen à fort : rassemble les joueurs à la même heure | M | Compteurs | 13 |
| **Classements, titres, cosmétiques** | Moyen : moteur des joueurs avancés | M | Niveau d'île, collections | 3, 13 |
| **Grimoire runique** | **Fort** : des choix, donc des façons de jouer différentes | M | Compteurs, métiers | 15 |
| **Golems anciens** | **Fort** : rendez-vous de groupe | L | Runes, événements | 16 |
| **Sets élémentaires et reliques** | **Fort** pour les avancés | L, surtout du dessin | Runes, golems anciens | 17 |
| **Donjons runiques** | **Très fort**, et le plus cher | XL | Golems anciens, sets | 18 |

**Échelle d'effort**, calée sur la taille réelle des plugins SAO (forge : 4 000 lignes, mobs et boss : 7 800, tests compris) :

| | Code | Mon temps de travail | Tes validations |
|---|---|---|---|
| **S** | moins de 800 lignes | moins de 30 min | 1 |
| **M** | 800 à 2 000 | 30 min à 1 h | 1 à 2 |
| **L** | 2 000 à 4 000 | 1 à 2 h | 2 à 3, dont les aperçus |
| **XL** | plus de 4 000 | 2 à 4 h, en plusieurs lots | 4 et plus |

Ces temps sont des ordres de grandeur. **Le calendrier dépend surtout de tes validations et des essais en jeu**, pas du code.

#### Trois règles communes

**1. Un système, une récompense.** Miner un bloc de fer fera avancer une quête, une collection, un métier, un outil et le grimoire. Si chacun donne de l'argent et du minage en plus, ils se ressemblent tous et l'économie s'emballe. Chacun a donc son rôle :

| Système | Question du joueur | Ce que lui seul donne |
|---|---|---|
| Paliers d'île | Que puis-je débloquer ? | L'accès aux systèmes |
| Quêtes | Que faire ce soir ? | Argent en une fois, poussière runique |
| Collections | Qu'ai-je amassé ? | Recettes, et un petit bonus sur la ressource collectée |
| Métiers | En quoi suis-je bon ? | Bonus de production, spécialité |
| Grimoire | Comment je joue ? | Talents passifs, au choix |
| Équipement | Avec quoi ? | Effets actifs des runes et des sets |
| Advancements | Qu'ai-je découvert ? | Titres, cosmétiques, petits cadeaux uniques |

**2. Un plafond de puissance.** Tous les bonus passent par un seul calculateur, qui les **additionne** puis les plafonne :

| Bonus total | Plafond de départ |
|---|---|
| Récolte et minage doublés | +60 % |
| Prix de vente | +15 % |
| Dégâts aux monstres | +80 % |
| Vitesse des golems | +40 % |

- Au plafond de minage, le générateur 8 arrive vers 20 heures au lieu de 31,5. La simulation sera relancée à chaque lot.
- **Le test anti-boucle de la boutique (section 3.5) devra compter le bonus de vente au plafond.** Sinon, un objet sans danger aujourd'hui devient une planche à billets le jour où le métier donne +15 %.
- Pas de stats Attaque ou Défense : uniquement des effets lisibles (« 8 % de chance de doubler le minerai »).

**3. Compter dès le Lot 1.** Un seul module enregistre les actions (bloc miné, récolte, mob, pêche, vente, fabrication), et tous les systèmes le lisent. Les collections, les métiers et l'essence du grimoire seront donc **rétroactifs** : personne ne perdra ses heures de bêta ou de début de serveur.

- **Ne comptent pas :** les blocs posés puis recassés, les cultures pas mûres, la production des golems, un joueur AFK.
- **Stockage :** SQLite local, écriture groupée en arrière-plan. Un événement par bloc miné ne doit jamais écrire sur le disque.

**Fichiers de réglage :** `paliers.yml`, `quetes.yml`, `collections.yml`, `metiers.yml`, `grimoire.yml`, `runes.yml`, `outils.yml`, `sets.yml`, `reliques.yml`, `boss.yml`, `donjons.yml`, `evenements.yml`, `marche.yml`, `marchand.yml`, `titres.yml`, `advancements.yml`, `bonus.yml` (plafonds). Un fichier invalide est refusé avec la liste des erreurs, et l'ancien reste actif : c'est le fonctionnement de SAOStuff, à reprendre.

### 3.9 Advancements : l'onglet « Glyphara »

**Fonctionnement :**

1. `advancements.yml` décrit l'arbre : id, parent, icône, titre, description, condition, récompense.
2. Un script en tire le datapack, contrôle l'arbre et dessine un aperçu.
3. Le lot pose le datapack dans `spawn/datapacks/`.
4. Notre plugin valide les conditions à partir des compteurs, et donne la récompense.

**50 advancements**, ajoutés au fil des lots. La liste complète sera validée avec chaque lot.

| Branche | Nombre | Exemples |
|---|---|---|
| **Débuts** | 8 | *Le vide sous les pieds* (créer son île), *Première étincelle* (premier générateur), *Marché conclu* (première vente) |
| **Île** | 9 | *L'îlot s'étire* (premier agrandissement), *À plusieurs* (inviter un ami), *Gardien de pierre* (premier golem) |
| **Runes** | 9 | *Trait maladroit* (graver une rune), *Trois voix* (trois runes sur un outil), *Langue ancienne* (rune Ancienne) |
| **Golems et donjons** | 9 | *Il a bougé* (réveiller un golem ancien), *Sans une égratignure*, *Plus bas encore* |
| **Collections et métiers** | 9 | *Mille pierres*, *Main sûre* (métier 25), *L'étagère est pleine* |
| **Secrets** | 6 | Invisibles jusqu'à leur obtention, absents du wiki |

**Points techniques :**

- **Format :** le fond de l'onglet, l'icône et les conditions ont été lus dans le client 1.21.11 **[vérifié]**. Le script visera une version de Minecraft donnée, car le format peut changer en 26.x.
- **Progression visible :** un advancement « 1 000 pierres » découpé en 10 étapes affichera sa barre **[à tester]**.
- **Icônes maison :** possibles avec nos modèles Nexo **[à tester]**. Sans le pack, l'icône serait cassée : icônes vanilla pour la branche Débuts.
- **Onglets vanilla : à masquer.** Beaucoup sont irréalisables dans le vide. Attention, il ne faut pas désactiver tout `minecraft` : 1 459 advancements vanilla servent au livre de recettes **[vérifié]**. On filtrera seulement les cinq onglets **[à tester]**.
- **Récompense donnée une seule fois :** le plugin garde sa propre liste. Si l'inventaire est plein, elle attend dans la boîte de récompenses (section 3.17).
- **Modifier un titre** demande de relancer le script puis de redémarrer. Les récompenses, elles, se rechargent à chaud.

### 3.10 Collections

**Contenu de départ :** 9 minerais, 8 récoltes, le bois, le poisson et 6 mobs. Compteur **par joueur**, pour que chacun garde sa progression s'il change d'île.

**Tes paliers 50 / 250 / 1 000 / 5 000 ne conviennent pas à toutes les ressources.** Heures de minage nécessaires, en suivant les taux de la section 3.2 :

| Ressource | 50 | 250 | 1 000 | 5 000 |
|---|---|---|---|---|
| Pierre | moins de 0,1 h | 0,1 h | 0,5 h | **3 h** |
| Fer | 2 h | 3 h | 6 h | 18 h |
| Diamant | 13 h | 18 h | 28 h | 63 h |
| Émeraude | 22 h | 32 h | 44 h | **111 h** |

**Proposition :** garder tes quatre paliers, avec un `facteur` par ressource dans le YAML. Pierre × 10, émeraude × 0,5, et ainsi de suite. Objectif : le 4e palier entre 30 et 70 heures pour chaque minerai.

| Palier | Donne |
|---|---|
| 1 | Entrée au wiki avec sa progression, petit cadeau |
| 2 | Une recette (blocs compressés, outil, décoration) |
| 3 | Une recette importante, et un **bonus permanent sur cette seule ressource** (base : 5 % de chance de la doubler) |
| 4 | Un titre et un cosmétique |

Le bonus du palier 3 passe par le calculateur commun : il compte dans le plafond de la section 3.8. Les récompenses de chaque palier se règlent dans `collections.yml`.

### 3.11 Grimoire runique

**40 talents en 5 chapitres :** Extraction, Récolte, Chasse, Artisanat, Voyage. Un joueur ne peut en prendre qu'environ 60 % : c'est ce qui crée de vrais choix.

- **Essence :** gagnée par toutes les activités, avec un rendement réduit après une grosse journée. Elle ne s'échange pas et n'achète rien d'autre : ce n'est donc **pas une deuxième monnaie** (décision 10 respectée).
- **Talents :** 3 à 5 rangs, petits effets, et un talent majeur au bout de chaque chapitre. Exemple : *Filon bavard*, un minerai rare fait briller le suivant.
- **Respec :** la première est gratuite, puis le prix monte (5 000, 15 000, 40 000...) et redescend avec le temps. Bonne sortie d'argent.
- **Affichage :** page MC GUI dessinée comme un livre. Version coffre : un chapitre par page.

### 3.12 Équipement

**Établi runique.** Un bloc Nexo posé sur l'île, plus un au spawn. Le menu est un coffre, car on y dépose de vrais objets.

| Rareté | Emplacement requis | Source |
|---|---|---|
| Commune | 1er | Minage, marchand |
| Rare | 1er | Défis de la semaine, événements |
| Épique | 2e | Golems anciens |
| Ancienne | 3e, une seule par objet | Donjons |

**Les raretés arrivent par étapes :** Commune et Rare au Lot 11, Épique au Lot 16, Ancienne au Lot 18. Les 2e et 3e emplacements servent dès le Lot 11, car ils acceptent aussi les raretés inférieures.

**12 runes au départ :**

| Support | Runes |
|---|---|
| Pioche | *Veine* (minerai doublé), *Faille* (casse les blocs voisins), *Aimant* (butin direct dans le sac) |
| Houe | *Moisson* (replante), *Semis* (zone 3 × 3) |
| Arme | *Écho* (second coup affaibli), *Cendre* (brûlure), *Givre* (ralentit) |
| Armure | *Racine* (moins de recul), *Plume* (chutes), **Retour** (sauve du vide, puis longue recharge) |
| Tout outil évolutif | *Mémoire* (expérience d'outil en plus) |

- **Graver** coûte de la poussière runique et de l'argent. **Retirer** une rune coûte plus cher, mais ne la détruit pas.
- **Les enchantements vanilla restent.** Les runes s'y ajoutent.

**Outils évolutifs.** Pioche, hache, houe, canne et épée gagnent de l'expérience à l'usage, jusqu'au niveau 30. Les emplacements de rune s'ouvrent aux niveaux 5, 15 et 30, et l'apparence change aux mêmes niveaux.

**4 sets élémentaires :**

| Set | Élément | 2 pièces | 4 pièces |
|---|---|---|---|
| **Veilleur de Grès** | Terre | Moins de recul | Un coup mortel est absorbé, longue recharge |
| **Cœur de Braise** | Feu | Résistance au feu | Les coups enflamment autour de soi |
| **Voile de Givre** | Eau | Pêche plus rapide | Ralentit les monstres proches |
| **Souffle d'Orage** | Air | Vitesse | Double saut |

**Reliques :** 12 objets très rares, un seul équipé à la fois, chacun numéroté et avec son histoire dans le wiki.

**Ne jamais perdre un objet de 50 heures.** Dans un Skyblock, la mort la plus courante est la chute dans le vide. Outils évolutifs, sets et reliques sont donc **liés** à leur propriétaire. L'inventaire est aussi gardé à la mort (décision 23).

**Réutilisé de SAO :** la chaîne de `nexo-pack/generate.py` (armes, outils, icônes), `design/armures3d/armures3d.py` (armures et casques 3D), la forge de SAOStuff. **Les moteurs sont repris, tous les dessins sont refaits.** Aucun nom, set ni texture SAO.

### 3.13 Paliers d'île et métiers

**10 paliers.** Les 8 premiers suivent les 8 générateurs, et chacun **ouvre un système**. Un débutant ne reçoit donc pas quinze menus d'un coup.

| Palier | Nom | Arrive vers (un joueur qui mine seul) | Ouvre |
|---|---|---|---|
| 1 | Éclat | début | Boutique, tutoriel, wiki, collections |
| 2 | Fragment | 0,5 h | Défis du jour, métiers |
| 3 | Îlot | 1,5 h | Spawners, marchand ambulant |
| 4 | Veilleur | 3,5 h | Premier golem, hôtel des ventes |
| 5 | Autel | 6,5 h | Établi runique, Nether |
| 6 | Sanctuaire | 11,5 h | Grimoire |
| 7 | Bastion | 20 h | Golems anciens |
| 8 | Citadelle | 31,5 h | Donjons, minerai maison |
| 9 | Arche | ensuite | Sets, donjons difficiles |
| 10 | Couronne | ensuite | Donjons extrêmes, décor d'île unique |

Passer un palier demande un niveau d'île, une quête et de l'argent. Un système pas encore livré n'apparaît pas.

**Table du Lot 3 [validé le 2026-12-20]**, dans `paliers.yml`. L'argent des paliers 2 à 8 est le prix du générateur : on ne paie pas deux fois. Le palier n autorise l'achat du générateur n + 1. La condition de quête arrive au Lot 5.

| Palier | Niveau d'île | Générateur | Prix | Taille | Équipe | Arrive vers (`outils/simulation_paliers.py`) |
|---|---|---|---|---|---|---|
| 1 Éclat | 0 | 1 | | 51 × 51 | 4 | début |
| 2 Fragment | 5 | 2 | | 61 × 61 | 4 | 0,3 h |
| 3 Îlot | 12 | 3 | | 71 × 71 | 5 | 1,7 h |
| 4 Veilleur | 25 | 4 | | 81 × 81 | 5 | 4 h |
| 5 Autel | 45 | 5 | | 101 × 101 | 6 | 7,5 h |
| 6 Sanctuaire | 80 | 6 | | 121 × 121 | 6 | 13 h |
| 7 Bastion | 130 | 7 | | 141 × 141 | 7 | 22 h |
| 8 Citadelle | 200 | 8 | | 161 × 161 | 7 | 35 h |
| 9 Arche | 320 | 8 | $150 000 | 181 × 181 | 8 | 50 h |
| 10 Couronne | 500 | 8 | $300 000 | 201 × 201 | 8 | 78 h |

**Un invité ou un nouveau membre** profite du palier de l'île, mais doit avoir fini le tutoriel pour accéder à l'hôtel des ventes. Cela freine les doubles comptes.

**Métiers, niveau 50 au maximum :**

| Métier | Gagne en | Bonus propre | Lot |
|---|---|---|---|
| **Fermier** | Récoltant, élevant | Récoltes doublées | 9 |
| **Chasseur** | Tuant des monstres | Butin de mobs | 9 |
| **Mineur** (ajout proposé) | Minant | Minerai doublé | 9 |
| **Pêcheur** (ajout proposé) | Pêchant | Trésors | 9 |
| **Forgeron** | Forgeant | Fabrication moins chère | 11 |
| **Graveur** | Gravant | Runes de meilleure qualité | 11 |
| **Alchimiste** | Distillant récoltes et butins | Potions d'île, respec moins chère | 15 |

- **Il manque un métier à ta liste pour l'activité principale.** Le minage représente presque toutes les 30 premières heures, et le plan prévoit déjà des quêtes Mineur et Pêcheur. Je conseille de les ajouter.
- **Deux spécialités à la fois.** On progresse partout, mais les bonus avancés ne valent que pour deux métiers choisis. Les joueurs ont alors besoin les uns des autres, ce qui fait vivre l'hôtel des ventes.

### 3.14 Activités

| Activité | Fonctionnement | Limites |
|---|---|---|
| **Quêtes du jour** | 3 par jour, tirées selon ce que le joueur a débloqué, 1 changement gratuit | Remise à zéro à 4 h |
| **Quêtes de la semaine** | 3 personnelles et 1 d'île | Remise à zéro le lundi à 4 h |
| **Série de connexion** | Cycle de 7 jours, récompense plus belle chaque jour | Un jour manqué **fait reculer d'un cran**, sans tout effacer. Un joker par semaine |
| **Événements** | Course au minerai, concours de pêche, pluie d'éclats. Calendrier dans le YAML, annoncé au spawn | 10 minutes, participation récompensée, pas seulement le podium |
| **Marchand ambulant** | PNJ du spawn, 5 offres par jour tirées d'une liste | Présent toute la journée : personne n'est exclu par ses horaires |
| **Hôtel des ventes** | Remplace le « Marché » de la section 3.7 : prix fixe, puis enchères | 5 % de taxe, 48 h, nombre d'annonces limité |
| **Golems anciens** | 4 boss liés aux 4 éléments, invoqués par un groupe avec une clé | 1 à 8 joueurs, butin selon la participation |
| **Donjons runiques** | 5 à 7 salles assemblées, puis un boss. 10 à 15 minutes, 3 difficultés, une règle spéciale par semaine | 1 à 4 joueurs, 3 donjons à la fois au départ, puis file d'attente |

**Deux points durs :**

- **Combats simultanés.** Le code de boss de SAO n'accepte qu'**un combat à la fois par boss** **[vérifié]**. Il faut donc le réécrire autour d'une « instance » dès les golems anciens. Les donjons s'appuieront dessus.
- **Charge.** La machine a 11 Go pour tout. Avant d'écrire les donjons : essai avec 3 instances et 30 joueurs simulés. S'il échoue, 1 ou 2 instances, ou des monstres sans modèle animé.

**Anti-duplication.** L'hôtel des ventes et les reliques manipulent des objets de valeur. Chaque objet unique porte un numéro, chaque transaction est écrite en base **avant** de rendre l'objet, et les tests coupent le serveur au pire moment.

### 3.15 Social

- **Murs de classement au spawn (MC GUI) :** niveau d'île, semaine en cours, collections, métiers, donjons. Rafraîchis toutes les 5 minutes, pas en continu.
- **Sans MC GUI :** `/classement` en coffre. Un hologramme simple double le mur pour les joueurs sous shader.
- **Titres :** gagnés par collections, advancements, événements et classements. Affichés dans le chat et la liste des joueurs.
- **Cosmétiques gagnés en jeu :** traînées, apparences de golems, capes et chapeaux 3D, bordures d'île. **Jamais de puissance, jamais de coffre aléatoire payant.**

### 3.16 Wiki en jeu : `/wiki`

**Principe : personne n'écrit le wiki.** Chaque module fournit ses fiches à partir des réglages **réellement chargés**. Un prix changé dans le YAML change dans le wiki au rechargement, sans nouveau lot.

```
YAML chargés + recettes du serveur + commandes
        → fiches (titre, catégorie, icône, description, tableaux, liens)
              ├ pages MC GUI : plugins/MCGUI/pages/wiki/...
              ├ version coffre : mêmes fiches, mêmes liens
              └ index de recherche
```

| Demande | Solution |
|---|---|
| **Accueil et catégories** | Objets, runes, recettes, mobs, boss, îles, métiers, commandes, plus collections et événements |
| **Une page par élément** | Oui, avec liens croisés : la fiche d'un minerai mène à ses recettes, son prix et sa collection |
| **Recherche** | MC GUI ne permet pas de taper du texte **[vérifié]**. Le bouton ferme la page et ouvre une fenêtre de saisie vanilla, disponible dans l'API Paper 1.21.11 **[API vérifiée, rendu à tester]**. `/wiki pioche` marche aussi, avec complétion. Accents et fautes simples tolérés |
| **Nouveautés** | Comparaison automatique avec la version précédente : ajouts, retraits, valeurs changées (« 500 → 650 »). Une phrase écrite à la main peut s'y ajouter |
| **Mise à jour automatique** (GitHub vers Pelican) | **Active** depuis le 2026-12-20. Un texte changé sur GitHub est arrivé en jeu sans redémarrage. Une mise à jour **avec** redémarrage (plugin, textures) n'a encore jamais tourné sur le vrai serveur. Les autres plugins et les mondes passent toujours par un lot et `deploy.sh` |
| **Nouveau style des menus** | **Aperçus prêts** le 2026-12-20 (`apercus/styles/`) : A Grimoire, B Cercle runique, C Monolithe. Le même jour, l'utilisateur a demandé de retravailler le A et d'en faire trois variantes : A Grimoire enluminé, A2 Heures noires, A3 Grimoire scellé, A4 Carnet du runiste (planche : `a-les-quatre-grimoires.jpg`). Puis trois styles « plus Minecraft » à sa demande, sur la grille de pixels du jeu : D Table d'enchantement, E Arbre de progrès, F Temple de blocs (planche : `minecraft-les-trois.jpg`). Rien n'est intégré, l'utilisateur choisit. Dessin : `design/interface/styles/apercus.py` |
| **Sortie des pages** (plugin 1.1.1) | **Prête** le 2026-12-20, branche `sortie-des-pages`. Essayée sur un Paper jetable (8 pages, 5 façons de sortir), pas encore avec un vrai client |
| **Joueurs sous shader** | Version coffre, selon leur choix `/menus coffre`, ou directement `/wiki coffre` |

**Livré en deux temps** (décidé le 2026-12-18) :

| | Lot 2 : première version (**codée**) | Lot 6 : version complète |
|---|---|---|
| **Pages** | Accueil, catégories, une page par élément, en page et en coffre | Catégories arrivées entre-temps, liens croisés vers prix, quêtes et recettes |
| **Contenu** | Îles (3), générateurs (8 niveaux), minerais (9 : à quel niveau, avec quel taux), premiers pas (8), commandes (liste choisie) | Tout ce qui existe |
| **Recherche** | `/wiki fer`, avec complétion | Fenêtre de saisie, fautes tolérées |
| **Nouveautés** | Non : rien à comparer | Oui |
| **Contrôles à la compilation** | Oui, dès le départ | Oui |

Entre les deux, les Lots 3, 4 et 5 ajoutent chacun leurs fiches : valeurs et paliers, prix, quêtes.

**À prévoir au Lot 2 :**

- **Le menu `/menus` est limité à 5 entrées en page**, et en a déjà 4. Avec les améliorations et le wiki, il en faut 6 : la page passe sur deux colonnes.
- **Le coffre est testé jusqu'à 12 entrées** (16 au maximum avec la disposition actuelle). Toutes les catégories du Lot 2 passent. La pagination arrive avec la première qui dépasse.
- **Une seule source pour les taux des générateurs :** le wiki lit ceux que le serveur applique, pas une copie. L'API de SuperiorSkyblock2 2026.3 donne les taux et le coût de chaque niveau (`UpgradeLevel.getGeneratorAmounts`, `getCosts`) **[API vérifiée, valeurs à tester]**.
- **Aucun revenu avant la boutique (Lot 4)**, sauf les $500 du tutoriel (section 3.2). Les niveaux 3 à 8 s'essaient avec de l'argent donné par un admin.
- **Les YAML déjà posés ne sont pas remplacés par le nouveau jar :** le lot remplace ceux du Lot 1 seulement s'ils n'ont pas été retouchés. Un message absent d'un fichier retouché est pris dans le jar.

**Ouverture sans être op :**

- `/wiki` est **notre** commande. Permission `glyphara.wiki`, accordée par défaut **et** inscrite dans le groupe `default` de LuckPerms.
- L'API de MC GUI ouvre une page sans regarder les permissions `mcgui.*` **[vérifié]**. Les joueurs n'en ont donc besoin d'aucune.
- **Ne jamais donner `mcgui.open` aux joueurs :** ils pourraient ouvrir n'importe quelle page, celles d'administration comprises.
- Essai obligatoire du lot : un compte **non op**, groupe `default`.

**Contrôles à la compilation :** aucune fiche sans description, icône ou catégorie, aucun lien mort, même nombre de fiches en page et en coffre. Un objet oublié bloque le lot : c'est ce qui garde le wiki complet.

**Deux limites à l'automatisme :**

- **Les descriptions** s'écrivent dans le YAML, avec l'objet.
- **Les commandes des autres plugins** (`/is`, `/pay`...) viennent d'une liste choisie. Tout prendre afficherait aussi les commandes d'administration.

**Le wiki ne montre pas** les secrets : une carte « ??? » indique seulement qu'il en reste.

### 3.17 Ce que tu avais oublié

**Indispensable, déjà placé dans les lots :**

| Ajout | Pourquoi | Effort | Lot |
|---|---|---|---|
| **Mesurer la rétention** | Retours après 1, 7 et 30 jours, étape où les joueurs abandonnent. Sans ces chiffres, on ajoute du contenu à l'aveugle. Calculé et gardé sur ta machine | S | 1 |
| **Sauvegarde hors du disque** | Prévue au dernier lot. Elle doit exister **avant la bêta**, dès qu'il y a des îles à perdre | S | 6 |
| **Boîte de récompenses** | Inventaire plein, gain hors ligne, vente conclue : rien ne doit se perdre | S | 5 |
| **Objets liés, sauvetage du vide** | Voir section 3.12 | S | 11 |
| **Anti-AFK** | Sans lui, essence et métiers se gagnent avec un poids sur la souris | S | 9 |

**Recommandé :**

| Ajout | Pourquoi | Effort | Lot |
|---|---|---|---|
| **« Pendant ton absence »** | Au retour : production des golems, ventes, quête à finir. Donne tout de suite quelque chose à faire | S | 10 |
| **Grand Glyphe du spawn** | Projet commun : tout le serveur offre des ressources, et les ruines du spawn se relèvent par étapes visibles. Grosse sortie d'argent, et un but même pour un petit serveur | M | 13 |
| **Bonus de retour et coup de pouce aux nouveaux** | Un joueur qui revient après deux semaines doit pouvoir rattraper | S | 14 |
| **Réglages de confort** | Couper particules, sons, messages. Beaucoup de systèmes finissent par faire beaucoup de bruit | S | 7 |

**Plus tard :**

| Ajout | Pourquoi attendre | Effort |
|---|---|---|
| **Renaissance d'île** | Recommencer volontairement contre un avantage cosmétique. Bonne réponse à la question des saisons, sans effacer le travail de personne. Utile seulement quand des joueurs auront tout fini | M |
| **Guildes ou alliances d'îles** | Inutile sans une trentaine de joueurs réguliers | L |
| **Annonces Discord** | Simple, mais c'est un service extérieur : à toi de décider | S |

**Déconseillé :** coffres à clés aléatoires et avantages payants. Ils rapportent vite, mais usent la confiance des joueurs.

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
| Forge (`SAOStuff`) | **Reprendre, Lot 11** | Configurable, déjà isolée de l'économie. Recettes et prix à refaire |
| Armures 3D (`design/armures3d/`) | **Reprendre l'outil** | Bon support de cosmétiques. Dessins à refaire |
| PNJ (`SAONPC`) | **Reprendre, Lot 4** | Marchand, guide, forgeron. Quêtes à rebrancher |
| Golems (`SAOMobs`) | **Reprendre les modèles** | L'intelligence de combat ne sert que pour les événements |
| Boss et arènes (`SAOMobs/boss`) | **Reprendre en partie, Lot 16** | Arène en monde vide, phases et butin réutilisables. Mais un seul combat à la fois par boss : à réécrire en instances |
| Système de stats Attaque, Défense, Vitesse | **Écarter pour l'instant** | Skyblock classique. Runes, sets et talents donnent des effets plafonnés, pas des stats (section 3.8) |
| Stats dans la grille de craft 2×2 | **Écarter** | Le joueur a besoin de cette grille au début |
| Protection « ni casse ni pose » | **Écarter** | L'inverse du Skyblock |
| Faim et régénération maison (`Survie`) | **Écarter** | La nourriture vanilla fait partie du jeu |
| Classes, Link Start, packs d'inventaire par classe | **Écarter** | Pas de classes |
| Zones d'apparition et analyse de carte | **Écarter** | Pas de monde ouvert |
| `SAOCore.java` | **Écarter** | Un fichier de 92 Ko qui mélange tout : on réécrit un noyau propre |

**Attention au nom :** les textures et textes qui citent Sword Art Online ou Aincrad ne doivent pas passer dans le Skyblock. C'est la marque d'un tiers, et ce serait confus avec un projet en pause.

## 5. Les lots

Même méthode que SAO : aperçus, ton accord, code et tests, répétition sur faux serveur, puis **tu déploies**.

**Numéros changés en version 4** à partir du Lot 6, pour que l'ordre des numéros reste l'ordre de travail. Ancien → nouveau : Interface 6 → 7, Spawners 7 → 8, Golems 8 → 10, Forge 9 → 11, Marché 10 → 12, Événements 11 → 13 et boss 16, Ouverture 12 → 14.

### Étape A : jusqu'à la bêta fermée

| Lot | Contenu | MC GUI | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **0. Socle** (**déployé** le 2026-12-18) | Plugins de base, spawn vide, scripts | **Lot 0b** (**déployé**) : MC GUI seul | Essai avec un vrai client : **bon** | |
| **1. Style, île de départ, noyau** (**déployé** le 2026-12-18) | Charte graphique, 3 îles, menu de création, textes français. **Compteurs, données joueur, mesure de rétention** | Menus à deux afficheurs, `/menus`, tutoriel, règles | Planche de style, vues 3D des îles, 2 pages | 0b |
| **2. Générateurs** (**en jeu** le 2026-12-19) | 8 niveaux, menu, $500 à la fin du tutoriel. **`/wiki`, première version** (section 3.16) | Page améliorations, accueil, catégories et fiches du wiki | Table de la section 3.2, menu, 3 pages types du wiki | 1 |
| **3. Niveau et paliers d'île** (**codé** le 2026-12-20) | **Menus au style « Arbre de progrès »**, sortie des pages. Valeurs des blocs, classements, **10 paliers**. Équipe jusqu'à 8, taille de l'île | Murs de classement | Valeurs, table des paliers | 2 |
| **4. Boutique** | Prix, `/vendre`, PNJ marchand et guide | Page boutique (achat) | Prix, simulation d'économie | 1 |
| **5. Quêtes** | Tutoriel, 5 branches, **jour, semaine, série, boîte de récompenses** | Page quêtes | Liste des quêtes | 2, 3, 4 |
| **6. Wiki et advancements** | **`/wiki` complet** : fenêtre de recherche, « Nouveautés », liens croisés. **Environ 20 advancements** (Débuts, Île). **Sauvegarde hors du disque** | Recherche et nouveautés du wiki | Aperçu de l'arbre, pages nouveautés et recherche | 5 |
| **→ Bêta fermée** | 5 à 10 joueurs, une à deux semaines. **Condition d'entrée : une sauvegarde hors du disque faite et restaurée une fois** | Qui utilise quoi, coût réel | Réglage des chiffres | 6 |

### Étape B : jusqu'à l'ouverture

| Lot | Contenu | MC GUI | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **7. Interface** | HUD, menu principal, fonds de coffres, **réglages de confort** | Page profil | Aperçus « Comme en jeu » | Bêta |
| **8. Spawners** | Empilement, limites, boutique | | Essai de charge | 4 |
| **9. Métiers et collections** | **Fermier, Chasseur, Mineur, Pêcheur**, 25 collections, calculateur de bonus, anti-AFK | Pages métiers et collections | Paliers, plafonds, simulation | 5, 8 |
| **10. Golems-minions** | Essai de charge d'abord, puis 4 golems, **« Pendant ton absence »** | | Aperçus, résultat de charge | 4 |
| **11. Forge et runes** | Établi runique, 12 runes, outils évolutifs, objets liés, **Forgeron et Graveur** | | Aperçus, recettes, effets | 9 |
| **12. Hôtel des ventes** | Prix fixe, puis enchères, historique, **marchand ambulant** | | Menus, tests anti-duplication | 4, 5 |
| **13. Événements et social** | 3 événements, titres, premiers cosmétiques, **Grand Glyphe du spawn** | Murs d'annonce | Calendrier, aperçus | 3, 9 |
| **14. Ouverture** | Anti-triche, règles, modération, charge finale, bonus de retour, **migration 26.x** | Charge avec pages ouvertes | Liste de contrôle | tout |
| **→ Ouverture au public** | | | | 14 |

### Étape C : une mise à jour toutes les 3 à 4 semaines

| Lot | Contenu | MC GUI | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **15. Grimoire et Alchimiste** | 40 talents, essence rétroactive, respec, potions d'île | Le grimoire en livre | Arbre complet, plafonds | 9 |
| **16. Golems anciens** | 4 boss, combats en instances | | Modèles, attaques, butin | 11, 13 |
| **17. Sets et reliques** | 4 sets 3D, 12 reliques | | Aperçus portés, bonus | 11, 16 |
| **18. Donjons runiques** | Essai de charge d'abord, puis 1 donjon, 3 difficultés | | Salles, charge, butin | 16, 17 |
| **Ensuite** | Nouveaux donjons, événements de saison, renaissance d'île | | Selon les chiffres de rétention | |

**Chaque lot ajoute aussi ses fiches de wiki (dès le Lot 2), ses advancements et sa ligne « Nouveautés » (dès le Lot 6).**

### Pourquoi cet ordre

1. **Le noyau d'abord.** Compter dès le Lot 1 ne coûte presque rien. Le faire au Lot 9 effacerait des semaines de jeu.
2. **Wiki dès le Lot 2, complet avant la bêta avec les advancements.** L'automatisme se rentabilise à chaque lot suivant, et les testeurs en ont besoin.
3. **Ouvrir avant d'avoir tout fini.** Le contenu jusqu'au Lot 14 occupe déjà bien au-delà des 30 premières heures. Garder le grimoire, les boss, les sets et les donjons pour la suite donne **quatre vraies mises à jour** à annoncer.
4. **La migration 26.x avant les gros modèles.** Les boss, sets et donjons seront dessinés une seule fois, pour la bonne version.
5. **Les donjons en dernier.** Ils sont les plus chers et réutilisent les boss, les runes et les sets.

**À ne pas faire :** tout développer avant d'ouvrir. La bêta peut montrer qu'un système prévu n'intéresse personne.

La charte graphique reste **en premier** : sur SAO, l'interface a été refaite après coup et a coûté plusieurs lots de reprise.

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
| Paper jetable | Chaque lot | Démarrage, commandes, création d'île, redémarrage sans perte. Menus et `/wiki` avec un compte **non op** |
| Simulation d'économie | Lots 2, 4, et 8 à 15 | Heures de jeu nécessaires par palier, recherche de boucles d'argent |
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
| Paper 1.21.11 sans correctifs | Pas de code NMS, migration prévue au Lot 14 au plus tard |
| Connecteur Nexo de SuperiorSkyblock2 trop ancien | Démarre sans erreur (Lot 0). Comptage des blocs testé au Lot 3, sinon on les déclare par l'API |
| MC GUI abandonné, cassé par une mise à jour ou trop lourd | Version coffre de chaque menu, interface `Pages`, version figée par SHA-256 |
| Joueur sous shader bloqué devant une page vide | Page de vérification, `/menus coffre`, avertissement traduit |
| Golems trop lourds à afficher | Essai de charge avant le code, deux plans B |
| Économie qui s'emballe | Simulation, test anti-boucle, bêta avant l'ouverture |
| Duplication d'objets | Tests dédiés au marché et aux minions, CoreProtect |
| Mémoire : 11 Go pour toute la machine, panel et base compris | Mesure avec spark à chaque lot, plafonds par île |
| Perte de données | Sauvegarde automatique hors du disque du serveur, **avant la bêta** (Lot 6) |
| Trop de systèmes, joueurs perdus | Un palier d'île ouvre un système à la fois, wiki, réglages de confort |
| Bonus qui s'additionnent sans fin | Un seul calculateur, plafonds dans `bonus.yml`, simulation au plafond |
| Projet trop gros, jamais ouvert | Ouverture au Lot 14, le reste en mises à jour |
| Donjons trop lourds pour la machine | Essai de charge avant le code, nombre d'instances réglable |
| Objets de valeur dupliqués ou perdus | Numéro unique, écriture en base d'abord, objets liés |

## 8. Où on en est

| Étape | État |
|---|---|
| Archivage d'Aincrad | **Fait** le 2026-12-18 |
| Lot 0, socle | **Déployé** le 2026-12-18 |
| Lot 0b, MC GUI | **Déployé** le 2026-12-18 |
| Essai de MC GUI avec un vrai client | **Bon** le 2026-12-18 : sans shader, et avec shader sous Lunar |
| Version 4 du plan | **Validée** le 2026-12-18, décisions 20 à 26 comprises |
| **Lot 1** | **Déployé** le 2026-12-18 (`lot1-iles-menus`, plugin `Glyphara 1.0.0`). **Validé en jeu** le 2026-12-19 : tableaux des îles alignés, arrivée et générateur bons |
| **Lot 2** | **Déployé** le 2026-12-20 à 14:41 (`lot2-generateur-wiki`, plugin `Glyphara 1.1.0`, journal TERMINE) : `/menus` sur deux colonnes, menu du générateur, `/wiki`, `/wiki fer` |
| **Lot 3** | **Codé et essayé sur le Paper jetable** le 2026-12-20 (plugin `Glyphara 1.2.0`, branche `lot3-paliers`) : 10 paliers, valeur des blocs, classements, murs du spawn, tous les menus au style « Arbre de progrès », bouton Fermer, touche et rappel Shift. Passe par GitHub, plus par `deploy.sh` |
| **Mise à jour automatique** (GitHub vers Pelican) | **Prête, pas installée** (branche `mise-a-jour-auto`, guide `maj/INSTALLER.md`). Essayée sur un Paper jetable derrière un faux panel Pelican. Une fusion dans `production` met à jour le plugin, ses réglages, Nexo et les générateurs. Les autres plugins et les mondes passent toujours par un lot et `deploy.sh` |
| Refus du pack MC GUI (étape 5 du Lot 0b) | **Vu en jeu par l'utilisateur le 2026-12-19** : `/menus` s'ouvre bien en coffre. Le message qui explique pourquoi arrive avec le Lot 2 |
| Sauvegarde hors du disque | À livrer au Lot 6 : **pas de bêta sans elle** |

Retour arrière d'un lot : `sudo bash /home/karito/skyblock/deploy.sh --retour <sauvegarde>`, la commande exacte est à la fin de chaque journal.

## 9. Décisions

**Prises le 2026-12-18 :**

| N° | Sujet | Décision |
|---|---|---|
| 1 | Version | Paper 1.21.11, migration avant l'ouverture si ModelEngine et MC GUI suivent |
| 2 | Socle | SuperiorSkyblock2 |
| 3 | Essais | Paper jetable dans le dossier temporaire, jamais sur le vrai serveur |
| 4 | Nom du serveur et du plugin | **Glyphara** |
| 5 | Univers | Ruines, golems et magie |
| 6 | Genre | Skyblock classique, forge (Lot 11 depuis la version 4), pas de stats au départ |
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

**Prises le 2026-12-18 avec la version 4 :**

| N° | Question | Décision | Pourquoi |
|---|---|---|---|
| 20 | Ouvrir après le Lot 14, ou attendre les donjons ? | **Ouvrir après le Lot 14** | Quatre mises à jour à annoncer, et des retours réels plus tôt |
| 21 | Ajouter les métiers Mineur et Pêcheur ? | **Oui** | Le minage est l'activité principale et n'a pas de métier |
| 22 | Puissance : effets plafonnés, sans stats ? | **Oui** | Respecte la décision 6, économie contrôlable |
| 23 | Garder l'inventaire à la mort ? | **Oui** | La chute dans le vide ne doit pas effacer un outil de 50 heures |
| 24 | Collections par joueur ou par île ? | **Par joueur** | Chacun garde sa progression s'il change d'île |
| 25 | Masquer les onglets d'advancements vanilla ? | **Oui** | Beaucoup sont irréalisables dans le vide |
| 26 | Afficher les chances de butin dans le wiki ? | **Oui** | Transparence, et moins de questions |

Validés aussi : le facteur par ressource des collections, la recherche du wiki par une fenêtre vanilla, et `/menus coffre` ou `/wiki coffre` pour les joueurs sous shader.

**Où j'hésite encore :**

| N° | Question | Pourquoi | En attendant |
|---|---|---|---|
| 16 | Combien de joueurs en même temps ? | Toi seul le sais. Le chiffre fixe les limites par île et la mémoire | Je dimensionne pour 30 |
| 14 | Des saisons avec remise à zéro ? | Elles relancent l'intérêt mais effacent le travail des joueurs. À annoncer avant l'ouverture, pas après | Pas de saison, classement hebdomadaire. Autre piste : la renaissance d'île, volontaire (section 3.17) |
| 18 | Boutique en argent réel ? | Je n'ai pas pu lire les règles de Mojang : leur page n'a pas répondu | Aucune boutique |

**Prises le 2026-12-20 :**

| N° | Sujet | Décision |
|---|---|---|
| 27 | Style des menus | **E, « Arbre de progrès »**, comme l'écran des advancements. Les autres essais restent dans `apercus/styles/` |
| 28 | Paliers, valeur des blocs, classements | Les tables proposées au Lot 3 |
| 29 | Livraison | Par GitHub : une branche par lot, pull request vers `main`, puis `main` vers `production` |

## 10. Sources

Consultées le 2026-12-18 :

- Paper : [versions et support](https://fill-ui.papermc.io/projects/paper/version/1.21.11)
- SuperiorSkyblock2 : [code source](https://github.com/BG-Software-LLC/SuperiorSkyblock2), [jars](https://hub.bg-software.com/), [page Spigot](https://www.spigotmc.org/resources/87411/)
- BentoBox : [code source](https://github.com/BentoBoxWorld/BentoBox), [BSkyBlock](https://github.com/BentoBoxWorld/BSkyBlock/releases), [modules](https://docs.bentobox.world/en/latest/BentoBox/About/Addons/)
- Nexo : [versions prises en charge](https://docs.nexomc.com/version-support)
- MC GUI : [code et documentation](https://github.com/resourcepack-ai/mcgui), version 0.9.1
- ModelEngine : [versions publiées](https://mvn.lumine.io/repository/maven-public/com/ticxo/modelengine/ModelEngine/maven-metadata.xml)
- Plugins de base : API de [Modrinth](https://modrinth.com), jars BentoBox compris (version de Java lue dans les fichiers)
