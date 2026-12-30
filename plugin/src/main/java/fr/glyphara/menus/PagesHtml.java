package fr.glyphara.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.bukkit.Material;

import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesPaliers.Manque;
import fr.glyphara.paliers.ReglagesPaliers.Palier;
import fr.glyphara.wiki.Wiki;

/** Dessine les menus en pages HTML pour MC GUI. Vue de 1024 x 576 ; couleurs et images viennent de design/interface/charte.py. */
public final class PagesHtml {
    private PagesHtml() { }

    /** Fin du nom d'une page ouverte depuis /menus : la meme, dont « Retour » ramene a /menus. Une fiche du wiki ne peut pas avoir ce nom. */
    static final String DEPUIS_MENUS = "_menus";
    /** Pareil pour une page ouverte depuis celle du palier. */
    static final String DEPUIS_PALIER = "_palier";
    /** Et pour une page ouverte depuis /aide. */
    static final String DEPUIS_AIDE = "_aide";
    /** Et pour la fiche d'un personnage ouverte depuis le journal. */
    static final String DEPUIS_JOURNAL = "_journal";
    /** Nom de la page d'un palier, suivi de son numero. */
    public static final String PALIER = "palier-", CLASSEMENT = "classement";
    static final int CRANS = 10;

    /** Toutes nos pages, par nom. Le bouton du haut s'ajoute ici et nulle part ailleurs : aucune page ne peut l'oublier. */
    public static Map<String, String> toutes(Reglages r, Wiki w) {
        Map<String, String> pages = new TreeMap<>(PagesWiki.toutes(w));
        pages.putAll(PagesBoutique.toutes(r.rayons(), r.boutique()));
        pages.put(Menu.ACCUEIL, accueil(r.accueil()));
        pages.put(etape(1) + "-verifier", tutoriel(r.tutoriel(), 1, true));
        for (int i = 1; i <= r.tutoriel().entrees().size(); i++) pages.put(etape(i), tutoriel(r.tutoriel(), i, false));
        pages.put(Menu.REGLES, regles(r.regles()));
        for (Palier p : r.paliers().paliers()) pages.put(PALIER + p.numero(), palier(r, p));
        pages.put(CLASSEMENT, classement(r));
        pages.put(MenuAide.PAGE, MenuAide.page(r.aide()));
        pages.putAll(PagesHistoire.journaux(r.histoire()));
        Map<String, String> retours = retours(r, w);
        for (String fin : List.of(DEPUIS_MENUS, DEPUIS_AIDE, DEPUIS_PALIER, DEPUIS_JOURNAL)) {
            retours.keySet().stream().filter(n -> n.endsWith(fin)).forEach(n -> pages.put(n, pages.get(n.substring(0, n.length() - fin.length()))));
        }
        pages.replaceAll((nom, page) -> page.replace("</body>", sortie(r.accueil().mots(), retours.get(nom)) + "</body>"));
        pages.putAll(PagesHistoire.dialogues(r.histoire()));        // un bandeau a sa propre sortie, « Plus tard »
        return pages;
    }

