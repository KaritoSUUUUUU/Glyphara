package fr.glyphara.menus;

import static fr.glyphara.menus.PagesHtml.*;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import fr.glyphara.histoire.Chapitre;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Rencontre;
import fr.glyphara.histoire.Personnage;
import fr.glyphara.histoire.Progression;
import fr.glyphara.histoire.ReglagesHistoire;
import fr.glyphara.histoire.Scene;
import fr.glyphara.noyau.Textes;

/** Le bandeau de dialogue, une page par bulle, et le journal, une page par etape. Dessines dans design/interface/apercus_lot5.py. */
public final class PagesHistoire {
    /** Pas de 5 % : MC GUI remplace une valeur du joueur dans une classe, pas dans une largeur. */
    static final int CRANS_JAUGE = 20;
    /** Interieur de la jauge. En pixels : un % dans une page ressemble a une valeur du joueur. */
    private static final int LARGE_JAUGE = 448;
    private static final String JOURNAL = "journal";

    private PagesHistoire() { }

    /** @param e null une fois le chapitre fini */
    public static String journal(Chapitre c, Etape e) {
        return JOURNAL + "-" + c.numero() + (e == null ? "" : "-" + e.id());
    }

    public static boolean estDialogue(String page) {
        return page.startsWith(Scene.PAGE);
    }

    static Map<String, String> dialogues(ReglagesHistoire r) {
        Map<String, String> m = new TreeMap<>();
        for (Scene s : r.scenes()) for (int i = 1; i <= s.bulles().size(); i++) m.put(s.page(i), bandeau(r, s, i));
        return m;
    }

    static Map<String, String> journaux(ReglagesHistoire r) {
        Map<String, String> m = new TreeMap<>();
        for (Chapitre c : r.chapitres()) {
            for (Etape e : c.etapes()) m.put(journal(c, e), page(r, c, e));
            m.put(journal(c, null), page(r, c, null));
        }
        return m;
    }

    // ------------------------------------------------------------------------------------------ dialogue
    /** Les bulles sont reliees par des liens : l'enchainement ne clignote pas, alors qu'une page ouverte par le plugin clignote. */
    private static String bandeau(ReglagesHistoire r, Scene s, int i) {
        boolean derniere = i == s.bulles().size();
        StringBuilder h = new StringBuilder(tete(s.qui().nom(), """
                .bandeau { left: 52px; top: 404px; width: 920px; height: 138px; }
                .portrait { position: absolute; left: 76px; top: 372px; width: 128px; height: 146px; border: 4px solid var(--encre); overflow: hidden;
                  background: var(--basalte) url("basalte.png"); box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
                .portrait img { position: absolute; left: 4px; bottom: 0; width: 112px; height: 120px; }
                .plaque { position: absolute; left: 220px; top: 384px; display: flex; align-items: center; gap: 12px; height: 36px; padding: 0 16px; color: var(--craie);
                  background: var(--basalte) url("basalte.png"); border: 4px solid var(--encre); box-shadow: inset 2px 2px 0 #6A6353, inset -2px -2px 0 #1F1C17; }
                .plaque .role { color: #B8AF9B; }
                .bulle { position: absolute; left: 224px; top: 432px; width: 724px; height: 96px; }
                .bulle p { line-height: 24px; }
                .pas { position: absolute; left: 0; bottom: 6px; display: flex; gap: 6px; }
                .pas i { width: 10px; height: 10px; background: var(--calcaire-ombre); box-shadow: inset 2px 2px 0 var(--taille); }
                .pas i.lu { background: var(--jade); box-shadow: inset -2px -2px 0 #0E5A41; }
                .suite { position: absolute; right: 0; bottom: 0; display: flex; gap: 10px; }
                .suite .bouton { height: 34px; padding: 0 14px; white-space: nowrap; }
                .suite .principal .touche { color: var(--encre); }
                .plus-tard { right: 52px; top: 370px; }
                """).replace("rgba(20, 22, 18, 0.45)", "none").replace("block.stone.place 0.7 0.7", "block.stone_button.click_on 0.4 1.4"));
        h.append("  <div class=\"stele bandeau\"></div>\n  <div class=\"portrait\">").append(image("", "p-" + s.qui().cle())).append("</div>\n  <div class=\"plaque\">").append(e(s.qui().nom()))
                .append("<span class=\"role\">").append(e(s.qui().role())).append("</span></div>\n  <div class=\"bulle\"><p>").append(riche(s.bulles().get(i - 1))).append("</p><div class=\"pas\">");
        if (s.bulles().size() > 1) for (int k = 1; k <= s.bulles().size(); k++) h.append("<i class=\"").append(k <= i ? "lu" : "").append("\"></i>");
        h.append("</div><div class=\"suite\">");
        if (derniere && s.refuser()) h.append("<a class=\"bouton\" ").append(action("fermer")).append(">").append(e(r.mot("plus-tard"))).append("</a>");
        h.append("<a class=\"bouton principal\" ").append(derniere ? action("histoire:suite") : "href=\"" + s.page(i + 1) + "\"").append(" data-key=\"space\">").append(e(derniere ? s.bouton() : r.mot("continuer")))
                .append("<span class=\"touche\">").append(e(r.mot("espace"))).append("</span></a></div></div>\n");
        return h.append("  <a class=\"quitter plus-tard\" data-event=\"glyphara\" data-retour=\"1\" data-key=\"q\">").append(e(r.mot("plus-tard"))).append("<span class=\"touche\">Q</span></a>\n</body>\n</html>\n").toString();
    }

