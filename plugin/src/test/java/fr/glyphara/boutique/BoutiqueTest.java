package fr.glyphara.boutique;

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
import fr.glyphara.noyau.Textes;

public class BoutiqueTest {
    /** Les recettes de Minecraft 1.21.11, exportees d'un vrai serveur : « RESULTAT nombre|choix,choix|choix ». */
    private static List<Controle.Recette> recettes() throws Exception {
        try (var in = new BufferedReader(new InputStreamReader(BoutiqueTest.class.getResourceAsStream("/recettes-1.21.11.txt")))) {
            return in.lines().map(l -> {
                String[] m = l.split("\\|");
                List<Set<Material>> i = Arrays.stream(m).skip(1).map(c -> (Set<Material>) Arrays.stream(c.split(",")).map(Material::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(Material.class)))).toList();
                return new Controle.Recette(Material.valueOf(m[0].split(" ")[0]), Integer.parseInt(m[0].split(" ")[1]), i);
            }).toList();
        }
    }

    private static Reglages avec(String avant, String apres) throws Exception {
        return Reglages.lire(f -> {
            String s = ReglagesTest.jar(f);
            if (!f.equals("boutique.yml")) return s;
            assertTrue(s.contains(avant), avant);
            return s.replace(avant, apres);
        });
    }

    @Test
    void aucuneBoucleDArgent() throws Exception {
        assertTrue(recettes().size() > 1200);
        assertEquals(Map.of(), Controle.refus(Reglages.lire(ReglagesTest::jar).rayons(), recettes()));
    }

    private static Map<Material, String> refus(String avant, String apres) throws Exception {
        return Controle.refus(avec(avant, apres).rayons(), recettes());
    }

    private static final String CAROTTE = "CARROT: {nom: \"Carotte\", prix: 15";

    /** La regle, objet par objet : l'achat coute strictement plus que la vente, bonus de +15 % compris. */
    @Test
    void acheterPuisRevendreNeRapporteRien() throws Exception {
        // la carotte se vend 0,50 : 0,575 avec le bonus
        assertEquals("CARROT s'achete $0,50 et se vend $0,50 : l'achat doit couter plus que la vente, bonus de +15 % compris.", refus(CAROTTE, CAROTTE.replace("15", "0.5")).get(Material.CARROT));
        assertEquals(Set.of(Material.CARROT), refus(CAROTTE, CAROTTE.replace("15", "0.4")).keySet());
        assertEquals(Set.of(Material.CARROT), refus(CAROTTE, CAROTTE.replace("15", "0.57")).keySet());
        assertEquals(Set.of(), refus(CAROTTE, CAROTTE.replace("15", "0.58")).keySet());
        assertFalse(Controle.sur(115, 100));        // strictement : a egalite, on refuse
        assertTrue(Controle.sur(115.01, 100));
        var b = Reglages.lire(ReglagesTest::jar).rayons();
        b.achats().forEach((m, achat) -> {
            var a = b.ventes().get(m);
            if (a != null) assertTrue(achat > a.formes().get(m), m.name());
        });
    }

    /** Un prix refuse disparait des deux cotes, et le reste de la boutique ne bouge pas. */
    @Test
    void unPrixRefuseNEstPasCharge() throws Exception {
        var b = avec(CAROTTE, CAROTTE.replace("15", "0.5")).rayons();
        var sans = b.sans(Controle.refus(b, recettes()).keySet());
        assertFalse(sans.ventes().containsKey(Material.CARROT));
        assertFalse(sans.achats().containsKey(Material.CARROT));
        assertNull(sans.aller("recoltes-carrot"));
        assertEquals(b.nombre() - 2, sans.nombre());
        assertEquals(Map.of(), Controle.refus(sans, recettes()));
        // une forme refusee ne retire pas l'article, un rayon vide disparait
        assertEquals(Set.of(Material.COAL), b.sans(Set.of(Material.COAL_BLOCK)).aller("minerais-coal").article().formes().keySet());
        assertNull(b.sans(b.aller("arbres").rayon().articles().stream().map(ReglagesBoutique.Article::objet).collect(Collectors.toSet())).aller("arbres"));
    }

    @Test
    void uneBoucleCacheeDerriereDesRecettesEstTrouvee() throws Exception {
        // par une recette : neuf bles a 0,90 font une botte vendue 9
        assertEquals(Set.of(Material.WHEAT, Material.HAY_BLOCK), refus("WHEAT_SEEDS: {nom: \"Blé\", prix: 5", "WHEAT: {nom: \"Blé\", prix: 0.9").keySet());
        // a la main : une pasteque cassee donne jusqu'a neuf tranches vendues 0,20
        assertEquals(20., Controle.couts(Map.of(Material.MELON, 180L), List.of()).get(Material.MELON_SLICE));
        // en chaine : le cout suit toutes les recettes
        var r = List.of(new Controle.Recette(Material.OAK_PLANKS, 4, List.of(Set.of(Material.BAMBOO))), new Controle.Recette(Material.STICK, 4, List.of(Set.of(Material.OAK_PLANKS), Set.of(Material.OAK_PLANKS))),
                new Controle.Recette(Material.DIAMOND, 1, List.of(Set.of(Material.STICK, Material.BEDROCK))));
        assertEquals(250., Controle.couts(Map.of(Material.BAMBOO, 2000L), r).get(Material.DIAMOND));
        assertFalse(Controle.couts(Map.of(Material.BAMBOO, 2000L), r).containsKey(Material.BEDROCK));
        // un seau rendu ne coute rien ; vide a la main, il coute le prix de la lave
        var lave = Controle.couts(Map.of(Material.LAVA_BUCKET, 10_000L), List.of(new Controle.Recette(Material.COAL, 1, List.of(Set.of(Material.LAVA_BUCKET)))));
        assertEquals(0., lave.get(Material.COAL));
        assertEquals(10_000., lave.get(Material.BUCKET));
    }

    /** Un villageois paie une emeraude, soit $40, pour dix boules d'argile qui en coutent 10. */
    @Test
    void unTrocNeRemplacePasLeTravail() throws Exception {
        var b = Reglages.lire(ReglagesTest::jar).rayons();
        var couts = Controle.couts(b.achats(), recettes());
        assertTrue(Controle.troc(couts, b.ventes(), Map.of(Material.CLAY_BALL, 10), Material.EMERALD, 1));
        assertTrue(Controle.troc(couts, b.ventes(), Map.of(Material.GLASS_PANE, 11), Material.EMERALD, 1));
        assertFalse(Controle.troc(couts, b.ventes(), Map.of(Material.WHEAT, 20), Material.EMERALD, 1));            // il faut le cultiver
        assertFalse(Controle.troc(couts, b.ventes(), Map.of(Material.CLAY_BALL, 10), Material.BREAD, 6));          // ne se vend pas
        assertFalse(Controle.troc(couts, b.ventes(), Map.of(Material.EMERALD, 1), Material.REDSTONE, 2));
        assertFalse(Controle.troc(couts, b.ventes(), Map.of(Material.CLAY_BALL, 10, Material.ROTTEN_FLESH, 1), Material.EMERALD, 1));
    }

    @Test
    void laListeNoireSeLit() throws Exception {
        var b = Reglages.lire(ReglagesTest::jar).rayons();
        assertEquals(List.of("nexo:id", "glyphara:histoire"), b.interdits().stream().map(x -> x.marque().toString()).toList());
        var n = avec("  - \"nexo:id\" ", "  - DIAMOND\n  - \"nexo:id=premiere_rune\" ").rayons();
        assertEquals(Material.DIAMOND, n.interdits().get(0).objet());
        assertEquals("premiere_rune", n.interdits().get(1).valeur());
        assertEquals("DIAMOND a un prix, mais il est dans la liste jamais-vendre.", Controle.refus(n, recettes()).get(Material.DIAMOND));
        for (String faux : List.of("DIAMANT", "nexo", "Nexo:ID", "rune magique")) {
            assertTrue(assertThrows(ErreurReglages.class, () -> avec("  - \"nexo:id\" ", "  - \"" + faux + "\" ")).erreurs().getFirst().contains("jamais-vendre"), faux);
        }
    }

    /** Acheter des blocs a la boutique ne doit pas faire monter l'ile plus vite que miner et poser : environ 2 points par dollar. */
    @Test
    void leNiveauDIleNeSAchetePas() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        var couts = Controle.couts(r.rayons().achats(), recettes());
        r.valeurs().suivis().forEach((nom, points) -> {
            double cout = couts.getOrDefault(Material.valueOf(nom), Double.POSITIVE_INFINITY) / 100;
            assertTrue(points / cout <= 1.5, nom + " : " + points + " points pour $" + cout);
        });
    }

    @Test
    void lesPrixSuiventLePlan() throws Exception {
        var v = Reglages.lire(ReglagesTest::jar).rayons().ventes();
        // prix d'un minerai, d'apres le nombre moyen d'objets qu'il donne : section 3.2 du plan
        Map<Material, double[]> plan = Map.of(Material.COBBLESTONE, new double[] {1, .5}, Material.COAL, new double[] {1, 2}, Material.COPPER_INGOT, new double[] {3.5, 2}, Material.IRON_INGOT, new double[] {1, 5},
                Material.REDSTONE, new double[] {4.5, 3}, Material.LAPIS_LAZULI, new double[] {6.5, 3}, Material.GOLD_INGOT, new double[] {1, 8}, Material.DIAMOND, new double[] {1, 25}, Material.EMERALD, new double[] {1, 40});
        plan.forEach((m, x) -> assertEquals(x[1], x[0] * v.get(m).prix() / 100, x[1] * .11, m.name()));
        // un bloc de minerai vaut ses neuf objets : ni perte ni gain a compacter
        for (var e : Map.of(Material.COAL, Material.COAL_BLOCK, Material.COPPER_INGOT, Material.COPPER_BLOCK, Material.IRON_INGOT, Material.IRON_BLOCK, Material.REDSTONE, Material.REDSTONE_BLOCK,
                Material.LAPIS_LAZULI, Material.LAPIS_BLOCK, Material.GOLD_INGOT, Material.GOLD_BLOCK, Material.DIAMOND, Material.DIAMOND_BLOCK, Material.EMERALD, Material.EMERALD_BLOCK, Material.WHEAT, Material.HAY_BLOCK).entrySet()) {
            assertEquals(9 * v.get(e.getKey()).prix(), v.get(e.getKey()).formes().get(e.getValue()), e.getValue().name());
        }
    }

    @Test
    void lesPrixSEcriventAvecOuSansCentimes() {
        assertEquals(List.of("$20", "$20,50", "$0,05", "$12 345,60"), List.of(Textes.prix(2000), Textes.prix(2050), Textes.prix(5), Textes.prix(1_234_560)));
    }

    @Test
    void uneErreurDePrixEstRefusee() {
        for (String prix : List.of("0", "-5", "1.005", "gratuit", "2000000")) {
            var e = assertThrows(ErreurReglages.class, () -> avec("COAL: {nom: \"Charbon\", prix: 2,", "COAL: {nom: \"Charbon\", prix: " + prix + ","));
            assertTrue(e.erreurs().getFirst().contains("minerais") && e.erreurs().getFirst().contains("prix"), e.erreurs().toString());
        }
        assertTrue(assertThrows(ErreurReglages.class, () -> avec("COAL_BLOCK: 18", "IRON_INGOT: 18")).erreurs().getFirst().contains("present deux fois"));
        assertTrue(assertThrows(ErreurReglages.class, () -> avec("paquet: 1}", "paquet: 5}")).erreurs().getFirst().contains("paquet"));
    }

    @Test
    void onSeRetrouveDansLesRayons() throws Exception {
        var b = Reglages.lire(ReglagesTest::jar).rayons();
        assertNull(b.aller("").rayon());
        assertNull(b.aller("graines").article());
        assertEquals(Material.CARROT, b.aller("graines-carrot").article().objet());
        assertFalse(b.aller("graines-carrot").rayon().vente());
        assertTrue(b.aller("recoltes-carrot").rayon().vente());
        assertNull(b.aller("rien"));
        assertEquals(List.of(1), b.aller("terrain-lava_bucket").article().lots());
        assertEquals(List.of(1, 4, 16), b.aller("animaux-cow_spawn_egg").article().lots());
    }
}
