package fr.glyphara.menus;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import fr.glyphara.noyau.Reglages;
import fr.glyphara.wiki.Wiki;

/** Dessine les menus en pages HTML pour MC GUI. Vue de 1024 x 576 ; couleurs et images viennent de design/interface/charte.py. */
public final class PagesHtml {
    private PagesHtml() { }

    /** Fin du nom d'une page ouverte depuis /menus : la meme, dont « Retour » ramene a /menus. Une fiche du wiki ne peut pas avoir ce nom. */
    static final String DEPUIS_MENUS = "_menus";

    /** Toutes nos pages, par nom. Le bouton du haut s'ajoute ici et nulle part ailleurs : aucune page ne peut l'oublier. */
    public static Map<String, String> toutes(Reglages r, Wiki w) {
        Map<String, String> pages = new TreeMap<>(PagesWiki.toutes(w));
        pages.put(Menu.ACCUEIL, accueil(r.accueil()));
        pages.put(etape(1) + "-verifier", tutoriel(r.tutoriel(), 1, true));
        for (int i = 1; i <= r.tutoriel().entrees().size(); i++) pages.put(etape(i), tutoriel(r.tutoriel(), i, false));
        pages.put(Menu.REGLES, regles(r.regles()));
        Map<String, String> retours = retours(r, w);
        retours.keySet().stream().filter(n -> n.endsWith(DEPUIS_MENUS)).forEach(n -> pages.put(n, pages.get(n.substring(0, n.length() - DEPUIS_MENUS.length()))));
        pages.replaceAll((nom, page) -> page.replace("</body>", sortie(r.accueil().mots(), retours.get(nom)) + "</body>"));
        return pages;
    }

    /** Ou mene le bouton du haut de chaque page : une action de menu, un niveau plus haut, ou rien pour fermer. */
    public static Map<String, String> retours(Reglages r, Wiki w) {
        Map<String, String> m = new TreeMap<>();
        m.put(Menu.ACCUEIL, "");
        for (String racine : List.of(Menu.REGLES, etape(1), etape(1) + "-verifier", PagesWiki.nom(""))) {
            m.put(racine, "");
            m.put(racine + DEPUIS_MENUS, "menus");
        }
        for (int i = 2; i <= r.tutoriel().entrees().size(); i++) m.put(etape(i), "tutoriel:" + (i - 1));
        for (Wiki.Categorie c : w.categories()) {
            m.put(PagesWiki.nom(c.cle()), "wiki:");
            c.fiches().forEach(f -> m.put(PagesWiki.nom(f.cle()), "wiki:" + c.cle()));
        }
        return m;
    }

    /** Nom de page d'une etape du tutoriel, a partir de 1. */
    public static String etape(int i) {
        return i == 1 ? Menu.TUTORIEL : Menu.TUTORIEL + "-" + i;
    }

    /**
     * Un lien laisse la page en place, et la souris sur « Suivant » : ouvrir une autre page la ramene au centre. La premiere etape passe par le plugin,
     * qui sait si le joueur vient de /menus.
     */
    private static String versEtape(int i) {
        return i == 1 ? action("tutoriel:1") : "href=\"" + etape(i) + "\"";
    }

    /**
     * Echap ne previent pas le serveur : le bouton, sa touche et le rappel sont les seules sorties que le joueur peut deviner. PagesMcgui sait ou mene le bouton.
     * MC GUI recoit des actions, pas des lettres : « q » est l'action jeter, donc A sur un clavier AZERTY. PagesMcgui.touches s'occupe de l'autre Q.
     */
    private static String sortie(Map<String, String> mots, String vers) {
        boolean ferme = vers.isEmpty();
        int etape = vers.startsWith("tutoriel:") ? Integer.parseInt(vers.substring("tutoriel:".length())) : 1;
        return "  <a class=\"quitter" + (ferme ? " ferme" : "") + "\" " + (etape > 1 ? versEtape(etape) : "data-event=\"glyphara\" data-retour=\"1\"") + " data-key=\"q\">" + e(mots.get(ferme ? "fermer" : "retour"))
                + "<span class=\"touche\">Q</span></a>\n  <p class=\"rappel\">"
                + riche(mots.get("rappel")).replace("<code>", "<span class=\"touche\">").replace("</code>", "</span>") + "</p>\n";
    }

