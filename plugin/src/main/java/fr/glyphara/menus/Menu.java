package fr.glyphara.menus;

import java.util.List;
import java.util.Map;

/** Un menu decrit une seule fois. {@link PagesHtml} le dessine en page, {@link Coffres} en coffre. */
public record Menu(String id, String titre, String sousTitre, List<Entree> entrees, Map<String, String> mots) {
    public static final String ACCUEIL = "menus", TUTORIEL = "tutoriel", REGLES = "regles";

    public Menu {
        entrees = List.copyOf(entrees);
        mots = Map.copyOf(mots);
    }
}
