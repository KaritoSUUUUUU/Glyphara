package fr.glyphara.menus;

import org.bukkit.entity.Player;

/** Ce que Glyphara demande au plugin de pages. Sans lui, tout passe en coffre. */
public interface Pages {
    /** Le joueur a-t-il le pack des menus ? Un refus donne false. */
    boolean peut(Player p);

    /** @return false si la page n'a pas pu s'ouvrir */
    boolean ouvrir(Player p, String page);

    void fermer(Player p);

    Pages AUCUNE = new Pages() {
        @Override
        public boolean peut(Player p) {
            return false;
        }

        @Override
        public boolean ouvrir(Player p, String page) {
            return false;
        }

        @Override
        public void fermer(Player p) { }
    };
}
