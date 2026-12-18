package fr.glyphara.menus;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import ai.resourcepack.ui.html.HtmlRenderer;
import ai.resourcepack.ui.html.Page;
import ai.resourcepack.ui.html.css.Selector;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;

class MenusTest {
    /** Nos pages, dessinees par le vrai moteur de MC GUI. Elles restent dans target/pages pour les apercus. */
    @Test
    void lesPagesTiennentDansLEcranSansErreur() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/pages"));
        try (var l = Files.list(Path.of("src/main/resources/pages"))) {
            for (Path f : l.toList()) Files.copy(f, d.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
        for (var p : Map.of("menus", PagesHtml.accueil(r.accueil()), "tutoriel", PagesHtml.tutoriel(r.tutoriel(), false),
                "tutoriel-verifier", PagesHtml.tutoriel(r.tutoriel(), true), "regles", PagesHtml.regles(r.regles())).entrySet()) {
            Path f = Files.writeString(d.resolve(p.getKey() + ".html"), p.getValue());
            Page page = Page.load(f, new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), p.getKey() + " : " + page.problems);
            for (var img : page.document.select("img")) assertTrue(Files.exists(d.resolve(img.attr("src"))), img.attr("src"));
            var vue = HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE);
            assertTrue(vue.pageHeight() <= 576, p.getKey() + " : " + vue.pageHeight());
        }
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
