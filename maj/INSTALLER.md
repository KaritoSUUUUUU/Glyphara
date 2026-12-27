# Mise à jour automatique du serveur

Une fusion dans la branche `production` met le serveur à jour. GitHub n'a aucun accès au serveur : c'est le serveur qui vient chercher la nouvelle version, une fois par minute.

```
pull request ──> main ──(tu fusionnes)──> production ──GitHub compile et essaie──> livraison <──chaque minute── serveur ──> Pelican
```

| Ce qui change | Mise en jeu |
|---|---|
| Textes et réglages de Glyphara | En direct, sans redémarrage |
| Plugin, textures Nexo, réglages de SuperiorSkyblock2 | À 5 h, après une annonce et une sauvegarde Pelican |
| Autres plugins, mondes, `server.properties` | Jamais par ici : toujours un lot et `deploy.sh` |

## Installation (une fois)

1. **Un compte Pelican à part.** Dans le panel, ouvre ton serveur, puis **Users**, et invite une deuxième adresse mail à toi. Donne seulement ces droits :
   - Control : `console`, `start`, `stop`
   - File : `read`, `read-content`, `create`, `update`
   - Backup : `read`, `create`, `delete` (pour remplacer ses propres sauvegardes quand la limite est atteinte)
2. **Sa clé.** Connecte-toi avec ce compte, puis **Profil > API Keys**, et crée une clé. Garde la page ouverte pour l'étape 4.
3. Vérifie que ton serveur a droit à des **sauvegardes** dans Pelican (limite supérieure à 0 ; 3 est un bon choix). Sans sauvegarde possible, une mise à jour qui redémarre est refusée, sans arrêter le serveur.
4. `sudo bash /home/karito/skyblock/maj/installer.sh` montre ce qui sera fait. Puis, avec l'adresse de ton panel :
   `sudo bash /home/karito/skyblock/maj/installer.sh --executer https://<adresse du panel>`
   Colle la clé Pelican quand il la demande.
5. Il affiche une clé SSH : ajoute-la sur GitHub (**Settings > Deploy keys**), **sans** cocher *Allow write access*.
6. Sur GitHub, crée la branche `production` à partir de `main`. Attends que le travail **Publier** soit vert dans **Actions**.
7. `sudo glyphara-maj verifier` montre ce qui changerait, sans rien modifier. Si la liste te convient :
   `sudo bash /home/karito/skyblock/maj/installer.sh --activer`

## Tous les jours

| Commande | Effet |
|---|---|
| `sudo glyphara-maj etat` | Version en place, en attente ou refusée |
| `sudo glyphara-maj maintenant` | N'attend pas 5 h ; réessaie aussi une version refusée |
| `sudo glyphara-maj retour` | Annule la dernière mise à jour |
| `sudo glyphara-maj ecraser <fichier>` | Remplace un fichier modifié à la main dans Pelican |

- **Journaux :** `/var/lib/glyphara-maj/journaux/`. La dernière ligne, `RESULTAT`, dit si c'est en place.
- **Si ça se passe mal :** l'ancienne version revient toute seule, et la version fautive n'est pas réessayée.
- **Sauvegardes :** avant chaque redémarrage, le programme en fait une. Si la limite est atteinte, il supprime la plus ancienne des siennes. Il ne touche jamais aux tiennes, ni à une sauvegarde verrouillée : verrouille celles que tu veux garder.
- **Anciennes versions :** dans le dossier `glyphara-maj/` du serveur. Rien n'est supprimé automatiquement, tu peux faire le ménage.
- **Heure, annonce :** `/etc/glyphara-maj/config.json`.
- **Droits LuckPerms** (`glyphara-droits-lotN`) : le fichier est déposé, mais `lp import` se tape toujours à la main.

## Mettre à jour ce programme

Il est copié hors du dépôt, exprès : fusionner ne le change pas. Quand `maj/glyphara_maj.py` a changé dans `main` :

```
cd /home/karito/skyblock && git switch main && git pull
sudo bash maj/installer.sh --executer https://<adresse du panel>
sudo glyphara-maj verifier
```

Les clés, les réglages et les passages automatiques restent en place.

**Qui peut écrire dans `production` peut mettre n'importe quel plugin sur ton serveur.** Avant d'inviter quelqu'un, passe le dépôt dans une organisation et donne à tes collègues le rôle **Read**.
