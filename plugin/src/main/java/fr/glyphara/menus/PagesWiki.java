package fr.glyphara.menus;

import static fr.glyphara.menus.Fenetre.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import fr.glyphara.noyau.Textes;
import fr.glyphara.wiki.Fiche;
import fr.glyphara.wiki.Wiki;

/**
 * Dessine le wiki en pages : accueil en arbre, une page par categorie, une page par fiche. Les categories sont des onglets en haut de la fenetre,
 * comme dans l'ecran des progres ; les fiches forment un arbre a gauche, celle choisie s'ouvre a droite.
 */
public final class PagesWiki {
    private static final String STYLE = """
            .cat { position: absolute; top: 4px; width: 56px; height: 42px; background: #8E8E8E; border: 2px solid #000000; border-bottom: none; border-radius: 4px 4px 0 0; box-shadow: inset 2px 2px 0 #C6C6C6, inset -2px 0 0 #4A4A4A; }
            .cat img { position: absolute; left: 10px; top: 4px; width: 32px; height: 32px; }
            .cat:hover { background: #E4E4E4; }
            .cat.ici { height: 48px; z-index: 2; background: #C6C6C6; box-shadow: inset 2px 2px 0 #FFFFFF, inset -2px 0 0 #555555; }
            .n { display: block; }
            .n .med { position: absolute; left: 36px; top: 0; }
            .n .nom { position: absolute; left: 0; width: 124px; top: 54px; text-align: center; line-height: 18px; }
            .n:hover .nom, .actif .nom { color: #FFD45A; }
            .tete { display: flex; align-items: center; gap: 12px; height: 60px; padding: 0 14px 0 10px; border-bottom: 2px solid #000000; }
            .tete .med { margin: -10px 0; }
            .dedans { position: absolute; left: 16px; right: 16px; top: 70px; bottom: 12px; display: flex; flex-direction: column; }
            .dedans p { margin-bottom: 8px; }
            .scene { width: 338px; height: 220px; margin: 0 auto 6px; image-rendering: auto; }
            .barres { display: flex; align-items: flex-end; justify-content: space-between; height: 116px; border-bottom: 2px solid #FFFFFF; }
            .barres a { width: 50px; text-align: center; }
            .barre { margin: 0 auto; width: 30px; background: #1F9E5A; border: 2px solid #000000; border-bottom: none; box-shadow: inset 6px 0 0 #7BF0A8, inset -4px 0 0 #0F5E34, inset 0 2px 0 #C9FFDD; }
            .barres a:hover .barre { background: #D99A1C; box-shadow: inset 6px 0 0 #FFE58A, inset -4px 0 0 #7E4C08; }
            .pieds { display: flex; justify-content: space-between; margin-bottom: 6px; }
            .pieds span { width: 50px; text-align: center; color: #A8A8A8; }
            .objets { display: flex; flex-wrap: wrap; justify-content: space-between; margin-bottom: 6px; }
            .o { display: flex; align-items: center; gap: 8px; width: 206px; height: 34px; border-bottom: 2px solid #3C3C48; }
            .un .o { width: 430px; }
            .o img { flex: none; width: 32px; height: 32px; }
            .o b { flex: 1; line-height: 16px; }
            .o span { white-space: nowrap; }
            a.o:hover b { color: #FFD45A; }
            .liens { margin-top: auto; display: flex; justify-content: space-between; white-space: nowrap; }
            """;

    private PagesWiki() { }

    /** Nom de page de l'accueil (cle vide), d'une categorie ou d'une fiche. */
    public static String nom(String cle) {
        return cle.isEmpty() ? "wiki" : "wiki-" + cle;
    }

