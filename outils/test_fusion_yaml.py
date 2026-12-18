"""python3 outils/test_fusion_yaml.py"""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from fusion_yaml import Structure, ajouter_liste, changer_quantites, changer_valeur, fusionner, mettre_a_jour, remplacer

SOURCE = """reglages:
  quantite_max: 20

mobs:
  goblin_pillard:
    nom: "neuf"

  # Le sanglier
  sanglier:
    nom: "S"
    drops:
      - { a: 1 }

  loup:
    nom: "L"
"""
CIBLE = """# mon fichier
reglages:
  quantite_max: 7   # mon reglage

mobs:
  goblin_pillard:
    nom: "a moi"
    pv_base: 99
"""


class Essais(unittest.TestCase):
    def test_ajoute_sans_toucher_au_reste(self):
        t, ajoutes, garde = fusionner(CIBLE, SOURCE, "mobs", ["goblin_pillard", "sanglier", "loup"])
        self.assertEqual(ajoutes, ["sanglier", "loup"])
        self.assertEqual(garde, ["goblin_pillard"])
        self.assertTrue(t.startswith(CIBLE.rstrip("\n")))
        self.assertIn('nom: "a moi"', t)
        self.assertNotIn('nom: "neuf"', t)
        self.assertIn("  # Le sanglier\n  sanglier:\n    nom: \"S\"\n    drops:\n      - { a: 1 }\n", t)
        self.assertTrue(t.endswith('  loup:\n    nom: "L"\n'))

    def test_deux_passages_ne_changent_rien(self):
        t, _, _ = fusionner(CIBLE, SOURCE, "mobs", ["sanglier"])
        t2, ajoutes, _ = fusionner(t, SOURCE, "mobs", ["sanglier"])
        self.assertEqual(t, t2)
        self.assertEqual(ajoutes, [])

    def test_section_au_milieu_du_fichier(self):
        cible = "mobs:\n  a:\n    x: 1\n\n# autre\nautre:\n  b: 2\n"
        t, _, _ = fusionner(cible, SOURCE, "mobs", ["loup"])
        self.assertIn('  loup:\n    nom: "L"\n\n# autre\nautre:\n  b: 2\n', t)
        self.assertLess(t.index("  a:"), t.index("  loup:"))

    def test_retrait_different(self):
        cible = "mobs:\n    a:\n        x: 1\n"
        t, _, _ = fusionner(cible, SOURCE, "mobs", ["loup"])
        self.assertIn('    loup:\n      nom: "L"\n', t)

    def test_section_absente_arrete_tout(self):
        with self.assertRaises(Structure):
            fusionner("autre:\n  a: 1\n", SOURCE, "mobs", ["loup"])

    def test_section_en_ligne_arrete_tout(self):
        with self.assertRaises(Structure):
            fusionner("mobs: {}\n", SOURCE, "mobs", ["loup"])

    def test_id_absent_de_la_source_arrete_tout(self):
        with self.assertRaises(Structure):
            fusionner(CIBLE, SOURCE, "mobs", ["dragon"])

    def test_fins_de_ligne_windows_conservees(self):
        t, _, _ = fusionner(CIBLE.replace("\n", "\r\n"), SOURCE, "mobs", ["loup"])
        self.assertNotIn("\n", t.replace("\r\n", ""))

    def test_racine(self):
        source = "a:\n  x: 1\nb:\n  y: 2\n"
        t, ajoutes, _ = fusionner("a:\n  x: 9\n", source, None, ["a", "b"])
        self.assertEqual(ajoutes, ["b"])
        self.assertEqual(t, "a:\n  x: 9\n\nb:\n  y: 2\n")

    def test_liste_ajoute_sans_toucher_au_reste(self):
        t = LISTE
        n, fait = ajouter_liste(t, "mobs.goblin_pillard.recompenses.drops", "- { stuff: surin, min: 1, max: 1, chance: 0.015 }")
        self.assertTrue(fait)
        self.assertIn("        - { item: LEATHER, chance: 0.9 }  # a moi\n        - { stuff: surin, min: 1, max: 1, chance: 0.015 }\n", n)
        self.assertEqual(n.replace("        - { stuff: surin, min: 1, max: 1, chance: 0.015 }\n", ""), t)

    def test_liste_second_passage_sans_effet_meme_chance_reglee(self):
        t = LISTE.replace("- { item: LEATHER, chance: 0.9 }", "- { stuff: surin, chance: 0.5 }")
        n, fait = ajouter_liste(t, "mobs.goblin_pillard.recompenses.drops", "- { stuff: surin, min: 1, max: 1, chance: 0.015 }")
        self.assertFalse(fait)
        self.assertEqual(n, t)

    def test_liste_ne_passe_pas_au_mob_suivant(self):
        n, _ = ajouter_liste(LISTE, "mobs.autre.recompenses.drops", "- { item: X, chance: 1 }")
        self.assertLess(n.index("autre:"), n.index("{ item: X"))
        self.assertEqual(n.count("{ item: X"), 1)

    def test_liste_chemin_absent_arrete(self):
        with self.assertRaises(Structure):
            ajouter_liste(LISTE, "mobs.gorzul.recompenses.drops", "- { item: X }")


