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
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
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
        var pages = PagesHtml.toutes(r, WikiTest.wiki(r));
        var retours = PagesHtml.retours(r, WikiTest.wiki(r));
        assertEquals(retours.keySet(), pages.keySet());
        for (var p : pages.entrySet()) {
            Path f = Files.writeString(d.resolve(p.getKey() + ".html"), p.getValue());
            Page page = Page.load(f, new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), p.getKey() + " : " + page.problems);
            assertEquals(retours.get(p.getKey()).isEmpty() ? "FermerQ" : "RetourQ", page.document.select("body > .quitter[data-key=q]").text(), p.getKey());
            // « Retour » demande au plugin, sauf entre deux etapes du tutoriel, ou un lien garde la souris en place
            var sortie = page.document.selectFirst("body > .quitter");
            if (!sortie.hasAttr("data-retour")) assertEquals(retours.get(p.getKey()), "tutoriel:" + sortie.attr("href").replace("tutoriel-", ""), p.getKey());
            page.document.select("a[href]").forEach(a -> assertTrue(pages.containsKey(a.attr("href")), p.getKey() + " mene a " + a.attr("href")));
            assertEquals("Shift pour quitter", page.document.select("body > .rappel").text(), p.getKey());
            for (var img : page.document.select("img")) assertTrue(Files.exists(d.resolve(img.attr("src"))), img.attr("src"));
            var vue = HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE);
            assertTrue(vue.pageHeight() <= 576, p.getKey() + " : " + vue.pageHeight());
        }
    }

    /** De n'importe quelle page, « Retour » repete finit par sortir, et chaque pas mene a une page qui existe. */
    @Test
    void retourRemonteUnNiveauALaFois() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var retours = PagesHtml.retours(r, WikiTest.wiki(r));
        assertEquals("", retours.get("menus"));
        assertEquals("", retours.get("wiki"));                  // /wiki tape dans le chat
        assertEquals("menus", retours.get("wiki_menus"));
        assertEquals("wiki:minerais", retours.get("wiki-fer"));
        assertEquals("wiki:", retours.get("wiki-minerais"));
        assertEquals("tutoriel:2", retours.get("tutoriel-3"));
        for (String page : retours.keySet()) {
            String ici = page;
            for (int pas = 0; !retours.get(ici).isEmpty(); pas++) {
                assertTrue(pas < 9, page);
                String a = retours.get(ici);
                ici = a.startsWith("wiki:") ? PagesWiki.nom(a.substring(5)) : a.startsWith("tutoriel:") ? PagesHtml.etape(Integer.parseInt(a.substring(9))) : a;
                assertTrue(retours.containsKey(ici), page + " -> " + a);
            }
        }
    }

    /** Un bouton qui ne mene nulle part ne doit pas sortir d'ici. */
    @Test
    void lesLiensDuWikiMenentQuelquePart() throws Exception {
        var wiki = WikiTest.wiki(Reglages.lire(ReglagesTest::jar));
        var pages = PagesWiki.toutes(wiki);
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
