package fr.glyphara.menus;

import static fr.glyphara.menus.Fenetre.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.bukkit.Material;

import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesPaliers.Palier;
import fr.glyphara.wiki.ReglagesWiki.Minerai;
import fr.glyphara.wiki.Wiki;

/** Dessine les menus en pages HTML pour MC GUI. Les mots sont dans les YAML, le dessin dans Fenetre, les chiffres du joueur dans Valeurs. */
public final class PagesHtml {
    private PagesHtml() { }

    /** Toutes nos pages, par nom. La sortie s'ajoute ici et nulle part ailleurs : aucune page ne peut l'oublier. */
    public static Map<String, String> toutes(Reglages r, Wiki w, Generateur g) {
        String menus = r.accueil().mots().get("revenir");
        Map<String, String> pages = new TreeMap<>(PagesWiki.toutes(w, menus));
        pages.put(Menu.ACCUEIL, accueil(r.accueil()));
        pages.put(Menu.TUTORIEL, tutoriel(r.tutoriel(), false, menus));
        pages.put(Menu.TUTORIEL + "-verifier", tutoriel(r.tutoriel(), true, menus));
        pages.put(Menu.REGLES, regles(r.regles()));
        for (Generateur.Niveau n : g.niveaux()) pages.put("generateur-" + n.numero(), generateur(g, n.numero(), r.wiki().minerais(), r.generateur(), menus));
        for (Palier p : r.paliers().paliers()) pages.put("palier-" + p.numero(), palier(r, p, menus));
        pages.put("classement", classement(r.classement(), menus));
        String sortie = sortie(r.accueil().mots());
        pages.replaceAll((nom, page) -> page.replace("</body>", sortie + "</body>"));
        return pages;
    }

    /**
     * Echap ne previent pas le serveur : le bouton, sa touche et le rappel sont les seules sorties que le joueur peut deviner.
     * MC GUI recoit des actions, pas des lettres : « q » est l'action jeter, donc A sur un clavier AZERTY. PagesMcgui.gauche s'occupe de l'autre Q.
     */
    private static String sortie(Map<String, String> mots) {
        return "<a class=\"onglet quitter\" data-action=\"close\" data-key=\"q\">" + e(mots.get("fermer")) + "<span class=\"touche\">Q</span></a>\n<p class=\"rappel\">"
                + riche(mots.get("rappel")).replace("<code>", "<span class=\"touche\">").replace("</code>", "</span>") + "</p>\n";
    }

    public static String accueil(Menu m) {
        return new Fenetre(m.titre(), e(m.sousTitre())).arbre("logo", "rune",
                m.entrees().stream().filter(x -> x.visible("page")).map(x -> new Noeud(x.titre(), x.texte(), x.icone(), x.cadre(), x.action())).toList()).page(false, "");
    }

