package fr.glyphara.wiki;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Material;

import fr.glyphara.noyau.Lecteur;

/** textes/wiki.yml : ce que les autres fichiers ne disent pas. */
public record ReglagesWiki(Map<String, String> mots, Map<String, Rubrique> rubriques, Map<String, String> phrases, Map<String, String> outils,
                           Map<Material, Minerai> minerais, Map<Material, String> objets, List<Commande> commandes) {
    public static final List<String> RUBRIQUES = List.of("iles", "paliers", "generateur", "minerais", "valeurs", "premiers-pas", "commandes");
    private static final List<String> MOTS = List.of("titre", "sous-titre", "nombre", "chercher", "chercher-texte", "accueil", "fermer"),
            PHRASES = List.of("ile", "ile-coffre", "niveau", "niveau-depart", "niveau-premier", "niveau-nouveau", "niveau-rien", "niveau-taux", "niveau-prix",
                    "minerai-taux", "minerai-niveau", "minerai-outil", "minerai-prix", "etape", "palier-depart", "palier-court", "palier-court-prix", "palier-premier", "palier-texte", "palier-prix",
                    "palier-taille", "palier-membres", "palier-generateur", "valeur-court", "valeur-niveau", "valeur-points", "valeur-point", "valeur-seuils"), OUTILS = List.of("bois", "pierre", "fer", "diamant");

    public record Rubrique(String nom, String texte, String intro, String toutes, String glyphe, Material icone) { }

    public record Minerai(String nom, String texte) { }

    public record Commande(String commande, String court, String texte, String glyphe, Material icone) { }

    public static ReglagesWiki lire(Lecteur l) {
        Map<String, Rubrique> rubriques = new LinkedHashMap<>();
        Map<String, Lecteur> c = new java.util.HashMap<>();
        l.sections("categories").forEach(x -> c.put(x.getKey(), x.getValue()));
        for (String cle : RUBRIQUES) {
            Lecteur x = c.get(cle);
            if (x == null) l.erreur("categories." + cle, "section manquante");
            else rubriques.put(cle, new Rubrique(x.texte("nom"), x.texte("texte"), x.texte("intro"), x.texte("toutes"), x.glyphe("glyphe"), x.matiere("icone")));
        }
        Map<Material, Minerai> minerais = new LinkedHashMap<>();
        for (var x : l.sections("minerais")) minerais.put(l.matiere("minerais", x.getKey()), new Minerai(x.getValue().texte("nom"), x.getValue().texte("texte")));
        if (minerais.size() > 9) l.erreur("minerais", minerais.size() + " minerais, 9 au plus dans le menu du generateur");
        Map<Material, String> objets = new LinkedHashMap<>();
        l.textes("objets").forEach((k, v) -> objets.put(l.matiere("objets", k), v));
        List<Commande> commandes = new ArrayList<>();
        for (Lecteur x : l.elements("commandes")) {
            commandes.add(new Commande(x.texte("commande"), x.texte("court"), x.texte("texte"), x.glyphe("glyphe"), x.matiere("icone")));
        }
        if (commandes.size() > Wiki.MAX) l.erreur("commandes", commandes.size() + " commandes, " + Wiki.MAX + " au plus sur une page");
        Map<String, String> mots = new LinkedHashMap<>();
        for (String m : MOTS) mots.put(m, l.texte(m));
        return new ReglagesWiki(mots, rubriques, l.textes("phrases", PHRASES), l.textes("outils", OUTILS), minerais, objets, commandes);
    }
}
