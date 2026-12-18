package fr.glyphara.menus;

import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Fond de menu dessine par Nexo dans le titre d'un coffre. Quatre tuiles en double resolution (un glyphe est limite a 256 pixels).
 * Le titre du jeu commence a x=8 : on recule de 8, une tuile de 88 avance de 89, et on revient a la place du titre.
 * Principe repris de SAO (FondMenu), textures refaites.
 */
final class FondNexo {
    private static boolean signale;

    private FondNexo() { }

    static String balises(String base) {
        return "<shift:-8><glyph:" + base + "_0><shift:-1><glyph:" + base + "_1><shift:-177><glyph:" + base + "_2><shift:-1><glyph:" + base + "_3><shift:-169>";
    }

    /** Vrai si Nexo connait les quatre tuiles : sinon les balises s'afficheraient en texte brut. */
    static boolean charge(String base, Logger log) {
        Plugin nexo = Bukkit.getPluginManager().getPlugin("Nexo");
        if (nexo == null || !nexo.isEnabled()) return false;
        try {
            Object polices = nexo.getClass().getMethod("fontManager").invoke(nexo);
            for (int i = 0; i < 4; i++) {
                Object g = polices.getClass().getMethod("glyphFromID", String.class).invoke(polices, base + "_" + i);
                if (g == null || !(base + "_" + i).equals(g.getClass().getMethod("getId").invoke(g))) return false;
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!signale) log.warning("Glyphes de Nexo introuvables (" + e + ") : menus sans fond.");
            signale = true;
            return false;
        }
    }
}
