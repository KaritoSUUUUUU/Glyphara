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

    /** @return false si la page n'a pas pu s'ouvrir */
    boolean ouvrir(Player p, String page);

    void fermer(Player p);

    Pages AUCUNE = new Pages() {
        @Override
        public Repli repli(Player p) {
            return Repli.SERVEUR;
        }

        @Override
        public boolean ouvrir(Player p, String page) {
            return false;
        }

        @Override
        public void fermer(Player p) { }
    };
}
