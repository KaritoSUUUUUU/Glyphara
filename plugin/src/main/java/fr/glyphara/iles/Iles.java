package fr.glyphara.iles;

import org.bukkit.World;
import org.bukkit.entity.Player;

/** Tout ce que Glyphara demande au plugin d'iles. Changer de socle ne touche que son implementation. */
public interface Iles {
    boolean aUneIle(Player p);

    /** @return false si la demande n'a pas pu partir (deja une ile, creation en cours, schema absent) */
    boolean creer(Player p, IleDepart ile);

    void aller(Player p);

    boolean estMondeIle(World w);

    /** Les niveaux du generateur, lus dans ce que le plugin d'iles applique. */
    Generateur generateur();

    /** Niveau du generateur de l'ile du joueur, 0 sans ile. */
    int niveauGenerateur(Player p);

    enum Amelioration { FAITE, TROP_CHER, SANS_DROIT, REFUSEE }

    /** Achete le niveau suivant avec l'argent du joueur. */
    Amelioration ameliorerGenerateur(Player p);

    /** Le joueur et les membres de son ile connectes. */
    java.util.List<Player> equipe(Player p);

    /**
     * Ou en est une ile.
     *
     * @param xp points gagnes vers le niveau suivant, de 0 a XP_PAR_NIVEAU - 1
     */
    record Progres(long niveau, int xp) {
        public static final int XP_PAR_NIVEAU = 100;
    }

    /** null sans ile */
    Progres progres(Player p);

    long argent(Player p);

    /** @return false si l'economie a refuse */
    boolean donner(Player p, long montant);
}