    /** Ou mene le bouton du haut de chaque page : une action de menu, un niveau plus haut, ou rien pour fermer. */
    public static Map<String, String> retours(Reglages r, Wiki w) {
        Map<String, String> m = new TreeMap<>();
        m.put(Menu.ACCUEIL, "");
        m.put(MenuAide.PAGE, "");
        List<String> racines = new ArrayList<>(List.of(Menu.REGLES, etape(1), etape(1) + "-verifier", PagesWiki.nom(""), PagesBoutique.nom(""), CLASSEMENT));
        r.paliers().paliers().forEach(p -> racines.add(PALIER + p.numero()));
        racines.addAll(PagesHistoire.journaux(r.histoire()).keySet());
        for (String racine : racines) {
            m.put(racine, "");
            m.put(racine + DEPUIS_MENUS, "menus");
            m.put(racine + DEPUIS_AIDE, "aide");
        }
        m.put(PagesWiki.nom("valeurs") + DEPUIS_AIDE, "aide");
        for (int i = 2; i <= r.tutoriel().entrees().size(); i++) m.put(etape(i), "tutoriel:" + (i - 1));
        for (Wiki.Categorie c : w.categories()) {
            m.put(PagesWiki.nom(c.cle()), "wiki:");
            c.fiches().forEach(f -> m.put(PagesWiki.nom(f.cle()), "wiki:" + c.cle()));
        }
        for (var x : r.rayons().rayons()) {
            m.put(PagesBoutique.nom(x.cle()), "boutique:");
            x.articles().forEach(a -> m.put(PagesBoutique.nom(a.cle()), "boutique:"));
        }
        PagesHistoire.connaissables(r.histoire()).forEach(p -> m.put(PagesWiki.nom(PagesHistoire.fiche(p)) + DEPUIS_JOURNAL, "journal"));
        PagesHistoire.dialogues(r.histoire()).keySet().forEach(nom -> m.put(nom, ""));
        // ce que la page du palier ouvre
        for (String page : List.of(CLASSEMENT, PagesWiki.nom("valeurs"))) m.put(page + DEPUIS_PALIER, "palier");
        r.paliers().paliers().forEach(p -> m.put(PagesWiki.nom(Wiki.cle(p.nom())) + DEPUIS_PALIER, "palier"));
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
        // MC GUI remplace {..} et %..% par les valeurs du joueur : nos textes n'en contiennent pas
        return insecable(t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("{", "&#123;"));
    }

    /** Pas de retour a la ligne avant « : », ni au milieu de 20 000 ou de 51 × 51. */
    static String insecable(String t) {
        return t.replaceAll(" ([:!?%])", "\u00a0$1").replaceAll("(?<=\\d) (?=\\d{3}(?!\\d))", "\u00a0").replaceAll("(?<=\\d) × (?=\\d)", "\u00a0×\u00a0");
    }

