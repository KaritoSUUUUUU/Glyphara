package fr.glyphara.menus;

import static fr.glyphara.menus.PagesHtml.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.boutique.ReglagesBoutique.Article;
import fr.glyphara.boutique.ReglagesBoutique.Rayon;
import fr.glyphara.noyau.Textes;

/**
 * Dessine la boutique en pages : accueil, une page par rayon, une par article. Les prix y sont ecrits en dur ; ce que le joueur a sur lui vient de
 * Valeurs.boutique, relu deux fois par seconde. Entre deux pages, de simples liens : la souris reste ou elle est.
 */
public final class PagesBoutique {
    private static final String CARTE = """
            .carte { display: flex; align-items: center; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); cursor: pointer; }
            .carte:hover { background: #EDE7D8; border-color: var(--jade); }
            .carte .doux { display: block; }
            .solde { color: var(--craie); background: var(--basalte) url("basalte.png"); box-shadow: inset 2px 2px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); padding: 5px 12px 6px; white-space: nowrap; }
            .solde b { font-weight: 400; color: var(--jade-vif); }
            h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); }
            .fait { color: #0F6A4B; }
            .non { color: var(--rouille); }
            """;

    private PagesBoutique() { }

    /** Nom de page de l'accueil (cle vide), d'un rayon ou d'un article. */
    public static String nom(String cle) {
        return cle.isEmpty() ? "boutique" : "boutique-" + cle;
    }

