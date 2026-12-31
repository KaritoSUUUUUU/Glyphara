# Plan : Glyphara, serveur Skyblock

**Version 5, validée le 2026-12-26** (décisions 31 à 37, section 9). Elle place l'histoire au centre : 35 chapitres, 4 hubs, groupes de 1 à 4 (sections 3.18 à 3.21), et revoit l'ordre des lots (section 5). Tout le reste vient de la version 4, validée le 2026-12-18.

L'univers est écrit dans `HISTOIRE.md`, l'état du projet dans `SUIVI.md`. Les décisions et les questions encore ouvertes sont en section 9.

Légende : **[vérifié]** = lu à la source (code, jar, API publique). **[à tester]** = à confirmer sur un Paper jetable ou en jeu. **[proposition]** = mon choix, modifiable.

## 1. En bref

- **Socle recommandé : SuperiorSkyblock2 2026.3.** Sa dernière version tourne sur Java 21. Celle de BentoBox exige Java 25.
- **Un plugin maison** par-dessus, pour ce qui fera la différence : interface, boutique, quêtes, golems-minions, forge, événements.
- **28 lots, de 0 à 27, en trois étapes :** bêta fermée avec l'Acte I (chapitres 1 à 5), ouverture avec l'Acte II (chapitres 6 à 15), puis une mise à jour toutes les 3 à 4 semaines jusqu'au chapitre 35.
- **L'histoire donne le rythme :** chaque chapitre demande des ressources de l'île, et chaque palier d'île demande un chapitre.
- **Contenu longue durée :** paliers d'île, métiers, collections, runes, grimoire, boss, donjons, et un wiki en jeu qui s'écrit tout seul.
- **Deux styles de menus :** pages MC GUI pour les menus « vitrine », coffres pour les actions rapides.
- **Paper 1.21.11 pour démarrer**, migration en 26.x juste après la bêta si ModelEngine et MC GUI suivent. Cette version n'est plus maintenue depuis le 2026-06-15 **[vérifié]**.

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

**Décision : démarrer en 1.21.11, sans code lié à une version précise du serveur (NMS), et vérifier ModelEngine pendant le Lot 0.** S'il est compatible, migrer juste après la bêta (Lot 11) : changer de version coûte peu sur des îles vides, beaucoup sur des îles habitées.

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
| Banque d'île | Module Bank | Intégrée, **intérêts coupés** (10 % par jour d'origine) |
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
| Empilement des mobs et spawners | RoseStacker | 1.5.42 | Lot 13, connecteur SuperiorSkyblock2 présent |
| Anti-triche | GrimAC | 2.3.74 | Lot 20, réglage long |
| Mesure des performances | spark | fourni par Paper | Déjà là : aucun jar spark dans `plugins/` |

**Pas retenus au départ :**

- **Hologrammes et PNJ :** les entités du jeu suffisent (voir le tableau suivant).
- **EconomyShopGUI (7.4.0) et AxMinions (1.0.21) :** compatibles et gratuits. Ce sont les plans B des Lots 4 et 15.

**Déjà installés :**

- **Nexo et ModelEngine** restent au centre.
- **Chunky et ChunkyBorder** n'ont plus d'usage : monde vide, bordures gérées par île.
- **BlueMap** peut rester pour le spawn seul. La carte Aincrad pesait 1,1 Go.

**Ajouts de la version 5.** Un seul plugin entre sur le serveur : DiscordSRV. Les jars ont été lus et démarrés le 2026-12-26 sur Paper 1.21.11 et Java 21, avec notre socle mais **sans Nexo ni ModelEngine**.

| Besoin | Choix | Compatibilité | Écartés |
|---|---|---|---|
| **Discord** | **DiscordSRV 1.30.6** | Démarre **[vérifié]**. Connexion à Discord **[à tester]** : il faut le jeton du bot | 1.30.5 et avant : une faille permettait, depuis Discord, de faire exécuter une commande à un joueur **[vérifié]** |
| **PNJ** | Aucun plugin. Entité `Mannequin` du jeu : apparence de joueur, immobile, skin pris dans notre pack | API présente en 1.21.11, et `SAONPC` est déjà bâti dessus **[vérifié]** | **FancyNpcs 2.13.0 : exige Java 25, ne démarre pas** **[vérifié]**. Citizens : code réglé sur Java 25 **[vérifié]**, jar pas essayé. ZNPCsPlus : rien pour 1.21.11 |
| **Dialogues** | Aucun plugin. Page MC GUI, ou fenêtre native du jeu | API `Dialog` présente **[vérifié]**, rendu **[à tester]** | |
| **Histoire et quêtes** | Module maison | | BetonQuest 3.3.0 démarre **[vérifié]** : plan B. Il a ses propres menus et ne connaît ni nos paliers ni la règle « le chef lance » |
| **Mondes des hubs** | Module maison, par l'API de Paper | API présente **[vérifié]** | Multiverse-Core 5.9.0 et VoidGen 2.4.0 démarrent **[vérifié]** : plans B |
| **Grandes cartes** | FastAsyncWorldEdit 2.16.3, **sur le Paper jetable seulement** | Démarre avec WorldGuard **[vérifié]** | WorldEdit 7.4.2 reste sur le vrai serveur |
| **Textes flottants** | Entités d'affichage du jeu | Déjà prévu | DecentHolograms 2.10.2 démarre : plan B. FancyHolograms : Java 25 |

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
          histoire · groupes · hubs · discord
          grimoire · boss · sets · donjons
