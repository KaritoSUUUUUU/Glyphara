package fr.glyphara.histoire;

import java.util.Map;

/** Un hub de hubs.yml : son monde et ses reperes. @param accueil le repere ou l'on arrive avec /hub */
public record Hub(String cle, String nom, String monde, int heure, String accueil, Map<String, Repere> reperes) {
    /** Ou se tient un joueur pour parler, devant un personnage. */
    static final double DISTANCE = 2.3;

    /**
     * @param regard 0 sud, 90 ouest, 180 nord, -90 est
     * @param devant ou se place le joueur pour parler a celui qui est la
     */
    public record Repere(double x, double y, double z, float regard, Point devant) {
        static Repere de(double x, double y, double z, float regard, Point devant) {
            double a = Math.toRadians(regard);
            return new Repere(x, y, z, regard, devant != null ? devant : new Point(x - Math.sin(a) * DISTANCE, y, z + Math.cos(a) * DISTANCE));
        }
    }

    public record Point(double x, double y, double z) { }
}
