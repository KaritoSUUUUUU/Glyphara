package fr.glyphara.menus;

import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Fond de menu dessine par Nexo dans le titre d'un coffre. Quatre tuiles en double resolution (un glyphe est limite a 256 pixels).
 * Le titre du jeu commence a x=8 : on recule de 8, une tuile de 88 avance de 89, et on revient a la place du titre.
 * Principe repris de SAO (FondMenu), textures refaites.
 */
final class FondNexo {
    /** Un morceau pose sur la fenetre : une case, ou un bouton de plusieurs cases. @param ou premiere case couverte */
    record Piece(String nom, int ou, int cases) { }

    private static final int TITRE = 8, BORD = 7, CASE = 18;
    private static boolean signale;

    private FondNexo() { }

    static String balises(String base) {
        return "<shift:-8><glyph:" + base + "_0><shift:-1><glyph:" + base + "_1><shift:-177><glyph:" + base + "_2><shift:-1><glyph:" + base + "_3><shift:-169>";
    }

    /** Les morceaux, chacun a la hauteur de sa ligne, puis retour a la place du titre. */
    static String balises(Collection<Piece> pieces) {
        StringBuilder s = new StringBuilder();
        int x = TITRE;
        for (Piece p : pieces) {
            int debut = BORD + CASE * (p.ou() % 9);
            s.append(decaler(debut - x)).append("<glyph:").append(glyphe(p)).append(">");
            x = debut + CASE * p.cases() + 1;       // le jeu laisse un pixel apres chaque glyphe
        }
        return s.append(decaler(TITRE - x)).toString();
    }

    private static String decaler(int n) {
        return n == 0 ? "" : "<shift:" + n + ">";
    }

    private static String glyphe(Piece p) {
        return "glyphara_" + p.nom() + "_" + p.ou() / 9;
    }

    static String fenetre(int lignes) {
        return "glyphara_fenetre_" + lignes;
    }

    /** Vrai si Nexo connait les quatre tuiles : sinon les balises s'afficheraient en texte brut. */
    static boolean charge(String base, Logger log) {
        return connait(List.of(base + "_0", base + "_1", base + "_2", base + "_3"), log);
    }

    /** La fenetre et ses pieces, declarees dans le meme fichier : un exemple de chaque suffit. */
    static boolean fenetreChargee(int lignes, Logger log) {
        return charge(fenetre(lignes), log) && connait(List.of("glyphara_case_0", "glyphara_case_sombre_0", "glyphara_bouton_retour_" + (lignes - 1)), log);
    }

    private static boolean connait(List<String> glyphes, Logger log) {
        Plugin nexo = Bukkit.getPluginManager().getPlugin("Nexo");
        if (nexo == null || !nexo.isEnabled()) return false;
        try {
            Object polices = nexo.getClass().getMethod("fontManager").invoke(nexo);
            for (String nom : glyphes) {
                Object g = polices.getClass().getMethod("glyphFromID", String.class).invoke(polices, nom);
                if (g == null || !nom.equals(g.getClass().getMethod("getId").invoke(g))) {
                    signaler(log, "Nexo ne connait pas le glyphe " + nom);
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            signaler(log, "Glyphes de Nexo introuvables (" + e + ")");
            return false;
        }
    }

    /** Dit une fois : sans cela, un fond manquant passerait pour un choix. */
    private static void signaler(Logger log, String quoi) {
        if (!signale) log.warning(quoi + " : menus en coffre sans fond.");
        signale = true;
    }
}