    static String e(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                // MC GUI remplace {..} et %..% par les valeurs du joueur : nos textes n'en contiennent pas
                .replace("{", "&#123;").replace(" :", "\u00a0:").replace(" !", "\u00a0!").replace(" ?", "\u00a0?").replace(" %", "\u00a0%");
    }

    /** `commande` devient une plaque. */
    static String riche(String t) {
        String[] m = e(t).split("`", -1);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < m.length; i++) s.append(i % 2 == 0 ? m[i] : "<code>" + m[i] + "</code>");
        return s.toString();
    }

    static String tete(String titre, String style) {
        return """
                <!doctype html>
                <html lang="fr">
                <head>
                <meta charset="utf-8">
                <title>%s</title>
                <!-- Ecrit par le plugin Glyphara a partir de plugins/Glyphara/textes : toute modification ici sera perdue. -->
                <meta name="ui:overlay" content="rgba(20, 22, 18, 0.45)">
                <meta name="ui:open-sound" content="block.stone.place 0.7 0.7">
                <link rel="stylesheet" href="style.css">
                <style>
                %s</style>
                </head>
                <body>
                """.formatted(e(titre), style);
    }

    static String action(String nom) {
        return "data-event=\"glyphara\" data-faire=\"" + nom + "\"";
    }

    static String image(String classe, String fichier) {
        return "<img class=\"" + classe + "\" src=\"" + fichier + ".png\" alt=\"\">";
    }

    static final String ENTETE = "header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }\n";

    static String entete(String glyphe, String titre, String sousTitre) {
        return "    <header><span class=\"niche\">" + image("", "g-" + glyphe + "-jade") + "</span><div><h1>" + e(titre) + "</h1><p class=\"doux\">" + e(sousTitre) + "</p></div></header>\n";
    }

    static String fin(StringBuilder s) {
        return s.append("    ").append(image("mousse-b", "mousse-bas")).append("\n  </div>\n</body>\n</html>\n").toString();
    }

    /** Deux colonnes, 8 entrees au plus. */
    public static String accueil(Menu m) {
        List<Entree> l = m.entrees().stream().filter(x -> x.visible("page")).toList();
        int h = 144 + 80 * ((l.size() + 1) / 2);
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 52px; top: %dpx; width: 920px; height: %dpx; padding: 24px 28px; }
                %s.grille { display: flex; flex-wrap: wrap; gap: 12px; margin-top: 14px; }
                .choix { display: flex; align-items: center; gap: 16px; width: 422px; height: 68px; padding: 0 12px; cursor: pointer;
                  background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .choix:hover { background: #EDE7D8; border-color: var(--jade); }
                .choix div { flex: 1; }
                .choix .doux { display: block; }
                """.formatted((576 - h) / 2, h, ENTETE)));
        s.append("  <div class=\"stele\">\n").append(entete("glyphara", m.titre(), m.sousTitre())).append("    <div class=\"grille\">\n");
        for (Entree x : l) {
            s.append("      <a class=\"choix\" ").append(action(x.action())).append("><span class=\"niche\">").append(image("", "g-" + x.glyphe() + "-jade"))
                    .append("</span><div>").append(e(x.titre())).append("<span class=\"doux\">").append(e(x.texte())).append("</span></div></a>\n");
        }
        return fin(s.append("    </div>\n"));
    }

    /**
     * @param i        l'etape montree, a partir de 1
     * @param verifier ajoute « Je vois bien cette page »
     */
    public static String tutoriel(Menu m, int i, boolean verifier) {
        List<Entree> l = m.entrees();
        int n = l.size();
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; display: flex; }
                nav { width: 296px; flex: none; padding: 26px 0 0 28px; }
                nav h1 { margin-left: 4px; }
                nav p { margin: 2px 0 14px 4px; }
                .etape { position: relative; display: flex; align-items: center; gap: 12px; height: 46px; padding-left: 4px; cursor: pointer; }
                .etape .niche { width: 36px; height: 36px; }
                .etape .niche img { width: 18px; height: 18px; }
                .etape::before { content: ""; position: absolute; left: 20px; top: 41px; width: 4px; height: 10px; background: var(--taille); }
                .etape:last-child::before { display: none; }
                .etape:hover { color: var(--jade); }
                .ici { color: #0F6A4B; }
                .volet { display: flex; position: absolute; left: 332px; top: 26px; width: 556px; height: 446px; flex-direction: column; }
                .scene { position: relative; height: 270px; background: #B9CFC9; box-shadow: inset 4px 4px 0 var(--taille), inset -4px -4px 0 var(--calcaire-clair); }
                .scene img { position: absolute; left: 74px; top: 7px; width: 400px; height: 260px; image-rendering: auto; }
                .volet h2 { margin-top: 16px; }
                .volet p { margin-top: 6px; }
                .bas { margin-top: auto; display: flex; gap: 12px; justify-content: flex-end; }
                """));
        s.append("  <div class=\"stele\">\n    <nav>\n      <h1>").append(e(m.titre())).append("</h1>\n      <p class=\"doux\">").append(e(m.sousTitre())).append("</p>\n");
        for (int k = 1; k <= n; k++) {
            Entree x = l.get(k - 1);
            s.append("      <a class=\"etape").append(k == i ? " ici" : "").append("\" data-key=\"").append(k).append("\" ").append(versEtape(k)).append("><span class=\"niche\">")
                    .append(image("", "g-" + x.glyphe() + (k == i ? "-jade" : "-craie"))).append("</span><span>").append(e(x.court())).append("</span></a>\n");
        }
        Entree x = l.get(i - 1);
        s.append("    </nav>\n    <section class=\"volet\">\n      <div class=\"scene\">").append(image("", "scene-" + x.scene())).append("</div>\n      <h2>")
                .append(e(x.titre())).append("</h2>\n      <p>").append(riche(x.texte())).append("</p>\n      <div class=\"bas\">");
        if (verifier) s.append("<a class=\"bouton principal\" ").append(action("page-vue")).append(">").append(e(m.mots().get("page-vue"))).append("</a>");
        if (i < n) s.append("<a class=\"bouton\" ").append(versEtape(i + 1)).append(">").append(e(m.mots().get("suivant"))).append("</a>");
        else s.append("<a class=\"bouton principal\" ").append(action("depart")).append(">").append(e(m.mots().get("fin"))).append("</a>");
        return s.append("</div>\n    </section>\n    ").append(image("mousse-h", "mousse-haut")).append(image("mousse-b", "mousse-bas")).append("\n  </div>\n</body>\n</html>\n").toString();
    }

    public static String regles(Menu m) {
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 152px; top: 34px; width: 720px; height: 508px; padding: 22px 36px 22px; }
                header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
                .regle { display: flex; gap: 16px; align-items: center; height: 56px; }
                .regle .niche { font-style: normal; color: var(--jade-vif); width: 36px; height: 36px; }
                .regle b { display: block; font-weight: 400; }
                .regle span { color: var(--encre-douce); }
                .liste { margin-top: 8px; }
                .accord { position: absolute; left: 36px; right: 36px; bottom: 24px; display: flex; align-items: center; justify-content: space-between; }
                .coche { display: flex; align-items: center; gap: 12px; cursor: pointer; height: 44px; }
                .coche i { width: 28px; height: 28px; display: grid; place-items: center; background: var(--basalte); box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
                .coche i img { display: none; width: 18px; height: 18px; }
                .coche:hover { color: #0F6A4B; }
                .oui { display: none; }
                #lu:checked ~ .stele .coche i img, #lu:checked ~ .stele .oui { display: flex; }
                #lu:checked ~ .stele .non { display: none; }
                """));
        s.append("  <input type=\"checkbox\" id=\"lu\">\n  <div class=\"stele\">\n    <header><span class=\"niche\">").append(image("", "g-regle-jade"))
                .append("</span><div><h1>").append(e(m.titre())).append("</h1></div></header>\n    <div class=\"liste\">\n");
        int i = 0;
        for (Entree x : m.entrees()) {
            s.append("      <div class=\"regle\"><i class=\"niche\">").append(++i).append("</i><div><b>").append(e(x.titre())).append("</b><span>").append(e(x.texte())).append("</span></div></div>\n");
        }
        String accepter = e(m.mots().get("accepter"));
        return s.append("    </div>\n    <div class=\"accord\"><label class=\"coche\" for=\"lu\"><i>").append(image("", "g-valide-jade")).append("</i>").append(e(m.mots().get("coche")))
                .append("</label><span class=\"bouton eteint non\">").append(accepter).append("</span><a class=\"bouton principal oui\" ").append(action("accepter")).append(">").append(accepter)
                .append("</a></div>\n    ").append(image("mousse-b", "mousse-bas")).append("\n  </div>\n</body>\n</html>\n").toString();
    }
}