    /** Les etapes en chaine, celle choisie ouverte dessous. @param verifier montre « Je vois bien cette page » sur la premiere */
    public static String tutoriel(Menu m, boolean verifier, String menus) {
        List<Entree> l = m.entrees();
        int n = l.size(), pas = Math.min(55, 400 / Math.max(1, n - 1)), x0 = 256 - pas * (n - 1) / 2;
        Fenetre f = new Fenetre(m.titre(), e(m.sousTitre())).css("""
                .volet { display: none; }
                .scene { position: absolute; left: 16px; top: 10px; width: 400px; height: 260px; }
                .suite { position: absolute; left: 436px; right: 18px; top: 54px; bottom: 16px; display: flex; flex-direction: column; }
                .suite .bas { margin-top: auto; display: flex; justify-content: flex-end; gap: 12px; }
                """);
        for (int i = 1; i <= n; i++) {
            f.avant("<input type=\"radio\" name=\"etape\" id=\"e" + i + (i == 1 ? "\" checked>\n" : "\">\n"));
            f.css("#e%1$d:checked ~ .v%1$d { display: block; } #e%1$d:checked ~ .n%1$d .vise { opacity: 1; }\n".formatted(i));
        }
        f.trait(x0, 64, x0 + pas * (n - 1), 64, false);
        for (int i = 1; i <= n; i++) {
            Entree x = l.get(i - 1);
            f.html("<label class=\"n", "" + i, "\" for=\"e", "" + i, "\" data-key=\"", "" + i, "\" style=\"", a(x0 + pas * (i - 1) - 18, 46, 36, 36), "\">", cadre("tache", "gris", 36, objet(x.icone(), 36)), "</label>");
        }
        for (int i = 1; i <= n; i++) {
            Entree x = l.get(i - 1);
            StringBuilder bas = new StringBuilder();
            if (i == 1 && verifier) bas.append("<a class=\"bouton principal\" ").append(action("page-vue")).append(">").append(e(m.mots().get("page-vue"))).append("</a>");
            if (i < n) bas.append("<label class=\"bouton\" for=\"e").append(i + 1).append("\">").append(e(m.mots().get("suivant"))).append("</label>");
            else bas.append("<a class=\"bouton principal\" ").append(action("depart")).append(">").append(e(m.mots().get("fin"))).append("</a>");
            f.html("<div class=\"panneau volet v", "" + i, "\" style=\"", a(40, 92, 432, 163), "\"><div class=\"bandeau bleu\">", i + ". " + e(x.titre()), "</div><div class=\"scene\">", "<img style=\"width: 400px; height: 260px; position: absolute; left: 0; top: 34px; image-rendering: auto;\" src=\"scene-" + x.scene() + ".png\" alt=\"\">",
                    "</div><div class=\"suite\"><p>", riche(x.texte()), "</p><div class=\"bas\">", bas.toString(), "</div></div></div>");
        }
        return f.page(true, menus);
    }

    /** Deux colonnes de trois regles, puis l'accord. Sans onglet « Menus » : a la premiere connexion, cette page vient avant tout. */
    public static String regles(Menu m) {
        Fenetre f = new Fenetre(m.titre(), "").css("""
                .regle { display: flex; gap: 14px; align-items: flex-start; }
                .regle div { flex: 1; padding-top: 4px; }
                .regle b { display: block; margin-bottom: 2px; }
                .coche { display: flex; align-items: center; gap: 12px; cursor: pointer; }
                .coche i { position: relative; width: 32px; height: 32px; background: #14141A; border: 2px solid #000000; box-shadow: inset 2px 2px 0 #373737, inset -2px -2px 0 #8B8B8B; }
                .coche i img { display: none; position: absolute; left: 4px; top: 4px; width: 20px; height: 20px; }
                .coche:hover { color: #7BF0A8; }
                .oui { display: none; }
                .eteint { color: #8B8B8B; cursor: default; }
                .eteint:hover { background: #6E6E6E; }
                #lu:checked ~ .accord .coche i img, #lu:checked ~ .accord .oui { display: flex; }
                #lu:checked ~ .accord .non { display: none; }
                .accord { display: flex; align-items: center; justify-content: space-between; }
                """).avant("<input type=\"checkbox\" id=\"lu\">\n");
        int i = 0;
        f.trait(61, 50, 277, 50, false);
        for (int c = 0; c < 2; c++) f.trait(61 + 216 * c, 50, 61 + 216 * c, 70 + 50 * ((m.entrees().size() - c - 1) / 2), false);
        for (Entree x : m.entrees()) {
            f.html("<div class=\"regle\" style=\"", a(48 + 216 * (i % 2), 57 + 50 * (i / 2), 206, 44), "\">", cadre("tache", "gris", 26, objet(x.icone(), 26)), "<div><b>", e(x.titre()), "</b><span class=\"doux\">", e(x.texte()), "</span></div></div>");
            i++;
        }
        String accepter = e(m.mots().get("accepter"));
        return f.html("<div class=\"accord\" style=\"", a(48, 226, 416, 24), "\"><label class=\"coche\" for=\"lu\"><i>", image("", "coche"), "</i>", e(m.mots().get("coche")),
                "</label><span class=\"bouton eteint non\">", accepter, "</span><a class=\"bouton principal oui\" ", action("accepter"), ">", accepter, "</a></div>").page(false, "");
    }