    // ------------------------------------------------------------------------------------------ journal
    /** Seuls les chiffres et les visages changent d'un joueur a l'autre : voir Valeurs.journal. */
    private static String page(ReglagesHistoire r, Chapitre c, Etape e) {
        StringBuilder jauges = new StringBuilder();
        for (int i = 0; i <= CRANS_JAUGE; i++) jauges.append(".jauge .j").append(i).append(" { width: ").append(LARGE_JAUGE * i / CRANS_JAUGE).append("px; }\n");
        StringBuilder s = new StringBuilder(tete(r.mot("titre"), ENTETE + """
                .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 20px 26px; }
                .deux { display: flex; gap: 26px; margin-top: 14px; }
                .gauche { width: 342px; }
                .droite { width: 492px; }
                .partie { display: flex; align-items: center; gap: 12px; height: 56px; margin-bottom: 8px; padding: 0 10px; background: var(--calcaire-clair); border: 2px solid var(--taille);
                  box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .partie .niche { width: 36px; height: 36px; }
                .partie .niche img { width: 18px; height: 18px; }
                .partie .doux { display: block; line-height: 18px; }
                .partie.ici { border-color: var(--jade); background: #EDE7D8; }
                .partie.apres { background: transparent; box-shadow: none; color: var(--encre-douce); }
                .but { padding: 10px 18px 12px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
                .but h2 { font-size: 16px; line-height: 24px; color: #0F6A4B; }
                .but p { margin-top: 4px; }
                .compte { display: flex; justify-content: space-between; margin-top: 8px; }
                .compte.fait { color: #0F6A4B; }
                .jauge { height: 14px; margin-top: 4px; background: var(--basalte); border: 2px solid var(--encre); }
                .jauge i { display: block; height: 10px; background: var(--jade); box-shadow: inset 0 2px 0 #45B68D; }
                .gains { margin-top: 10px; }
                .actions { display: flex; gap: 12px; margin-top: 12px; }
                .actions .bouton { width: 238px; }
                .croises { position: absolute; left: 26px; bottom: 20px; width: 860px; padding-top: 12px; border-top: 4px solid var(--taille); box-shadow: 0 -2px 0 var(--calcaire-ombre);
                  display: flex; align-items: center; gap: 12px; height: 64px; }
                .croises .niche { width: 48px; height: 48px; cursor: pointer; }
                .croises .niche img { width: 32px; height: 32px; }
                .croises .mot { margin-right: 6px; }
                .croises .cache { display: none; }
                """ + jauges));
        s.append("  <div class=\"stele\">\n").append(entete("wiki", c.titre(), Textes.remplir(r.mot("sous-titre"), "numero", c.numero(), "hub", c.hub().nom()))).append("    <div class=\"deux\"><div class=\"gauche\">\n");
        for (Partie p : parties(r, c, e)) {
            s.append("      <div class=\"partie ").append(p.etat()).append("\"><span class=\"niche\">").append(image("", p.etat().equals("faite") ? "g-valide-jade" : p.etat().equals("ici") ? "g-prairie-jade" : "g-wiki-craie"))
                    .append("</span><div>").append(e(p.nom())).append("<span class=\"doux\">").append(e(p.texte())).append("</span></div></div>\n");
        }
        s.append("    </div><div class=\"droite\"><div class=\"but\">\n      <h2>").append(e(e == null ? r.mot("fin-titre") : e.but())).append("</h2>\n");
        String aide = e == null ? r.mot("fin-texte") : e.aide();
        if (!aide.isEmpty()) s.append("      <p>").append(riche(aide)).append("</p>\n");
        if (e != null) for (Ligne l : lignes(e)) {
            s.append("      <div class=\"compte ").append(v(l.cle() + "_etat")).append("\"><span>").append(e(l.nom())).append("</span><span>").append(v(l.cle())).append("</span></div>");
            if (l.jauge()) s.append("<div class=\"jauge\"><i class=\"").append(v(l.cle() + "_jauge")).append("\"></i></div>");
            s.append("\n");
        }
        if (e != null && e.argent() > 0) s.append("      <p class=\"gains doux\">").append(e(Textes.remplir(r.mot("recompense"), "montant", Textes.nombre(e.argent())))).append("</p>\n");
        boolean surIle = e == null || e.genre() == Chapitre.Genre.FAIRE;
        s.append("      </div>\n      <div class=\"actions\"><a class=\"bouton").append(surIle ? "" : " principal").append("\" ").append(action("hub")).append(" data-key=\"1\">").append(e(r.mot("village"))).append("<span class=\"touche\">1</span></a><a class=\"bouton")
                .append(surIle ? " principal" : "").append("\" ").append(action("ile")).append(" data-key=\"2\">").append(e(r.mot("ile"))).append("<span class=\"touche\">2</span></a></div>\n    </div></div>\n    <div class=\"croises\"><span class=\"mot\">")
                .append(e(r.mot("rencontres"))).append("</span>");
        for (Personnage p : connaissables(r)) s.append("<a class=\"niche ").append(v("vu_" + Valeurs.cle(p.cle()))).append("\" ").append(action("wiki:" + fiche(p))).append(">").append(image("", p.visage())).append("</a>");
        return s.append("<span class=\"doux\">").append(v("vus")).append("</span></div>\n  </div>\n</body>\n</html>\n").toString();
    }

