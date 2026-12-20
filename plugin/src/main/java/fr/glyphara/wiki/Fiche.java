package fr.glyphara.wiki;

import java.util.List;

import org.bukkit.Material;

/**
 * Une fiche du wiki, decrite une fois et dessinee en page ou en coffre.
 *
 * @param cle    unique dans tout le wiki : /wiki cle
 * @param court  ligne sous le titre, dans la liste de la categorie
 * @param numero affiche a la place de l'icone pour un niveau ou un palier, sinon 0
 * @param scene  grande image du tutoriel, ou vide
 * @param detail titre des barres ou des objets
 */
public record Fiche(String cle, String titre, String court, Material icone, int numero, String scene, String texte, String detail,
                    List<Barre> barres, List<Objet> objets, List<String> faits) {
    /** Une colonne de graphique, en pour cent. lien : cle d'une fiche, ou vide. */
    public record Barre(String nom, int valeur, String lien) { }

    /** @param valeur ce qui s'affiche a cote du nom : « 12 % », « × 8 », « 40 pt » */
    public record Objet(Material matiere, String nom, int nombre, String valeur, String lien) { }

    public Fiche {
        barres = List.copyOf(barres);
        objets = List.copyOf(objets);
        faits = List.copyOf(faits);
    }
}
