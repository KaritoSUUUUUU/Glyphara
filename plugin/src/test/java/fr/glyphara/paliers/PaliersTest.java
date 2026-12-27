package fr.glyphara.paliers;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import fr.glyphara.donnees.Donnees;
import fr.glyphara.iles.Generateur;
import fr.glyphara.iles.IleDepart;
import fr.glyphara.iles.Iles;
import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
import fr.glyphara.paliers.Paliers.Classement;
import fr.glyphara.paliers.Paliers.Passage;
import fr.glyphara.paliers.Paliers.Rang;
import fr.glyphara.paliers.ReglagesPaliers.Manque;

public class PaliersTest {
    public static final List<UUID> ILES = java.util.stream.IntStream.range(0, 12).mapToObj(i -> new UUID(0, i + 1)).toList();
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final long LUNDI = ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, PARIS).toInstant().toEpochMilli(), JOUR = 86_400_000L;
    @TempDir
    Path dossier;

    /** Des pseudos de 16 lettres et des nombres longs : le pire cas d'une ligne. */
    public static Classement classement() {
        List<Rang> n = new ArrayList<>(), s = new ArrayList<>();
        String[] noms = {"Brindille", "WWWWWWWWWWWWWWWW", "Karito", "Lanterne", "Moussu", "Obsidia", "Cairn", "Silex_", "Fougere", "Argile", "Lichen", "Roseau"};
        for (int i = 0; i < 12; i++) n.add(new Rang(ILES.get(i), noms[i], 10 - i / 2, i == 0 ? 12_345 : 400 - 30 * i));
        for (int i = 0; i < 7; i++) s.add(new Rang(ILES.get(11 - i), noms[11 - i], 4, 41 - 5 * i));
        return new Classement(n, s);
    }

    /** Un classement ordinaire, pour les apercus. L'ile du joueur est celle de Karito. */
    public static Classement exemple() {
        List<Rang> n = new ArrayList<>(), s = new ArrayList<>();
        String[] noms = {"Brindille", "Tessère", "Vieux_Galet", "Lanterne", "Moussu", "Obsidia", "Cairn", "Silex_", "Fougère", "Argile", "Karito", "Roseau"};
        int[] niveaux = {347, 291, 264, 218, 187, 152, 139, 118, 96, 84, 63, 29}, paliers = {9, 8, 8, 8, 7, 7, 7, 6, 6, 6, 5, 4}, gagnes = {24, 16, 9, 5, 11, 6, 41, 3, 2, 33, 27, 15};
        for (int i = 0; i < 12; i++) {
            n.add(new Rang(ILES.get(i), noms[i], paliers[i], niveaux[i]));
            s.add(new Rang(ILES.get(i), noms[i], paliers[i], gagnes[i]));
        }
        s.sort(java.util.Comparator.comparingInt(Rang::valeur).reversed());
        return new Classement(n, s);
    }

    private static Reglages reglages() throws Exception {
        return Reglages.lire(ReglagesTest::jar);
    }

    // ------------------------------------------------------------------------------------------ valeurs
    @Test
    void lesSeuilsLimitentLEmpilement() throws Exception {
        ReglagesValeurs v = reglages().valeurs();
        assertEquals(0, v.points(Map.of()));
        assertEquals(1000, v.points(Map.of(Material.COBBLESTONE, 1000L)));
        assertEquals(1500, v.points(Map.of(Material.COBBLESTONE, 2000L)));
        assertEquals(3000, v.points(Map.of(Material.COBBLESTONE, 5000L)));
        assertEquals(3000, v.points(Map.of(Material.COBBLESTONE, 1_000_000L)));
        assertEquals(0, v.points(Map.of(Material.DIRT, 500L, Material.DIAMOND_ORE, 64L)));
        assertEquals(3, v.niveau(Map.of(Material.EMERALD_BLOCK, 1L, Material.COBBLESTONE, 99L)));
        assertEquals(4, v.niveau(Map.of(Material.DIAMOND_BLOCK, 2L)));      // le palier 2 demande un niveau 5
    }

    /** Seize couleurs de laine ne valent pas seize plafonds, et toutes les essences de bois se valent. */
    @Test
    void lesVariantesPartagentLeMemePlafond() throws Exception {
        ReglagesValeurs v = reglages().valeurs();
        assertEquals(v.points(Map.of(Material.WHITE_WOOL, 6000L)), v.points(Map.of(Material.RED_WOOL, 3000L, Material.BLUE_WOOL, 3000L)));
        for (Material m : List.of(Material.ACACIA_LOG, Material.BIRCH_LOG, Material.OAK_LOG)) assertEquals(40, v.points(Map.of(m, 10L)), m.name());
        assertEquals(340, v.points(Map.of(Material.DAMAGED_ANVIL, 1L)));
    }

    @Test
    void uneErreurDeReglageEstRefusee() {
        for (String[] x : new String[][] {{"paliers.yml", "niveau: 12, ", "niveau: 3, ", "palier precedent"}, {"paliers.yml", "generateur: 4, ", "generateur: 6, ", "personne ne peut passer"},
                {"paliers.yml", "chapitre: 11", "chapitre: 7", "chapitre"}, {"paliers.yml", ", chapitre: 30", "", "chapitre"},
                {"paliers.yml", "rayon: 60,  membres: 6", "rayon: 40,  membres: 6", "perdraient du terrain"}, {"valeurs.yml", "seuils: [1000, 5000]", "seuils: [5000, 1000]", "croissants"},
                {"valeurs.yml", "HOPPER: 60", "HOPPER: beaucoup", "nombre de points"}, {"valeurs.yml", "  BEACON: \"Balise\"", "", "noms.BEACON"}}) {
            ErreurReglages e = assertThrows(ErreurReglages.class, () -> Reglages.lire(f -> {
                String s = ReglagesTest.jar(f);
                if (!f.equals(x[0])) return s;
                assertTrue(s.contains(x[1]), x[1]);
                return s.replace(x[1], x[2]);
            }));
            assertTrue(String.join("\n", e.erreurs()).contains(x[3]), x[3] + " dans " + e.erreurs());
        }
    }

    // ------------------------------------------------------------------------------------------ paliers
    /** Un plugin d'iles en memoire, avec une seule ile par joueur. */
    private static final class FaussesIles implements Iles {
        final Map<UUID, Map<Material, Long>> blocs = new HashMap<>();
        final Map<UUID, String> tailles = new HashMap<>();
        final List<UUID> recomptees = new ArrayList<>();
        UUID ile;
        int generateur = 1;
        long argent;
        boolean droit = true;

        void blocs(UUID u, long cobble) {
            blocs.put(u, Map.of(Material.EMERALD_BLOCK, cobble));
        }

        @Override
        public void suivre(Map<String, Integer> blocs, int parNiveau) { }

        @Override public boolean aUneIle(Player p) { return ile != null; }
        @Override public boolean creer(Player p, IleDepart i) { return false; }
        @Override public void aller(Player p) { }
        @Override public boolean estMondeIle(World w) { return true; }
        @Override public Generateur generateur() { return new Generateur(List.of()); }
        @Override public int niveauGenerateur(Player p) { return generateur; }
        @Override public Amelioration ameliorerGenerateur(Player p) { return Amelioration.REFUSEE; }
        @Override public List<Player> equipe(Player p) { return List.of(); }
        @Override public Etat etat(Player p) { return ile == null ? null : new Etat(ile, "Chef", blocs.get(ile), 1); }
        @Override public List<Etat> toutes() { return blocs.entrySet().stream().map(e -> new Etat(e.getKey(), "Chef" + e.getKey().getLeastSignificantBits(), e.getValue(), 1)).toList(); }
        @Override public void agrandir(UUID i, int rayon, int membres) { tailles.put(i, rayon + "/" + membres); }
        @Override public void recompter(UUID i, Runnable fini) { recomptees.add(i); fini.run(); }
        @Override public boolean peutAmeliorer(Player p) { return droit; }
        @Override public boolean prendreCentimes(Player p, long n) { if (argent * 100 < n) return false; argent -= n / 100; return true; }
        @Override public long centimes(Player p) { return argent * 100; }
        @Override public boolean donnerCentimes(Player p, long n) { argent += n / 100; return true; }
    }

    private Donnees base() throws Exception {
        return new Donnees(new File(dossier.toFile(), "g.db"), PARIS);
    }

    private Paliers service(Reglages r, FaussesIles i, Donnees d) {
        return new Paliers(r::paliers, r::valeurs, i, d, PARIS, Logger.getAnonymousLogger());
    }

    @Test
    void unPalierDemandeToutEtNeSePayeQuUneFois() throws Exception {
        Reglages r = reglages();
        FaussesIles i = new FaussesIles();
        try (Donnees d = base()) {
            Paliers p = service(r, i, d);
            assertNull(p.vue(null));
            assertEquals(Passage.SANS_ILE, p.passer(null));
            i.ile = ILES.getFirst();
            i.blocs(i.ile, 0);
            p.creee(null);
            assertEquals("25/4", i.tailles.get(i.ile));
            assertEquals(List.of(Manque.GENERATEUR, Manque.NIVEAU), p.vue(null).manques());
            assertEquals(Passage.PAS_PRET, p.passer(null));
            i.blocs(i.ile, 2);      // niveau 7
            i.generateur = 2;
            i.droit = false;
            assertEquals(Passage.SANS_DROIT, p.passer(null));
            i.droit = true;
            assertEquals(Passage.FAIT, p.passer(null));
            assertEquals(Passage.PAS_PRET, p.passer(null));
            assertEquals(2, p.palier(i.ile));
            assertEquals("30/4", i.tailles.get(i.ile));
        }
        try (Donnees d = base()) {      // et il survit a un redemarrage
            assertEquals(2, service(r, i, d).palier(i.ile));
        }
    }

    /** Table du plan, section 3.13. Aucun chapitre n'est sorti : la cle est lue, et ne bloque personne. */
    @Test
    void leChapitreEstPretMaisSansEffet() throws Exception {
        ReglagesPaliers r = reglages().paliers();
        assertEquals(List.of(1, 2, 3, 5, 8, 11, 15, 20, 25, 30), r.paliers().stream().map(ReglagesPaliers.Palier::chapitre).toList());
        for (var p : r.paliers()) assertEquals(List.of(), ReglagesPaliers.manques(p, p.niveau(), p.generateur(), p.prix()));
    }

    /** Le tableau de droite va de 0 a 99 XP, quel que soit le nombre de points par niveau. */
    @Test
    void lesPointsFontLeNiveauEtLXp() throws Exception {
        assertEquals(new Paliers.Progres(0, 0), Paliers.Progres.de(0, 100));
        assertEquals(new Paliers.Progres(12, 45), Paliers.Progres.de(1245, 100));
        assertEquals(new Paliers.Progres(4, 98), Paliers.Progres.de(1245, 250));
        Reglages r = reglages();
        FaussesIles i = new FaussesIles();
        try (Donnees d = base()) {
            Paliers p = service(r, i, d);
            assertNull(p.progres(null));
            i.ile = ILES.getFirst();
            i.blocs.put(i.ile, Map.of(Material.EMERALD_BLOCK, 1L, Material.COBBLESTONE, 45L));
            assertEquals(new Paliers.Progres(3, 72), p.progres(null));      // 745 points
            assertEquals(3, p.vue(null).niveau());
        }
    }

    @Test
    void lesDeuxDerniersPaliersCoutentDeLArgent() throws Exception {
        Reglages r = reglages();
        FaussesIles i = new FaussesIles();
        i.ile = ILES.getFirst();
        i.blocs(i.ile, 900);
        i.generateur = 8;
        try (Donnees d = base()) {
            Paliers p = service(r, i, d);
            for (int n = 2; n <= 8; n++) assertEquals(Passage.FAIT, p.passer(null), "palier " + n);
            i.argent = 149_999;
            assertEquals(Passage.PAS_PRET, p.passer(null));
            assertEquals(149_999, i.argent);
            i.argent = 450_000;
            assertEquals(Passage.FAIT, p.passer(null));
            assertEquals(Passage.FAIT, p.passer(null));
            assertEquals(0, i.argent);
            assertNull(p.vue(null).suivant());
            assertEquals(Passage.PAS_PRET, p.passer(null));
            assertEquals("100/8", i.tailles.get(i.ile));
        }
    }

    // ------------------------------------------------------------------------------------------ classement
    @Test
    void laSemaineCommenceLundiAQuatreHeures() {
        long lundi3h = ZonedDateTime.of(2026, 12, 21, 3, 59, 0, 0, PARIS).toInstant().toEpochMilli();
        assertEquals(Paliers.semaine(LUNDI, PARIS), Paliers.semaine(lundi3h + 60_000, PARIS));
        assertEquals(Paliers.semaine(LUNDI, PARIS) - 7, Paliers.semaine(lundi3h, PARIS));
        assertEquals(Paliers.semaine(LUNDI, PARIS), Paliers.semaine(LUNDI + 6 * JOUR, PARIS));
    }

    @Test
    void cacherSesBlocsNeFaitRienGagner() throws Exception {
        Reglages r = reglages();
        FaussesIles i = new FaussesIles();
        UUID a = ILES.get(0), b = ILES.get(1);
        i.blocs(a, 20);     // niveau 70
        i.blocs(b, 40);
        try (Donnees d = base()) {
            Paliers p = service(r, i, d);
            long maintenant = System.currentTimeMillis();
            p.rafraichir(maintenant);
            assertEquals(List.of(b, a), p.classement().niveaux().stream().map(Rang::ile).toList());
            assertEquals(List.of(), p.classement().semaine());      // deja la avant les paliers : recomptees, pas gagnees
            assertEquals(java.util.Set.of(a, b), new java.util.HashSet<>(i.recomptees));
            assertEquals(2, i.recomptees.size());
            i.blocs(a, 60);
            p.rafraichir(maintenant);
            assertEquals(List.of(140), p.classement().semaine().stream().map(Rang::valeur).toList());
            i.blocs(a, 10);         // caches avant lundi, reposes apres
            p.rafraichir(maintenant + 7 * JOUR);
            i.blocs(a, 60);
            p.rafraichir(maintenant + 7 * JOUR);
            assertEquals(List.of(), p.classement().semaine());
            i.blocs(a, 62);
            p.rafraichir(maintenant + 7 * JOUR);
            assertEquals(List.of(7), p.classement().semaine().stream().map(Rang::valeur).toList());
            assertEquals(1, Classement.place(p.classement().niveaux(), a));
            assertEquals(0, Classement.place(p.classement().niveaux(), ILES.get(5)));
            p.supprimee(a);
            assertEquals(1, p.palier(a));
        }
    }

    /** De 100 a 200 points par niveau : une ile ne doit pas rester bloquee sous un record mesure a l'ancienne echelle. */
    @Test
    void changerLEchelleNeFigePasLeClassementDeLaSemaine() throws Exception {
        Reglages neuf = reglages(), ancien = Reglages.lire(f -> ReglagesTest.jar(f).replace("points-par-niveau: 200", "points-par-niveau: 100"));
        assertNotEquals(neuf.valeurs().empreinte(), ancien.valeurs().empreinte());
        FaussesIles i = new FaussesIles();
        UUID a = i.ile = ILES.getFirst();
        i.generateur = 2;
        i.blocs(a, 20);
        long maintenant = System.currentTimeMillis();
        try (Donnees d = base()) {
            Paliers p = service(ancien, i, d);
            p.rafraichir(maintenant);
            assertEquals(140, p.classement().niveaux().getFirst().valeur());
            assertEquals(Passage.FAIT, p.passer(null));
        }
        i.recomptees.clear();
        try (Donnees d = base()) {
            Paliers p = service(neuf, i, d);
            p.rafraichir(maintenant);
            assertEquals(List.of(a), i.recomptees);
            assertEquals(70, p.classement().niveaux().getFirst().valeur());
            assertEquals(List.of(), p.classement().semaine());
            assertEquals(2, p.palier(a));       // un palier passe reste acquis
            i.blocs(a, 22);
            p.rafraichir(maintenant);
            assertEquals(List.of(7), p.classement().semaine().stream().map(Rang::valeur).toList());
            assertEquals(1, i.recomptees.size());
        }
    }
}
