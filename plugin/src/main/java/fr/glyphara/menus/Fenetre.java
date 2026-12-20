package fr.glyphara.menus;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.Material;

/**
 * Une page dans le style « arbre de progres » : la fenetre des progres du jeu, ses cadres, ses liens et ses bulles.
 * Positions en pixels d'interface : la vue fait 512 x 288, l'interieur de la fenetre va de (32, 42) a (479, 261). MC GUI la double.
 * Images : design/interface/fenetre.py.
 */
final class Fenetre {
    private final StringBuilder css = new StringBuilder(), avant = new StringBuilder(), bords = new StringBuilder(), traits = new StringBuilder(), corps = new StringBuilder();
    private final String titre, droite;

    /** @param droite texte a droite du titre, deja en HTML ; vide pour rien */
    Fenetre(String titre, String droite) {
        this.titre = titre;
        this.droite = droite;
    }

    Fenetre css(String s) {
        css.append(s);
        return this;
    }

    /** Place avant tout le reste : les cases a cocher, que le style relie a la suite de la page. */
    Fenetre avant(String html) {
        avant.append(html);
        return this;
    }

    Fenetre html(String... morceaux) {
        for (String s : morceaux) corps.append(s);
        corps.append('\n');
        return this;
    }

    /** Lien de l'arbre, horizontal ou vertical. Les bords noirs passent tous dessous : les croisements restent ouverts. */
    Fenetre trait(int x0, int y0, int x1, int y1, boolean dore) {
        int x = Math.min(x0, x1), y = Math.min(y0, y1), l = Math.abs(x1 - x0) + 1, h = Math.abs(y1 - y0) + 1;
        bords.append("<i class=\"bord\" style=\"").append(a(x - 1, y - 1, l + 2, h + 2)).append("\"></i>");
        traits.append("<i class=\"trait").append(dore ? " dore" : "").append("\" style=\"").append(a(x, y, l, h)).append("\"></i>");
        return this;
    }

    Fenetre panneau(int x, int y, int l, int h, String ton, String titre, String dedans) {
        return html("<div class=\"panneau\" style=\"", a(x, y, l, h), "\"><div class=\"bandeau ", ton, "\">", titre, "</div>", dedans, "</div>");
    }

    String page(boolean revenir, String mot) {
        return entete(titre, css.toString()) + avant + image("fond", "fenetre") + "\n<p class=\"titre\">" + e(titre) + "</p>" + (droite.isEmpty() ? "" : "<p class=\"droite\">" + droite + "</p>") + "\n"
                + bords + traits + "\n" + corps + (revenir ? "<a class=\"onglet revenir\" " + action("menus") + ">← " + e(mot) + "</a>\n" : "") + "</body>\n</html>\n";
    }

    // ------------------------------------------------------------------------------------------ morceaux
    static String entete(String titre, String css) {
        return """
                <!doctype html>
                <html lang="fr">
                <head>
                <meta charset="utf-8">
                <title>%s</title>
                <!-- Ecrit par le plugin Glyphara a partir de plugins/Glyphara : toute modification ici sera perdue. -->
                <meta name="ui:overlay" content="rgba(8, 8, 12, 0.5)">
                <meta name="ui:open-sound" content="ui.toast.in 0.6 1.2">
                <link rel="stylesheet" href="style.css">
                <style>
                %s</style>
                </head>
                <body>
                """.formatted(e(titre), css);
    }

    static String a(int x, int y, int l, int h) {
        return "position: absolute; left: " + x * 2 + "px; top: " + y * 2 + "px; width: " + l * 2 + "px; height: " + h * 2 + "px;";
    }

    static String e(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                // MC GUI remplace {..} et %..% par les valeurs du joueur : nos textes n'en contiennent pas
                .replace("{", "&#123;").replace(" :", "\u00a0:").replace(" !", "\u00a0!").replace(" ?", "\u00a0?").replace(" %", "\u00a0%").replaceAll("(?<=\\d) (?=\\d{3})", "\u00a0");
    }

