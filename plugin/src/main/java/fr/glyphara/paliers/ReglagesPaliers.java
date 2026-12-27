package fr.glyphara.paliers;

import java.util.ArrayList;
import java.util.List;

import fr.glyphara.noyau.Lecteur;

/** paliers.yml */
public record ReglagesPaliers(List<Palier> paliers, int minutes) {
    public static final int NOMBRE = 10, GENERATEURS = 8, CHAPITRES = 35;

    /**
     * @param niveau     niveau d'ile demande
     * @param generateur niveau de generateur demande
     * @param prix       0 quand le palier arrive avec un nouveau generateur, deja paye
     * @param rayon      25 donne 51 x 51 blocs
     * @param chapitre   chapitre de l'histoire a finir. Sans effet pour l'instant : aucun n'est sorti, et un chapitre pas encore sorti ne bloque rien.
     *                   Le moteur d'histoire le lira.
     */
    public record Palier(int numero, String nom, int niveau, int generateur, int prix, int rayon, int membres, int chapitre) {
        public int cote() {
            return 2 * rayon + 1;
        }

        /** Ce que les menus montrent, chacune avec sa barre : le prix, ou le generateur deja paye, puis le niveau d'ile. */
        public List<Manque> conditions() {
            return List.of(prix > 0 ? Manque.ARGENT : Manque.GENERATEUR, Manque.NIVEAU);
        }
    }

    /** Ce qui manque pour passer un palier. */
    public enum Manque { GENERATEUR, NIVEAU, ARGENT }

    public static ReglagesPaliers lire(Lecteur l) {
        List<Palier> r = new ArrayList<>();
        for (Lecteur x : l.elements("paliers")) {
            Palier p = new Palier(r.size() + 1, x.texte("nom"), x.entier("niveau", 0, 1_000_000), x.entier("generateur", 1, GENERATEURS), x.entier("prix", 0, 100_000_000),
                    x.entier("rayon", 10, 100), x.entier("membres", 1, 8), x.entier("chapitre", 1, CHAPITRES));
            if (r.isEmpty()) {
                if (p.niveau() != 0 || p.generateur() != 1 || p.prix() != 0) x.erreur("niveau", "le premier palier est donne : niveau 0, generateur 1, prix 0");
            } else {
                Palier a = r.getLast();
                if (p.niveau() <= a.niveau()) x.erreur("niveau", "doit depasser celui du palier precedent");
                if (p.rayon() < a.rayon()) x.erreur("rayon", "ne peut pas baisser : les joueurs perdraient du terrain");
                if (p.membres() < a.membres()) x.erreur("membres", "ne peut pas baisser");
                if (p.chapitre() <= a.chapitre()) x.erreur("chapitre", "doit suivre celui du palier precedent");
                // le palier n ouvre le generateur n + 1 : en demander plus bloquerait tout le monde
                if (p.generateur() < a.generateur() || p.generateur() > p.numero()) x.erreur("generateur", "de " + a.generateur() + " a " + p.numero() + " attendu, sinon personne ne peut passer");
            }
            r.add(p);
        }
        if (r.size() != NOMBRE) l.erreur("paliers", r.size() + " paliers, " + NOMBRE + " attendus");
        return new ReglagesPaliers(List.copyOf(r), l.entier("classement.minutes", 1, 60));
    }

    /** null au-dela du dernier */
    public Palier palier(int numero) {
        return numero < 1 || numero > paliers.size() ? null : paliers.get(numero - 1);
    }

    /** Niveau de generateur le plus haut qu'une ile de ce palier peut acheter. */
    public static int generateurMax(int palier) {
        return palier + 1;
    }

    public static List<Manque> manques(Palier vise, int niveau, int generateur, long argent) {
        List<Manque> r = new ArrayList<>();
        if (generateur < vise.generateur()) r.add(Manque.GENERATEUR);
        if (niveau < vise.niveau()) r.add(Manque.NIVEAU);
        if (argent < vise.prix()) r.add(Manque.ARGENT);
        return r;
    }
}