    /** Une valeur du joueur, donnee par Valeurs a l'ouverture de la page. MC GUI la remplace dans un texte ou une classe, pas dans un style. */
    static String v(String cle) {
        return "%glyphara_" + cle + "%";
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

    /** Deux colonnes, 8 entrees au plus, et le changement d'affichage en haut. */
    public static String accueil(Menu m) {
        // changer d'affichage n'est pas une destination : un bouton de l'en-tete, pas une neuvieme carte
        List<Entree> l = m.entrees().stream().filter(x -> x.visible("page") && !x.enTete()).toList();
        int h = 144 + 80 * ((l.size() + 1) / 2);
        StringBuilder s = new StringBuilder(tete(m.titre(), """
                .stele { left: 52px; top: %dpx; width: 920px; height: %dpx; padding: 24px 28px; }
                %s.grille { display: flex; flex-wrap: wrap; gap: 12px; margin-top: 14px; }
                .choix { display: flex; align-items: center; gap: 16px; width: 422px; height: 68px; padding: 0 12px; cursor: pointer;
                  background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .choix:hover { background: #EDE7D8; border-color: var(--jade); }
                .choix div { flex: 1; }
                .choix .doux { display: block; }
                header div { flex: 1; }
                .affichage img { width: 18px; height: 18px; }
                """.formatted((576 - h) / 2, h, ENTETE)));
        StringBuilder boutons = new StringBuilder();
        m.entrees().stream().filter(x -> x.visible("page") && x.enTete()).forEach(x -> boutons.append("<a class=\"bouton affichage\" ").append(action(x.action())).append(">")
                .append(image("", "g-" + x.glyphe() + "-craie")).append(e(x.titre())).append("</a>"));
        s.append("  <div class=\"stele\">\n").append(entete("glyphara", m.titre(), m.sousTitre()).replace("</header>", boutons + "</header>")).append("    <div class=\"grille\">\n");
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

    // ------------------------------------------------------------------------------------------ palier
    private static final String CARTE = "background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre);";

    /** Une page par palier : seuls les chiffres du joueur changent a l'ouverture, voir Valeurs.palier. */
    static String palier(Reglages r, Palier ici) {
        Map<String, String> mots = r.palier();
        Palier suivant = r.paliers().palier(ici.numero() + 1);
        StringBuilder s = new StringBuilder(tete(Textes.remplir(mots.get("titre"), "palier", ici.numero(), "nom", ici.nom()), """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 24px 28px; }
                %s.frise { display: flex; justify-content: space-between; position: relative; margin: 16px 0 14px; }
                .frise::before { content: ""; position: absolute; left: 20px; right: 20px; top: 20px; height: 4px; background: var(--taille); }
                .pas { position: relative; width: 48px; height: 44px; display: grid; place-items: center; cursor: pointer; background: var(--basalte); color: var(--calcaire-ombre);
                  box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
                .pas:hover { background: var(--basalte-clair); color: var(--craie); }
                .fait { color: var(--jade-vif); }
                .la, .la:hover { background: var(--jade); color: var(--craie); box-shadow: inset 2px 2px 0 var(--jade-vif), inset -2px -2px 0 #0E5A41; }
                .deux { display: flex; gap: 12px; }
                .bloc { width: 422px; height: 232px; padding: 14px 16px; %s }
                .bloc h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); margin-bottom: 12px; }
                .ligne { display: flex; align-items: center; gap: 14px; height: 48px; margin-bottom: 8px; }
                .ligne div { flex: 1; }
                .ligne .doux { display: block; }
                a.ligne { cursor: pointer; }
                a.ligne:hover { color: #0F6A4B; }
                .manque .doux { color: var(--rouille); }
                .manque .valide, .ok .attend { display: none; }
                .crans { display: flex; gap: 4px; margin-bottom: 14px; }
                .crans i { flex: 1; height: 14px; background: var(--calcaire-ombre); box-shadow: inset 2px 2px 0 var(--taille); }
                .crans .plein { background: var(--jade); box-shadow: inset 2px 2px 0 #45B68D, inset -2px -2px 0 #0E5A41; }
                .fini { width: 856px; }
                .fini h2 { margin-bottom: 8px; }
                .bas { position: absolute; left: 28px; right: 28px; bottom: 24px; display: flex; gap: 12px; }
                .bas .fin { margin-left: auto; width: 300px; }
                """.formatted(ENTETE, CARTE)));
        s.append("  <div class=\"stele\">\n").append(enteteDuJoueur("palier", Textes.remplir(mots.get("titre"), "palier", ici.numero(), "nom", ici.nom()), v("ile"))).append("    <div class=\"frise\">");
        for (Palier p : r.paliers().paliers()) {
            s.append("<a class=\"pas").append(p == ici ? " la" : p.numero() < ici.numero() ? " fait" : "").append("\" ").append(action("wiki:" + Wiki.cle(p.nom()))).append(">").append(p.numero()).append("</a>");
        }
        s.append("</div>\n    <div class=\"deux\">\n");
        if (suivant == null) {
            s.append("      <div class=\"bloc fini\"><h2>").append(e(mots.get("dernier-titre"))).append("</h2><p>").append(e(mots.get("dernier-texte"))).append("</p></div>\n");
        } else {
            s.append("      <div class=\"bloc\"><h3>").append(e(Textes.remplir(mots.get("pour"), "palier", suivant.numero(), "nom", suivant.nom()))).append("</h3>\n");
            for (Manque m : suivant.conditions()) {
                switch (m) {
                    case ARGENT -> condition(s, m, "regle", Textes.remplir(mots.get("condition-prix"), "prix", Textes.argent(suivant.prix())), "");
                    case GENERATEUR -> condition(s, m, "generateur", Textes.remplir(mots.get("condition-generateur"), "niveau", suivant.generateur()), "ameliorations");
                    case NIVEAU -> condition(s, m, "valeur", Textes.remplir(mots.get("condition-niveau"), "niveau", suivant.niveau()), "wiki:valeurs");
                }
                s.append("        <div class=\"crans\">");
                for (int i = 1; i <= Valeurs.crans(suivant, m); i++) s.append("<i class=\"").append(v(Valeurs.cran(m, i))).append("\"></i>");
                s.append("</div>\n");
            }
            s.append("      </div>\n      <div class=\"bloc\"><h3>").append(e(mots.get("gains"))).append("</h3>\n");
            for (Gain g : gains(mots, ici, suivant)) {
                s.append("        <div class=\"ligne\"><span class=\"niche\">").append(image("", "g-" + g.glyphe() + "-jade")).append("</span><div>").append(e(g.titre())).append("<span class=\"doux\">")
                        .append(e(g.avant())).append("</span></div></div>\n");
            }
            s.append("      </div>\n");
        }
        s.append("    </div>\n    <div class=\"bas\"><a class=\"bouton\" ").append(action("wiki:valeurs")).append(">").append(e(mots.get("valeurs"))).append("</a><a class=\"bouton\" ").append(action("classement")).append(">")
                .append(e(mots.get("classement"))).append("</a>");
        if (suivant != null) s.append("<a class=\"bouton fin ").append(v("etat")).append("\" ").append(action("passer:" + ici.numero())).append(">").append(e(mots.get("passer-court"))).append("</a>");
        return s.append("</div>\n  </div>\n</body>\n</html>\n").toString();
    }

    /** L'en-tete d'une page dont la seconde ligne change selon le joueur. */
    private static String enteteDuJoueur(String glyphe, String titre, String sousTitre) {
        return entete(glyphe, titre, "@").replace("@", sousTitre);
    }

    /** @param faire ce que fait un clic sur la ligne, ou vide */
    private static void condition(StringBuilder s, Manque m, String glyphe, String titre, String faire) {
        String cle = Valeurs.cle(m);
        String b = faire.isEmpty() ? "div" : "a";
        s.append("        <").append(b).append(" class=\"ligne ").append(v("c_" + cle)).append("\"").append(faire.isEmpty() ? "" : " " + action(faire)).append("><span class=\"niche\">")
                .append(image("valide", "g-valide-jade")).append(image("attend", "g-" + glyphe + "-craie")).append("</span><div>").append(e(titre)).append("<span class=\"doux\">").append(v("t_" + cle))
                .append("</span></div></").append(b).append(">\n");
    }

    /** Ce qu'un palier ajoute au precedent. */
    record Gain(String glyphe, Material icone, int nombre, String titre, String avant) { }

    static List<Gain> gains(Map<String, String> mots, Palier ici, Palier suivant) {
        List<Gain> r = new ArrayList<>();
        if (suivant.rayon() > ici.rayon()) {
            r.add(new Gain("agrandir", Material.GRASS_BLOCK, 1, Textes.remplir(mots.get("gain-taille"), "cote", suivant.cote()), Textes.remplir(mots.get("avant-taille"), "cote", ici.cote())));
        }
        if (suivant.membres() > ici.membres()) {
            r.add(new Gain("ami", Material.PLAYER_HEAD, suivant.membres(), Textes.remplir(mots.get("gain-membres"), "membres", suivant.membres()), Textes.remplir(mots.get("avant-membres"), "membres", ici.membres())));
        }
        int g = ReglagesPaliers.generateurMax(suivant.numero());
        if (g <= ReglagesPaliers.GENERATEURS) r.add(new Gain("generateur", Material.LAVA_BUCKET, g, Textes.remplir(mots.get("gain-generateur"), "niveau", g), mots.get("avant-generateur")));
        return r;
    }

    // ------------------------------------------------------------------------------------------ classement
    /** Lignes affichees, sur la page comme sur un mur. */
    static final int RANGS = 10;
    private static final String RANG = """
            .rang { display: flex; align-items: center; gap: 12px; }
            .rang b { font-weight: 400; width: 34px; height: 26px; line-height: 26px; text-align: center; color: var(--calcaire-clair); background: var(--basalte); }
            .rang .haut { color: var(--encre); background: var(--laiton); }
            .rang span { flex: 1; min-width: 0; white-space: nowrap; }
            .rang .doux { flex: none; width: 92px; }
            .rang em { flex: none; font-style: normal; min-width: 64px; text-align: right; white-space: nowrap; }
            .moi, .moi .doux { color: #0F6A4B; }
            .vide, .vide .doux { color: var(--calcaire-ombre); }
            """;

    /** Les deux classements. Noms et chiffres viennent de Valeurs.classement : la ligne du joueur ressort. */
    static String classement(Reglages r) {
        Map<String, String> mots = r.classement();
        StringBuilder s = new StringBuilder(tete(mots.get("titre"), ENTETE + RANG + """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 20px 28px; }
                .deux { display: flex; gap: 32px; margin-top: 10px; }
                .deux > div { width: 412px; }
                h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); margin-bottom: 4px; }
                .rang { height: 29px; }
                .bas { position: absolute; left: 28px; right: 28px; bottom: 20px; display: flex; align-items: center; gap: 20px; }
                """));
        s.append("  <div class=\"stele\">\n").append(entete("classement", mots.get("titre"), Textes.remplir(mots.get("rythme"), "minutes", r.paliers().minutes()))).append("    <div class=\"deux\">\n");
        for (String c : List.of("n", "s")) {
            s.append("      <div><h3>").append(e(mots.get(c.equals("n") ? "niveau" : "semaine"))).append("</h3>\n");
            for (int i = 1; i <= RANGS; i++) rang(s, v(c + i), i, v(c + i + "_nom"), v(c + i + "_palier"), v(c + i + "_valeur"));
            s.append("      </div>\n");
        }
        return s.append("    </div>\n    <div class=\"bas\"><a class=\"bouton\" ").append(action("palier")).append(">").append(e(mots.get("mon-palier"))).append("</a><p>").append(v("mon_ile"))
                .append("</p></div>\n  </div>\n</body>\n</html>\n").toString();
    }

    private static void rang(StringBuilder s, String classe, int i, String nom, String palier, String valeur) {
        s.append("        <div class=\"rang ").append(classe).append("\"><b").append(i <= 3 ? " class=\"haut\"" : "").append(">").append(i).append("</b><span>").append(nom).append("</span><span class=\"doux\">").append(palier)
                .append("</span><em>").append(valeur).append("</em></div>\n");
    }

    /**
     * Un mur du spawn, 4 x 4 cartes, le meme pour tous : les rangs y sont ecrits en dur. La page est reecrite quand le classement change, et MC GUI la recharge.
     * Pose par un responsable : /mcgui place glyphara/mur-niveau 4 4 mur-niveau shared
     */
    public static String mur(Map<String, String> mots, boolean semaine, List<Rang> rangs) {
        String cle = semaine ? "mur-semaine" : "mur-niveau";
        StringBuilder s = new StringBuilder(tete(mots.get(cle), ENTETE + RANG + """
                .stele { left: 0; top: 0; width: 512px; height: 512px; padding: 22px 26px; clip-path: none; }
                .rang { height: 37px; }
                .rangs { margin-top: 12px; }
                """)).append("  <div class=\"stele\">\n").append(entete(semaine ? "palier" : "classement", mots.get(cle), mots.get(cle + "-texte"))).append("    <div class=\"rangs\">\n");
        if (rangs.isEmpty()) s.append("      <p>").append(e(mots.get("vide"))).append("</p>\n");
        for (int i = 1; i <= Math.min(RANGS, rangs.size()); i++) {
            Rang x = rangs.get(i - 1);
            rang(s, "", i, e(x.chef()), e(Textes.remplir(mots.get("palier"), "palier", x.palier())), (semaine ? "+" : "") + Textes.nombre(x.valeur()));
        }
        return s.append("    </div>\n  </div>\n</body>\n</html>\n").toString();
    }
}
