package fr.glyphara.wiki;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;

public class WikiTest {
    private static final java.util.function.Predicate<Fiche> TOUT = f -> true;
    private static final Path LOT = Path.of("../livraisons/lot2-generateur-wiki/volume/plugins/SuperiorSkyblock2/modules/upgrades/config.yml");

    /** Les niveaux livres a SuperiorSkyblock2. En jeu, ils viennent de son API. */
    public static Generateur generateur() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LOT));
        var s = y.getConfigurationSection("upgrades.generator-rates");
        List<Generateur.Niveau> l = new ArrayList<>();
        for (String n : s.getKeys(false)) {
            Map<Material, Integer> t = new HashMap<>();
            var taux = s.getConfigurationSection(n + ".generator-rates.normal");
            for (String m : taux.getKeys(false)) t.put(Material.valueOf(m), taux.getInt(m));
            l.add(new Generateur.Niveau(Integer.parseInt(n), (long) s.getDouble(n + ".price"), t));
        }
        return new Generateur(l);
    }

    public static Wiki wiki(Reglages r) throws Exception {
        return Wiki.faire(r, generateur(), m -> m == Material.COBBLESTONE ? "bois" : "pierre");
    }

    private static Wiki wiki() throws Exception {
        return wiki(Reglages.lire(ReglagesTest::jar));
    }

    @Test
    void leGenerateurLivreEstCeluiDuPlan() throws Exception {
        Generateur g = generateur();
        assertEquals(List.of(), g.problemes());
        assertEquals(List.of(500L, 1500L, 4500L, 9000L, 20000L, 50000L, 100000L, 0L), g.niveaux().stream().map(Generateur.Niveau::prixSuivant).toList());
        Map<Material, Double> valeur = Map.of(Material.COBBLESTONE, .5, Material.COAL_ORE, 2., Material.COPPER_ORE, 2., Material.IRON_ORE, 5., Material.REDSTONE_ORE, 3.,
                Material.LAPIS_ORE, 3., Material.GOLD_ORE, 8., Material.DIAMOND_ORE, 25., Material.EMERALD_ORE, 40.);
        double[] plan = {.57, .74, 1.13, 1.47, 2.06, 3.00, 4.22, 5.72};
        for (Generateur.Niveau n : g.niveaux()) {
            double v = n.taux().entrySet().stream().mapToDouble(e -> e.getValue() * valeur.get(e.getKey())).sum() / 100;
            assertEquals(plan[n.numero() - 1], v, .0101, "niveau " + n.numero());
        }
    }

    /** Un element oublie, sans description, sans image ou sans nom bloque la compilation. */
    @Test
    void leWikiEstComplet() throws Exception {
        Wiki w = wiki();
        assertEquals(List.of(), w.problemes());
        assertEquals(List.of("iles", "personnages", "paliers", "generateur", "minerais", "valeurs", "premiers-pas", "commandes"), w.categories().stream().map(Wiki.Categorie::cle).toList());
        assertEquals(List.of(3, 6, 10, 8, 9, 5, 8, 4), w.categories().stream().map(c -> c.fiches().size()).toList());
    }

    @Test
    void lesPaliersEtLesValeursDisentCeQueDisentLesReglages() throws Exception {
        Wiki w = wiki();
        Fiche autel = w.aller("autel").fiche(), arche = w.aller("arche").fiche(), metaux = w.aller("valeur-metaux").fiche();
        assertEquals(List.of("Autel", "Île niv. 45, gén. 5"), List.of(autel.titre(), autel.court()));
        assertEquals(List.of("Ton île fait 101 × 101 blocs.", "Ton équipe compte jusqu'à 6 membres.", "Tu peux acheter le générateur niveau 6."), autel.faits());
        assertEquals("Il demande une île niveau 320, un générateur niveau 8 et $150 000.", arche.texte());
        assertEquals(2, arche.faits().size());
        assertEquals("4 000 points", metaux.objets().getLast().valeur());
        assertEquals("1 point", w.aller("valeur-pierre").fiche().objets().getFirst().valeur());
        assertEquals("200 points font un niveau d'île", metaux.detail());
        assertEquals(List.of("autel"), w.chercher("autel", TOUT).stream().map(Fiche::cle).toList());
    }

    /** /aide promet toutes les commandes des joueurs : une commande ajoutee a plugin.yml et oubliee ici bloque la compilation. */
    @Test
    void lAideConnaitToutesNosCommandes() throws Exception {
        ReglagesAide a = Reglages.lire(ReglagesTest::jar).aide();
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(ReglagesTest.jar("plugin.yml"));
        for (String c : y.getConfigurationSection("commands").getKeys(false)) {
            assertTrue(y.isConfigurationSection("permissions.glyphara." + c) || y.getConfigurationSection("permissions").getKeys(false).contains("glyphara." + c) || c.equals("glyphara"), c + " sans permission");
            if (!c.equals("glyphara")) assertNotNull(a.commande("/" + c), "/" + c + " manque dans textes/aide.yml");
        }
        assertEquals(List.of("Île", "Progression", "Économie", "Aide"), a.groupes().stream().map(ReglagesAide.Groupe::nom).toList());
        assertEquals("taper:/is invite", a.commande("/is invite").faire());
        assertEquals("wiki:valeurs", a.commande("/valeurs").faire());
        assertNull(a.commande("/op"));
        assertFalse(a.groupes().getLast().cliquables().contains(a.commande("/aide")));
    }

    @Test
    void unMineraiSansFicheEstSignale() throws Exception {
        Generateur g = new Generateur(List.of(new Generateur.Niveau(1, 0, Map.of(Material.COBBLESTONE, 99, Material.ANCIENT_DEBRIS, 1))));
        Wiki w = Wiki.faire(Reglages.lire(ReglagesTest::jar), g, m -> "bois");
        assertTrue(w.problemes().stream().anyMatch(x -> x.contains("ANCIENT_DEBRIS")), w.problemes().toString());
    }

    @Test
    void sansGenerateurLeResteDuWikiMarche() throws Exception {
        Wiki w = Wiki.faire(Reglages.lire(ReglagesTest::jar), new Generateur(List.of()), m -> "bois");
        assertEquals(List.of("iles", "personnages", "paliers", "valeurs", "premiers-pas", "commandes"), w.categories().stream().map(Wiki.Categorie::cle).toList());
    }

    /** Le nom d'un personnage pas encore croise ne sort ni de la recherche, ni de Tab. */
    @Test
    void unPersonnageInconnuNeSeTrouvePas() throws Exception {
        Wiki w = wiki();
        java.util.function.Predicate<Fiche> sansBram = f -> !f.cle().equals("personnage-bram");
        assertEquals(List.of("personnage-bram"), w.chercher("Bram", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(List.of(), w.chercher("Bram", sansBram));
        assertTrue(w.cles(TOUT).contains("personnage-bram"));
        assertFalse(w.cles(sansBram).contains("personnage-bram"));
        assertTrue(w.cles(sansBram).contains("personnage-lysa"));
        assertNull(w.aller("personnage-grelot"), "Grelot n'a pas de fiche : personne ne sait ce qu'il est");
    }

    @Test
    void laRechercheComprendLesAccentsEtLesCommandes() throws Exception {
        Wiki w = wiki();
        assertEquals(List.of("fer"), w.chercher("Fer", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(List.of("emeraude"), w.chercher("ÉMERAUDE", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(List.of("commandes-ile"), w.chercher("/is invite", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(List.of("commandes-economie"), w.chercher("vendre", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(List.of("commandes-progression"), w.chercher("/generateur", TOUT).stream().map(Fiche::cle).toList());
        assertEquals(8, w.chercher("niveau", TOUT).stream().filter(f -> f.cle().startsWith("niveau-")).count());
        assertEquals(List.of(), w.chercher("dragon", TOUT));
        assertEquals(List.of(), w.chercher("!?", TOUT));
        assertEquals("fer", w.aller("fer").fiche().cle());
        assertNull(w.aller("fer").fiche().barres().stream().filter(b -> w.aller(b.lien()) == null).findAny().orElse(null));
    }
}
