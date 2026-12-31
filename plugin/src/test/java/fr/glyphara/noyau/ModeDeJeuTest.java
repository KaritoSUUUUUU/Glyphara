package fr.glyphara.noyau;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.Test;

class ModeDeJeuTest {
    /** @param avant ce que MC GUI a note a l'ouverture de la page, null si aucune page n'est ouverte */
    private static Player joueur(GameMode mode, String avant) {
        ClassLoader l = ModeDeJeuTest.class.getClassLoader();
        Object notes = Proxy.newProxyInstance(l, new Class<?>[] {PersistentDataContainer.class}, (o, m, a) -> m.getName().equals("get") && a[0].toString().equals("mcgui:seated") ? avant : null);
        return (Player) Proxy.newProxyInstance(l, new Class<?>[] {Player.class}, (o, m, a) -> switch (m.getName()) {
            case "getGameMode" -> mode;
            case "getPersistentDataContainer" -> notes;
            default -> throw new UnsupportedOperationException(m.getName());
        });
    }

    @Test
    void unePageOuverteNeCachePasLeCreatif() {
        assertTrue(ModeDeJeu.gratuit(joueur(GameMode.ADVENTURE, "CREATIVE")));
        assertTrue(ModeDeJeu.gratuit(joueur(GameMode.ADVENTURE, "SPECTATOR")));
        assertFalse(ModeDeJeu.gratuit(joueur(GameMode.ADVENTURE, "SURVIVAL")));
        assertEquals(GameMode.CREATIVE, ModeDeJeu.vrai(joueur(GameMode.ADVENTURE, "CREATIVE")));
    }

    @Test
    void sansPageLeModeDuJeuCompte() {
        assertTrue(ModeDeJeu.gratuit(joueur(GameMode.CREATIVE, null)));
        assertFalse(ModeDeJeu.gratuit(joueur(GameMode.SURVIVAL, null)));
        assertFalse(ModeDeJeu.gratuit(joueur(GameMode.SURVIVAL, "n'importe quoi")));
    }
}
