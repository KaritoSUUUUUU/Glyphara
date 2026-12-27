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

    /** Ce que le joueur a. L'economie compte a virgule : on arrondit au centime. */
    long centimes(Player p);

    /** @return false si le joueur n'a pas assez, ou si l'economie a refuse */
    boolean prendreCentimes(Player p, long centimes);

    /** @return false si l'economie a refuse */
    boolean donnerCentimes(Player p, long centimes);

    /** En dollars entiers. */
    default long argent(Player p) {
        return Math.floorDiv(centimes(p), 100);
    }

    default boolean prendre(Player p, long dollars) {
        return prendreCentimes(p, Math.multiplyExact(dollars, 100));
    }

    default boolean donner(Player p, long dollars) {
        return donnerCentimes(p, Math.multiplyExact(dollars, 100));
    }
}
