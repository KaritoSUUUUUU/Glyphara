# Glyphara — suivi du développement

Dec 21, 2026 · @Max

## Où on en est

Le socle, les îles, les menus, le générateur et la première version du wiki tournent sur le serveur, et les mises à jour arrivent toutes seules depuis GitHub.

| Étape | Contenu | État |
| --- | --- | --- |
| Archivage | Aincrad et SAO mis de côté sans rien supprimer, avec `REPRISE.md` pour reprendre plus tard | Fait |
| Lot 0 — Socle | SuperiorSkyblock2, EssentialsX, LuckPerms, Vault, PlaceholderAPI, WorldEdit, WorldGuard, CoreProtect ; spawn dans le vide protégé | Déployé et testé |
| Lot 0b — MC GUI | Pages HTML en jeu, pack hébergé sur `packs.karito.fr`, repli en coffre si le pack est refusé | Déployé et testé |
| Lot 1 — Îles et menus | 3 îles de départ (classique, Désert en savane, Mycélium en forêt sombre), tutoriel en 8 étapes, règles, menu de création d’île, `/menus` en page ou en coffre | Déployé |
| Lot 2 — Générateur et wiki | Générateur à 8 niveaux, menu d’amélioration, `/menus` sur deux colonnes, wiki v1 (`/wiki`, 5 catégories, 38 fiches), récompense du tutoriel | Déployé |
| Mise à jour automatique | Fusion dans `production` sur GitHub → serveur à jour (textes en quelques minutes, plugin à 5 h) | Activée et testée |
| Histoire et univers | Bible de l’univers : roi humain contre roi démon, 35 chapitres sur 4 hubs, 20 PNJ dont 5 récurrents, joueur muet, histoire de 1 à 4 joueurs, Acte 2 | Écrite |
| Discord | Script creer\_discord\_glyphara.py : 12 rôles, 9 catégories, 36 salons, textes d’accueil, webhooks, AutoMod | Monté, finitions à la main |

## Les lots à venir

Le serveur ouvre au public après le lot 20, avec les chapitres 1 à 15 ; Cendrefort, le Seuil, les donjons et les boss arrivent ensuite en mises à jour. Un point sécurité et bugs a lieu tous les 5 lots, avec une checklist de tests à faire en jeu.

| Lots | Contenu prévu | État |
| --- | --- | --- |
| 3 | Paliers d’île, valeur des blocs, classements | En ligne et testé en jeu le 2026-12-27 |
| 4 | Boutique et argent : `/boutique`, `/vendre`, 8 rayons, 79 articles | En ligne (1.3.0) et testé en jeu le 2026-12-27 |
| 5 | Moteur d’histoire, PNJ, dialogues, `/hub`, Brumebourg provisoire, début du chapitre 1 | Codé (1.4.0) et essayé sur serveur jetable, à fusionner, déployer et tester en jeu |
| Après le 5 | Point sécurité et bugs n° 1 (exploits, duplication, argent, permissions) : rapport et liste de tests dans `SECURITE.md` | Corrections prêtes (1.4.1 et lot `lot5b-securite`), à mettre en ligne et à tester |
| 6 | Chapitre 1 complet, `/groupe`, combats | À faire |
| 7 | Quêtes du jour et de la semaine, série de connexion | À faire |
| 8 | Chapitres 2 à 5 (fin de l’Acte I) | À faire |
| 9 | DiscordSRV : chat, console, liaison, rôles, statut, classements, annonces | À faire |
| 10 | Wiki complet, 20 premiers advancements, sauvegarde hors disque | À faire |
| Après le 10 | Point sécurité et bugs n° 2 | À faire |
| — | Bêta fermée (condition : sauvegarde hors disque faite et restaurée une fois) | À faire |
| 11 à 18 | Migration 26.x (11), interface (12), Aurelia et spawners (13), métiers et collections (14), golems-minions (15), forge et runes (16), hôtel des ventes (17), événements et social (18). Chapitres 6 à 15 répartis dans les lots 13 à 18 | À faire |
| 19 | Vrais hubs : Brumebourg et Aurelia | Cartes à acheter |
| 20 | Ouverture au public, avec 15 chapitres | À faire |
| 21 à 27 | Cendrefort (21), grimoire (22), golems anciens (23), donjons (24), le Seuil et les sets (25), le château et le choix final (26), Nouveau cycle (27) | Mises à jour |
| Idées | Site vitrine Glyphara, wiki web, carte BlueMap publique des hubs, cinématiques de chapitre, musique par hub, récompenses de vote, boutique cosmétique, Uptime Kuma, Geyser (Bedrock) | À trier |

La référence détaillée reste `PLAN-SKYBLOCK.md` dans le dépôt (version 5, validée le 2026-12-26) : l’ordre exact peut bouger.

## Points ouverts

