package fr.glyphara.noyau;

import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * Le vrai mode de jeu. MC GUI met le joueur en aventure tant qu'une page est ouverte et note l'ancien mode sur lui :
 * lire seulement getGameMode() laisserait vendre ou livrer depuis une page en creatif.
 */
public final class ModeDeJeu {
    private static final NamespacedKey AVANT_LA_PAGE = new NamespacedKey("mcgui", "seated");

    private ModeDeJeu() { }

    public static GameMode vrai(Player p) {
        String avant = p.getPersistentDataContainer().get(AVANT_LA_PAGE, PersistentDataType.STRING);
        for (GameMode m : GameMode.values()) if (m.name().equals(avant)) return m;
        return p.getGameMode();
    }

    /** En creatif ou en spectateur, les objets ne valent rien : ni vente, ni livraison. */
    public static boolean gratuit(Player p) {
        GameMode m = vrai(p);
        return m == GameMode.CREATIVE || m == GameMode.SPECTATOR;
    }
}
