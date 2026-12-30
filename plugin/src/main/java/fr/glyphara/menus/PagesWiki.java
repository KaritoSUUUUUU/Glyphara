package fr.glyphara.menus;

import static fr.glyphara.menus.PagesHtml.*;

import java.util.LinkedHashMap;
import java.util.Map;

import fr.glyphara.noyau.Textes;
import fr.glyphara.wiki.Fiche;
import fr.glyphara.wiki.ReglagesAide;
import fr.glyphara.wiki.Wiki;

/** Dessine le wiki en pages : accueil, une page par categorie, une page par fiche. */
public final class PagesWiki {
    private static final String CARTE = "background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); cursor: pointer;",
            VOLET = """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; display: flex; }
                nav { width: 216px; flex: none; padding: 26px 0 0 28px; }
                nav h1 { margin: 0 0 14px 4px; }
                .rub { display: flex; align-items: center; gap: 12px; height: 43px; padding-left: 4px; cursor: pointer; }
                .rub:hover { color: var(--jade); }
                .rub .niche { width: 36px; height: 36px; }
                .rub .niche img { width: 18px; height: 18px; }
                .actif { color: #0F6A4B; }
                nav .bouton { width: 172px; margin: 22px 0 0 4px; }
                .volet { position: absolute; left: 252px; top: 26px; width: 632px; height: 446px; display: flex; flex-direction: column; }
                .grille { display: flex; flex-wrap: wrap; gap: 12px; }
                .carte { display: flex; align-items: center; gap: 12px; padding: 0 12px; %s }
                .carte:hover { background: #EDE7D8; border-color: var(--jade); }
                .carte .doux { display: block; }
                .carte > img { width: 48px; height: 48px; image-rendering: auto; }
                """.formatted(CARTE);

    private PagesWiki() { }

    /** Nom de page de l'accueil (cle vide), d'une categorie ou d'une fiche. */
    public static String nom(String cle) {
        return cle.isEmpty() ? "wiki" : "wiki-" + cle;
    }

