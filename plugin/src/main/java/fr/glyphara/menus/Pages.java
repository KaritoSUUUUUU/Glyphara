package fr.glyphara.menus;

import org.bukkit.entity.Player;

/** Ce que Glyphara demande au plugin de pages. Sans lui, tout passe en coffre. */
public interface Pages {
    /** @return pourquoi les pages sont impossibles pour ce joueur, null si elles sont possibles */
    Repli repli(Player p);

    /** Le joueur a-t-il le pack des menus ? Un refus donne false. */
    default boolean peut(Player p) {
        return repli(p) == null;
    }

    /**
     * @param valeurs ce que cette page affiche de personnel, par cle ; vide si elle est la meme pour tous
     * @return pourquoi la page ne s'est pas ouverte, null si elle est ouverte
     */
    Repli ouvrir(Player p, String page, java.util.Map<String, String> valeurs);

    void fermer(Player p);

    /** La page ouverte devant ce joueur, null s'il n'y en a pas une des notres. */
    default String page(Player p) {
        return null;
    }

    /** Change ce que la page ouverte affiche, sans la rouvrir. Elle doit demander a etre relue : voir PagesBoutique. */
    default void actualiser(Player p, java.util.Map<String, String> valeurs) { }

    Pages AUCUNE = new Pages() {
        @Override
        public Repli repli(Player p) {
            return Repli.SERVEUR;
        }

        @Override
        public Repli ouvrir(Player p, String page, java.util.Map<String, String> valeurs) {
            return Repli.SERVEUR;
        }

        @Override
        public void fermer(Player p) { }
    };
}