    static Map<String, String> toutes(ReglagesBoutique b, Map<String, String> mots) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put(nom(""), accueil(b, mots));
        for (Rayon x : b.rayons()) {
            r.put(nom(x.cle()), rayon(b, x, null, mots));
            for (Article a : x.articles()) r.put(nom(a.cle()), rayon(b, x, a, mots));
        }
        return r;
    }

    private static String debut(Map<String, String> mots, String style) {
        return tete(mots.get("titre"), CARTE + style).replace("<link ", "<meta name=\"ui:refresh\" content=\"0.5\">\n<link ");
    }

    private static String lien(String cle) {
        return "href=\"" + nom(cle) + "\"";
    }

    private static String niche(String glyphe, String ton) {
        return "<span class=\"niche\">" + image("g", "g-" + glyphe + "-" + ton) + "</span>";
    }

    private static String solde(Map<String, String> mots) {
        return "<span class=\"solde\">" + e(Textes.remplir(mots.get("argent"), "argent", "@")).replace("@", "<b>" + v("argent") + "</b>") + "</span>";
    }

    private static String accueil(ReglagesBoutique b, Map<String, String> mots) {
        StringBuilder s = new StringBuilder(debut(mots, """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 24px 28px; }
                %sheader div { flex: 1; }
                .sac { display: flex; align-items: center; gap: 16px; height: 92px; margin-top: 14px; padding: 0 16px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .sac div { flex: 1; }
                .sac span { display: block; }
                .sac .niche { display: grid; }
                h3 { margin: 12px 0 6px; }
                .rangee { display: flex; gap: 12px; }
                .vend .carte { flex: 1; height: 78px; gap: 14px; padding: 0 14px; }
                .achete .carte { flex: 1; height: 84px; flex-direction: column; justify-content: center; gap: 6px; }
                .achete .niche { width: 36px; height: 36px; }
                .achete .niche img { width: 18px; height: 18px; }
                """.formatted(ENTETE)));
        s.append("  <div class=\"stele\">\n").append(entete("boutique", mots.get("titre"), mots.get("sous-titre")).replace("</header>", solde(mots) + "</header>"));
        s.append("    <div class=\"sac\">").append(niche("coffre", "jade")).append("<div>").append(v("sac_titre")).append("<span class=\"").append(v("sac_ton")).append("\">").append(v("sac_texte"))
                .append("</span><span class=\"doux\">").append(e(mots.get("sac-barre"))).append("</span></div><a class=\"bouton ").append(v("sac_etat")).append("\" ").append(action("vendre::0")).append(">")
                .append(e(mots.get("tout-vendre"))).append("<span>").append(v("sac_prix")).append("</span></a></div>\n");
        for (boolean vente : new boolean[] {true, false}) {
            s.append("    <h3>").append(e(mots.get(vente ? "tu-vends" : "tu-achetes"))).append("</h3>\n    <div class=\"rangee ").append(vente ? "vend" : "achete").append("\">\n");
            for (Rayon r : b.rayons(vente)) {
                s.append("      <a class=\"carte\" ").append(lien(r.cle())).append(">").append(niche(r.glyphe(), "jade")).append(vente ? "<div>" : "<span>").append(e(r.nom()));
                s.append(vente ? "<span class=\"doux\">" + v(Valeurs.cle(r.cle()) + "_sac") + "</span></div>" : "</span>").append("</a>\n");
            }
            s.append("    </div>\n");
        }
        return fin(s);
    }

    /** @param ici l'article choisi, null pour le rayon seul */
    private static String rayon(ReglagesBoutique b, Rayon r, Article ici, Map<String, String> mots) {
        StringBuilder s = new StringBuilder(debut(mots, """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; display: flex; }
                nav { width: 216px; flex: none; padding: 24px 0 0 28px; }
                nav h1 { margin: 0 0 8px 4px; }
                nav h3 { margin: 6px 0 4px 4px; }
                .rub { display: flex; align-items: center; gap: 12px; height: 41px; padding-left: 4px; white-space: nowrap; cursor: pointer; }
                .rub:hover { color: var(--jade); }
                .rub .niche { width: 34px; height: 34px; }
                .rub .niche img { width: 18px; height: 18px; }
                .actif { color: #0F6A4B; }
                .volet { position: absolute; left: 252px; top: 24px; width: 632px; height: 452px; }
                .haut { display: flex; align-items: center; justify-content: space-between; height: 60px; }
                .grille { position: absolute; left: 0; top: 74px; width: 364px; display: flex; flex-wrap: wrap; gap: 9px 12px; }
                .grille .carte { width: 176px; height: 68px; gap: 8px; padding-left: 6px; white-space: nowrap; }
                .grille .pris { border-color: var(--jade); background: #EDE7D8; box-shadow: inset 2px 2px 0 var(--jade), inset -2px -2px 0 var(--jade); }
                .objet { flex: none; width: 36px; height: 36px; }
                .objet img { width: 36px; height: 36px; image-rendering: auto; }
                .nom { flex: 1; }
                .prix { display: flex; justify-content: space-between; padding-right: 6px; color: var(--encre-douce); }
                .prix b { font-weight: 400; color: #0F6A4B; }
                .detail { position: absolute; left: 376px; top: 74px; width: 256px; height: 376px; padding: 14px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .quoi { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
                .quoi .niche { width: 56px; height: 56px; }
                .quoi .niche img { width: 40px; height: 40px; image-rendering: auto; }
                .quoi .niche .g { width: 36px; height: 36px; image-rendering: pixelated; }
                .quoi .doux { display: block; }
                .bas { position: absolute; left: 14px; right: 14px; bottom: 14px; }
                .bas p { margin-bottom: 6px; }
                .combien { display: flex; justify-content: space-between; }
                .bas .bouton { justify-content: space-between; height: 40px; padding: 0 14px; margin-top: 6px; }
                """));
        s.append("  <div class=\"stele\">\n    <nav>\n      <h1>").append(e(mots.get("titre"))).append("</h1>\n");
        for (boolean vente : new boolean[] {true, false}) {
            s.append("      <h3>").append(e(mots.get(vente ? "tu-vends" : "tu-achetes"))).append("</h3>\n");
            for (Rayon x : b.rayons(vente)) {
                s.append("      <a class=\"rub").append(x == r ? " actif" : "").append("\" ").append(lien(x.cle())).append(">").append(niche(x.glyphe(), x == r ? "jade" : "craie")).append("<span>").append(e(x.nom())).append("</span></a>\n");
            }
        }
        s.append("    </nav>\n    <section class=\"volet\">\n      <div class=\"haut\"><div><h2>").append(e(r.nom())).append("</h2><p class=\"doux\">").append(e(r.texte())).append("</p></div>").append(solde(mots))
                .append("</div>\n      <div class=\"grille\">\n");
        for (Article a : r.articles()) {
            s.append("        <a class=\"carte").append(a == ici ? " pris" : "").append("\" ").append(lien(a.cle())).append("><span class=\"objet\">").append(image("", objet(a))).append("</span><div class=\"nom\">").append(e(a.nom()))
                    .append("<span class=\"prix\">").append(e(Textes.prix(a.prix()))).append(r.vente() ? "<b>" + v(Valeurs.cle(a.cle()) + "_nb") + "</b>" : "").append("</span></div></a>\n");
        }
        s.append("      </div>\n      <div class=\"detail\">\n        <div class=\"quoi\">");
        String cle = Valeurs.cle(ici == null ? r.cle() : ici.cle());
        if (ici == null) {
            s.append(niche(r.glyphe(), "jade")).append("<div>").append(e(r.vente() ? mots.get("rayon-entier") : r.nom())).append("<span class=\"doux\">").append(e(Textes.remplir(mots.get("rayon-articles"), "nombre", r.articles().size())))
                    .append("</span></div></div>\n        <p>").append(e(mots.get(r.vente() ? "choisir-vente" : "choisir-achat"))).append("</p>\n");
        } else {
            s.append("<span class=\"niche\">").append(image("", objet(ici))).append("</span><div>").append(e(ici.nom())).append("<span class=\"doux\">").append(e(Textes.remplir(mots.get("unite"), "prix", Textes.prix(ici.prix()))))
                    .append("</span></div></div>\n        <p>").append(e(ici.texte())).append("</p>\n");
        }
        if (ici != null || r.vente()) {
            s.append("        <div class=\"bas\"><p class=\"").append(v(cle + "_ton")).append("\">").append(v(cle + "_ligne")).append("</p><p class=\"combien\"><span>").append(e(mots.get(r.vente() ? "vendre" : "acheter")))
                    .append("</span><span class=\"doux\">").append(v(cle + "_n")).append("</span></p>");
            if (r.vente()) {
                if (ici != null) bouton(s, v(cle + "_64"), "lot:" + ici.cle() + ":64", Textes.remplir(mots.get("lot"), "nombre", 64), e(Textes.prix(64 * ici.prix())));
                bouton(s, v(cle + "_etat"), "vendre:" + (ici == null ? r.cle() : ici.cle()) + ":0", mots.get("tout"), v(cle + "_tout"));
            } else {
                List<Integer> lots = ici.lots();
                for (int i = 0; i < lots.size(); i++) bouton(s, v(cle + "_" + i), "acheter:" + ici.cle() + ":" + lots.get(i), Textes.remplir(mots.get("lot"), "nombre", lots.get(i)), e(Textes.prix(lots.get(i) * ici.prix())));
            }
            s.append("</div>\n");
        }
        return s.append("      </div>\n    </section>\n  </div>\n</body>\n</html>\n").toString();
    }

    private static String objet(Article a) {
        return fr.glyphara.wiki.Wiki.image(a.objet());
    }

    private static void bouton(StringBuilder s, String classe, String faire, String quoi, String prix) {
        s.append("<a class=\"bouton ").append(classe).append("\" ").append(action(faire)).append("><span>").append(e(quoi)).append("</span><span>").append(prix).append("</span></a>");
    }
}