    // ------------------------------------------------------------------------------------------ generateur
    private static final String LIGNES = """
            .l { display: flex; align-items: center; gap: 12px; height: 38px; margin: 0 14px; border-bottom: 2px solid #3C3C48; }
            .l img { flex: none; width: 32px; height: 32px; }
            .l b { flex: 1; }
            .lueur { image-rendering: pixelated; }
            .pied { position: absolute; left: 14px; right: 14px; bottom: 12px; }
            .paire { display: flex; justify-content: space-between; height: 22px; }
            .pied .bouton { margin-top: 8px; }
            """;

    static String generateur(Generateur g, int niveau, Map<Material, Minerai> minerais, Map<String, String> mots, String menus) {
        Generateur.Niveau ici = g.niveau(niveau), suivant = g.niveau(niveau + 1);
        int n = g.niveaux().size();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 64 + i * 385 / Math.max(1, n - 1);
        Fenetre f = new Fenetre(mots.get("page"), e(Textes.remplir(mots.get("page-niveau"), "niveau", niveau, "dernier", n))).css(LIGNES);
        if (suivant != null) f.trait(x[niveau], 64, x[niveau], 92, false);
        f.trait(x[niveau - 1], 64, x[niveau - 1], 86, true).trait(134, 86, x[niveau - 1], 86, true).trait(134, 86, 134, 92, true);
        f.chaine(x, 64, niveau, i -> "wiki:niveau-" + i);
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        minerais.forEach((m, o) -> {
            int t = ici.taux(m), s = suivant == null ? 0 : suivant.taux(m);
            if (t > 0) a.append("<div class=\"l\">").append(objet(m, 26)).append("<b>").append(e(o.nom())).append("</b>").append(t).append("</div>");
            if (s > t) b.append("<div class=\"l\">").append(objet(m, 26)).append("<b>").append(e(o.nom())).append(t == 0 ? " <span class=\"or\">" + e(mots.get("page-nouveau")) + "</span>" : "").append("</b>")
                    .append(t == 0 ? "" : "<span class=\"doux\">" + t + " →</span>").append("<span class=\"vert\">").append(s).append("</span></div>");
        });
        long hausses = suivant == null ? 0 : minerais.keySet().stream().filter(m -> suivant.taux(m) > ici.taux(m)).count();
        f.css(".serre .l { height: " + Math.min(38, 282 / Math.max(1, minerais.size())) + "px; } .hausses .l { height: " + Math.min(34, 168 / Math.max(1, hausses)) + "px; }\n");
        f.panneau(40, 92, 188, 163, "dore", e(mots.get("page-maintenant")), "<div class=\"serre\">" + a + "</div>");
        if (suivant == null) return f.panneau(240, 92, 233, 163, "bleu", e(mots.get("maximum")), "<p style=\"padding: 14px;\">" + e(mots.get("page-dernier")) + "</p>").page(true, menus);
        return f.panneau(240, 92, 233, 163, "bleu", e(Textes.remplir(mots.get("page-ensuite"), "niveau", niveau + 1)), "<div class=\"hausses\">" + b + "</div><div class=\"pied\"><div class=\"paire\"><span>"
                + e(mots.get("page-prix")) + "</span><span class=\"or\">" + e(Textes.argent(ici.prixSuivant())) + "</span></div><div class=\"paire doux\"><span>" + e(mots.get("page-argent")) + "</span><span>" + v("argent")
                + "</span></div><a class=\"bouton " + v("etat") + "\" " + action("ameliorer:" + niveau) + ">" + v("bouton") + "</a></div>").page(true, menus);
    }