    /** @param menus texte de l'onglet qui ramene au menu principal */
    public static Map<String, String> toutes(Wiki w, String menus) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put(nom(""), accueil(w, menus));
        for (Wiki.Categorie c : w.categories()) {
            r.put(nom(c.cle()), page(w, c, null, menus));
            for (Fiche f : c.fiches()) r.put(nom(f.cle()), page(w, c, f, menus));
        }
        return r;
    }

    private static String vers(String cle) {
        return action("wiki:" + cle);
    }

    static String accueil(Wiki w, String menus) {
        List<Noeud> l = w.categories().stream().map(c -> new Noeud(c.rubrique().nom(), c.rubrique().texte(), c.rubrique().icone(), "tache", "wiki:" + c.cle())).toList();
        return new Fenetre(w.mot("titre"), riche(w.mot("chercher-texte")).replace("<code>", "<code style=\"color: #0B5C87;\">")).arbre("logo-wiki", "grand-knowledge_book", l).page(true, menus);
    }

    /** Une categorie, avec une de ses fiches ouverte, ou son introduction. */
    static String page(Wiki w, Wiki.Categorie c, Fiche ici, String menus) {
        Fenetre f = new Fenetre(w.mot("titre") + ", " + c.rubrique().nom(), e(Textes.remplir(w.mot("nombre"), "nombre", c.fiches().size()))).css(STYLE);
        int n = w.categories().size(), x = 190 + (626 - 62 * n) / 2;
        for (Wiki.Categorie k : w.categories()) {
            f.html("<a class=\"cat", k == c ? " ici" : "", "\" style=\"left: ", x + "px;\" ", vers(k.cle()), ">", objet(k.rubrique().icone(), 26), "</a>");
            x += 62;
        }
        int nf = c.fiches().size(), rangs = (nf + 2) / 3, pas = rangs > 3 ? 50 : 58, y0 = 66;
        f.trait(37, 42, 37, y0 + pas * (rangs - 1), false);
        for (int r = 0; r < rangs; r++) f.trait(37, y0 + pas * r, 70 + 62 * (Math.min(3, nf - 3 * r) - 1), y0 + pas * r, false);
        for (int i = 0; i < nf; i++) {
            Fiche k = c.fiches().get(i);
            f.html("<a class=\"n", k == ici ? " actif" : "", "\" ", vers(k.cle()), " style=\"", a(70 + 62 * (i % 3) - 31, y0 + pas * (i / 3) - 13, 62, 46), "\">", cadre("tache", "gris", 26, signe(k, 26)),
                    "<span class=\"nom\">", e(k.titre()), "</span></a>");
        }
        StringBuilder s = new StringBuilder();
        if (ici == null) tete(s, objet(c.rubrique().icone(), 36), c.rubrique().nom()).append("<p>").append(e(c.rubrique().intro())).append("</p><p class=\"doux\">").append(e(w.mot("choisir"))).append("</p></div>");
        else fiche(s, c, ici);
        return f.html("<div class=\"panneau\" style=\"", a(240, 48, 233, 207), "\">", s.toString(), "</div>").page(true, menus);
    }

    /** Numero pour les niveaux et les paliers, objet pour le reste. */
    private static String signe(Fiche f, int cadre) {
        return f.numero() > 0 ? numero(f.numero()) : objet(f.icone(), cadre);
    }

    private static StringBuilder tete(StringBuilder s, String signe, String titre) {
        return s.append("<div class=\"tete bleu\">").append(cadre("but", "or", 36, signe)).append("<h1").append(titre.length() > 13 ? " class=\"long\"" : "").append(">").append(e(titre)).append("</h1></div><div class=\"dedans\">");
    }

    private static void fiche(StringBuilder s, Wiki.Categorie c, Fiche f) {
        tete(s, signe(f, 36), f.titre());
        if (!f.scene().isEmpty()) s.append(image("scene", "scene-" + f.scene()));
        s.append("<p>").append(riche(f.texte())).append("</p>");
        if (!f.detail().isEmpty()) s.append("<p class=\"vert\">").append(e(f.detail())).append("</p>");
        if (!f.barres().isEmpty()) barres(s, f);
        if (!f.objets().isEmpty()) {
            s.append("<div class=\"objets").append(f.objets().size() <= 5 ? " un" : "").append("\">");
            for (Fiche.Objet o : f.objets()) {
                boolean lien = !o.lien().isEmpty();
                s.append(lien ? "<a class=\"o\" " + vers(o.lien()) + ">" : "<div class=\"o\">").append(objet(o.matiere(), 26)).append("<b>").append(e(o.nom())).append("</b><span class=\"vert\">").append(e(o.valeur()))
                        .append("</span>").append(lien ? "</a>" : "</div>");
            }
            s.append("</div>");
        }
        for (String x : f.faits()) s.append("<p>").append(riche(x)).append("</p>");
        s.append("<div class=\"liens\">");
        if (c.fiches().size() > 1) {
            Fiche avant = Wiki.voisine(c, f, -1), apres = Wiki.voisine(c, f, 1);
            s.append("<a class=\"lien\" ").append(vers(avant.cle())).append(">← ").append(e(avant.titre())).append("</a><a class=\"lien\" ").append(vers(apres.cle())).append(">").append(e(apres.titre())).append(" →</a>");
        }
        s.append("</div></div>");
    }

    private static void barres(StringBuilder s, Fiche f) {
        int haut = Math.max(1, f.barres().stream().mapToInt(Fiche.Barre::valeur).max().orElse(1));
        s.append("<div class=\"barres\">");
        for (Fiche.Barre b : f.barres()) {
            s.append("<a ").append(vers(b.lien())).append(">").append(b.valeur() == 0 ? "<span class=\"doux\">0\u00a0%</span>" : b.valeur() + "\u00a0%");
            if (b.valeur() > 0) s.append("<div class=\"barre\" style=\"height: ").append(Math.max(6, Math.round(90f * b.valeur() / haut))).append("px\"></div>");
            s.append("</a>");
        }
        s.append("</div><div class=\"pieds\">");
        for (Fiche.Barre b : f.barres()) s.append("<span>").append(e(b.nom())).append("</span>");
        s.append("</div>");
    }
}