```

**Un seul jar [proposition].** SAO en avait quatre, avec du code recopié de l'un à l'autre et des versions à synchroniser à chaque lot. Cinq interfaces isolent l'extérieur : `Iles`, `Economie`, `Objets`, `Pages`, `Donnees`. Changer de socle, d'économie ou de système de pages ne touchera qu'elles.

**Mondes :** `spawn` (vide, monde principal, sert de secours si un hub ne se charge pas), celui des îles (créé par SuperiorSkyblock2), **un monde par hub** (`hub_brumebourg`, `hub_aurelia`, `hub_cendrefort`, `hub_seuil`, section 3.20) et `evenements` (arènes et donjons).

### 2.5 MC GUI : les menus « vitrine »

[MC GUI](https://github.com/resourcepack-ai/mcgui) 0.9.1 affiche des pages HTML et CSS en plein écran ou sur des murs, sans mod côté joueur. Licence AGPL-3.0. Faits lus dans son code et sa documentation le 2026-12-18 **[vérifié]**, sauf mention.

**Qui affiche quoi :**

| Page MC GUI | Menu en coffre |
|---|---|
| Boutique (achat), quêtes et défis, améliorations d'île, profil, tutoriel, règles | Vente, tri, générateurs, coffres des golems, forge |
| Murs de classement des îles dans les hubs | Marché : il faut y déposer de vrais objets |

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
- **Contenu :** un arbre, 1 seau de lave, 2 glaces, de quoi planter et un coffre. Le guide, c'est Aldric, au chapitre 1.
- **Taille :** 50 × 50 blocs au départ, jusqu'à 200 × 200 par améliorations.
- **Nether :** débloqué par quête, au palier d'île 5 (section 3.13). **End :** plus tard, avec un événement.
- **Objectif :** premier générateur en route en moins de 5 minutes, sans lire de wiki. L'histoire ne doit pas le retarder : voir la question 35.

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
- **Départ (Lot 2) :** finir le tutoriel donne **$500**, une seule fois par joueur : exactement le prix du niveau 2. Le niveau 3 coûte $1 500 de plus et attend la boutique. Réglable dans `config.yml`, `tutoriel.recompense`. **À partir du Lot 6**, c'est la fin du chapitre 1 qui la donne ; ceux qui l'ont déjà reçue ne la touchent pas deux fois.
- **Une seule source :** les taux et les prix vivent dans `SuperiorSkyblock2/modules/upgrades/config.yml`. Le menu et le wiki les relisent.
- **Autres améliorations de SuperiorSkyblock2** (entonnoirs, cultures, spawners, butin, membres, taille, wagonnets) : retirées au Lot 2, leurs prix par défaut n'ont jamais été validés. Elles reviendront avec les paliers d'île (Lot 3). D'ici là : 4 membres par île.
- **Plus tard :** un minerai maison Nexo au niveau 8, matière première de la forge. Le connecteur reconnaît les blocs Nexo, leur génération reste **[à tester]**.

### 3.3 Niveau d'île et classement

- **Niveau = valeur des blocs posés.** Seuls comptent les blocs listés, avec un rendement décroissant pour éviter le mur de 10 000 blocs identiques.
- **Les blocs empilés comptent**, ce qui évite les tours géantes et garde le serveur fluide.
- **Classements :** niveau, valeur, et un classement de la semaine remis à zéro, pour laisser une chance aux nouveaux.
- **Récompenses :** cosmétiques et titres, pas de puissance.

**Réglages du Lot 3** (`valeurs.yml` et `paliers.yml` du plugin, images dans `apercus/lot3/`) **[validé le 2026-12-20]** :

- **200 points font un niveau** **[validé le 2026-12-27]**, 100 au départ : 2 blocs de diamant suffisaient au palier 2. Le bloc de diamant garde sa valeur (450 points, 2 par dollar comme les autres minerais). Baisser le seul diamant aurait poussé à le vendre pour empiler de la pierre. Un palier déjà passé reste acquis. Les blocs de l'île de départ ne comptent pas : tout le monde commence à 0.
- **Rendement décroissant :** un même bloc compte plein jusqu'à 1 000, à moitié jusqu'à 5 000, puis plus du tout. SuperiorSkyblock2 ne sait pas le faire, notre plugin calcule le niveau à partir de son comptage des blocs.
- **Valeurs alignées sur la vente :** environ 2 points par $1 de minerai, quel que soit le minerai. Minerais bruts, dalles et blocs absents de la liste valent 0.
- **Deux classements au lieu de trois :** niveau d'île, et niveaux gagnés depuis lundi. « Valeur » donnerait le même ordre que « niveau ».
- **La semaine se compte depuis le plus haut niveau déjà atteint :** casser ses blocs le dimanche et les reposer le lundi ne fait rien gagner.
- **SuperiorSkyblock2 ne compte que les blocs dont il connaît la valeur.** Le plugin lui donne lui-même la liste de `valeurs.yml`. Si ce fichier change, chaque île est recomptée une fois, l'une après l'autre.

### 3.4 Quêtes et défis

| Type | Exemple | Rôle |
|---|---|---|
| Histoire, 35 chapitres | Le chapitre 1 sert de tutoriel (section 3.18) | Le fil conducteur |
| Progression, 5 branches | Mineur, Fermier, Pêcheur, Chasseur, Bâtisseur | Objectif des 30 premières heures |
| Défis du jour, 3 par jour | Vendre 500 blés | Raison de revenir |
| Défi d'île de la semaine | 20 000 blocs minés ensemble | Jouer en équipe |

Les branches passent par les missions de SuperiorSkyblock2. Les défis du jour et de la semaine sont à nous. Leur détail est en section 3.14.

### 3.5 Économie et boutique

Une seule monnaie. La règle : **tout ce qui crée de l'argent doit avoir en face de quoi le dépenser.**

| Entrées | Sorties |
|---|---|
| Vente de minerais et récoltes | Générateurs et améliorations d'île |
| Quêtes et défis | Boutique : blocs de décoration, graines, spawners |
| Minions | Minions, niveaux et carburant |
| Événements | Forge, taxe du marché (5 %) |
| | Gravure de runes, respec du grimoire, paliers d'île, Grand Glyphe |

- **Boutique par catégories** (`/boutique`), `/vendre` pour l'objet en main, `/vendre tout`, et coffre de vente automatique plus tard.
- **Jamais vendus :** la barre du bas (seul `/vendre` vend l'objet tenu en main), et tout objet spécial : renommé, enchanté, usé, marqué par un plugin, objets de Nexo, et objets d'histoire à partir du Lot 5. Une liste noire, `jamais-vendre` dans `boutique.yml`, complète la règle.
- **Règle de sécurité :** pour chaque objet, l'achat coûte strictement plus que la vente, bonus de vente au plafond compris (+15 %). Vaut aussi pour ce qui se fabrique avec des objets achetés, même en chaîne. Le plugin le vérifie au démarrage et à chaque `/glyphara recharger` : un prix incohérent n'est pas chargé, et la console dit pourquoi. C'est la faille la plus courante des Skyblocks.
- **Villageois :** un troc est refusé quand la boutique vend ce qu'il demande pour moins que ce que rapporte ce qu'il donne. Sans cela, 10 boules d'argile à $10 deviennent une émeraude à $40.
- **Objets d'histoire (Lot 5) :** chacun portera la marque invisible `glyphara:histoire`, déjà dans la liste noire.
- **Prix dans un seul fichier**, lu par la boutique, les minions et la valeur d'île.

### 3.6 Minions : des golems

**Le point fort visuel du serveur.** Les golems de pierre, fer, cristal et magma existent déjà, animations comprises.

| Golem | Travail |
|---|---|
| Pierre | Mine le générateur |
| Fer | Récolte et replante |
| Cristal | Ramasse et range dans un coffre |
| Magma | Combat les mobs des spawners |

- **5 niveaux :** vitesse et stockage. **Limite par île :** 3 à partir du palier d'île 6, 12 au maximum.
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
| **Histoire, groupes et hubs** | **Très fort** : un but à chaque heure de jeu, à plusieurs | XL, en plusieurs lots | PNJ, compteurs, paliers | 5, 6, 8, puis chaque lot |
| **Compteurs et données joueur** (socle commun) | Aucun seul, mais tout le reste s'y branche | M | Rien | 1 |
| **Paliers d'île** | **Fort**, dès le 1er jour : toujours un prochain but visible | S | Générateurs, niveau d'île | 3 |
| **Quêtes du jour et de la semaine, série** | **Fort**, chaque jour : la raison de se reconnecter | M | Compteurs, boutique | 7 |
| **Wiki en jeu** | Moyen : il évite surtout les départs par incompréhension | M | Menus à deux afficheurs | 2, 10 |
| **Advancements** | Moyen : guide au début, chasse aux secrets ensuite | M | Compteurs, quêtes | 10 |
| **Métiers** | **Fort**, sur des mois | M | Compteurs, spawners | 14, 16, 22 |
| **Collections** | **Fort**, sur des mois, pour peu de code | S | Compteurs, boutique, spawners | 14 |
| **Runes et outils évolutifs** | **Fort** : un objet à soi, qu'on ne veut pas abandonner | L | Forge, métiers | 16 |
| **Hôtel des ventes** | **Fort** s'il y a du monde, faible à moins de 10 joueurs | L | Boutique, base de données | 17 |
| **Marchand ambulant** | Moyen : deux minutes par jour, très rentable | S | Boutique, PNJ | 17 |
| **Événements planifiés** | Moyen à fort : rassemble les joueurs à la même heure | M | Compteurs | 18 |
| **Classements, titres, cosmétiques** | Moyen : moteur des joueurs avancés | M | Niveau d'île, collections | 3, 18 |
| **Grimoire runique** | **Fort** : des choix, donc des façons de jouer différentes | M | Compteurs, métiers | 22 |
| **Golems anciens** | **Fort** : rendez-vous de groupe | L | Runes, événements | 23 |
| **Sets élémentaires et reliques** | **Fort** pour les avancés | L, surtout du dessin | Runes, golems anciens | 25 |
| **Donjons runiques** | **Très fort**, et le plus cher | XL | Golems anciens | 24 |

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
| Histoire | Que se passe-t-il ensuite ? | Les hubs et leurs services |
| Paliers d'île | Que puis-je débloquer ? | Les systèmes de l'île |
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
- **Le test anti-boucle de la boutique (section 3.5) compte déjà le bonus de vente au plafond** (`Controle.BONUS`, 15 %, à suivre si ce plafond change). Sinon, un objet sans danger aujourd'hui devient une planche à billets le jour où le métier donne +15 %.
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

**Établi runique.** Un à l'académie d'Aurelia dès le Lot 16, puis un bloc Nexo à poser sur l'île au palier 8 (Cendrefort). Le menu est un coffre, car on y dépose de vrais objets.

| Rareté | Emplacement requis | Source |
|---|---|---|
| Commune | 1er | Minage, marchand |
| Rare | 1er | Défis de la semaine, événements |
| Épique | 2e | Golems anciens |
| Ancienne | 3e, une seule par objet | Donjons |

**Les raretés arrivent par étapes :** Commune et Rare au Lot 16, Épique au Lot 23, Ancienne au Lot 24. Les 2e et 3e emplacements servent dès le Lot 16, car ils acceptent aussi les raretés inférieures.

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

**10 paliers.** Les 8 premiers suivent les 8 générateurs, chacun **ouvre quelque chose** et correspond à une étape de l'histoire. Un débutant ne reçoit donc pas quinze menus d'un coup.

| Palier | Nom | Chapitre à finir | Hub | Ouvre sur l'île |
|---|---|---|---|---|
| 1 | Éclat | 1 | Brumebourg | Générateur 2, boutique |
| 2 | Fragment | 2 | Brumebourg | Générateur 3, défi d'île de la semaine |
| 3 | Îlot | 3 | Brumebourg | Générateur 4, 5e membre |
| 4 | Veilleur | 5 | Brumebourg | Générateur 5, spawners |
| 5 | Autel | 8 | Aurelia | Générateur 6, Nether, nouveaux biomes |
| 6 | Sanctuaire | 11 | Aurelia | Générateur 7, golems-minions |
| 7 | Bastion | 15 | Aurelia | Générateur 8, décorations royales |
| 8 | Citadelle | 20 | Cendrefort | Minerai maison, établi runique et forge sur l'île, défenses contre les invasions |
| 9 | Arche | 25 | Cendrefort | Défenses avancées |
| 10 | Couronne | 30 | Le Seuil | Biome des Terres Noires, autel de glyphe |

**Un palier demande trois choses :** un niveau d'île, un générateur ou de l'argent (table ci-dessous, inchangée), et maintenant **un chapitre terminé** **[validé]**.

- **Un chapitre pas encore sorti ne bloque rien.** Le palier s'ouvre alors sans lui. Sinon, après l'ouverture, un joueur atteindrait le palier 8 vers 39 heures et devrait attendre la sortie de Cendrefort.
- **Un palier obtenu n'est jamais repris**, même quand son chapitre sort plus tard.
- **Le membre le plus avancé de l'île compte.** L'histoire est personnelle, le palier appartient à l'île.
- **L'île ouvre des systèmes par les paliers, les hubs par les chapitres.** L'hôtel des ventes, la banque, l'académie et le marché noir suivent donc l'histoire du joueur, pas son île.

**Table du Lot 3 [validé le 2026-12-20, temps recalculés à 200 points par niveau le 2026-12-27]**, dans `paliers.yml`. L'argent des paliers 2 à 8 est le prix du générateur : on ne paie pas deux fois. Le palier n autorise l'achat du générateur n + 1. Dans `paliers.yml`, une clé `chapitre` s'ajoute dès le Lot 3 ; elle reste sans effet tant que le chapitre n'est pas sorti.

| Palier | Niveau d'île | Générateur | Prix | Taille | Équipe | Arrive vers (`outils/simulation_paliers.py`) |
|---|---|---|---|---|---|---|
| 1 Éclat | 0 | 1 | | 51 × 51 | 4 | début |
| 2 Fragment | 5 | 2 | | 61 × 61 | 4 | 0,6 h |
| 3 Îlot | 12 | 3 | | 71 × 71 | 5 | 2,3 h |
| 4 Veilleur | 25 | 4 | | 81 × 81 | 5 | 5 h |
| 5 Autel | 45 | 5 | | 101 × 101 | 6 | 9 h |
| 6 Sanctuaire | 80 | 6 | | 121 × 121 | 6 | 15 h |
| 7 Bastion | 130 | 7 | | 141 × 141 | 7 | 25 h |
| 8 Citadelle | 200 | 8 | | 161 × 161 | 7 | 39 h |
| 9 Arche | 320 | 8 | $150 000 | 181 × 181 | 8 | 55 h |
| 10 Couronne | 500 | 8 | $300 000 | 201 × 201 | 8 | 86 h |

**Un invité ou un nouveau membre** profite du palier de l'île, mais doit avoir atteint lui-même le chapitre 14 pour accéder à l'hôtel des ventes. Cela freine les doubles comptes.

**Métiers, niveau 50 au maximum :**

| Métier | Gagne en | Bonus propre | Lot |
|---|---|---|---|
| **Fermier** | Récoltant, élevant | Récoltes doublées | 14 |
| **Chasseur** | Tuant des monstres | Butin de mobs | 14 |
| **Mineur** (ajout proposé) | Minant | Minerai doublé | 14 |
| **Pêcheur** (ajout proposé) | Pêchant | Trésors | 14 |
| **Forgeron** | Forgeant | Fabrication moins chère | 16 |
| **Graveur** | Gravant | Runes de meilleure qualité | 16 |
| **Alchimiste** | Distillant récoltes et butins | Potions d'île, respec moins chère | 22 |

- **Il manque un métier à ta liste pour l'activité principale.** Le minage représente presque toutes les 30 premières heures, et le plan prévoit déjà des quêtes Mineur et Pêcheur. Je conseille de les ajouter.
- **Deux spécialités à la fois.** On progresse partout, mais les bonus avancés ne valent que pour deux métiers choisis. Les joueurs ont alors besoin les uns des autres, ce qui fait vivre l'hôtel des ventes.

### 3.14 Activités

| Activité | Fonctionnement | Limites |
|---|---|---|
| **Quêtes du jour** | 3 par jour, tirées selon ce que le joueur a débloqué, 1 changement gratuit | Remise à zéro à 4 h |
| **Quêtes de la semaine** | 3 personnelles et 1 d'île | Remise à zéro le lundi à 4 h |
| **Série de connexion** | Cycle de 7 jours, récompense plus belle chaque jour | Un jour manqué **fait reculer d'un cran**, sans tout effacer. Un joker par semaine |
| **Événements** | Course au minerai, concours de pêche, pluie d'éclats. Calendrier dans le YAML, annoncé dans les hubs | 10 minutes, participation récompensée, pas seulement le podium |
| **Marchand ambulant** | Tobin, dans le hub du joueur, 5 offres par jour tirées d'une liste | Présent toute la journée : personne n'est exclu par ses horaires |
| **Hôtel des ventes** | Remplace le « Marché » de la section 3.7 : prix fixe, puis enchères | 5 % de taxe, 48 h, nombre d'annonces limité |
| **Golems anciens** | 4 boss liés aux 4 éléments, invoqués par un groupe avec une clé | 1 à 8 joueurs, butin selon la participation |
| **Donjons runiques** | 5 à 7 salles assemblées, puis un boss. 10 à 15 minutes, 3 difficultés, une règle spéciale par semaine | 1 à 4 joueurs, 3 donjons à la fois au départ, puis file d'attente |

**Deux points durs :**

- **Combats simultanés.** Le code de boss de SAO n'accepte qu'**un combat à la fois par boss** **[vérifié]**. Il faut donc le réécrire autour d'une « instance » dès les golems anciens. Les donjons s'appuieront dessus.
- **Charge.** La machine a 11 Go pour tout. Avant d'écrire les donjons : essai avec 3 instances et 30 joueurs simulés. S'il échoue, 1 ou 2 instances, ou des monstres sans modèle animé.

**Anti-duplication.** L'hôtel des ventes et les reliques manipulent des objets de valeur. Chaque objet unique porte un numéro, chaque transaction est écrite en base **avant** de rendre l'objet, et les tests coupent le serveur au pire moment.

### 3.15 Social

- **Murs de classement dans les hubs (MC GUI) :** niveau d'île, semaine en cours, collections, métiers, donjons. Rafraîchis toutes les 5 minutes, pas en continu.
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
| **Mise à jour automatique** | MC GUI recharge une page modifiée en une seconde environ, sous-dossiers compris **[vérifié]** |
| **Joueurs sous shader** | Version coffre, selon leur choix `/menus coffre`, ou directement `/wiki coffre` |

**Livré en deux temps** (décidé le 2026-12-18) :

| | Lot 2 : première version (**codée**) | Lot 10 : version complète |
|---|---|---|
| **Pages** | Accueil, catégories, une page par élément, en page et en coffre | Catégories arrivées entre-temps, liens croisés vers prix, quêtes et recettes |
| **Contenu** | Îles (3), générateurs (8 niveaux), minerais (9 : à quel niveau, avec quel taux), premiers pas (8), commandes (liste choisie) | Tout ce qui existe |
| **Recherche** | `/wiki fer`, avec complétion | Fenêtre de saisie, fautes tolérées |
| **Nouveautés** | Non : rien à comparer | Oui |
| **Contrôles à la compilation** | Oui, dès le départ | Oui |

Entre les deux, les Lots 3 à 8 ajoutent chacun leurs fiches : valeurs et paliers, prix, personnages rencontrés, quêtes.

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
| **Sauvegarde hors du disque** | Prévue au dernier lot. Elle doit exister **avant la bêta**, dès qu'il y a des îles à perdre | S | 10 |
| **Boîte de récompenses** | Inventaire plein, gain hors ligne, vente conclue : rien ne doit se perdre | S | 7 |
| **Objets liés, sauvetage du vide** | Voir section 3.12 | S | 16 |
| **Anti-AFK** | Sans lui, essence et métiers se gagnent avec un poids sur la souris | S | 14 |

**Recommandé :**

| Ajout | Pourquoi | Effort | Lot |
|---|---|---|---|
| **« Pendant ton absence »** | Au retour : production des golems, ventes, quête à finir. Donne tout de suite quelque chose à faire | S | 15 |
| **Grand Glyphe d'Aurelia** | Projet commun : tout le serveur offre des ressources, et le Grand Glyphe se rallume par étapes visibles. Grosse sortie d'argent, et un but même pour un petit serveur | M | 18 |
| **Bonus de retour et coup de pouce aux nouveaux** | Un joueur qui revient après deux semaines doit pouvoir rattraper | S | 20 |
| **Réglages de confort** | Couper particules, sons, messages. Beaucoup de systèmes finissent par faire beaucoup de bruit | S | 12 |

**Plus tard :**

| Ajout | Pourquoi attendre | Effort |
|---|---|---|
| **Renaissance d'île** | Recommencer volontairement contre un avantage cosmétique. Bonne réponse à la question des saisons, sans effacer le travail de personne. Utile seulement quand des joueurs auront tout fini | M |
| **Guildes ou alliances d'îles** | Inutile sans une trentaine de joueurs réguliers | L |

**Déconseillé :** coffres à clés aléatoires et avantages payants. Ils rapportent vite, mais usent la confiance des joueurs.

### 3.18 Histoire : 35 chapitres **[validé]**

`HISTOIRE.md` dit **quoi** raconter. Cette section dit **comment** le jeu le fait.

| Hub | Chapitres | Sort avec | Moment |
|---|---|---|---|
| **Brumebourg** | 1 à 5 | Lots 5, 6 et 8 | Bêta |
| **Aurelia** | 6 à 15 | Lots 13 à 18 | Ouverture |
| **Cendrefort** | 16 à 25 | Lots 21 à 24 | Mises à jour |
| **Le Seuil** | 26 à 35 | Lots 25 et 26 | Mises à jour |

**Un moteur, puis du contenu.** Le moteur s'écrit une fois (Lots 5 et 6). Chaque chapitre est ensuite un fichier `histoire/chapitre-01.yml` : des étapes, des dialogues, des récompenses.

| Type d'étape | Exemple |
|---|---|
| Parler | Aldric te confie l'île |
| Aller | Trouver Bram à la forge |
| **Livrer** | Rapporter 64 blés et 16 lingots de fer **de ton île** |
| Construire, fabriquer | Poser un générateur, fabriquer une pioche |
| Atteindre | Palier 2, générateur 3 |
| Combattre | Repousser les éclaireurs démons |
| Regarder | Une scène courte, sans action |

**Chaque chapitre demande des ressources de l'île.** Budget visé : 20 à 30 minutes d'île sur l'heure du chapitre, à régler avec la simulation d'économie. Les objets livrés sont consommés : c'est aussi une sortie de ressources utile.

**Dialogues.** Le joueur est muet : seulement des boutons d'action (« Continuer », « Accepter », « Plus tard ») et parfois un geste. Un même texte a deux affichages :

| Joueur | Affichage |
|---|---|
| Menus en page | Bandeau de calcaire en bas de l'écran, façon Zelda : nom, texte, boutons. Le monde reste visible au-dessus |
| Shader, pack refusé, menus en coffre | Fenêtre native du jeu : elle marche sans pack, et Échap y fonctionne |

- **Quitter ne fait rien perdre.** Shift, Fermer ou Échap valent « Plus tard » : le personnage reprend au même endroit.
- **En combat, pas de page.** MC GUI assoit le joueur : les répliques passent alors en texte au-dessus du personnage.
- **`/journal`** : chapitre en cours, prochaine étape, ressources déjà réunies.

**Combats dans le hub, sans copie du monde.** Les démons ne sont visibles et vulnérables que pour le groupe concerné, et la nuit ne tombe que pour lui. L'API de Paper le permet **[vérifié]**, l'effet en jeu est **[à tester]**. De vraies arènes séparées n'arrivent qu'avec les boss (Lot 23).

**La première rune se voit dès le chapitre 1, mais ne donne rien.** Le glyphe s'allume sur la main du joueur pendant l'attaque, puis il reçoit la rune :

| Quand | Ce que fait la rune |
|---|---|
| **Chapitre 1** (Lot 6) | **Effet purement visuel :** la main brille et des particules l'entourent. Aucun pouvoir, aucun bonus, aucune ligne qui laisse croire le contraire |
| **Chapitre 12** (Lot 16) | Elle s'éveille à l'académie d'Aurelia et reçoit son vrai effet |

- C'est un objet lié : ni vendu, ni jeté, ni perdu, ni échangé.
- L'effet a son interrupteur dans les réglages de confort, et reste discret : quelques particules, vues des joueurs proches seulement.
- **[à tester]** au Lot 6 : l'éclat sur la main, vu par soi et par les autres, avec et sans shader.

**Ne jamais bloquer un joueur :**

- Progression enregistrée à chaque étape. Après une déconnexion, l'étape en cours recommence.
- `/histoire reprendre` relance l'étape. Côté admin, `/histoire aller <joueur> <chapitre> <étape>` sert à tester sans tout rejouer.
- La compilation refuse un chapitre qui cite un personnage ou un objet absent, ou une ressource que l'île ne peut pas encore produire.

**Vérifié pour le Lot 5** (vrai client, serveur jetable, 2026-12-27) :

| Sujet | Constat |
|---|---|
| Personnages | Les mannequins du jeu portent nos peaux, lues dans le pack du serveur. Aucun plugin de PNJ à ajouter |
| Sans le pack | La peau manquerait : ces joueurs voient un villageois du bon métier à la place |
| Bandeau | Le personnage reste visible au-dessus. MC GUI tourne la vue vers un point cardinal : le plugin place donc le joueur face au personnage |
| Place | S'il manque de la place autour du joueur, MC GUI change de caméra et cache le personnage. Chaque repère de dialogue doit être dégagé |
| Bulles | Une page par bulle, reliées par des liens : pas de clignotement. Le premier appui sur Espace est à lire par notre plugin |
| Brume | Un biome à nous, dans un petit datapack livré avec le monde : couleur et distance de la brume, sans pack ni shader |
| Changement de monde | MC GUI garde une image du monde derrière la page. Ouverte pendant l'écran de chargement, elle montrerait l'ancien monde : le plugin attend que le joueur voie le hub |
| Discussion | Les messages s'affichent par-dessus le bandeau : ceux d'une étape attendent la fin du dialogue |
| WorldGuard | Refuser l'apparition des créatures dans le hub bloquerait aussi nos personnages : le hub interdit seulement de casser, poser et se battre |

**Wiki sans divulgation :** une fiche de personnage ou de lieu n'apparaît qu'une fois rencontré.

### 3.19 Groupes : `/groupe` **[validé]**

Les règles viennent de la bible : 1 à 4 joueurs, le chef lance le chapitre.

| Situation | Règle |
|---|---|
| Un membre en est au même point | Il valide l'étape avec le groupe |
| Un membre est plus avancé | Il aide, ne perd rien, ne valide rien. Petite récompense, une fois par jour |
| Un membre est moins avancé | Il participe au combat, sans avancer dans l'histoire |
| Ressources à livrer | **Une seule livraison pour tout le groupe, payée une seule fois.** Tous ceux qui valident l'étape sont marqués : aucun ne peut la refaire, ni seul, ni dans un autre groupe |
| Dialogue | Chacun lit à son rythme ; le combat part quand tous sont prêts |
| Difficulté | Vie des ennemis × 1, 1,6, 2,2 et 2,8 pour 1 à 4 joueurs |
| Tous à terre | Le combat recommence, rien n'est perdu |
| Déconnexion | Place gardée 5 minutes, puis le rôle de chef passe au suivant |

Le groupe est indépendant de l'équipe d'île. Les donjons (Lot 24) et les golems anciens (Lot 23) le réutilisent.

### 3.20 Hubs **[validé]**

**Chaque hub est un monde à part, décrit par des repères.** Un fichier `hubs.yml` donne la position de chaque repère : `auberge`, `forge`, `marche`, `porte`... Les chapitres et les PNJ citent le repère, jamais des coordonnées. Changer de carte revient donc à remplacer le monde et ce fichier.

- **`/hub`** mène au hub le plus avancé. `/hub brumebourg` ou le menu ramènent aux anciens. `/spawn` devient un raccourci de `/hub`.
- **Hub provisoire :** une plateforme de 64 × 64 environ, avec les bâtiments clés en version simple et les PNJ du moment.
- **Protection :** ni casse, ni pose, ni monstres naturels, ni PvP.
- **Mémoire :** un monde vide de joueurs ne charge presque rien. Mesure avec spark à chaque nouveau hub.
- **Livraison :** un monde passe par un lot et `deploy.sh`, avec un snapshot Proxmox avant. Jamais par la mise à jour automatique.

| Hub | Vraie carte | À savoir avant d'acheter |
|---|---|---|
| **Brumebourg** | **À choisir avant le Lot 19.** Piste : [Farmer's Heaven](https://builtbybit.com/resources/spawn-farmers-heaven-150x150.106958/), 150 × 150 | Il faut **un petit village**, comme dans la bible. Azure Crown est écarté : 400 × 400, et c'est un château. À vérifier pour Farmer's Heaven : le résumé de la fiche parle d'une île avec une grande montagne au centre, des maisons, un marché et 6 emplacements de PNJ. Prix, version du jeu et licence non vus |
| **Aurelia** | [Large Medieval Hub](https://builtbybit.com/threads/%E2%AD%90-hub-%C2%BB-large-medieval-hub-%C2%BB-600x600.635704/) | 600 × 600. La fiche annonce des **blocs 1.8** dans tous les fichiers, même celui pour 1.18+. Je n'ai vu de blocs 1.16 que pour la version hiver. Licence non trouvée |
| **Cendrefort** | Aurelia copiée puis détruite | Ruines faites par script sur le Paper jetable. Il faut donc la vraie Aurelia d'abord, et une licence qui permet de la modifier |
| **Le Seuil** | À trouver, avant le Lot 25 | |

Ces informations viennent d'extraits de recherche, pas des pages elles-mêmes : **à relire sur chaque fiche avant de payer.** D'après BuiltByBit, la « Standard EULA » couvre tous tes projets et oblige à citer l'auteur, mais ne s'étend pas à d'autres personnes. Conséquences :

- Les cartes ne vont **pas dans le dépôt GitHub**.
- Leurs auteurs sont cités dans le wiki et dans le hub.

### 3.21 Discord : DiscordSRV **[validé]**

| Fonction | Comment |
|---|---|
| **Chat** | Un salon relié au chat du jeu, dans les deux sens |
| **Console** | Un salon visible des seuls administrateurs. **Liste blanche de commandes**, commande `!c` coupée, adresses IP retirées des lignes par un filtre |
| **Liaison des comptes** | `/discord link` donne un code à envoyer au bot. Récompense donnée par **notre** plugin, une fois par joueur **et** une fois par compte Discord. Sinon, délier puis relier pourrait la redonner |
| **Rôles de progression** | Quatre groupes LuckPerms sans aucune permission : Brumebourg, Aurelia, Cendrefort, Le Seuil. DiscordSRV les copie, **du jeu vers Discord seulement** : un rôle donné à la main sur Discord n'ouvre rien en jeu |
| **Statut et classements** | Deux messages fixes, modifiés toutes les 5 minutes par notre plugin |
| **Annonces de mise à jour** | Une étape à la fin du workflow Publier envoie les nouveautés par un webhook. L'adresse est dans le secret GitHub `DISCORD_WEBHOOK_MAJ`. Si Discord ne répond pas, la publication réussit quand même |

- **Récompense de liaison proposée :** un titre et $250, pas plus. Discord ne doit pas devenir obligatoire.
- **Publier vert ne veut pas dire « en jeu ».** Les textes arrivent en quelques minutes, le plugin à 5 h. Le message le dira.
- **Le jeton du bot reste sur le serveur**, dans `plugins/DiscordSRV/config.yml`, tapé par toi dans Pelican. Ni dans GitHub, ni dans un journal, ni dans une conversation. En cas de doute : le régénérer sur le portail Discord.
- **Le salon console vaut un accès administrateur au serveur :** double authentification pour tous ceux qui le voient.
- **À annoncer dans les règles :** la liaison enregistre l'identifiant Discord du joueur.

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
| Forge (`SAOStuff`) | **Reprendre, Lot 16** | Configurable, déjà isolée de l'économie. Recettes et prix à refaire |
| Armures 3D (`design/armures3d/`) | **Reprendre l'outil** | Bon support de cosmétiques. Dessins à refaire |
| PNJ (`SAONPC`) | **Reprendre, Lot 5** | Déjà bâti sur l'entité `Mannequin`. Les 20 personnages de l'histoire, quêtes à rebrancher |
| Golems (`SAOMobs`) | **Reprendre les modèles** | L'intelligence de combat ne sert que pour les événements |
| Boss et arènes (`SAOMobs/boss`) | **Reprendre en partie, Lot 23** | Arène en monde vide, phases et butin réutilisables. Mais un seul combat à la fois par boss : à réécrire en instances |
| Système de stats Attaque, Défense, Vitesse | **Écarter pour l'instant** | Skyblock classique. Runes, sets et talents donnent des effets plafonnés, pas des stats (section 3.8) |
| Stats dans la grille de craft 2×2 | **Écarter** | Le joueur a besoin de cette grille au début |
| Protection « ni casse ni pose » | **Écarter** | L'inverse du Skyblock |
| Faim et régénération maison (`Survie`) | **Écarter** | La nourriture vanilla fait partie du jeu |
| Classes, Link Start, packs d'inventaire par classe | **Écarter** | Pas de classes |
| Zones d'apparition et analyse de carte | **Écarter** | Pas de monde ouvert |
| `SAOCore.java` | **Écarter** | Un fichier de 92 Ko qui mélange tout : on réécrit un noyau propre |

**Attention au nom :** les textures et textes qui citent Sword Art Online ou Aincrad ne doivent pas passer dans le Skyblock. C'est la marque d'un tiers, et ce serait confus avec un projet en pause.

## 5. Les lots

Même méthode que SAO : aperçus, ton accord, code et tests, répétition sur faux serveur, puis **tu mets en ligne**. Le plugin, ses textes et les textures passent par GitHub ; les autres plugins et les mondes par `deploy.sh`.

**Numéros changés en version 5** à partir du Lot 5. Ancien → nouveau : Quêtes 5 → 7, Wiki 6 → 10, Interface 7 → 12, Spawners 8 → 13, Métiers 9 → 14, Golems 10 → 15, Forge 11 → 16, Hôtel des ventes 12 → 17, Événements 13 → 18, Ouverture 14 → 20, Grimoire 15 → 22, Golems anciens 16 → 23, Sets 17 → 25, Donjons 18 → 24.

### Déjà en jeu

Lots 0, 0b, 1 et 2 : socle, MC GUI, îles de départ et menus, générateur et première version du wiki.

### Étape A : jusqu'à la bêta fermée, avec l'Acte I

| Lot | Système | Histoire | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **3. Paliers d'île** (**moteur codé**, menus à refaire) | Valeurs des blocs, classements, 10 paliers, équipe jusqu'à 8. Menus en calcaire | Clé `chapitre` prête, sans effet | Pages en calcaire | 2 |
| **4. Boutique et argent** (**commencé**) | Prix, `/vendre`, contrôle anti-boucle | Le marchand est Tobin | Prix, simulation d'économie | 3 |
| **5. Moteur d'histoire et hubs** | PNJ, dialogues, `/journal`, `/hub`, Brumebourg provisoire | Chapitre 1, étapes 1 à 3 : réveil, village, île | Bandeau de dialogue, hub, 3 étapes en jeu | 4 |
| **→ Point sécurité et bugs n° 1** | | | Ta liste de tests | 5 |
| **6. Chapitre 1 et groupes** | `/groupe`, combats privés, récompenses de chapitre, première rune (effet visuel seulement) | **Chapitre 1 complet** : attaque, marque, Orin | Le chapitre, seul puis à plusieurs | 5 |
| **7. Quêtes** | Défis du jour et de la semaine, série, boîte de récompenses, 5 branches | | Liste des quêtes | 3, 4 |
| **8. Fin de l'Acte I** | Quêtes annexes de Brumebourg | **Chapitres 2 à 5** | Textes, puis les chapitres | 6, 7 |
| **9. DiscordSRV** | Section 3.21 | Rôle Brumebourg | Salons, commandes permises, récompense | 5 |
| **10. Wiki et advancements** | Wiki complet : recherche, nouveautés, liens. 20 advancements. **Sauvegarde hors du disque** | Fiches des personnages rencontrés | Arbre, pages du wiki | 8 |
| **→ Point sécurité et bugs n° 2** | | | Ta liste de tests | 10 |
| **→ Bêta fermée** | 5 à 10 joueurs, une à deux semaines. **Condition d'entrée : une sauvegarde hors du disque faite et restaurée une fois** | Acte I | Réglage des chiffres | |

### Étape B : jusqu'à l'ouverture, avec l'Acte II

| Lot | Système | Histoire | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **11. Migration 26.x** | Paper et Java 25, si ModelEngine et MC GUI suivent | | Essai complet en jeu | Bêta |
| **12. Interface** | HUD avec l'objectif du chapitre, profil, réglages de confort | | Aperçus « Comme en jeu » | 11 |
| **13. Aurelia et spawners** | Aurelia provisoire, boutique complète, spawners | Chapitres 6 et 7 | Hub, essai de charge | 8 |
| **14. Métiers et collections** | 4 métiers, 25 collections, calculateur de bonus, anti-AFK | Chapitres 8 et 9 | Plafonds, simulation | 7, 13 |
| **15. Golems-minions** | Essai de charge d'abord, puis 4 golems, « Pendant ton absence » | Chapitres 10 et 11 : le roi reconnaît le Porteur | Aperçus, charge | 4 |
| **→ Point sécurité et bugs n° 3** | | | Ta liste de tests | 15 |
| **16. Forge et runes** | 12 runes, outils évolutifs, objets liés, Forgeron et Graveur | Chapitres 12 et 13 : l'académie, Élyne. La première rune s'éveille | Aperçus, recettes, effets | 14 |
| **17. Hôtel des ventes** | Prix fixe, enchères, banque, marchand ambulant | Chapitre 14 : Mortimer | Menus, tests anti-duplication | 4 |
| **18. Événements et social** | 3 événements, titres, cosmétiques, Grand Glyphe | Chapitre 15 : la trahison de Séraphis | Calendrier, aperçus | 3, 14 |
| **19. Vrais hubs** | Le village choisi pour Brumebourg et Large Medieval Hub, à la place des provisoires | Repères replacés, chapitres 1 à 15 rejoués | Les deux cartes en jeu | Tes achats |
| **20. Ouverture** | Anti-triche, règles, modération, charge finale, bonus de retour | | Liste de contrôle | tout |
| **→ Point sécurité et bugs n° 4, puis ouverture** | | Actes I et II | | 20 |

### Étape C : une mise à jour toutes les 3 à 4 semaines

| Lot | Système | Histoire | Ce que tu valides | Dépend de |
|---|---|---|---|---|
| **21. Cendrefort** | Hub en ruine, minerai maison, établi runique et forge sur l'île, invasions | Chapitres 16 à 18 | Hub, invasions, charge | 16, 19 |
| **22. Grimoire et Alchimiste** | 40 talents, essence rétroactive, respec, potions d'île | Chapitres 19 et 20 : Orin, sœur Maëlle | Arbre complet, plafonds | 14 |
| **23. Golems anciens** | Moteur de boss en arènes séparées, 4 boss | Chapitres 21 et 22 | Modèles, attaques, butin | 16, 18 |
| **24. Donjons runiques** | Essai de charge d'abord, puis 1 donjon, 3 difficultés | Chapitres 23 à 25 : combat contre Séraphis | Salles, charge, butin | 23 |
| **25. Le Seuil, sets et reliques** | Dernier hub, 4 sets 3D, 12 reliques | Chapitres 26 à 30 | Aperçus portés, bonus | 23, une carte |
| **→ Point sécurité et bugs n° 5** | | | Ta liste de tests | 25 |
| **26. Le château** | Donjon final, Vorhan, Morvhaal en plusieurs phases | **Chapitres 31 à 35**, choix final | Les combats, les deux fins | 24, 25 |
| **27. Nouveau cycle** | Histoire rejouable, contrats, premières Chroniques | Dialogues qui changent | Récompenses | 26 |
| **Ensuite** | Acte 2, événements de saison, renaissance d'île | | Selon les chiffres de rétention | |

**Chaque lot ajoute aussi ses fiches de wiki, ses advancements et sa ligne « Nouveautés » (dès le Lot 10).**

### Ce qui change dans les lots déjà prévus

| Lot de la version 4 | Changement |
|---|---|
| **3. Paliers** | Le moteur codé sur la branche `lot3-paliers` est gardé. **Ses menus sont au style « Arbre de progrès » : à refaire en calcaire, gravé, mousse et jade.** Une clé `chapitre` par palier. Ne pas fusionner cette branche telle quelle |
| **4. Boutique** | Suit le Lot 3 comme prévu : sans elle, un joueur n'a aucun revenu. Les golems de cuivre marchands laissent la place à Tobin |
| **5. Quêtes** | Perd le tutoriel, remplacé par le chapitre 1. Garde les défis, la série et les branches |
| **6. Wiki** | Gagne les fiches de personnages, cachées avant la rencontre |
| **8 à 13** | Chaque système est présenté par un ou deux chapitres d'Aurelia |
| **11. Forge et runes** | Runes à l'académie d'Aurelia, établi sur l'île seulement à Cendrefort |
| **14. Ouverture** | La migration 26.x en sort et passe juste après la bêta |
| **17 et 18** | Échangés : Séraphis (chapitre 25) a besoin des donjons, les sets légendaires vont au Seuil |

### Pourquoi cet ordre

1. **Paliers et boutique d'abord.** Ils sont presque faits, et les chapitres s'appuient dessus : livrer des ressources n'a de sens que si l'île et l'argent tournent.
2. **Le moteur avant les chapitres.** Trois étapes jouables au Lot 5 suffisent pour juger les dialogues et le hub, avant d'écrire 35 chapitres dessus.
3. **DiscordSRV juste avant la bêta.** Les testeurs auront un endroit où parler. Il ne dépend que des hubs : il peut avancer si tu le veux plus tôt.
4. **Un système, un chapitre qui le présente.** Le joueur n'ouvre jamais un menu qu'aucun personnage ne lui a expliqué.
5. **Les hubs provisoires d'abord.** Tu n'achètes les cartes qu'une fois l'histoire validée en bêta. Elles arrivent au Lot 19, déjà converties pour la bonne version du jeu.
6. **Ouvrir avant d'avoir tout fini.** Quinze chapitres représentent environ 15 heures d'histoire, et l'île occupe au-delà. Les vingt autres donnent de vraies mises à jour à annoncer.

**Le prix de ce choix :** l'ouverture demande 18 lots au lieu de 12 depuis aujourd'hui. L'histoire n'est pas un ajout, c'est presque un second projet.

### Points sécurité et bugs

Tous les 5 lots, sans nouveauté dedans. Livrable : un rapport, les corrections, et **une liste de tests à cocher pour toi**.

| N° | Après | Ce qui est examiné en priorité |
|---|---|---|
| 1 | Lot 5 | Argent et prix, duplication par les menus, permissions d'un compte non op, îles protégées |
| 2 | Lot 10 | Groupes, récompenses en double, console Discord, secrets, sauvegarde restaurée |
| 3 | Lot 15 | Spawners et golems, production hors ligne, bonus cumulés, charge |
| 4 | Lot 20 | Hôtel des ventes, objets uniques, coupure du serveur au pire moment, anti-triche |
| 5 | Lot 25 | Boss, donjons, butin, objets liés |

**Point n° 1 fait** le 2026-12-27 : rapport, corrections et liste de tests dans `SECURITE.md`.

**Tests d'exploit de la boutique, au point n° 1.** À refaire sur le vrai serveur, avec un compte non op :

- [ ] **Règle des prix :** acheter puis revendre chaque objet présent des deux côtés perd toujours de l'argent.
- [ ] **Prix incohérent :** mettre l'achat au prix de la vente, puis en dessous. Le plugin refuse l'objet et l'écrit dans la console, au démarrage comme après `/glyphara recharger`.
- [ ] **Recettes :** acheter, fabriquer, fondre ou casser, puis revendre ne rapporte rien, recettes ajoutées par d'autres plugins comprises.
- [ ] **Villageois :** argile et verre achetés, contre émeraudes : troc refusé. Blé cultivé contre émeraudes : accepté.
- [ ] **Objets spéciaux :** renommé, enchanté, objet Nexo, première rune, objet de quête. Ni `/vendre`, ni `/vendre tout`, ni les menus ne les prennent.
- [ ] **Barre du bas :** aucun menu ni `/vendre tout` n'y touche.
- [ ] **Duplication :** clics répétés, inventaire plein, déconnexion ou mort pendant un achat ou une vente. Argent et objets tombent juste au centime.
- [ ] **Livraison à Aldric :** 16 bûches et 64 pierres contre $150, une seule fois par joueur. Double appui, `/histoire reprendre`, déconnexion au moment du clic, redémarrage, mode créatif : jamais deux paiements, jamais un paiement sans les objets.
- [ ] **Livraison en groupe** (dès le Lot 6) : un seul paiement pour le groupe. Un membre qui l'a déjà faite, seul ou ailleurs, ne la refait pas en changeant de groupe.
- [ ] **Objets d'histoire :** le pain de Hilda ne se vend pas, ne se jette pas et ne se reçoit qu'une fois.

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
| Simulation d'économie | Lots 2, 4, 8, et 13 à 22 | Heures de jeu nécessaires par palier, recherche de boucles d'argent |
| **Chapitre joué par un faux joueur** | Chaque chapitre | Du début à la fin, seul et à quatre, avec une déconnexion à chaque étape |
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
| Paper 1.21.11 sans correctifs, et des plugins qui passent à Java 25 (WorldEdit, FancyNpcs, FancyHolograms) | Pas de code NMS, migration au Lot 11, avant les gros modèles et les vrais hubs |
| Connecteur Nexo de SuperiorSkyblock2 trop ancien | Démarre sans erreur (Lot 0). Comptage des blocs testé au Lot 3, sinon on les déclare par l'API |
| MC GUI abandonné, cassé par une mise à jour ou trop lourd | Version coffre de chaque menu, interface `Pages`, version figée par SHA-256 |
| Joueur sous shader bloqué devant une page vide | Page de vérification, `/menus coffre`, avertissement traduit |
| Golems trop lourds à afficher | Essai de charge avant le code, deux plans B |
| Économie qui s'emballe | Simulation, test anti-boucle, bêta avant l'ouverture |
| Duplication d'objets | Tests dédiés au marché et aux minions, CoreProtect |
| Mémoire : 11 Go pour toute la machine, panel et base compris | Mesure avec spark à chaque lot, plafonds par île |
| Perte de données | Sauvegarde automatique hors du disque du serveur, **avant la bêta** (Lot 10) |
| Trop de systèmes, joueurs perdus | Un palier d'île ouvre un système à la fois, wiki, réglages de confort |
| Bonus qui s'additionnent sans fin | Un seul calculateur, plafonds dans `bonus.yml`, simulation au plafond |
| **Projet trop gros, jamais ouvert** | Ouverture avec 15 chapitres sur 35. Si ça traîne : ouvrir avec 10, à la reconnaissance du Porteur |
| **Tester l'histoire prend du temps** | Une heure de jeu par chapitre, donc environ 15 heures pour toi avant l'ouverture. Un faux joueur vérifie la mécanique, la commande admin saute à l'étape voulue. **Seul un vrai joueur juge si c'est bien raconté** |
| **Histoire finie trop vite après l'ouverture** | Ressources d'île à chaque chapitre, quêtes annexes, défis du jour. Cendrefort (chapitres 16 à 18) est la toute première mise à jour |
| **Joueur bloqué dans un chapitre** | Étape relançable, contrôles à la compilation, commande admin |
| **Récompense de chapitre touchée deux fois** | Marque en base écrite avant de donner, tests avec coupure |
| **Beaucoup de combats privés en même temps** | Essai de charge au Lot 6, nombre maximal réglable puis file d'attente |
| **Carte achetée inutilisable** (licence, vieux blocs, taille) | Lire la fiche avant de payer, conversion essayée sur le Paper jetable, repères au lieu de coordonnées |
| **Jeton Discord volé ou console exposée** | Jeton sur le serveur seulement, liste blanche de commandes, double authentification, DiscordSRV 1.30.6 au minimum |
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
| **Lot 3** | **En ligne** depuis le 2026-12-27 (plugin `Glyphara 1.2.0`, mise à jour automatique) et **testé en jeu** le même jour : exploits bloqués, pages Palier et Classement, tableau à droite. Corrections `1.2.1` (fond calcaire de tous les menus en coffre, message d'affichage unique, une barre par condition) **confirmées en jeu** le même jour. `1.2.2` : un même refus ne se répète pas avant 5 secondes. `1.2.3` : 200 points par niveau d'île |
| **Lot 4** | **En ligne et testé en jeu** le 2026-12-27 (plugin `Glyphara 1.3.0`), échange de villageois rentable bloqué compris. `1.3.1`, confirmée en jeu : `/generateur`, `/valeurs`, `/ile` et `/aide`. L'ancien début, au style « Arbre de progrès », reste sur la VM (branche locale `lot4-boutique`) |
| **Lot 5** | **Codé et essayé sur serveur jetable** le 2026-12-27 (plugin `Glyphara 1.4.0`, lot `lot5-hub`) : moteur d'histoire, hub provisoire de Brumebourg, journal, étapes 1 à 3 du chapitre 1. **À mettre en ligne et à tester en jeu** |
| **Histoire et univers** | **Écrits** le 2026-12-21 (`HISTOIRE.md`) |
| **Version 5 du plan** | **Validée** le 2026-12-26, décisions 31 à 37 comprises |
| **Mise à jour automatique** (GitHub vers Pelican) | **Active** depuis le 2026-12-20, avec et sans redémarrage. La première avec redémarrage a échoué parce que Pelican autorisait 0 sauvegarde : limite passée à 3 le 2026-12-26. Le programme remplace ses propres sauvegardes quand la limite est atteinte (branche `maj-sauvegardes`). Les autres plugins et les mondes passent toujours par un lot et `deploy.sh` |
| **Sortie des pages**, tableau à droite et barre du haut (plugins 1.1.1 et 1.1.2) | **En ligne et validés en jeu** le 2026-12-26 : E, Retour (Q), Shift, tutoriel, tableau, barre, menus en coffre et en page |
| Refus du pack MC GUI (étape 5 du Lot 0b) | **Vu en jeu par l'utilisateur le 2026-12-19** : `/menus` s'ouvre bien en coffre. Le message qui explique pourquoi arrive avec le Lot 2 |
| Sauvegarde hors du disque | À livrer au Lot 10 : **pas de bêta sans elle** |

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
| 6 | Genre | Skyblock classique, forge (Lot 16 depuis la version 5), pas de stats au départ |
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

**Prises le 2026-12-18 avec la version 4** (numéros de lots de l'époque) **:**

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
| 27 | Style des menus | « Arbre de progrès ». **Remplacée par la décision 30** |
| 28 | Paliers, valeur des blocs, classements | Les tables proposées au Lot 3 |
| 29 | Livraison | Par GitHub : une branche par sujet, pull request vers `main`, puis `main` vers `production` |

**Prise le 2026-12-26 :**

| N° | Sujet | Décision |
|---|---|---|
| 30 | Style des menus | **Le style actuel** : calcaire gravé, mousse, jade |

**Prises le 2026-12-26 avec la version 5 :**

| N° | Question | Décision | Pourquoi |
|---|---|---|---|
| 31 | Ouvrir avec combien de chapitres ? | **15, à la fin de l'Acte II** | Attendre les 35 repousserait l'ouverture de 6 lots |
| 32 | Lien entre paliers et chapitres | **La table de la section 3.13**, sans blocage si le chapitre n'est pas sorti | L'histoire guide, sans enfermer |
| 33 | Quand migrer en 26.x ? | **Juste après la bêta**, au Lot 11 | 1.21.11 n'a plus de correctifs, et de plus en plus de plugins exigent Java 25. Condition : que ModelEngine R4.2.0 suive |
| 34 | Dialogues | **Bandeau de calcaire**, fenêtre native en secours | Garde ton style, et marche aussi sous shader |
| 35 | Un joueur peut-il avoir son île sans attendre la fin de l'introduction ? | **Oui**, `/is` marche dès l'arrivée, l'histoire l'attend | Garde l'objectif d'un générateur en moins de 5 minutes |
| 36 | La première rune du chapitre 1 | **Un effet purement visuel dès le chapitre 1** (main qui brille, particules), **sans pouvoir**. Le vrai effet s'éveille au chapitre 12 (section 3.18) | Le joueur voit tout de suite qu'il est à part, sans avantage avant le Lot 16 |
| 37 | Carte de Brumebourg | **Pas Azure Crown : c'est un château, pas un village.** Brumebourg sera un petit village, piste [Farmer's Heaven](https://builtbybit.com/resources/spawn-farmers-heaven-150x150.106958/) (150 × 150), à choisir avant le Lot 19 | La bible décrit un village de 150 × 150. Le hub provisoire suffit d'ici là |

Certains tableaux de la bible comptent deux fois les chapitres 5, 15 et 25. J'ai suivi ton découpage : 1 à 5, 6 à 15, 16 à 25, 26 à 35.

## 10. Sources

Consultées le 2026-12-18 :

- Paper : [versions et support](https://fill-ui.papermc.io/projects/paper/version/1.21.11)
- SuperiorSkyblock2 : [code source](https://github.com/BG-Software-LLC/SuperiorSkyblock2), [jars](https://hub.bg-software.com/), [page Spigot](https://www.spigotmc.org/resources/87411/)
- BentoBox : [code source](https://github.com/BentoBoxWorld/BentoBox), [BSkyBlock](https://github.com/BentoBoxWorld/BSkyBlock/releases), [modules](https://docs.bentobox.world/en/latest/BentoBox/About/Addons/)
- Nexo : [versions prises en charge](https://docs.nexomc.com/version-support)
- MC GUI : [code et documentation](https://github.com/resourcepack-ai/mcgui), version 0.9.1
- ModelEngine : [versions publiées](https://mvn.lumine.io/repository/maven-public/com/ticxo/modelengine/ModelEngine/maven-metadata.xml)
- Plugins de base : API de [Modrinth](https://modrinth.com), jars BentoBox compris (version de Java lue dans les fichiers)

Consultées le 2026-12-26 :

- DiscordSRV : [version 1.30.6](https://github.com/DiscordSRV/DiscordSRV/releases/tag/v1.30.6), et ses fichiers de réglage dans le même dépôt
- FancyNpcs, FancyHolograms, DecentHolograms, BetonQuest, Multiverse-Core, VoidGen, FastAsyncWorldEdit : jars de [Modrinth](https://modrinth.com), version de Java lue dans les fichiers
- Citizens : [réglage de compilation](https://github.com/CitizensDev/Citizens2/blob/master/main/pom.xml)
- Paper : [fenêtres de dialogue](https://docs.papermc.io/paper/dev/dialogs/), et l'API 1.21.11 elle-même
- Cartes : [Farmer's Heaven](https://builtbybit.com/resources/spawn-farmers-heaven-150x150.106958/), [Azure Crown](https://builtbybit.com/resources/azure-crown-survival-spawn.89481/) (écarté), [Large Medieval Hub](https://builtbybit.com/threads/%E2%AD%90-hub-%C2%BB-large-medieval-hub-%C2%BB-600x600.635704/), [licences BuiltByBit](https://builtbybit.com/wiki/resource-eulas/), lus par extraits de recherche