    // ------------------------------------------------------------------------------------------ palier
    static String palier(Reglages r, Palier ici, String menus) {
        Map<String, String> mots = r.palier();
        Palier suivant = r.paliers().palier(ici.numero() + 1);
        int n = r.paliers().paliers().size();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 58 + i * 396 / Math.max(1, n - 1);
        Fenetre f = new Fenetre(mots.get("titre"), v("niveau")).css(LIGNES + """
                .k { display: flex; align-items: center; gap: 14px; height: 62px; padding: 0 14px; }
                .k div { flex: 1; }
                .k span { display: block; }
                .manque .vert-si, .ok .gris-si { display: none; }
                .jauge { height: 14px; margin: 4px 14px 0; background: #14141A; border: 2px solid #000000; }
                .jauge i { display: block; height: 100%; background: #1F9E5A; box-shadow: inset 0 2px 0 #7BF0A8; }
                .liens { display: flex; justify-content: space-between; }
                """);
        StringBuilder crans = new StringBuilder();
        for (int i = 0; i <= 20; i++) crans.append(".p").append(i).append(" { width: ").append(5 * i).append("%; } ");
        f.css(crans + "\n");
        if (suivant != null) f.trait(x[ici.numero()], 64, x[ici.numero()], 86, false).trait(134, 86, 356, 86, false).trait(134, 86, 134, 92, false).trait(356, 86, 356, 92, false)
                .trait(Math.min(134, x[ici.numero()]), 86, Math.max(356, x[ici.numero()]), 86, false);
        f.chaine(x, 64, ici.numero(), i -> "wiki:" + Wiki.cle(r.paliers().palier(i).nom()));
        String liens = "<a class=\"lien\" " + action("wiki:valeurs") + ">" + e(mots.get("valeurs")) + "</a><a class=\"lien\" " + action("classement") + ">" + e(mots.get("classement")) + " →</a>";
        if (suivant == null) {
            return f.panneau(140, 110, 232, 120, "dore", e(Textes.remplir(mots.get("dernier"), "palier", ici.numero(), "nom", ici.nom())),
                    "<p style=\"padding: 14px;\">" + e(mots.get("dernier-texte")) + "</p><div class=\"pied liens\">" + liens + "</div>").page(true, menus);
        }
        StringBuilder c = new StringBuilder();
        condition(c, "generateur", Material.LAVA_BUCKET, Textes.remplir(mots.get("condition-generateur"), "niveau", suivant.generateur()), "ameliorations");
        condition(c, "niveau", Material.GRASS_BLOCK, Textes.remplir(mots.get("condition-niveau"), "niveau", suivant.niveau()), "wiki:valeurs");
        c.append("<div class=\"jauge\"><i class=\"").append(v("avance")).append("\"></i></div>");
        if (suivant.prix() > 0) condition(c, "prix", Material.GOLD_INGOT, Textes.remplir(mots.get("condition-prix"), "prix", Textes.argent(suivant.prix())), "");
        f.panneau(40, 92, 216, 163, "dore", e(Textes.remplir(mots.get("pour"), "palier", suivant.numero(), "nom", suivant.nom())), c + "<div class=\"pied liens\">" + liens + "</div>");
        StringBuilder g = new StringBuilder();
        for (Gain x1 : gains(mots, ici, suivant)) {
            g.append("<div class=\"k\">").append(cadre("but", "vert", 26, objet(x1.icone(), 26))).append("<div>").append(e(x1.titre())).append("<span class=\"doux\">").append(e(x1.avant())).append("</span></div></div>");
        }
        return f.panneau(264, 92, 209, 163, "bleu", e(mots.get("gains")), g + "<div class=\"pied\"><a class=\"bouton " + v("etat") + "\" " + action("passer:" + ici.numero()) + ">"
                + e(Textes.remplir(mots.get("passer"), "palier", suivant.numero())) + "</a></div>").page(true, menus);
    }

    private static void condition(StringBuilder s, String cle, Material icone, String titre, String faire) {
        String dedans = "<span class=\"vert-si\">" + cadre("tache", "vert", 26, objet(icone, 26)) + "</span><span class=\"gris-si\">" + cadre("tache", "gris", 26, objet(icone, 26)) + "</span><div>" + e(titre)
                + "<span class=\"etat\">" + v("t_" + cle) + "</span></div>";
        s.append(faire.isEmpty() ? "<div class=\"k " + v("c_" + cle) + "\">" + dedans + "</div>" : "<a class=\"k " + v("c_" + cle) + "\" " + action(faire) + ">" + dedans + "</a>");
    }

    /** Ce qu'un palier ajoute au precedent. */
    record Gain(Material icone, String titre, String avant) { }