    /** `commande` ressort en dore. */
    static String riche(String t) {
        String[] m = e(t).split("`", -1);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < m.length; i++) s.append(i % 2 == 0 ? m[i] : "<code>" + m[i] + "</code>");
        return s.toString();
    }

    /** Valeur du joueur, remplacee par MC GUI au moment de dessiner : dans un texte ou une classe, jamais dans un style. Voir Valeurs. */
    static String v(String cle) {
        return "%glyphara_" + cle + "%";
    }

    static String action(String nom) {
        return "data-event=\"glyphara\" data-faire=\"" + nom + "\"";
    }

    static String image(String classe, String fichier) {
        return "<img class=\"" + classe + "\" src=\"" + fichier + ".png\" alt=\"\">";
    }

    static String objet(Material m, int cadre) {
        return image("objet", (cadre == 36 ? "grand-" : "o-") + m.name().toLowerCase(Locale.ROOT));
    }

    /**
     * Cadre de progres et ce qu'il contient. Dore quand un parent est vise ou actif.
     *
     * @param genre tache, but ou defi
     * @param ton   gris, or, vert ou jade
     * @param cote  26 ou 36
     */
    static String cadre(String genre, String ton, int cote, String dedans) {
        String nom = "c-" + genre + "-";
        return "<span class=\"med c" + cote + "\">" + image("", nom + ton + "-" + cote) + (ton.equals("gris") ? image("vise", nom + "or-" + cote) : "") + dedans + "</span>";
    }

    static String numero(int n) {
        return "<b>" + n + "</b>";
    }

    /** Un noeud de l'arbre principal. */
    record Noeud(String titre, String texte, Material icone, String cadre, String faire) { }

    /** Le menu en arbre : une racine, puis des branches de quatre au plus. Douze noeuds au plus. */
    Fenetre arbre(String logo, String racine, List<Noeud> l) {
        final int rx = 80, tronc = 130, dx = 82, x0 = 186;
        int branches = branches(l.size()), milieu = 150;
        boolean ouvert = branches <= 2;         // la place de montrer tous les textes
        int[] ys = switch (branches) {
            case 1 -> new int[] {milieu};
            case 2 -> new int[] {80, 180};
            default -> new int[] {68, 134, 200};
        };
        css("""
                .ch { display: block; }
                .ch .med { position: absolute; left: 46px; top: 0; }
                .ch .bulle { position: absolute; left: 0; top: 34px; width: 164px; height: 124px; background: #262630; border: 2px solid #000000; box-shadow: inset 2px 2px 0 #5C5C6A, inset -2px -2px 0 #14141A; opacity: 0; }
                .ch .bulle i { display: block; height: 52px; border-bottom: 2px solid #000000; }
                .ch:hover { z-index: 5; }
                .ch:hover .bulle { opacity: 1; }
                .ch > b { position: absolute; left: -10px; width: 184px; top: 76px; text-align: center; white-space: nowrap; }
                .ch > span.texte { position: absolute; left: 4px; width: 156px; top: 98px; text-align: center; color: #B4B4B4; opacity: %s; }
                .ch:hover > span.texte { color: #7BF0A8; opacity: 1; }
                .racine { position: absolute; left: %dpx; top: %dpx; width: 144px; height: 144px; }
                .racine img { position: absolute; left: 0; top: 0; width: 144px; height: 144px; }
                .racine .signe { left: 36px; top: 36px; width: 72px; height: 72px; }
                .halo { position: absolute; left: %dpx; top: %dpx; width: 250px; height: 250px; }
                .logo { position: absolute; left: 64px; top: 112px; width: 192px; height: 44px; object-fit: contain; }
                """.formatted(ouvert ? "1" : "0", rx * 2 - 72, milieu * 2 - 72 + 8, rx * 2 - 125, milieu * 2 - 125 + 8));
        trait(rx + 34, milieu + 4, tronc, milieu + 4, false);
        if (ys[0] != milieu || branches > 1) trait(tronc, ys[0], tronc, ys[branches - 1], false);
        else trait(tronc, milieu, tronc, milieu + 4, false);
        html(image("halo", "halo-jade"), image("logo", logo), "<div class=\"racine\">", image("", "c-defi-jade-36"), image("signe", racine), "</div>");
        int i = 0;
        for (int b = 0; b < branches; b++) {
            int ici = (l.size() - i + branches - b - 1) / (branches - b);
            trait(tronc, ys[b], x0 + dx * (ici - 1), ys[b], false);
            for (int k = 0; k < ici; k++, i++) {
                Noeud n = l.get(i);
                html("<a class=\"ch\" ", action(n.faire()), " style=\"", a(x0 + dx * k - 41, ys[b] - 18, 82, 80), "\"><span class=\"bulle\"><i class=\"bleu\"></i></span>",
                        cadre(n.cadre(), "gris", 36, objet(n.icone(), 36)), "<b>", e(n.titre()), "</b><span class=\"texte\">", e(n.texte()), "</span></a>");
            }
        }
        return this;
    }

    static int branches(int n) {
        return Math.max(1, (n + 3) / 4);
    }

    /** Une chaine de niveaux : dores jusqu'a celui du joueur, gris ensuite. x : leurs centres. */
    Fenetre chaine(int[] x, int y, int ici, java.util.function.IntFunction<String> faire) {
        int n = x.length;
        if (ici < n) trait(x[ici - 1], y, x[n - 1], y, false);
        if (ici > 1) trait(x[0], y, x[ici - 1], y, true);
        html("<img class=\"lueur\" style=\"", a(x[ici - 1] - 34, y - 34, 68, 68), "\" src=\"halo-or.png\" alt=\"\">");
        for (int i = 1; i <= n; i++) {
            int c = i == ici ? 36 : 26;
            html("<a ", action(faire.apply(i)), " style=\"", a(x[i - 1] - c / 2, y - c / 2, c, c), "\">", cadre(i == ici ? "defi" : "tache", i <= ici ? "or" : "gris", c, numero(i)), "</a>");
        }
        return this;
    }

    static String mot(Map<String, String> mots, String cle) {
        return e(mots.get(cle));
    }
}