    // ------------------------------------------------------------------------------------------ commun a la page et au coffre
    /** @param etat faite, ici ou apres */
    record Partie(String nom, String texte, String etat) { }

    /** Les parties du chapitre, puis « A suivre ». */
    static List<Partie> parties(ReglagesHistoire r, Chapitre c, Etape e) {
        List<Partie> l = new java.util.ArrayList<>();
        int ici = e == null ? c.parties().size() : c.parties().indexOf(e.partie());
        for (int i = 0; i < c.parties().size(); i++) {
            String nom = c.parties().get(i);
            List<Etape> etapes = c.etapes().stream().filter(x -> x.partie().equals(nom)).toList();
            l.add(i < ici ? new Partie(nom, r.mot("termine"), "faite") : i > ici ? new Partie(nom, r.mot("a-venir"), "apres")
                    : new Partie(nom, etapes.size() == 1 ? r.mot("en-cours-seule") : Textes.remplir(r.mot("en-cours"), "n", etapes.indexOf(e) + 1, "total", etapes.size()), "ici"));
        }
        l.add(new Partie(r.mot("a-suivre"), c.suite(), "apres"));
        return l;
    }

    /** Une ligne chiffree de l'etape. @param cle nom de sa valeur, voir Valeurs.journal */
    record Ligne(String cle, String nom, boolean jauge) { }

    static List<Ligne> lignes(Etape e) {
        List<Ligne> l = new java.util.ArrayList<>();
        if (e.livraison() != null) for (Besoin b : e.livraison().besoins()) l.add(new Ligne("j" + l.size(), b.nom(), true));
        else if (e.genre() == Chapitre.Genre.FAIRE) l.add(new Ligne("j0", e.but(), true));
        else if (Progression.but(e) > 0) for (Rencontre x : e.rencontres()) l.add(new Ligne("j" + l.size(), x.but(), false));
        return l;
    }

    /** Ceux qui ont une fiche dans le wiki. */
    public static List<Personnage> connaissables(ReglagesHistoire r) {
        return r.personnages().values().stream().filter(p -> !p.texte().isEmpty()).toList();
    }

    public static String fiche(Personnage p) {
        return "personnage-" + p.cle();
    }
}
