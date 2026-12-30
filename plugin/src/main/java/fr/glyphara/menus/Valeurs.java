package fr.glyphara.menus;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;

import fr.glyphara.boutique.Boutique.Stock;
import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.boutique.ReglagesBoutique.Article;
import fr.glyphara.boutique.ReglagesBoutique.Rayon;
import fr.glyphara.donnees.Joueur;
import fr.glyphara.histoire.Chapitre;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Personnage;
import fr.glyphara.histoire.Progression;
import fr.glyphara.histoire.ReglagesHistoire;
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

    // ------------------------------------------------------------------------------------------ boutique
    /** Dernier echange, a redire sur la page ou il a eu lieu. @param cle article, rayon, ou vide pour l'accueil */
    public record Note(String cle, String phrase, boolean fait) { }

    /** Un nom de valeur : PlaceholderAPI et le jeu n'aiment pas les tirets. */
    static String cle(String endroit) {
        return endroit.replace('-', '_');
    }

    /**
     * Tout ce que les pages de la boutique montrent, d'un coup : on y passe d'une page a l'autre par de simples liens, sans revenir au plugin.
     *
     * @param note null s'il n'y a rien a redire
     */
    public static Map<String, String> boutique(ReglagesBoutique b, Map<String, Stock> stocks, long centimes, Note note, Map<String, String> mots) {
        Map<String, String> r = new HashMap<>();
        r.put("argent", Textes.prix(centimes));
        int nombre = 0;
        long total = 0;
        Map<String, Long> noms = new LinkedHashMap<>();
        for (Rayon x : b.rayons()) {
            int n = 0, articles = 0;
            long prix = 0;
            for (Article a : x.articles()) {
                Stock s = stocks.getOrDefault(a.cle(), VIDE);
                String cle = cle(a.cle());
                if (x.vente()) {
                    n += s.nombre();
                    prix += s.centimes();
                    if (s.nombre() > 0) noms.put(a.nom(), s.centimes());
                    r.put(cle + "_nb", s.nombre() == 0 ? "" : "×" + s.nombre());       // sans espace : 1728 tient tout juste
                    r.put(cle + "_n", Textes.remplir(mots.get("a-vendre"), "nombre", Textes.nombre(s.nombre())));
                    r.put(cle + "_64", s.nombre() < 64 ? "eteint" : "pret");
                    r.put(cle + "_etat", s.nombre() == 0 ? "eteint" : "principal");
                    r.put(cle + "_tout", Textes.prix(s.centimes()));
                    ligne(r, note, a.cle(), "doux", s.barre() == 0 ? "" : Textes.remplir(mots.get("barre"), "nombre", Textes.nombre(s.barre())));
                } else {
                    r.put(cle + "_n", Textes.remplir(mots.get("sur-toi"), "nombre", Textes.nombre(s.nombre())));
                    String manque = "";
                    for (int i = 0; i < a.lots().size(); i++) {
                        long reste = a.lots().get(i) * a.prix() - centimes;
                        r.put(cle + "_" + i, reste > 0 ? "eteint" : i == 0 ? "principal" : "pret");
                        if (reste > 0 && manque.isEmpty()) manque = Textes.remplir(mots.get("manque"), "manque", Textes.prix(reste), "nombre", a.lots().get(i));
                    }
                    ligne(r, note, a.cle(), "non", manque);
                }
            }
            if (!x.vente()) continue;
            String cle = cle(x.cle());
            r.put(cle + "_sac", n == 0 ? mots.get("rayon-vide") : Textes.remplir(mots.get("rayon-plein"), "prix", Textes.prix(prix)));
            r.put(cle + "_n", Textes.remplir(mots.get("a-vendre"), "nombre", Textes.nombre(n)));
            r.put(cle + "_etat", n == 0 ? "eteint" : "principal");
            r.put(cle + "_tout", Textes.prix(prix));
            ligne(r, note, x.cle(), "doux", "");
            nombre += n;
            total += prix;
        }
        r.put("sac_titre", sac(nombre, mots));
        r.put("sac_etat", nombre == 0 ? "eteint" : "principal");
        r.put("sac_prix", Textes.prix(total));
        boolean redire = note != null && note.cle().isEmpty();
        r.put("sac_ton", redire ? ton(note) : "doux");
        r.put("sac_texte", redire ? note.phrase() : noms(noms, mots));
        return r;
    }

    private static final Stock VIDE = new Stock(0, 0, 0);

    private static String ton(Note n) {
        return n.fait() ? "fait" : "non";
    }

    private static void ligne(Map<String, String> r, Note note, String ou, String ton, String phrase) {
        boolean redire = note != null && note.cle().equals(ou);
        r.put(cle(ou) + "_ton", redire ? ton(note) : ton);
        r.put(cle(ou) + "_ligne", redire ? note.phrase() : phrase);
    }

    static String sac(int n, Map<String, String> mots) {
        return Textes.remplir(mots.get(n == 0 ? "sac-vide" : n == 1 ? "sac-un" : "sac-plein"), "nombre", Textes.nombre(n));
    }

    /** Quatre noms au plus, ce qui rapporte le plus d'abord : « Fer, charbon, cuivre et 3 autres. » */
    static String noms(Map<String, Long> noms, Map<String, String> mots) {
        if (noms.isEmpty()) return mots.get("sac-aide");
        List<String> l = noms.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
        int dits = l.size() > 4 ? 3 : l.size();
        String t = String.join(", ", l.subList(0, dits)).toLowerCase(Locale.FRENCH);
        return Textes.remplir(mots.get(l.size() > dits ? "sac-noms-autres" : "sac-noms"), "noms", t.substring(0, 1).toUpperCase(Locale.FRENCH) + t.substring(1), "nombre", l.size() - dits);
    }

    // ------------------------------------------------------------------------------------------ journal
    /** @param e null une fois le chapitre fini. @param reuni ce que le joueur a sur lui, pour une livraison */
    public static Map<String, String> journal(ReglagesHistoire r, Joueur j, Chapitre c, Etape e, Map<Besoin, Integer> reuni) {
        Map<String, String> m = new LinkedHashMap<>();
        List<PagesHistoire.Ligne> lignes = e == null ? List.of() : PagesHistoire.lignes(e);
        for (int i = 0; i < lignes.size(); i++) {
            String cle = lignes.get(i).cle();
            if (lignes.get(i).jauge()) {
                Besoin b = e.livraison() == null ? null : e.livraison().besoins().get(i);
                int but = b == null ? e.nombre() : b.nombre(), a = Math.min(but, b == null ? Progression.fait(j, c, e) : reuni.getOrDefault(b, 0));
                m.put(cle, a + " / " + but);
                m.put(cle + "_jauge", "j" + a * PagesHistoire.CRANS_JAUGE / but);       // vers le bas : une jauge pleine veut dire que tout est la
                m.put(cle + "_etat", a == but ? "fait" : "");
            } else {
                boolean fait = Progression.rencontre(j, c, e, e.rencontres().get(i));
                m.put(cle, r.mot(fait ? "salue" : "pas-salue"));
                m.put(cle + "_etat", fait ? "fait" : "");
            }
        }
        m.putAll(connus(r, j));
        m.put("vus", r.mot(m.containsValue("vu") ? "rencontres-aide" : "rencontres-vide"));
        return m;
    }

    /** Les visages deja croises : une fiche de personnage n'existe, pour un joueur, qu'une fois la rencontre faite. */
    public static Map<String, String> connus(ReglagesHistoire r, Joueur j) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Personnage p : PagesHistoire.connaissables(r)) m.put("vu_" + cle(p.cle()), j.aEtape(Progression.vu(p.cle())) ? "vu" : "cache");
        m.put("personne", m.containsValue("vu") ? "cache" : "doux");
        return m;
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
