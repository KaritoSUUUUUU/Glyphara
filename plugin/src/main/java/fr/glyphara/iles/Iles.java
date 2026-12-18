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
}
