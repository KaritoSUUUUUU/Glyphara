package fr.glyphara.menus;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.junit.jupiter.api.Test;

import ai.resourcepack.ui.html.HtmlRenderer;
import ai.resourcepack.ui.html.Page;
import ai.resourcepack.ui.html.css.Selector;
import ai.resourcepack.ui.libs.jsoup.nodes.Document;
import ai.resourcepack.ui.libs.jsoup.nodes.Element;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
import fr.glyphara.paliers.Paliers;
import fr.glyphara.paliers.PaliersTest;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.wiki.WikiTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

class MenusTest {
    /** Nos pages, dessinees par le vrai moteur de MC GUI. Elles restent dans target/pages pour les apercus. */
    @Test
    void lesPagesTiennentDansLEcranSansErreur() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/pages"));
        try (var l = Files.list(Path.of("src/main/resources/pages"))) {
            for (Path f : l.toList()) Files.copy(f, d.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
        var pages = PagesHtml.toutes(r, WikiTest.wiki(r), WikiTest.generateur());
        assertEquals(WikiTest.wiki(r).nombre() + WikiTest.wiki(r).categories().size() + 1 + 4 + 8 + 10 + 1, pages.size());
        for (var p : pages.entrySet()) {
            Path f = Files.writeString(d.resolve(p.getKey() + ".html"), remplie(p.getKey(), p.getValue(), r));
            Page page = Page.load(f, new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), p.getKey() + " : " + page.problems);
            assertEquals(1, page.document.select("body > .quitter[data-action=close][data-key=q]").size(), p.getKey() + " : bouton Fermer");
            assertEquals("Shift pour quitter", page.document.select("body > .rappel").text(), p.getKey());
            assertEquals(List.of(Menu.ACCUEIL, Menu.REGLES).contains(p.getKey()) ? 0 : 1, page.document.select(".revenir").size(), p.getKey() + " : onglet Menus");
            for (var img : page.document.select("img")) assertTrue(Files.exists(d.resolve(img.attr("src"))), img.attr("src"));
            var vue = HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE);
            assertTrue(vue.pageHeight() <= 576, p.getKey() + " : " + vue.pageHeight());
            tient(p.getKey(), page.document, vue);
            for (int i = 2; page.document.getElementById("e" + i) != null; i++) {       // chaque etape du tutoriel, une fois ouverte
                page.document.getElementById("e" + (i - 1)).removeAttr("checked");
                page.document.getElementById("e" + i).attr("checked", "");
                tient(p.getKey() + " etape " + i, page.document, HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE));
            }
        }
        assertEquals("", String.join("\n", deborde));
    }

    private final List<String> deborde = new java.util.ArrayList<>();

    /** Rien ne sort de son panneau, rien n'y recouvre son voisin, et les noms de l'arbre n'atteignent pas le rang suivant. */
    private void tient(String nom, Document doc, HtmlRenderer.Frame vue) {
        for (Element p : doc.select(".panneau")) {
            var cadre = vue.boundsOf(p);
            if (cadre == null || cadre.isEmpty()) continue;
            for (Element x : p.select("*")) {
                var b = vue.boundsOf(x);
                if (b == null || b.isEmpty() || x.hasClass("med") || x.parents().hasClass("med")) continue;
                if (b.getMaxX() > cadre.getMaxX() + 1 || b.getMaxY() > cadre.getMaxY() + 1 || b.getMinX() < cadre.getMinX() - 1) deborde.add(nom + " : « " + x.text() + " » sort de son panneau, " + b);
            }
            for (Element x : p.select("*")) {
                List<Element> l = x.children().stream().filter(c -> !c.is(".scene, .suite, img, .bandeau") && vue.boundsOf(c) != null && !vue.boundsOf(c).isEmpty()).toList();
                for (int i = 0; i < l.size(); i++) for (int k = i + 1; k < l.size(); k++) {
                    var a = vue.boundsOf(l.get(i));
                    var b = vue.boundsOf(l.get(k));
                    var commun = a.createIntersection(b);
                    if (commun.getWidth() > 2 && commun.getHeight() > 2 && !x.hasClass("med") && !x.parents().hasClass("med")) deborde.add(nom + " : « " + l.get(i).text() + " » recouvre « " + l.get(k).text() + " »");
                }
            }
        }
        for (Element x : doc.select(".n .nom")) if (vue.boundsOf(x).getHeight() > 37) deborde.add(nom + " : « " + x.text() + " » fait plus de deux lignes");
        for (Element x : doc.select(".ch .texte")) if (vue.boundsOf(x).getHeight() > 61) deborde.add(nom + " : « " + x.text() + " » fait plus de trois lignes");
    }

    /** La page telle que MC GUI la dessine pour un joueur. Une valeur oubliee laisserait un trou : elle fait echouer le test. */
    private static String remplie(String nom, String page, Reglages r) throws Exception {
        Map<String, String> v = new java.util.HashMap<>();
        String[] m = nom.split("-");
        if (nom.startsWith("generateur-")) v.putAll(Valeurs.generateur(WikiTest.generateur(), Integer.parseInt(m[1]), 23_400, 5, r.generateur()));
        if (nom.startsWith("palier-")) v.putAll(Valeurs.palier(vue(r, Integer.parseInt(m[1]), 63, 5, 4_200), r.palier()));
        if (nom.equals("classement")) v.putAll(Valeurs.classement(PaliersTest.classement(), PaliersTest.ILES.get(2), 139, r.classement()));
        var cle = java.util.regex.Pattern.compile("%glyphara_([a-z0-9_]+)%").matcher(page);
        String s = cle.replaceAll(x -> {
            assertTrue(v.containsKey(x.group(1)), nom + " : valeur absente, " + x.group(1));
            return java.util.regex.Matcher.quoteReplacement(Fenetre.e(v.get(x.group(1))));
        });
        assertFalse(s.contains("%glyphara"), nom);
        return s;
    }

    private static Paliers.Vue vue(Reglages r, int palier, int niveau, int generateur, long argent) {
        var suivant = r.paliers().palier(palier + 1);
        return new Paliers.Vue(PaliersTest.ILES.getFirst(), r.paliers().palier(palier), suivant, niveau, generateur, 4, argent,
                suivant == null ? List.of() : ReglagesPaliers.manques(suivant, niveau, generateur, argent));
    }

    /** Les murs du spawn : 4 x 4 cartes, dix lignes, sans valeur de joueur. */
    @Test
    void lesMursTiennentDansQuatreCartes() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/pages"));
        Files.copy(Path.of("src/main/resources/pages/style.css"), d.resolve("style.css"), StandardCopyOption.REPLACE_EXISTING);
        for (boolean semaine : new boolean[] {false, true}) {
            String s = PagesHtml.mur(r.classement(), semaine, semaine ? PaliersTest.classement().semaine() : PaliersTest.classement().niveaux());
            assertFalse(s.contains("%glyphara"));
            Page page = Page.load(Files.writeString(d.resolve(semaine ? "mur-semaine.html" : "mur-niveau.html"), s), new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), page.problems.toString());
            assertTrue(HtmlRenderer.render(page, page.document, 1024, 1024, 2, 0, Selector.State.NONE).pageHeight() <= 512);
        }
        assertTrue(PagesHtml.mur(r.classement(), true, List.of()).contains("Personne pour l"));
        assertFalse(PagesHtml.mur(r.classement(), false, List.of(new Paliers.Rang(PaliersTest.ILES.getFirst(), "<b>x", 1, 3))).contains("<b><b>x"));
    }

    @Test
    void leBoutonDitPourquoiIlNeMarchePas() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var g = WikiTest.generateur();
        assertEquals("pret", Valeurs.generateur(g, 5, 20_000, 5, r.generateur()).get("etat"));
        assertEquals("Passer au niveau 6", Valeurs.generateur(g, 5, 20_000, 5, r.generateur()).get("bouton"));
        assertEquals("Il te manque $1", Valeurs.generateur(g, 5, 19_999, 5, r.generateur()).get("bouton"));
        assertEquals("Passe d'abord au palier 5", Valeurs.generateur(g, 5, 20_000, 4, r.generateur()).get("bouton"));       // le palier d'abord : c'est lui qui bloque
        assertEquals("attente", Valeurs.generateur(g, 5, 20_000, 4, r.generateur()).get("etat"));
        var pret = Valeurs.palier(vue(r, 5, 82, 6, 0), r.palier());
        assertEquals(List.of("pret", "p20", "ok", "C'est fait"), List.of(pret.get("etat"), pret.get("avance"), pret.get("c_niveau"), pret.get("t_generateur")));
        var pas = Valeurs.palier(vue(r, 9, 600, 8, 299_999), r.palier());
        assertEquals(List.of("attente", "ok", "manque", "Tu as $299 999"), List.of(pas.get("etat"), pas.get("c_niveau"), pas.get("c_prix"), pas.get("t_prix")));
    }

    /** Le fond du menu en coffre est dessine pour un nombre d'entrees : il doit suivre textes/menus.yml. */
    @Test
    void lesFondsDeCoffreSontLivres() throws Exception {
        long n = Reglages.lire(ReglagesTest::jar).accueil().entrees().stream().filter(x -> x.visible("coffre")).count();
        Path nexo = Path.of("../serveur/plugins/Nexo");
        for (String f : List.of("menus_" + n, "creation", "generateur", "generateur_max", "palier", "palier_max")) {
            for (int i = 0; i < 4; i++) assertTrue(Files.exists(nexo.resolve("pack/assets/glyphara/textures/gui/" + f + "_" + i + ".png")), f + " : lance python3 design/interface/fenetre.py");
        }
        assertTrue(Files.readString(nexo.resolve("glyphs/glyphara_menus.yml")).contains("glyphara_menus_" + n + "_3:"));
        for (int i = 1; i <= 10; i++) assertTrue(Files.exists(nexo.resolve("pack/assets/glyphara/items/menu/niveau_" + i + "_futur.json")));
    }

    @Test
    void lArbreDuCoffreTientEnCinqLignes() {
        assertEquals(List.of(11, 13, 15, 17, 29, 31, 33, 35), Coffres.arbre(8));
        assertEquals(List.of(2, 4, 6, 8, 20, 22, 24, 38, 40, 42), Coffres.arbre(10));
        for (int n = 1; n <= 12; n++) {
            assertEquals(n, new HashSet<>(Coffres.arbre(n)).size());
            assertTrue(Coffres.arbre(n).stream().allMatch(x -> x < 45 && x % 9 >= 2), n + " : " + Coffres.arbre(n));
        }
    }

    /** Un bouton qui ne mene nulle part ne doit pas sortir d'ici. */
    @Test
    void lesLiensDuWikiMenentQuelquePart() throws Exception {
        var wiki = WikiTest.wiki(Reglages.lire(ReglagesTest::jar));
        var pages = PagesWiki.toutes(wiki, "Menus");
        assertEquals(wiki.nombre() + wiki.categories().size() + 1, pages.size());
        var lien = java.util.regex.Pattern.compile("data-faire=\"wiki:([^\"]*)\"");
        for (var p : pages.entrySet()) {
            var m = lien.matcher(p.getValue());
            int n = 0;
            for (; m.find(); n++) assertNotNull(wiki.aller(m.group(1)), p.getKey() + " -> " + m.group(1));
            assertTrue(n >= 5, p.getKey());
            assertFalse(p.getValue().contains("{") && p.getValue().substring(p.getValue().indexOf("<body>")).contains("{"), p.getKey() + " : valeur non remplie");
        }
    }

    @Test
    void lesGainsDuGenerateurDisentCeQuiAugmente() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var g = WikiTest.generateur();
        List<String> l = MenuGenerateur.gains(g.niveau(5), g.niveau(6), 1234, r.wiki().minerais(), r.generateur());
        assertEquals(List.of("Fer : 16 → 19", "Redstone : 5 → 6", "Lapis : 4 → 5", "Or : 5 → 9", "Diamant : 2, nouveau", "`Prix : $20 000`", "Ton argent : $1 234"), l);
    }

    @Test
    void leRepliDitLaVraieRaison() throws Exception {
        assertEquals(Repli.PACK_REFUSE, Repli.selon(List.of(Status.SUCCESSFULLY_LOADED, Status.DECLINED)));
        for (Status s : List.of(Status.FAILED_DOWNLOAD, Status.FAILED_RELOAD, Status.INVALID_URL)) assertEquals(Repli.PACK_ECHEC, Repli.selon(List.of(s)));
        for (Status s : List.of(Status.ACCEPTED, Status.DOWNLOADED, Status.DISCARDED)) assertEquals(Repli.PACK_ATTENDU, Repli.selon(List.of(s)));
        assertEquals(Repli.PACK_ATTENDU, Repli.selon(List.of()));
        assertEquals(Repli.SERVEUR, Pages.AUCUNE.repli(null));
        var textes = Reglages.lire(ReglagesTest::jar).textes();
        for (Repli r : Repli.values()) {
            String t = PlainTextComponentSerializer.plainText().serialize(textes.lire(r.message));
            assertTrue(t.startsWith("Glyphara Version coffre, car ") && !t.contains("<"), r + " : " + t);
        }
        // renvoyer le pack a un jeu qui le refuse ne sert a rien : ce message doit parler du reglage
        assertFalse(PlainTextComponentSerializer.plainText().serialize(textes.lire(Repli.PACK_REFUSE.message)).contains("mcgui"));
    }

    @Test
    void unTexteNePeutPasCasserLaPage() {
        Menu m = new Menu(Menu.ACCUEIL, "<b>\"{player}", "x", List.of(), Map.of());
        assertFalse(PagesHtml.accueil(m).contains("<b>\"{player}"));
    }

    @Test
    void lesCasesSontCentreesEtDistinctes() {
        assertEquals(List.of(13), Coffres.cases(1));
        assertEquals(List.of(10, 12, 14, 16), Coffres.cases(4));
        assertEquals(List.of(11, 13, 15, 20, 22, 24), Coffres.cases(6));
        for (int n = 1; n <= 12; n++) {
            List<Integer> c = Coffres.cases(n);
            assertEquals(n, new HashSet<>(c).size());
            assertTrue(c.getLast() < 45);
        }
    }

    @Test
    void uneCommandeNEstJamaisCoupee() {
        List<String> l = Coffres.lignes("Agrandis ton île avec `/is upgrade` puis invite un ami avec `/is invite pseudo` : il te rejoint.", 38);
        assertTrue(l.stream().allMatch(x -> x.chars().filter(c -> c == '`').count() % 2 == 0), l.toString());
        assertTrue(l.stream().noneMatch(x -> x.startsWith(":")), l.toString());
    }
}