    public static Map<String, String> toutes(Wiki w) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put(nom(""), accueil(w));
        for (Wiki.Categorie c : w.categories()) {
            r.put(nom(c.cle()), categorie(w, c));
            for (Fiche f : c.fiches()) r.put(nom(f.cle()), fiche(w, c, f));
        }
        return r;
    }

    private static String vers(String cle) {
        return action("wiki:" + cle);
    }

    private static String niche(String image) {
        return "<span class=\"niche\">" + image("", image) + "</span>";
    }

    static String accueil(Wiki w) {
        StringBuilder s = new StringBuilder(tete(w.mot("titre"), """
                .stele { left: 52px; top: 54px; width: 920px; height: 468px; padding: 24px 28px; }
                %s.grille { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 18px; }
                .carte { width: 206px; height: 148px; padding: 14px 10px; %s }
                .carte:hover { background: #EDE7D8; border-color: var(--jade); }
                .haut { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; white-space: nowrap; }
                .haut .doux { display: block; }
                .cherche { margin-top: 10px; }
                """.formatted(ENTETE, CARTE)));
        s.append("  <div class=\"stele\">\n").append(entete("wiki", w.mot("titre"), Textes.remplir(w.mot("sous-titre"), "nombre", w.nombre()))).append("    <div class=\"grille\">\n");
        for (Wiki.Categorie c : w.categories()) {
            s.append("      <a class=\"carte\" ").append(vers(c.cle())).append("><div class=\"haut\">").append(niche("g-" + c.rubrique().glyphe() + "-jade")).append("<div>")
                    .append(e(c.rubrique().nom())).append("<span class=\"doux\">").append(e(Textes.remplir(w.mot("nombre"), "nombre", c.fiches().size())))
                    .append("</span></div></div><p>").append(e(c.rubrique().texte())).append("</p></a>\n");
        }
        s.append("    </div>\n    <p class=\"cherche doux\">").append(e(w.mot("chercher"))).append("\u00a0: ").append(riche(w.mot("chercher-texte"))).append("</p>\n");
        return fin(s);
    }

    private static void nav(StringBuilder s, Wiki w, Wiki.Categorie ici) {
        s.append("  <div class=\"stele\">\n    <nav>\n      <h1>").append(e(w.mot("titre"))).append("</h1>\n");
        for (Wiki.Categorie c : w.categories()) {
            boolean la = c == ici;
            s.append("      <a class=\"rub").append(la ? " actif" : "").append("\" ").append(vers(c.cle())).append(">").append(niche("g-" + c.rubrique().glyphe() + (la ? "-jade" : "-craie")))
                    .append("<span>").append(e(c.rubrique().nom())).append("</span></a>\n");
        }
        s.append("      <a class=\"bouton\" ").append(vers("")).append(">").append(e(w.mot("accueil"))).append("</a>\n    </nav>\n    <section class=\"volet\">\n");
    }

    static String categorie(Wiki w, Wiki.Categorie c) {
        int n = c.fiches().size();
        // trois colonnes pour les noms courts, deux pour les autres : la place ne manque jamais avec 12 fiches au plus
        boolean trois = c.fiches().stream().allMatch(f -> f.titre().length() <= 9 && f.court().length() <= 10);
        int rangs = trois ? (n + 2) / 3 : (n + 1) / 2, h = Math.min(104, (370 - 12 * (rangs - 1)) / rangs);
        StringBuilder s = new StringBuilder(tete(c.rubrique().nom(), VOLET + ".grille { margin-top: 18px; }\n.volet .carte { width: " + (trois ? 202 : 310) + "px; height: " + h + "px; }\n.volet .cache { display: none; }\n"));
        boolean gens = c.cle().equals(Wiki.PERSONNAGES);
        nav(s, w, c);
        s.append("      <h2>").append(e(c.rubrique().nom())).append("</h2>\n      <p class=\"doux\">").append(riche(c.rubrique().intro())).append("</p>\n      <div class=\"grille\">\n");
        for (Fiche f : c.fiches()) {
            s.append("        <a class=\"carte").append(gens ? " " + v("vu_" + Valeurs.cle(f.cle().substring("personnage-".length()))) : "").append("\" ").append(vers(f.cle())).append(">").append(f.image().startsWith("g-") ? niche(f.image()) : image("", f.image()))
                    .append("<div>").append(e(f.titre())).append("<span class=\"doux\">").append(e(f.court())).append("</span></div></a>\n");
        }
        s.append("      </div>\n");
        if (gens) s.append("      <p class=\"").append(v("personne")).append("\">").append(riche(w.textes().phrases().get("personnage-inconnu"))).append("</p>\n");
        return fin(s.append("    </section>\n"));
    }

    static String fiche(Wiki w, Wiki.Categorie c, Fiche f) {
        StringBuilder s = new StringBuilder(tete(f.titre(), VOLET + """
                .titre { display: flex; align-items: center; gap: 18px; }
                .titre .niche { width: 76px; height: 76px; }
                .titre .niche img { width: 54px; height: 54px; }
                .titre .niche .objet { width: 56px; height: 56px; image-rendering: auto; }
                .titre .niche .visage { width: 56px; height: 56px; }
                .titre div { flex: 1; }
                .scene { position: relative; flex: none; height: 246px; margin-bottom: 14px; background: #B9CFC9; box-shadow: inset 4px 4px 0 var(--taille), inset -4px -4px 0 var(--calcaire-clair); }
                .scene img { position: absolute; left: 132px; top: 4px; width: 366px; height: 238px; image-rendering: auto; }
                .detail { margin: 20px 0 10px; }
                .barres { display: flex; gap: 8px; align-items: flex-end; height: 144px; border-bottom: 4px solid var(--taille); }
                .col { width: 72px; text-align: center; cursor: pointer; }
                .col:hover { color: #0F6A4B; }
                .barre { background: var(--jade); box-shadow: inset 2px 2px 0 #45B68D, inset -2px 0 0 #0E5A41; }
                .pieds { display: flex; gap: 8px; margin-top: 4px; }
                .pieds span { width: 72px; text-align: center; color: var(--encre-douce); }
                .volet .objets .carte { width: 202px; height: 56px; }
                .volet .larges .carte { width: 310px; }
                .volet .hautes { gap: 8px 12px; }
                .volet .hautes .carte { height: 68px; }
                .volet .objets .carte img { width: 36px; height: 36px; }
                .fixe, .fixe:hover { cursor: default; background: var(--calcaire-clair); border-color: var(--taille); }
                .fait { margin-top: 10px; }
                .commande { display: block; margin-top: 8px; padding: 4px 8px; line-height: 20px; cursor: pointer; border: 2px solid transparent; }
                a.commande:hover { background: var(--calcaire-clair); border-color: var(--jade); }
                div.commande { cursor: default; }
                .bas { margin-top: auto; display: flex; gap: 12px; }
                .bas .bouton { white-space: nowrap; }
                .bas .fin { margin-left: auto; }
                """));
        nav(s, w, c);
        if (!f.scene().isEmpty()) s.append("      <div class=\"scene\">").append(image("", "scene-" + f.scene())).append("</div>\n");
        s.append("      <div class=\"titre\"><span class=\"niche\">").append(image(f.image().startsWith("o-") ? "objet" : f.image().startsWith("t-") ? "visage" : "", f.image())).append("</span><div><h2>").append(e(f.titre()))
                .append("</h2><p>").append(riche(f.texte())).append("</p></div></div>\n");
        if (!f.detail().isEmpty()) s.append("      <p class=\"detail\">").append(e(f.detail())).append("</p>\n");
        if (!f.barres().isEmpty()) barres(s, f);
        if (!f.objets().isEmpty()) {
            boolean trois = f.objets().size() > 6 || f.objets().stream().allMatch(o -> o.nom().length() <= 11);
            s.append("      <div class=\"grille objets").append(trois ? "" : " larges").append(trois && f.objets().stream().anyMatch(o -> o.nom().length() > 11) ? " hautes" : "").append("\">\n");
            for (Fiche.Objet o : f.objets()) {
                s.append(o.lien().isEmpty() ? "        <div class=\"carte fixe\">" : "        <a class=\"carte\" " + vers(o.lien()) + ">").append(image("", Wiki.image(o.matiere())))
                        .append("<div>").append(e(o.nom())).append("<span class=\"doux\">").append(e(o.valeur())).append("</span></div>").append(o.lien().isEmpty() ? "</div>\n" : "</a>\n");
            }
            s.append("      </div>\n");
        }
        for (String x : f.faits()) s.append("      <p class=\"fait\">").append(riche(x)).append("</p>\n");
        for (ReglagesAide.Commande x : f.commandes()) {
            boolean lien = !x.action().equals(ReglagesAide.RIEN);
            s.append(lien ? "      <a class=\"commande\" " + action(x.faire()) + ">" : "      <div class=\"commande\">").append("<code>").append(e(x.commande())).append("</code> ").append(riche(x.texte()))
                    .append(lien ? "</a>\n" : "</div>\n");
        }
        s.append("      <div class=\"bas\"><a class=\"bouton\" ").append(vers(c.cle())).append(">").append(e(c.rubrique().toutes())).append("</a>");
        if (Wiki.feuilleter(c)) {
            Fiche avant = Wiki.voisine(c, f, -1), apres = Wiki.voisine(c, f, 1);
            boolean noms = c.rubrique().toutes().length() + avant.titre().length() + apres.titre().length() <= 37;      // sinon les trois boutons debordent
            s.append("<a class=\"bouton fin\" ").append(vers(avant.cle())).append(">←").append(noms ? " " + e(avant.titre()) : "").append("</a><a class=\"bouton\" ").append(vers(apres.cle()))
                    .append(">").append(noms ? e(apres.titre()) + " " : "").append("→</a>");
        }
        return fin(s.append("</div>\n    </section>\n"));
    }

    private static void barres(StringBuilder s, Fiche f) {
        int haut = Math.max(1, f.barres().stream().mapToInt(Fiche.Barre::valeur).max().orElse(1));
        s.append("      <div class=\"barres\">");
        for (Fiche.Barre b : f.barres()) {
            s.append("<a class=\"col\" ").append(vers(b.lien())).append(">").append(b.valeur() == 0 ? "<span class=\"doux\">0\u00a0%</span>" : b.valeur() + "\u00a0%")
                    .append("<div class=\"barre\" style=\"height: ").append(Math.round(112f * b.valeur() / haut)).append("px\"></div></a>");
        }
        s.append("</div>\n      <div class=\"pieds\">");
        for (Fiche.Barre b : f.barres()) s.append("<span>").append(e(b.nom())).append("</span>");
        s.append("</div>\n");
    }
}
