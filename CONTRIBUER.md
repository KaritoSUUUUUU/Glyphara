# Travailler à plusieurs sur Glyphara

1. Copie le dépôt (**Fork**), crée une branche, fais ta modification.
2. Lance `outils/verifier.sh`. Il faut Java 21, Maven, Python 3 avec PyYAML, et git.
3. Ouvre une pull request vers `main`. GitHub relance les mêmes contrôles.

| Tu veux changer | Fichier |
|---|---|
| Textes, réglages du plugin, wiki | `plugin/src/main/resources/` |
| Code du plugin | `plugin/src/main/java/` |
| Textures et glyphes Nexo, générateurs, îles de départ | `serveur/plugins/` |
| Ce qui est prévu | `PLAN-SKYBLOCK.md` |

- **Ne modifie rien directement dans Pelican** : le changement ne serait pas dans GitHub, et la mise à jour le signalerait comme un écart.
- **Ne modifie pas `livraisons/`** : ce sont les lots déjà déployés, scellés par leurs sommes.
- **Nouveau code :** augmente `<version>` dans `plugin/pom.xml`.
- **Jamais de mot de passe, de clé ni de plugin payant** dans le dépôt.