- [x] Sortie des pages MC GUI : bouton Fermer, touche pour quitter, rappel « Shift pour quitter » (Échap ne ferme pas) — plugin 1.1.1, confirmé en jeu
- [x] Plugin 1.3.1, confirmé en jeu : `/generateur`, `/valeurs`, `/ile`, `/aide`, avec un compte non op
- [x] Lot 5, aperçus validés le 2026-12-27. Livraison à Aldric payée une seule fois par joueur, et une seule fois par groupe ; seuls les nouveaux joueurs se réveillent à l’auberge ; villageois à la place des personnages sans le pack
- [ ] Plugin 1.4.0 et lot `lot5-hub`, à mettre en ligne et à tester en jeu : `/hub`, `/journal`, étapes 1 à 3 du chapitre 1, après `lp import glyphara-droits-lot5`
- [ ] **À déployer vite :** `lot5b-securite` coupe les missions d’origine et les intérêts de la banque de SuperiorSkyblock2, qui donnent de l’argent sans travail
- [ ] Décider : `/pay` seulement à partir du palier 2, contre les comptes secondaires
- [ ] Fiches des lieux dans le wiki, et fiche de Grelot : pas encore écrites
- [x] Plugin 1.2.2, confirmé en jeu : un même refus (« Ce niveau s’ouvre au palier 2 ») s’affiche au plus une fois toutes les 5 secondes
- [x] Plugin 1.3.0, confirmé en jeu : boutique en page et en coffre, `/vendre`, barre du bas et objets spéciaux jamais vendus, prix incohérents refusés dans la console, échanges de villageois rentables refusés
- [ ] Économie, à regarder en bêta : un villageois maçon donne une émeraude ($40) contre 20 pierres cuites, soit $10 de pierre taillée. Il faut les miner, ce n’est pas une boucle, mais c’est quatre fois le prix de la boutique
- [x] Plugin 1.2.3, confirmé en jeu : 200 points par niveau d’île (niveaux divisés par deux, paliers gardés)
- [x] Plugin 1.2.1, confirmé en jeu : menus en coffre sur fond calcaire, un seul message quand on change d’affichage, une barre par condition sur la page Palier
- [x] Plugin 1.1.2, confirmé en jeu : E ferme la page (un second E ouvre l’inventaire), « Retour » remonte d’un niveau, tableau à droite et barre du haut
- [ ] Changer l’adresse du site dans la barre du haut quand Glyphara aura le sien : `site`, dans `plugin/src/main/resources/config.yml`
- [x] Remettre un vrai texte à la place de « Zeub » dans la description du wiki
- [ ] Sauvegarde hors du disque (TrueNAS), testée par une restauration — obligatoire avant la bêta
- [ ] Protéger la branche `production` sur GitHub (pull request + Verifier obligatoires)
- [ ] Passer le dépôt dans une organisation GitHub gratuite avant d’inviter l’ami
- [ ] Copier les archives Aincrad hors de la VM (`/var/lib/pelican/archives/`, `/home/karito/archives/`)
- [ ] Paper 1.21.11 n’est plus maintenu : vérifier quelles versions accepte ModelEngine R4.2.0 avant de migrer
- [x] Écrire l’histoire et l’univers (bible de l’univers : 35 chapitres, 4 hubs, 20 PNJ)
- [ ] Choisir le village de Brumebourg avant le lot 19 (piste : [Farmer’s Heaven](https://builtbybit.com/resources/spawn-farmers-heaven-150x150.106958/), 150 × 150 ; pas Azure Crown, c’est un château), acheter Large Medieval Hub pour Aurelia, trouver le Seuil
- [x] Monter le Discord avec le script `creer_discord_glyphara.py` (rôles, salons, AutoMod)
- [ ] Discord à finir à la main : mode Communauté, onboarding, forum d’idées, Ticket Tool
- [ ] Discord avec Claude Code : DiscordSRV (chat du jeu, console, liaison des comptes avec récompense, rôles de progression automatiques), statut et classements en direct, annonces de mises à jour depuis le workflow Publier
- [ ] Ranger les scripts Discord dans le dépôt, dossier `discord/`, sans les fichiers d’identifiants et de secrets

## Comment on travaille

On modifie toujours sur GitHub, jamais directement dans le panel Pelican.

1. Une branche par sujet, puis une pull request vers `main` ; on fusionne quand **Verifier** est vert.
2. Pour mettre en ligne : pull request de `main` vers `production`, puis on attend **Publier** vert dans Actions.
3. Le serveur se met à jour seul : textes et réglages en quelques minutes, plugin et textures à 5 h (ou tout de suite avec `sudo glyphara-maj maintenant`).
4. Les autres plugins et les mondes passent toujours par `sudo bash /home/karito/skyblock/deploy.sh <lot>` (aperçu, puis `--executer`), avec un snapshot Proxmox avant.

| Commande | Rôle |
| --- | --- |
| `sudo glyphara-maj etat` | Version en place |
| `sudo glyphara-maj verifier` | Ce qui changerait, sans rien modifier |
| `sudo glyphara-maj retour` | Annuler la dernière mise à jour |
| `sudo bash /home/karito/skyblock/maj/installer.sh --desactiver` | Couper la mise à jour automatique |