    static List<Gain> gains(Map<String, String> mots, Palier ici, Palier suivant) {
        List<Gain> r = new ArrayList<>();
        if (suivant.rayon() > ici.rayon()) r.add(new Gain(Material.GRASS_BLOCK, Textes.remplir(mots.get("gain-taille"), "cote", suivant.cote()), Textes.remplir(mots.get("avant-taille"), "cote", ici.cote())));
        if (suivant.membres() > ici.membres()) r.add(new Gain(Material.PLAYER_HEAD, Textes.remplir(mots.get("gain-membres"), "membres", suivant.membres()), Textes.remplir(mots.get("avant-membres"), "membres", ici.membres())));
        int g = ReglagesPaliers.generateurMax(suivant.numero());
        if (g <= ReglagesPaliers.GENERATEURS) r.add(new Gain(Material.LAVA_BUCKET, Textes.remplir(mots.get("gain-generateur"), "niveau", g), mots.get("avant-generateur")));
        return r;
    }

    // ------------------------------------------------------------------------------------------ classement
    private static final String RANGS = """
            .r { display: flex; align-items: center; gap: 8px; height: 36px; padding: 0 14px 0 10px; border-bottom: 2px solid #3C3C48; }
            .r i { flex: none; width: 26px; text-align: right; color: #A8A8A8; }
            .r b { flex: 1; min-width: 0; white-space: nowrap; }
            .r span { white-space: nowrap; }
            .r em { flex: none; min-width: 54px; text-align: right; font-style: normal; color: #7BF0A8; }
            .r:nth-child(-n+3) i { color: #FFD45A; }
            .r.moi { background: #3A3320; }
            .r.moi b { color: #FFD45A; }
            .r.vide * { opacity: .4; }
            """;

    static String classement(Map<String, String> mots, String menus) {
        Fenetre f = new Fenetre(mots.get("titre"), v("mon_ile")).css(RANGS);
        for (int c = 0; c < 2; c++) {
            String s = c == 0 ? "n" : "s";
            StringBuilder l = new StringBuilder("<div>");
            for (int i = 1; i <= 10; i++) {
                l.append("<div class=\"r ").append(v(s + i)).append("\"><i>").append(i).append("</i><b>").append(v(s + i + "_nom")).append("</b><span class=\"doux\">").append(v(s + i + "_palier")).append("</span><em>")
                        .append(v(s + i + "_valeur")).append("</em></div>");
            }
            f.panneau(c == 0 ? 40 : 262, 48, 211, 207, c == 0 ? "bleu" : "dore", e(mots.get(c == 0 ? "niveau" : "semaine")), l + "</div>");
        }
        return f.page(true, menus);
    }

    /** Un mur du spawn, 4 x 4 cartes : memes rangs, ecrits en dur. La page est reecrite quand le classement change, et MC GUI la recharge. */
    public static String mur(Map<String, String> mots, boolean semaine, List<Rang> rangs) {
        StringBuilder s = new StringBuilder(entete(mots.get(semaine ? "mur-semaine" : "mur-niveau"), RANGS + """
                body { background: #262630; border: 4px solid #000000; box-shadow: inset 2px 2px 0 #5C5C6A, inset -2px -2px 0 #14141A; }
                .haut { height: 84px; padding: 12px 18px; border-bottom: 4px solid #000000; }
                .haut h1 { white-space: nowrap; }
                .r { height: 41px; padding: 0 18px; }
                """)).append("<div class=\"haut ").append(semaine ? "dore" : "bleu").append("\"><h1>").append(e(mots.get(semaine ? "mur-semaine" : "mur-niveau"))).append("</h1><p>")
                .append(e(mots.get(semaine ? "semaine" : "niveau"))).append("</p></div>\n<div>");
        if (rangs.isEmpty()) s.append("<p style=\"padding: 18px;\">").append(e(mots.get("vide"))).append("</p>");
        for (int i = 0; i < Math.min(10, rangs.size()); i++) {
            var r = rangs.get(i);
            s.append("<div class=\"r\"><i>").append(i + 1).append("</i><b>").append(e(r.chef())).append("</b><span class=\"doux\">").append(e(Textes.remplir(mots.get("palier"), "palier", r.palier()))).append("</span><em>")
                    .append(semaine ? "+" : "").append(r.valeur()).append("</em></div>");
        }
        return s.append("</div>\n</body>\n</html>\n").toString();
    }
}
