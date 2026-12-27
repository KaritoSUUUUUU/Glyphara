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
     * Une ile, telle que le plugin d'iles la connait.
     *
     * @param blocs ce que les joueurs ont pose, sans les blocs de l'ile de depart
     */
    record Etat(java.util.UUID id, String chef, java.util.Map<org.bukkit.Material, Long> blocs, int membres) { }

    /** null sans ile */
    Etat etat(Player p);

    java.util.List<Etat> toutes();

    /** Les blocs a compter sur les iles, avec leurs points. A redonner quand valeurs.yml change. */
    void suivre(java.util.Map<String, Integer> blocs, int parNiveau);

    /** Agrandit l'ile et son equipe. Ne retire jamais de place a personne. */
    void agrandir(java.util.UUID ile, int rayon, int membres);

    /** Recompte tous les blocs de l'ile, puis previent sur le fil principal. */
    void recompter(java.util.UUID ile, Runnable fini);

    /** Le joueur a-t-il le role qu'il faut pour ameliorer son ile ? */
    boolean peutAmeliorer(Player p);

    /** @return false si le joueur n'a pas assez, ou si l'economie a refuse */
    boolean prendre(Player p, long montant);

    long argent(Player p);

    /** @return false si l'economie a refuse */
    boolean donner(Player p, long montant);
}
