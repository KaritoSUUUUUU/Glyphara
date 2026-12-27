# Points sécurité et bugs

## Point n° 1, après le Lot 5 (2026-12-27)

Essais faits avec un vrai client et des joueurs simulés, tous **non op**, sur un serveur jetable. Le vrai serveur n'est pas lisible d'ici : les réglages d'origine y sont supposés, l'aperçu de `deploy.sh lot5b-securite` dira s'ils y sont encore.

### Trouvé et corrigé

| Gravité | Faille | Preuve | Correction |
|---|---|---|---|
| **Grave** | Les missions d'origine de SuperiorSkyblock2 sont actives (`/is missions`). Elles donnent de l'argent, jusqu'à $1 000 000, et des niveaux de générateur sans payer ni monter de palier | 64 blocs minés : $1 000 et le générateur au niveau 3 | Lot `lot5b-securite` : missions coupées. Nos quêtes arrivent au Lot 7 |
| **Grave** | La banque des îles verse 10 % d'intérêts par jour, sans plafond | Lu dans ses réglages, pas attendu 24 heures | Même lot : intérêts coupés, la banque reste |
| Moyenne | En créatif, un membre du staff pouvait vendre depuis la page `/boutique`, et livrer une quête : MC GUI met le joueur en mode aventure pendant une page | Livraison payée en créatif | 1.4.0 : le vrai mode de jeu est lu, vente, achat et livraison refusés |
| Faible | `/plugins` et `/version` montrent à tous les plugins et leurs versions | Essayé | Droits refusés dans `glyphara-droits-securite1` |
| Bug | Un hub vide ferait tomber les joueurs en boucle | Vu après un retour arrière | 1.4.0 : le hub reste fermé, la console dit pourquoi |

Le plugin 1.4.1 prévient aussi dans la console, à chaque démarrage, si les missions ou les intérêts reviennent, par exemple après une mise à jour de SuperiorSkyblock2.

### Essayé, rien trouvé

- **Boutique :** 45 essais sur 45. Barre du bas, objets renommés, enchantés, Nexo et d'histoire, sac plein, quantités inventées, centimes.
- **Argent :** `/pay` et la banque avec des montants négatifs, minuscules, énormes ou qui ne sont pas des nombres. Rien ne se crée.
- **Quêtes :** livraison à Aldric par double appui, après `/histoire aller`, sans les objets, avec une pile renommée. Un seul paiement. Le pain de Hilda ne se reçoit qu'une fois.
- **Droits :** une soixantaine de commandes. Celles d'administration ou de triche sont toutes refusées.
- **Îles :** un visiteur ne peut ni casser, ni poser, ni verser de lave, ni ouvrir un coffre, ni ramasser, ni frapper un animal, ni commercer. Portail du Nether : sans effet.
- **Blocs empilés :** dix posés, dix repris. Une explosion ne les multiplie pas.
- **Hub :** ni casse, ni coffre, ni lit. Une chute ramène sur la place.

### Reste ouvert

- [ ] **Comptes secondaires :** chaque nouveau compte peut gagner $650 (tutoriel et Aldric) et les envoyer avec `/pay`. Proposition : `/pay` ouvert à partir du palier 2, à décider avant la bêta.
- [ ] **Coupure brutale du serveur :** l'argent est écrit tout de suite, l'inventaire toutes les quelques minutes. Un objet vendu juste avant pourrait revenir. Un joueur ne peut pas le provoquer. À revoir au point n° 4.
- [ ] **Livraison en groupe :** testée dans le code seulement, les groupes arrivent au Lot 6.
- [ ] **Shader :** le repli en fenêtre du jeu n'est pas essayé avec un vrai shader.

### Ta liste, sur le vrai serveur, avec un compte non op

**Argent**
- [ ] `/is missions` n'ouvre plus rien. `/is bank` s'ouvre, et ce que tu y laisses n'a pas grossi le lendemain.
- [ ] `/pay <ami> -5` et `/pay <ami> 0` : refusés.

**Boutique**
- [ ] Achète puis revends un même objet : tu perds de l'argent.
- [ ] `/vendre tout` : la barre du bas, un objet renommé et un objet enchanté restent.
- [ ] Clique très vite sur « Tout vendre » : une seule vente.
- [ ] Sac plein, puis un achat : refusé, l'argent ne bouge pas.
- [ ] En créatif, avec ton compte op : vendre depuis la page est refusé.

**Villageois**
- [ ] Argile achetée contre émeraude : refusé. Blé cultivé contre émeraude : accepté.

**Quêtes**
- [ ] Livraison à Aldric : deux appuis rapides sur Espace, un seul paiement. Reparle-lui : il ne demande plus rien.
- [ ] Déconnecte-toi pendant le dialogue : l'étape reprend, rien n'est perdu ni payé deux fois.
- [ ] Le pain de Hilda : ni `/vendre`, ni `/vendre tout` ne le prennent.

**Droits**
- [ ] `/plugins`, `/version`, `/gamemode`, `/histoire aller`, `/glyphara recharger` : refusés.
- [ ] Chez un ami qui ne t'a pas invité : ni casse, ni coffre, ni objet ramassé.

**Pages**
- [ ] Page ouverte, appuie sur la touche pour jeter : rien ne tombe.
- [ ] Ouvre une page en sautant, puis ferme-la : tu n'es pas expulsé.
