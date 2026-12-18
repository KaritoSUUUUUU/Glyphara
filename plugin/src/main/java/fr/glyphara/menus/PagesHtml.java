package fr.glyphara.menus;

import java.util.List;

/** Dessine les menus en pages HTML pour MC GUI. Vue de 1024 x 576 ; couleurs et images viennent de design/interface/charte.py. */
public final class PagesHtml {
    private PagesHtml() { }

    private static String e(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                // MC GUI remplace {..} et %..% par les valeurs du joueur : nos textes n'en contiennent pas
                .replace("{", "&#123;").replace(" :", "\u00a0:").replace(" !", "\u00a0!").replace(" ?", "\u00a0?");
    }

    /** `commande` devient une plaque. */
    private static String riche(String t) {
        String[] m = e(t).split("`", -1);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < m.length; i++) s.append(i % 2 == 0 ? m[i] : "<code>" + m[i] + "</code>");
        return s.toString();
    }

    private static String tete(String titre, String style) {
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

    private static String action(String nom) {
        return "data-event=\"glyphara\" data-faire=\"" + nom + "\"";
    }

    private static String image(String classe, String fichier) {
        return "<img class=\"" + classe + "\" src=\"" + fichier + ".png\" alt=\"\">";
    }

    public static String accueil(Menu m) {
        List<Entree> l = m.entrees().stream().filter(x -> x.visible("page")).toList();
        int h = 168 + 76 * l.size();
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 212px; top: %dpx; width: 600px; height: %dpx; padding: 24px 32px; }
                header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
                .choix { position: relative; display: flex; align-items: center; gap: 16px; height: 64px; margin-top: 12px; padding: 0 12px; cursor: pointer;
                  background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .choix:hover { background: #EDE7D8; border-color: var(--jade); }
                .choix div { flex: 1; }
                .choix .doux { display: block; }
                """.formatted((576 - h) / 2, h)));
        s.append("  <div class=\"stele\">\n    <header><span class=\"niche\">").append(image("", "g-glyphara-jade")).append("</span><div><h1>").append(e(m.titre()))
                .append("</h1><p class=\"doux\">").append(e(m.sousTitre())).append("</p></div></header>\n");
        for (Entree x : l) {
            s.append("    <a class=\"choix\" ").append(action(x.action())).append("><span class=\"niche\">").append(image("", "g-" + x.glyphe() + "-jade"))
                    .append("</span><div>").append(e(x.titre())).append("<span class=\"doux\">").append(e(x.texte())).append("</span></div></a>\n");
        }
        return s.append("    ").append(image("mousse-b", "mousse-bas")).append("\n  </div>\n</body>\n</html>\n").toString();
    }

    /** @param verifier montre « Je vois bien cette page » sur la premiere etape */
    public static String tutoriel(Menu m, boolean verifier) {
        List<Entree> l = m.entrees();
        int n = l.size();
        StringBuilder style = new StringBuilder("""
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
                .etape .jade { display: none; }
                .volet { display: none; position: absolute; left: 332px; top: 26px; width: 556px; height: 446px; flex-direction: column; }
                .scene { position: relative; height: 270px; background: #B9CFC9; box-shadow: inset 4px 4px 0 var(--taille), inset -4px -4px 0 var(--calcaire-clair); }
                .scene img { position: absolute; left: 74px; top: 7px; width: 400px; height: 260px; image-rendering: auto; }
                .volet h2 { margin-top: 16px; }
                .volet p { margin-top: 6px; }
                .bas { margin-top: auto; display: flex; gap: 12px; justify-content: flex-end; }
                """);
        for (int i = 1; i <= n; i++) {
            style.append("#e%1$d:checked ~ .stele .v%1$d { display: flex; } #e%1$d:checked ~ .stele .n%1$d .jade { display: block; } #e%1$d:checked ~ .stele .n%1$d .eteint { display: none; } #e%1$d:checked ~ .stele .n%1$d { color: #0F6A4B; }\n".formatted(i));
        }
        StringBuilder s = new StringBuilder(tete(m.titre(), style.toString()));
        for (int i = 1; i <= n; i++) s.append("  <input type=\"radio\" name=\"etape\" id=\"e").append(i).append(i == 1 ? "\" checked>\n" : "\">\n");
        s.append("  <div class=\"stele\">\n    <nav>\n      <h1>").append(e(m.titre())).append("</h1>\n      <p class=\"doux\">").append(e(m.sousTitre())).append("</p>\n");
        for (int i = 1; i <= n; i++) {
            Entree x = l.get(i - 1);
            s.append("      <label class=\"etape n").append(i).append("\" for=\"e").append(i).append("\" data-key=\"").append(i).append("\"><span class=\"niche\">")
                    .append(image("eteint", "g-" + x.glyphe() + "-craie")).append(image("jade", "g-" + x.glyphe() + "-jade")).append("</span><span>")
                    .append(e(x.court())).append("</span></label>\n");
        }
        s.append("    </nav>\n");
        for (int i = 1; i <= n; i++) {
            Entree x = l.get(i - 1);
            s.append("    <section class=\"volet v").append(i).append("\">\n      <div class=\"scene\">").append(image("", "scene-" + x.scene())).append("</div>\n      <h2>")
                    .append(e(x.titre())).append("</h2>\n      <p>").append(riche(x.texte())).append("</p>\n      <div class=\"bas\">");
            if (i == 1 && verifier) s.append("<a class=\"bouton principal\" ").append(action("page-vue")).append(">").append(e(m.mots().get("page-vue"))).append("</a>");
            if (i < n) s.append("<label class=\"bouton\" for=\"e").append(i + 1).append("\">").append(e(m.mots().get("suivant"))).append("</label>");
            else s.append("<a class=\"bouton principal\" ").append(action("depart")).append(">").append(e(m.mots().get("fin"))).append("</a>");
            s.append("</div>\n    </section>\n");
        }
        return s.append("    ").append(image("mousse-h", "mousse-haut")).append(image("mousse-b", "mousse-bas")).append("\n  </div>\n</body>\n</html>\n").toString();
    }

    public static String regles(Menu m) {
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 152px; top: 22px; width: 720px; height: 532px; padding: 24px 36px 22px; }
                header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
                .regle { display: flex; gap: 16px; align-items: center; height: 60px; }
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
