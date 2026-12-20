package fr.glyphara.menus;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;

import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Classement;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.Paliers.Vue;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesPaliers.Manque;

/** Ce que les pages affichent de personnel, calcule une fois a l'ouverture : %glyphara_cle% dans la page. */
public final class Valeurs {
    private Valeurs() { }

    /** @param palier celui de l'ile : il limite le generateur qu'elle peut acheter */
    public static Map<String, String> generateur(Generateur g, int niveau, long argent, int palier, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        Generateur.Niveau suivant = g.niveau(niveau + 1);
        long manque = suivant == null ? 0 : g.niveau(niveau).prixSuivant() - argent;
        boolean ferme = suivant != null && niveau + 1 > ReglagesPaliers.generateurMax(palier);
        r.put("argent", Textes.argent(argent));
        r.put("etat", suivant != null && !ferme && manque <= 0 ? "pret" : "attente");
        r.put("bouton", suivant == null ? "" : ferme ? Textes.remplir(mots.get("palier"), "palier", niveau) : manque > 0 ? Textes.remplir(mots.get("manque"), "manque", Textes.argent(manque))
                : Textes.remplir(mots.get("ameliorer"), "niveau", niveau + 1));
        return r;
    }

    public static Map<String, String> palier(Vue v, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("niveau", Textes.remplir(mots.get("niveau"), "niveau", v.niveau()));
        if (v.suivant() == null) return r;
        r.put("etat", v.pret() ? "pret" : "attente");
        r.put("avance", "p" + (v.suivant().niveau() == 0 ? 20 : Math.min(20, 20L * v.niveau() / v.suivant().niveau())));
        for (Manque m : Manque.values()) {
            String cle = cle(m);
            boolean ok = !v.manques().contains(m);
            r.put("c_" + cle, ok ? "ok" : "manque");
            r.put("t_" + cle, etat(v, m, mots));
        }
        return r;
    }

    static String cle(Manque m) {
        return switch (m) {
            case GENERATEUR -> "generateur";
            case NIVEAU -> "niveau";
            case ARGENT -> "prix";
        };
    }

    /** Sous une condition : « C'est fait », ou ou en est l'ile. */
    static String etat(Vue v, Manque m, Map<String, String> mots) {
        return !v.manques().contains(m) ? mots.get("ok")
                : Textes.remplir(mots.get("manque-" + cle(m)), "niveau", m == Manque.GENERATEUR ? v.generateur() : v.niveau(), "argent", Textes.argent(v.argent()));
    }

    /** Une condition du palier vise, en clair. */
    public static String condition(Vue v, Manque m, Map<String, String> mots) {
        return Textes.remplir(mots.get("condition-" + cle(m)), "niveau", m == Manque.GENERATEUR ? v.suivant().generateur() : v.suivant().niveau(), "prix", Textes.argent(v.suivant().prix()));
    }

    /** @param ile celle du joueur, null s'il n'en a pas */
    public static Map<String, String> classement(Classement c, UUID ile, int niveau, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("mon_ile", monIle(c, ile, niveau, mots));
        rangs(r, "n", "", c.niveaux(), ile, mots);
        rangs(r, "s", "+", c.semaine(), ile, mots);
        return r;
    }

    static String monIle(Classement c, UUID ile, int niveau, Map<String, String> mots) {
        int place = ile == null ? 0 : Classement.place(c.niveaux(), ile);
        return ile == null ? mots.get("sans-ile") : place == 0 ? Textes.remplir(mots.get("sans-place"), "niveau", niveau) : Textes.remplir(mots.get("mon-ile"), "place", place, "niveau", niveau);
    }

    private static void rangs(Map<String, String> r, String liste, String signe, List<Rang> l, UUID ile, Map<String, String> mots) {
        for (int i = 1; i <= 10; i++) {
            Rang x = i <= l.size() ? l.get(i - 1) : null;
            String cle = liste + i;
            r.put(cle, x == null ? "vide" : x.ile().equals(ile) ? "moi" : "autre");
            r.put(cle + "_nom", x == null ? "-" : x.chef());
            r.put(cle + "_palier", x == null ? "-" : Textes.remplir(mots.get("palier"), "palier", x.palier()));
            r.put(cle + "_valeur", x == null ? "-" : signe + x.valeur());
        }
    }

    static Material medaille(int place) {
        return place == 1 ? Material.GOLD_BLOCK : place == 2 ? Material.IRON_BLOCK : place == 3 ? Material.COPPER_BLOCK : Material.STONE_BRICKS;
    }
}
