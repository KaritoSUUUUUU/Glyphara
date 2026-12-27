package fr.glyphara.wiki;

import java.util.List;

import org.bukkit.Material;

/**
 * Une fiche du wiki, decrite une fois et dessinee en page ou en coffre.
 *
 * @param cle    unique dans tout le wiki : /wiki cle
 * @param court  ligne sous le titre, dans la liste de la categorie
 * @param image  image de la page, sans .png : o- objet, n- numero, g- glyphe
 * @param scene  grande image du tutoriel, ou vide
 * @param detail titre des barres ou des objets
 */
public record Fiche(String cle, String titre, String court, Material icone, String image, String scene, String texte, String detail,
                    List<Barre> barres, List<Objet> objets, List<String> faits, List<ReglagesAide.Commande> commandes) {
    /** Une colonne de graphique, en pour cent. lien : cle d'une fiche, ou vide. */
    public record Barre(String nom, int valeur, String lien) { }

    /**
     * @param nombre quantite affichee sur l'objet, en coffre
     * @param valeur ce qui s'ecrit a cote du nom : « 12 % », « × 8 », « 40 points »
     */
    public record Objet(Material matiere, String nom, int nombre, String valeur, String lien) { }

    public Fiche {
        barres = List.copyOf(barres);
        objets = List.copyOf(objets);
        faits = List.copyOf(faits);
        commandes = List.copyOf(commandes);
    }

    /** Sans commandes : toutes les fiches, sauf celles de la rubrique « Commandes ». */
    public Fiche(String cle, String titre, String court, Material icone, String image, String scene, String texte, String detail, List<Barre> barres, List<Objet> objets, List<String> faits) {
        this(cle, titre, court, icone, image, scene, texte, detail, barres, objets, faits, List.of());
    }
}
