package fr.glyphara.menus;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;

import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Classement;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.Paliers.Vue;
import fr.glyphara.paliers.ReglagesPaliers.Manque;
import fr.glyphara.paliers.ReglagesPaliers.Palier;

/** Ce que les pages affichent de personnel, calcule une fois a l'ouverture : %glyphara_cle% dans la page. Un texte, ou une classe de style. */
public final class Valeurs {
    private Valeurs() { }

    // ------------------------------------------------------------------------------------------ palier
    public static Map<String, String> palier(Vue v, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("ile", ile(v, mots));
        if (v.suivant() == null) return r;
        r.put("etat", v.pret() ? "principal" : "eteint");
        for (Manque m : Manque.values()) {
            r.put("c_" + cle(m), v.manques().contains(m) ? "manque" : "ok");
            r.put("t_" + cle(m), etat(v, m, mots));
        }
        for (Manque m : v.suivant().conditions()) {
            int pleins = pleins(v, m);
            for (int i = 1; i <= crans(v.suivant(), m); i++) r.put(cran(m, i), i <= pleins ? "plein" : "creux");
        }
        return r;
    }

    /** Une barre par condition. Celle du generateur a un cran par niveau demande : 1 sur 2 se lit d'un coup d'oeil. */
    static int crans(Palier vise, Manque m) {
        return m == Manque.GENERATEUR ? vise.generateur() : PagesHtml.CRANS;
    }

    static String cran(Manque m, int i) {
        return "b_" + cle(m) + i;
    }

    /** Arrondi vers le bas : une barre pleine veut dire que cette condition est remplie. */
    static int pleins(Vue v, Manque m) {
        Palier vise = v.suivant();
        long ici = switch (m) {
            case GENERATEUR -> v.generateur();
            case NIVEAU -> v.niveau();
            case ARGENT -> v.argent();
        }, but = switch (m) {
            case GENERATEUR -> vise.generateur();
            case NIVEAU -> vise.niveau();
            case ARGENT -> vise.prix();
        };
        int crans = crans(vise, m);
        return but <= 0 ? crans : (int) (Math.clamp(ici, 0, but) * crans / but);
    }

    static String ile(Vue v, Map<String, String> mots) {
        return Textes.remplir(mots.get("ile"), "niveau", Textes.nombre(v.niveau()), "cote", v.palier().cote(), "membres", v.membres(), "places", v.palier().membres());
    }

    static String cle(Manque m) {
        return switch (m) {
            case GENERATEUR -> "generateur";
            case NIVEAU -> "niveau";
            case ARGENT -> "prix";
        };
    }

    /** Sous une condition : « C'est fait », ou ce qui manque. */
    static String etat(Vue v, Manque m, Map<String, String> mots) {
        if (!v.manques().contains(m)) return mots.get("ok");
        int reste = v.suivant().niveau() - v.niveau();
        return Textes.remplir(mots.get(m == Manque.NIVEAU && reste == 1 ? "manque-un-niveau" : "manque-" + cle(m)), "niveau", v.generateur(), "reste", Textes.nombre(reste), "argent", Textes.argent(v.argent()));
    }

    /** Une condition du palier vise, en clair. */
    public static String condition(Vue v, Manque m, Map<String, String> mots) {
        return Textes.remplir(mots.get("condition-" + cle(m)), "niveau", m == Manque.GENERATEUR ? v.suivant().generateur() : v.suivant().niveau(), "prix", Textes.argent(v.suivant().prix()));
    }

    // ------------------------------------------------------------------------------------------ classement
    /** @param ile celle du joueur, null s'il n'en a pas */
    public static Map<String, String> classement(Classement c, UUID ile, int niveau, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("mon_ile", monIle(c, ile, niveau, mots));
        rangs(r, "n", "", c.niveaux(), ile, mots);
        rangs(r, "s", "+", c.semaine(), ile, mots);
        return r;
    }

    static String monIle(Classement c, UUID ile, int niveau, Map<String, String> mots) {
        if (ile == null) return mots.get("sans-ile");
        int place = Classement.place(c.niveaux(), ile), semaine = Classement.place(c.semaine(), ile);
        String t = Textes.remplir(mots.get(place == 0 ? "sans-place" : "mon-ile"), "place", Textes.nombre(place), "niveau", Textes.nombre(niveau));
        return semaine == 0 ? t : t + " " + Textes.remplir(mots.get("place-semaine"), "place", Textes.nombre(semaine));
    }

    private static void rangs(Map<String, String> r, String liste, String signe, List<Rang> l, UUID ile, Map<String, String> mots) {
        for (int i = 1; i <= PagesHtml.RANGS; i++) {
            Rang x = i <= l.size() ? l.get(i - 1) : null;
            String cle = liste + i;
            r.put(cle, x == null ? "vide" : x.ile().equals(ile) ? "moi" : "autre");
            r.put(cle + "_nom", x == null ? "-" : x.chef());
            r.put(cle + "_palier", x == null ? "" : Textes.remplir(mots.get("palier"), "palier", x.palier()));
            r.put(cle + "_valeur", x == null ? "" : signe + Textes.nombre(x.valeur()));
        }
    }

    static Material medaille(int place) {
        return place == 1 ? Material.GOLD_BLOCK : place == 2 ? Material.IRON_BLOCK : place == 3 ? Material.COPPER_BLOCK : Material.STONE_BRICKS;
    }
}
