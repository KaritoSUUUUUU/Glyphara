package fr.glyphara.histoire;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import fr.glyphara.donnees.Joueur;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Genre;
import fr.glyphara.histoire.Chapitre.Rencontre;

/**
 * Ou en est un joueur. Chaque pas est une marque de sa fiche, ecrite en base : l'etape en cours est la premiere qui n'a pas la sienne.
 * Les noms des marques sont en base : une etape livree ne change jamais d'id.
 */
public final class Progression {
    static final String COMPTEUR = "HISTOIRE";
    /** Ce joueur est arrive sur le serveur avec l'histoire : il se reveille a l'auberge. */
    static final String AUBERGE = "auberge";

    private Progression() { }

    /** @param etape null quand tout ce qui est ecrit est fini */
    public record Ici(Chapitre chapitre, Etape etape) {
        public boolean est(Etape e) {
            return etape != null && etape == e;
        }
    }

    // ------------------------------------------------------------------------------------------ marques
    public static String marque(Chapitre c, Etape e) {
        return "histoire/" + c.numero() + "/" + e.id();
    }

    private static String marque(Chapitre c, Etape e, Rencontre r) {
        return marque(c, e) + "/" + r.avec();
    }

    /** Argent et objets se donnent une fois, meme si un responsable fait refaire l'etape : ces marques-la ne s'effacent jamais. */
    static String recu(Chapitre c, Etape e) {
        return "recu/" + c.numero() + "/" + e.id();
    }

    public static String vu(String personnage) {
        return "vu/" + personnage;
    }

    private static String compteur(Chapitre c, Etape e) {
        return c.numero() + "/" + e.id();
    }

    // ------------------------------------------------------------------------------------------ lire
    public static Ici de(ReglagesHistoire r, Joueur j) {
        for (Chapitre c : r.chapitres()) for (Etape e : c.etapes()) if (!j.aEtape(marque(c, e))) return new Ici(c, e);
        return new Ici(r.chapitres().getLast(), null);
    }

    public static boolean rencontre(Joueur j, Chapitre c, Etape e, Rencontre r) {
        return j.aEtape(marque(c, e, r));
    }

    /** Ce qui est fait dans l'etape en cours : blocs casses, ou personnes saluees. */
    public static int fait(Joueur j, Chapitre c, Etape e) {
        if (e.genre() == Genre.FAIRE) return (int) Math.min(e.nombre(), j.total(COMPTEUR, compteur(c, e)));
        return (int) e.rencontres().stream().filter(x -> rencontre(j, c, e, x)).count();
    }

    /** Sur combien, 0 s'il n'y a rien a compter. */
    public static int but(Etape e) {
        return e.genre() == Genre.FAIRE ? e.nombre() : e.rencontres().size() > 1 ? e.rencontres().size() : 0;
    }

    /** Le personnage a-t-il quelque chose a dire a ce joueur, maintenant ? */
    static boolean attendu(Joueur j, Ici ici, String personnage) {
        if (ici.etape() == null) return false;
        if (ici.etape().livraison() != null) return ici.etape().livraison().avec().equals(personnage);
        Rencontre x = ici.etape().rencontre(personnage);
        return x != null && !rencontre(j, ici.chapitre(), ici.etape(), x);
    }

    /** Le repere ou ce joueur voit ce personnage. */
    static String place(Ici ici, Personnage p) {
        return ici.etape() == null ? p.chez() : ici.etape().places().getOrDefault(p.cle(), p.chez());
    }

    // ------------------------------------------------------------------------------------------ avancer
    /** @return true si l'etape vient de se finir */
    static boolean saluer(Joueur j, Chapitre c, Etape e, Rencontre r) {
        j.etape(marque(c, e, r));
        return e.rencontres().stream().allMatch(x -> rencontre(j, c, e, x)) && j.etape(marque(c, e));
    }

    /** @return true si l'etape vient de se finir */
    static boolean compter(Joueur j, Chapitre c, Etape e, long n) {
        if (n > 0) j.compter(COMPTEUR, compteur(c, e), n);
        return fait(j, c, e) >= e.nombre() && j.etape(marque(c, e));
    }

    /**
     * Une livraison se fait une fois par joueur, et une fois pour tout son groupe : celui qui donne la valide pour ceux qui en sont au meme point.
     * Aucun d'eux ne pourra la refaire, ni seul, ni dans un autre groupe.
     *
     * @param groupe celui du joueur qui donne, lui compris
     * @return ceux qui la valident ; vide si le joueur l'a deja faite, ou n'en est pas la
     */
    static List<Joueur> livrer(ReglagesHistoire r, Joueur j, List<Joueur> groupe, Chapitre c, Etape e) {
        List<Joueur> l = new ArrayList<>();
        if (!de(r, j).est(e)) return l;
        for (Joueur x : groupe) if (de(r, x).est(e)) l.add(x);
        return l;
    }

    /** A n'appeler qu'une fois la livraison payee. */
    static void valider(List<Joueur> l, Chapitre c, Etape e) {
        for (Joueur x : l) {
            x.etape(marque(c, e));
            x.etape(recu(c, e));
        }
    }

    /** Ce qui manque, par ressource. Vide : tout est la. @param stock combien le joueur en a */
    static Map<Besoin, Integer> manques(List<Besoin> besoins, ToIntFunction<Besoin> stock) {
        Map<Besoin, Integer> m = new java.util.LinkedHashMap<>();
        for (Besoin b : besoins) if (stock.applyAsInt(b) < b.nombre()) m.put(b, b.nombre() - stock.applyAsInt(b));
        return m;
    }

    /** Pour un responsable qui essaie : le joueur se retrouve au debut de cette etape. Ce qu'il a deja recu n'est pas redonne. */
    static void aller(ReglagesHistoire r, Joueur j, Chapitre vers, Etape la) {
        boolean avant = true;
        for (Chapitre c : r.chapitres()) for (Etape e : c.etapes()) {
            if (c == vers && e == la) avant = false;
            if (avant) {
                e.rencontres().forEach(x -> j.etape(marque(c, e, x)));
                j.etape(marque(c, e));
                continue;
            }
            j.oublier(marque(c, e));
            e.rencontres().forEach(x -> j.oublier(marque(c, e, x)));
            j.compter(COMPTEUR, compteur(c, e), -j.total(COMPTEUR, compteur(c, e)));
        }
    }
}
