package fr.glyphara.histoire;

import java.util.List;

/**
 * Ce qu'un personnage dit d'une traite : une bulle par page, ou par fenetre du jeu.
 *
 * @param cle     debut du nom de ses pages
 * @param bouton  le dernier bouton ; les autres disent « Continuer »
 * @param refuser « Plus tard » est aussi ecrit a cote du dernier bouton
 */
public record Scene(String cle, Personnage qui, List<String> bulles, String bouton, boolean refuser) {
    public static final String PAGE = "dialogue-";

    /** Nom de la page d'une bulle, a partir de 1. */
    public String page(int i) {
        return cle + "-" + i;
    }

    /** Le numero de la bulle montree par cette page, 0 si elle n'est pas de cette scene. */
    int bulle(String page) {
        for (int i = 1; i <= bulles.size(); i++) if (page(i).equals(page)) return i;
        return 0;
    }
}