class Remplacement(unittest.TestCase):
    CIBLE = """menu:
  lignes: 3

defis:
  goblin_chef:
    slot: 11
    disponible: true

  boss_2:
    slot: 12
    disponible: false
    nom: "?"

  boss_3:
    slot: 13
    disponible: true   # le mien
    nom: "a moi"

  boss_4:
    slot: 14
    disponible: false
"""
    SOURCE = """defis:
  loup_alpha:
    slot: 12
    disponible: true

  sorciere:
    slot: 13
    disponible: true
"""

    def test_bloc_verrouille_remplace_sur_place(self):
        t, faits, gardes = remplacer(self.CIBLE, self.SOURCE, "defis", [("boss_2", "loup_alpha")])
        self.assertEqual(faits, ["boss_2 -> loup_alpha"])
        self.assertNotIn("boss_2", t)
        self.assertLess(t.index("goblin_chef"), t.index("loup_alpha"))
        self.assertLess(t.index("loup_alpha"), t.index("boss_3"))

    def test_bloc_personnalise_garde(self):
        t, faits, gardes = remplacer(self.CIBLE, self.SOURCE, "defis", [("boss_3", "sorciere")])
        self.assertEqual(t, self.CIBLE)
        self.assertEqual(gardes, ["boss_3"])

    def test_second_passage_sans_effet(self):
        t, _, _ = remplacer(self.CIBLE, self.SOURCE, "defis", [("boss_2", "loup_alpha")])
        n, faits, gardes = remplacer(t, self.SOURCE, "defis", [("boss_2", "loup_alpha")])
        self.assertEqual(n, t)
        self.assertEqual(faits, [])

    def test_ni_ancien_ni_nouveau_arrete(self):
        with self.assertRaises(Structure):
            remplacer("defis:\n  a:\n    slot: 1\n", self.SOURCE, "defis", [("boss_2", "loup_alpha")])


LISTE = """mobs:
  goblin_pillard:
    recompenses:
      xp_base: 5
      drops:
        - { item: LEATHER, chance: 0.9 }  # a moi

  autre:
    recompenses:
      drops:
        - { item: BONE, chance: 1 }
"""


RECETTES = """recettes:
  gilded_sword:
    base: { materiau: NETHERITE_SWORD, vierge: true }
    ingredients:
      - { materiau: NETHERITE_INGOT, quantite: 3 }
      - { materiau: GOLD_BLOCK, quantite: 128 }   # mon commentaire
    coins: 50000

  gilded_axe:
    ingredients:
      - materiau: GOLD_BLOCK
        quantite: 64
      - { materiau: DIAMOND_BLOCK, quantite: 20 }
"""


