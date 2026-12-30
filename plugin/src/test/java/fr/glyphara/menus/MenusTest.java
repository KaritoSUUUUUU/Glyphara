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
import fr.glyphara.boutique.Boutique.Stock;
import fr.glyphara.histoire.HistoireTest;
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
        var pages = PagesHtml.toutes(r, WikiTest.wiki(r));
        var retours = PagesHtml.retours(r, WikiTest.wiki(r));
        assertEquals(retours.keySet(), pages.keySet());
        for (var p : pages.entrySet()) {
            Path f = Files.writeString(d.resolve(p.getKey() + ".html"), remplie(p.getKey(), p.getValue(), valeurs(p.getKey(), r)));
            Page page = Page.load(f, new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), p.getKey() + " : " + page.problems);
            boolean dialogue = PagesHistoire.estDialogue(p.getKey());
            assertEquals(dialogue ? "Plus tardQ" : retours.get(p.getKey()).isEmpty() ? "FermerQ" : "RetourQ", page.document.select("body > .quitter[data-key=q]").text(), p.getKey());
            // « Retour » demande au plugin, sauf entre deux etapes du tutoriel, ou un lien garde la souris en place
            var sortie = page.document.selectFirst("body > .quitter");
            if (!sortie.hasAttr("data-retour")) assertEquals(retours.get(p.getKey()), "tutoriel:" + sortie.attr("href").replace("tutoriel-", ""), p.getKey());
            page.document.select("a[href]").forEach(a -> assertTrue(pages.containsKey(a.attr("href")), p.getKey() + " mene a " + a.attr("href")));
            assertEquals(dialogue ? "" : "Shift pour quitter", page.document.select("body > .rappel").text(), p.getKey());
            // dans un dialogue, Espace avance toujours, d'une bulle a la suivante puis vers le plugin
            if (dialogue) assertEquals(1, page.document.select(".suite .principal[data-key=space]").size(), p.getKey());
            for (var img : page.document.select("img")) assertTrue(Files.exists(d.resolve(img.attr("src"))), img.attr("src"));
            var vue = HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE);
            assertTrue(vue.pageHeight() <= 576, p.getKey() + " : " + vue.pageHeight());
            tient(p.getKey(), page.document, vue);
        }
        assertEquals("", String.join("\n", deborde));
    }

    /** Pour design/interface/apercus_lot3.py : un palier pret a passer, un classement et des murs avec des noms ordinaires. */
    @Test
    void lesApercus() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/pages"));
        var pages = PagesHtml.toutes(r, WikiTest.wiki(r));
        var c = PaliersTest.exemple();
        Files.writeString(d.resolve("apercu-palier-pret.html"), remplie("palier-5", pages.get("palier-5_menus"), Valeurs.palier(vue(r, 5, 82, 6, 0), r.palier())));
        Files.writeString(d.resolve("apercu-classement.html"), remplie("classement", pages.get("classement_menus"), Valeurs.classement(c, PaliersTest.ILES.get(10), 63, r.classement())));
        Files.writeString(d.resolve("apercu-mur-niveau.html"), PagesHtml.mur(r.classement(), false, c.niveaux()));
        Files.writeString(d.resolve("apercu-mur-semaine.html"), PagesHtml.mur(r.classement(), true, c.semaine()));
    }

    private final List<String> deborde = new java.util.ArrayList<>();

    /** Rien ne sort de la stele ni de sa carte, et le bas de page ne recouvre rien. */
    private void tient(String nom, Document doc, HtmlRenderer.Frame vue) {
        for (Element cadre : doc.select(".stele, .bulle, .plaque, .partie, .but, .carte, .choix, .bloc, .ligne, .rang, .bouton, .volet, .commande")) {
            var c = vue.boundsOf(cadre);
            if (c == null || c.isEmpty()) continue;
            for (Element x : cadre.select("*")) {
                var b = vue.boundsOf(x);
                if (x == cadre || b == null || b.isEmpty() || x.hasClass("mousse-h") || x.hasClass("mousse-b")) continue;
                if (b.getMaxX() > c.getMaxX() + 1 || b.getMaxY() > c.getMaxY() + 1 || b.getMinX() < c.getMinX() - 1 || b.getMinY() < c.getMinY() - 1) {
                    deborde.add(nom + " : « " + x.text() + " » " + b + " sort de ." + cadre.className() + " " + c);
                }
            }
        }
        for (Element bas : doc.select(".bas")) {
            var b = vue.boundsOf(bas);
            for (Element x : bas.parent().children()) {
                var a = vue.boundsOf(x);
                if (x != bas && !x.tagName().equals("img") && a != null && b != null && a.createIntersection(b).getHeight() > 1 && a.createIntersection(b).getWidth() > 1) deborde.add(nom + " : le bas de page recouvre « " + x.text() + " »");
            }
        }
    }

    /** La page telle que MC GUI la dessine pour un joueur. Une valeur oubliee laisserait un trou : elle fait echouer le test. */
    private static String remplie(String nom, String page, Map<String, String> v) {
        String s = java.util.regex.Pattern.compile("%glyphara_([a-z0-9_]+)%").matcher(page).replaceAll(x -> {
            assertTrue(v.containsKey(x.group(1)), nom + " : valeur absente, " + x.group(1));
            return java.util.regex.Matcher.quoteReplacement(PagesHtml.e(v.get(x.group(1))));
        });
        assertFalse(s.contains("%glyphara"), nom);
        return s;
    }

    private static Map<String, String> valeurs(String nom, Reglages r) {
        if (nom.startsWith(PagesHtml.PALIER)) return Valeurs.palier(vue(r, Integer.parseInt(nom.split("[-_]")[1]), 63, 5, 4_200), r.palier());
        if (nom.startsWith(PagesHtml.CLASSEMENT)) return Valeurs.classement(PaliersTest.classement(), PaliersTest.ILES.get(2), 139, r.classement());
        if (nom.startsWith("journal")) return journal(nom, r);
        if (nom.equals("wiki-personnages")) return Valeurs.connus(r.histoire(), HistoireTest.joueur("Karito", "vu/lysa", "vu/hilda"));
        if (nom.startsWith("boutique")) return Valeurs.boutique(r.rayons(), SAC, 185_050, nom.equals("boutique-minerais-iron_ingot") ? new Valeurs.Note("minerais-iron_ingot", "Vendu pour $320", true) : null, r.boutique());
        return Map.of();
    }

    /** Le joueur est au milieu de l'etape que la page raconte. */
    private static Map<String, String> journal(String nom, Reglages r) {
        var c = r.histoire().chapitres().getFirst();
        String page = nom.split("_")[0];
        var e = c.etapes().stream().filter(x -> PagesHistoire.journal(c, x).equals(page)).findFirst().orElse(null);
        var j = HistoireTest.joueur("Karito", "vu/lysa", "vu/hilda", "vu/tobin", "histoire/1/village/tobin");
        j.compter("HISTOIRE", "1/generateur", 7);
        return Valeurs.journal(r.histoire(), j, c, e, e == null || e.livraison() == null ? Map.of() : Map.of(e.livraison().besoins().getFirst(), 9, e.livraison().besoins().getLast(), 200));
    }

    @Test
    void leJournalDitOuJEnSuis() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var g = journal("journal-1-generateur", r);
        assertEquals(List.of("7 / 32", "j4", ""), List.of(g.get("j0"), g.get("j0_jauge"), g.get("j0_etat")));
        var l = journal("journal-1-consolider_menus", r);
        assertEquals(List.of("9 / 16", "j11", "", "64 / 64", "j20", "fait"), java.util.stream.Stream.of("j0", "j0_jauge", "j0_etat", "j1", "j1_jauge", "j1_etat").map(l::get).toList());
        assertEquals(List.of("vu", "cache", "cache"), List.of(l.get("vu_tobin"), l.get("vu_bram"), l.get("personne")));
        assertEquals(List.of("fait", ""), List.of(journal("journal-1-village", r).get("j0_etat"), journal("journal-1-village", r).get("j1_etat")));
        assertEquals("doux", Valeurs.connus(r.histoire(), HistoireTest.joueur("Neuf")).get("personne"));
        var c = r.histoire().chapitres().getFirst();
        assertEquals(List.of("faite", "faite", "ici", "apres"), PagesHistoire.parties(r.histoire(), c, c.etape("generateur")).stream().map(PagesHistoire.Partie::etat).toList());
        assertEquals(List.of("faite", "faite", "faite", "apres"), PagesHistoire.parties(r.histoire(), c, null).stream().map(PagesHistoire.Partie::etat).toList());
    }

    /** Un joueur au palier 2 qui rentre de sa mine, et qui garde du charbon dans sa barre du bas. */
    private static final Map<String, Stock> SAC = Map.of("minerais-cobblestone", new Stock(1_640, 82_000, 0), "minerais-coal", new Stock(96, 19_200, 1_024), "minerais-copper_ingot", new Stock(74, 4_440, 0),
            "minerais-iron_ingot", new Stock(18, 9_000, 0), "recoltes-wheat", new Stock(45, 4_500, 0), "butin-oak_log", new Stock(24, 3_600, 0), "terrain-dirt", new Stock(12, 0, 0));

    @Test
    void laBoutiqueDitCeQueLeJoueurA() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var v = Valeurs.boutique(r.rayons(), SAC, 185_050, null, r.boutique());
        assertEquals(List.of("1 897 objets à vendre sur toi", "Pierre, charbon, fer et 3 autres.", "$1 227,40", "principal"), List.of(v.get("sac_titre"), v.get("sac_texte"), v.get("sac_prix"), v.get("sac_etat")));
        assertEquals(List.of("×96", "96 à vendre", "pret", "$192", "Et 1 024 dans ta barre du bas."), java.util.stream.Stream.of("nb", "n", "64", "tout", "ligne").map(x -> v.get("minerais_coal_" + x)).toList());
        assertEquals(List.of("", "eteint", "eteint", ""), java.util.stream.Stream.of("nb", "64", "etat", "ligne").map(x -> v.get("minerais_diamond_" + x)).toList());
        assertEquals(List.of("principal", "eteint", "eteint", "Il te manque $1 349,50 pour 4.", "non"), java.util.stream.Stream.of("0", "1", "2", "ligne", "ton").map(x -> v.get("animaux_horse_spawn_egg_" + x)).toList());
        assertEquals(List.of("Rien sur toi", "$45 sur toi"), List.of(Valeurs.boutique(r.rayons(), Map.of(), 0, null, r.boutique()).get("recoltes_sac"), v.get("recoltes_sac")));
        var vide = Valeurs.boutique(r.rayons(), Map.of(), 0, new Valeurs.Note("", "Vendu : 3 objets, $5", true), r.boutique());
        assertEquals(List.of("Rien à vendre sur toi", "Vendu : 3 objets, $5", "fait", "eteint"), List.of(vide.get("sac_titre"), vide.get("sac_texte"), vide.get("sac_ton"), vide.get("sac_etat")));
    }

    /** Le cadre de droite n'est pas haut : la description la plus longue et le refus le plus long doivent y tenir ensemble. */
    @Test
    void lesRefusTiennentSousLesDescriptions() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/refus"));
        try (var l = Files.list(Path.of("src/main/resources/pages"))) {
            for (Path f : l.toList()) Files.copy(f, d.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
        for (var x : r.rayons().rayons()) {
            var a = x.articles().stream().max(java.util.Comparator.comparingInt(y -> y.texte().length())).orElseThrow();
            for (String mot : x.vente() ? List.of("rien-barre", "pas-assez", "creatif") : List.of("trop-cher", "creatif", "echec")) {
                String phrase = fr.glyphara.noyau.Textes.remplir(r.boutique().get(mot), "nombre", 64, "manque", "$11 111 111,50"), nom = PagesBoutique.nom(a.cle());
                Path f = Files.writeString(d.resolve(nom + ".html"), remplie(nom, PagesHtml.toutes(r, WikiTest.wiki(r)).get(nom), Valeurs.boutique(r.rayons(), SAC, 0, new Valeurs.Note(a.cle(), phrase, false), r.boutique())));
                Page page = Page.load(f, new Page.Loader(false, null));
                tient(nom + " " + mot, page.document, HtmlRenderer.render(page, page.document, 2048, 1152, 2, 0, Selector.State.NONE));
            }
        }
        assertEquals("", String.join("\n", deborde));
    }

    private static Paliers.Vue vue(Reglages r, int palier, int niveau, int generateur, long argent) {
        var suivant = r.paliers().palier(palier + 1);
        return new Paliers.Vue(PaliersTest.ILES.getFirst(), r.paliers().palier(palier), suivant, niveau, generateur, 4, argent,
                suivant == null ? List.of() : ReglagesPaliers.manques(suivant, niveau, generateur, argent));
    }

    @Test
    void laPageDuPalierDitCeQuiManque() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var pas = Valeurs.palier(vue(r, 5, 63, 5, 0), r.palier());
        assertEquals("Ton île : niveau 63, 101 × 101 blocs, équipe de 4 sur 6.", pas.get("ile"));
        assertEquals(List.of("eteint", "manque", "Le tien est au niveau 5", "manque", "Encore 17 niveaux", "plein", "creux"),
                List.of(pas.get("etat"), pas.get("c_generateur"), pas.get("t_generateur"), pas.get("c_niveau"), pas.get("t_niveau"), pas.get("b_niveau7"), pas.get("b_niveau8")));
        assertEquals(List.of("Générateur niveau 6 : `le tien est au niveau 5`", "Île niveau 80 : `encore 17 niveaux`"), MenuPalier.bouton(vue(r, 5, 63, 5, 0), List.of(), r.palier()));
        assertEquals("Encore un niveau", Valeurs.palier(vue(r, 5, 79, 6, 0), r.palier()).get("t_niveau"));
        var pret = Valeurs.palier(vue(r, 5, 82, 6, 0), r.palier());
        assertEquals(List.of("principal", "ok", "C'est fait", "plein"), List.of(pret.get("etat"), pret.get("c_niveau"), pret.get("t_generateur"), pret.get("b_niveau10")));
        var argent = Valeurs.palier(vue(r, 9, 600, 8, 299_999), r.palier());
        assertEquals(List.of("eteint", "ok", "manque", "Tu as $299 999"), List.of(argent.get("etat"), argent.get("c_niveau"), argent.get("c_prix"), argent.get("t_prix")));
        assertEquals(java.util.Set.of("ile"), Valeurs.palier(vue(r, 10, 600, 8, 0), r.palier()).keySet());
    }

    @Test
    void leClassementRetrouveMonIle() throws Exception {
        var mots = Reglages.lire(ReglagesTest::jar).classement();
        var c = PaliersTest.classement();
        assertEquals("Tu n'as pas encore d'île.", Valeurs.classement(c, null, 0, mots).get("mon_ile"));
        assertEquals("Ton île : n° 3, niveau 139.", Valeurs.classement(c, PaliersTest.ILES.get(2), 139, mots).get("mon_ile"));
        assertEquals("Ton île : n° 12, niveau 70. N° 1 cette semaine.", Valeurs.classement(c, PaliersTest.ILES.get(11), 70, mots).get("mon_ile"));
        assertEquals("moi", Valeurs.classement(c, PaliersTest.ILES.get(2), 139, mots).get("n3"));
        assertEquals("vide", Valeurs.classement(c, null, 0, mots).get("s8"));
    }

    /** Les murs du spawn : 4 x 4 cartes, dix lignes, sans valeur de joueur. */
    @Test
    void lesMursTiennentDansQuatreCartes() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        Path d = Files.createDirectories(Path.of("target/pages"));
        for (String f : List.of("style.css", "palette.css", "pierre.png", "basalte.png", "g-palier-jade.png", "g-classement-jade.png")) {
            Files.copy(Path.of("src/main/resources/pages").resolve(f), d.resolve(f), StandardCopyOption.REPLACE_EXISTING);
        }
        for (boolean semaine : new boolean[] {false, true}) {
            String s = PagesHtml.mur(r.classement(), semaine, semaine ? PaliersTest.classement().semaine() : PaliersTest.classement().niveaux());
            assertFalse(s.contains("%glyphara"));
            Page page = Page.load(Files.writeString(d.resolve(semaine ? "mur-semaine.html" : "mur-niveau.html"), s), new Page.Loader(false, null));
            assertTrue(page.problems.isEmpty(), page.problems.toString());
            var vue = HtmlRenderer.render(page, page.document, 1024, 1024, 2, 0, Selector.State.NONE);
            assertTrue(vue.pageHeight() <= 512);
            tient("mur", page.document, vue);
        }
        assertEquals("", String.join("\n", deborde));
        assertTrue(PagesHtml.mur(r.classement(), true, List.of()).contains("Personne pour l"));
        assertFalse(PagesHtml.mur(r.classement(), false, List.of(new Paliers.Rang(PaliersTest.ILES.getFirst(), "<b>x", 1, 3))).contains("<span><b>x"));
    }

    @Test
    void lesFondsDeCoffreSontLivres() throws Exception {
        Path nexo = Path.of("../serveur/plugins/Nexo");
        for (String f : List.of("creation", "generateur", "generateur_max", "palier", "palier_attente", "palier_max")) {
            for (int i = 0; i < 4; i++) assertTrue(Files.exists(nexo.resolve("pack/assets/glyphara/textures/gui/" + f + "_" + i + ".png")), f + " : lance python3 design/interface/charte.py");
        }
        for (String f : List.of("niveau_1_passe", "niveau_9_actuel", "niveau_10_futur", "wiki", "valeur", "classement", "chercher", "rayon_boutique", "rayon_minerai", "rayon_lanterne_actuel")) assertTrue(Files.exists(nexo.resolve("pack/assets/glyphara/items/menu/" + f + ".json")), f);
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
        assertEquals("", retours.get("palier-3"));              // /palier tape dans le chat
        assertEquals("menus", retours.get("palier-3_menus"));
        assertEquals("palier", retours.get("classement_palier"));
        assertEquals("palier", retours.get("wiki-valeurs_palier"));
        assertEquals("menus", retours.get("boutique_menus"));
        assertEquals("boutique:", retours.get("boutique-minerais-coal"));
        assertEquals("", retours.get("aide"));
        assertEquals("aide", retours.get("palier-3_aide"));
        assertEquals("aide", retours.get("wiki-valeurs_aide"));
        assertEquals("", retours.get("journal-1-village"));     // /journal tape dans le chat
        assertEquals("menus", retours.get("journal-1-village_menus"));
        assertEquals("journal", retours.get("wiki-personnage-lysa_journal"));
        assertEquals("wiki:personnages", retours.get("wiki-personnage-lysa"));
        assertEquals("", retours.get("dialogue-1-reveil-lysa-2"));
        for (String page : retours.keySet()) {
            String ici = page;
            for (int pas = 0; !retours.get(ici).isEmpty(); pas++) {
                assertTrue(pas < 9, page);
                String a = retours.get(ici);
                ici = a.equals("boutique:") ? "boutique" : a.equals("journal") ? "journal-1-reveil" : a.startsWith("wiki:") ? PagesWiki.nom(a.substring(5)) : a.startsWith("tutoriel:") ? PagesHtml.etape(Integer.parseInt(a.substring(9))) : a.equals("palier") ? "palier-1" : a;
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
        List<String> l = MenuGenerateur.gains(g.niveau(5), g.niveau(6), 1234, 5, r.wiki().minerais(), r.generateur());
        assertEquals(List.of("Fer : 16 → 19", "Redstone : 5 → 6", "Lapis : 4 → 5", "Or : 5 → 9", "Diamant : 2, nouveau", "`Prix : $20 000`", "Ton argent : $1 234"), l);
        assertEquals("`S'ouvre au palier 5 de ton île`", MenuGenerateur.gains(g.niveau(5), g.niveau(6), 1234, 4, r.wiki().minerais(), r.generateur()).getLast());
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
        assertEquals(List.of(9, 11, 13, 15, 17, 18, 20, 22, 24, 26), Coffres.cases(10, 5));
        assertEquals(List.of(9, 11, 13, 15, 17, 19, 21, 23, 25), Coffres.cases(9, 5));
        for (int n = 1; n <= 12; n++) {
            List<Integer> c = Coffres.cases(n);
            assertEquals(n, new HashSet<>(c).size());
            assertTrue(c.getLast() < 45);
        }
    }

    /** Une barre pleine veut dire que sa condition est remplie, et l'inverse. */
    @Test
    void chaqueConditionASaBarre() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        assertEquals("1/2 10/10", barres(r, vue(r, 1, 9, 1, 0)));           // le defaut signale en jeu : ile au niveau, generateur en retard
        assertEquals("2/2 8/10", barres(r, vue(r, 1, 4, 2, 0)));
        assertEquals("9/10 10/10", barres(r, vue(r, 9, 600, 8, 299_999)));
        for (int palier = 1; palier < 10; palier++) {
            for (int niveau : new int[] {0, 4, 63, 499, 5_000}) for (int g = 1; g <= 8; g++) for (long argent : new long[] {0, 149_999, 300_000, 4_000_000_000_000L}) {
                var v = vue(r, palier, niveau, g, argent);
                for (var m : v.suivant().conditions()) assertEquals(!v.manques().contains(m), Valeurs.pleins(v, m) == Valeurs.crans(v.suivant(), m), palier + " " + niveau + " " + g + " " + argent + " " + m);
            }
        }
    }

    private static String barres(Reglages r, Paliers.Vue v) {
        var x = Valeurs.palier(v, r.palier());
        return String.join(" ", v.suivant().conditions().stream().map(m -> {
            int n = Valeurs.crans(v.suivant(), m);
            return java.util.stream.IntStream.rangeClosed(1, n).filter(i -> "plein".equals(x.get(Valeurs.cran(m, i)))).count() + "/" + n;
        }).toList());
    }

    /** Suit le curseur du texte comme le jeu : chaque piece doit tomber sur sa case, et le titre rester a sa place. */
    @Test
    void lesPiecesTombentSurLeursCases() throws Exception {
        String glyphes = Files.readString(Path.of("../serveur/plugins/Nexo/glyphs/glyphara_pieces.yml"));
        var pieces = List.of(new FondNexo.Piece("case", 10, 1), new FondNexo.Piece("case", 11, 1), new FondNexo.Piece("case", 16, 1), new FondNexo.Piece("case_sombre", 0, 1),
                new FondNexo.Piece("bouton_retour", 45, 3), new FondNexo.Piece("bouton_palier", 48, 6));
        int x = 8, i = 0;
        for (var m = java.util.regex.Pattern.compile("<(shift|glyph):([^>]+)>").matcher(FondNexo.balises(pieces)); m.find(); ) {
            if (m.group(1).equals("shift")) {
                x += Integer.parseInt(m.group(2));
                continue;
            }
            var p = pieces.get(i++);
            assertEquals(7 + 18 * (p.ou() % 9), x, m.group(2));
            assertTrue(glyphes.contains("\n" + m.group(2) + ":\n"), m.group(2));
            assertTrue(glyphes.contains(m.group(2) + ":\n  texture: glyphara:gui/" + p.nom() + "\n  font: glyphara:gui\n  ascent: " + (13 - 17 - 18 * (p.ou() / 9)) + "\n  height: 18\n"), m.group(2));
            var image = javax.imageio.ImageIO.read(Path.of("../serveur/plugins/Nexo/pack/assets/glyphara/textures/gui/" + p.nom() + ".png").toFile());
            assertEquals(36 * p.cases(), image.getWidth(), p.nom());
            x += image.getWidth() / 2 + 1;
        }
        assertEquals(pieces.size(), i);
        assertEquals(8, x);
        for (int n = 3; n <= 6; n++) for (int k = 0; k < 4; k++) assertTrue(glyphes.contains("\n" + FondNexo.fenetre(n) + "_" + k + ":"), n + "_" + k);
    }

    /** Les fonds sont dans le pack de Nexo : celui de MC GUI ne dit rien d'eux. */
    @Test
    void leFondDependDuPackDeNexo() {
        java.util.UUID nexo = new java.util.UUID(0, 1), mcgui = new java.util.UUID(0, 2);
        assertTrue(PackNexo.selon(Map.of(nexo, Status.SUCCESSFULLY_LOADED, mcgui, Status.DECLINED), nexo, null, true));
        assertFalse(PackNexo.selon(Map.of(nexo, Status.FAILED_DOWNLOAD, mcgui, Status.SUCCESSFULLY_LOADED), nexo, null, true));
        assertTrue(PackNexo.selon(Map.of(mcgui, Status.DECLINED), nexo, Status.SUCCESSFULLY_LOADED, true));
        assertFalse(PackNexo.selon(Map.of(mcgui, Status.SUCCESSFULLY_LOADED), nexo, Status.FAILED_DOWNLOAD, true));
        assertTrue(PackNexo.selon(Map.of(), null, null, true));
        assertFalse(PackNexo.selon(Map.of(), null, null, false));
    }

    @Test
    void uneCommandeNEstJamaisCoupee() {
        List<String> l = Coffres.lignes("Agrandis ton île avec `/is upgrade` puis invite un ami avec `/is invite pseudo` : il te rejoint.", 38);
        assertTrue(l.stream().allMatch(x -> x.chars().filter(c -> c == '`').count() % 2 == 0), l.toString());
        assertTrue(l.stream().noneMatch(x -> x.startsWith(":")), l.toString());
    }
}