class TestQuantites(unittest.TestCase):

    def test_change_seulement_l_ancienne_valeur(self):
        t, faits, deja, gardes = changer_quantites(RECETTES, "recettes", [("gilded_sword", "GOLD_BLOCK", 128, 16),
                                                                           ("gilded_axe", "GOLD_BLOCK", 64, 8),
                                                                           ("gilded_axe", "DIAMOND_BLOCK", 16, 2)])
        self.assertIn("- { materiau: GOLD_BLOCK, quantite: 16 }   # mon commentaire", t)
        self.assertIn("        quantite: 8", t)
        self.assertIn("DIAMOND_BLOCK, quantite: 20", t)
        self.assertEqual(len(faits), 2)
        self.assertEqual(gardes, ["gilded_axe DIAMOND_BLOCK = 20 (reglee a la main)"])
        self.assertIn("NETHERITE_INGOT, quantite: 3", t)

    def test_second_passage_sans_effet(self):
        specs = [("gilded_sword", "GOLD_BLOCK", 128, 16)]
        t, _, _, _ = changer_quantites(RECETTES, "recettes", specs)
        n, faits, deja, _ = changer_quantites(t, "recettes", specs)
        self.assertEqual(n, t)
        self.assertEqual((faits, deja), ([], ["gilded_sword GOLD_BLOCK"]))

    def test_recette_absente_signalee(self):
        _, faits, _, gardes = changer_quantites(RECETTES, "recettes", [("soul_sword", "GOLD_BLOCK", 1, 2)])
        self.assertEqual((faits, gardes), ([], ["soul_sword absente"]))


class TestValeur(unittest.TestCase):
    Z = "reglages:\n  actif: false   # interrupteur\n  plafond_global: 60         # tous\nzones:\n  a:\n    plafond: 60\n"

    def test_change_l_ancienne(self):
        t, etat = changer_valeur(self.Z, "reglages.plafond_global", "60", "75")
        self.assertEqual(etat, "changee")
        self.assertIn("  plafond_global: 75         # tous", t)
        self.assertIn("    plafond: 60", t)

    def test_garde_une_valeur_reglee(self):
        t, etat = changer_valeur(self.Z.replace("plafond_global: 60", "plafond_global: 90"), "reglages.plafond_global", "60", "75")
        self.assertTrue(etat.startswith("conservee"))

    def test_actif_vers_true(self):
        t, etat = changer_valeur(self.Z, "reglages.actif", "false", "true")
        self.assertIn("  actif: true   # interrupteur", t)



class MettreAJour(unittest.TestCase):
    ANCIEN = "items:\n  hoe:\n    nom: Houe\n    degats: 1\n  epee:\n    degats: 13\n"
    NEUF = "items:\n  # faux\n  hoe:\n    nom: Faux\n    degats: 11\n  epee:\n    degats: 13\n"

    def test_bloc_d_origine_remplace(self):
        cible = "# mon fichier\nitems:\n  # ma note\n  hoe:\n    nom: Houe   \n\n    degats: 1\n  epee:\n    degats: 13\nautre: 1\n"
        texte, faits, deja, gardes, absents = mettre_a_jour(cible, self.NEUF, self.ANCIEN, "items", ["hoe", "epee"])
        self.assertEqual(faits, ["hoe"])
        self.assertEqual(deja, ["epee"])
        self.assertIn("  # ma note\n  hoe:\n    nom: Faux\n    degats: 11\n  epee:", texte)
        self.assertTrue(texte.endswith("autre: 1\n"))

    def test_bloc_modifie_garde(self):
        cible = "items:\n  hoe:\n    nom: Houe\n    degats: 3\n"
        texte, faits, deja, gardes, absents = mettre_a_jour(cible, self.NEUF, self.ANCIEN, "items", ["hoe"])
        self.assertEqual((faits, gardes), ([], ["hoe"]))
        self.assertEqual(texte, cible)

    def test_absent_et_deja_fait(self):
        cible = "items:\n  hoe:\n    nom: Faux\n    degats: 11\n"
        _, faits, deja, gardes, absents = mettre_a_jour(cible, self.NEUF, self.ANCIEN, "items", ["hoe", "epee"])
        self.assertEqual((faits, deja, absents), ([], ["hoe"], ["epee"]))

if __name__ == "__main__":
    unittest.main()
