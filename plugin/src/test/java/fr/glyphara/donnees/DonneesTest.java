package fr.glyphara.donnees;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class DonneesTest {
    private static final long JOUR = 86_400_000L, T0 = 1_800_000_000_000L;
    @TempDir
    Path dossier;

    private Donnees ouvrir() throws Exception {
        return new Donnees(new File(dossier.toFile(), "g.db"), ZoneId.of("Europe/Paris"));
    }

    @Test
    void unJoueurEstRetrouveApresRedemarrage() throws Exception {
        UUID u = UUID.randomUUID();
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(u, "Ana", T0).join();
            assertTrue(j.nouveau);
            j.compter("MINE", "COBBLESTONE", 5);
            j.regles(1);
            j.enCoffre(true);
            assertTrue(j.etape("regles"));
            assertFalse(j.etape("regles"));
            d.ecrire(List.of(j.prelever(T0 + 60_000))).join();
            j.compter("MINE", "COBBLESTONE", 2);
            d.ecrire(List.of(j.prelever(T0 + 120_000)));        // pas attendu : close doit finir le travail
        }
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(u, "Ana", T0 + JOUR).join();
            assertFalse(j.nouveau);
            assertEquals(7, j.total("MINE", "COBBLESTONE"));
            assertEquals(1, j.regles());
            assertTrue(j.enCoffre());
            assertFalse(j.etape("regles"));
            assertEquals(7L, d.compteursDe("ana").join().get("MINE/COBBLESTONE"));
            assertNull(d.compteursDe("inconnu").join());
        }
    }

    /** Un joueur sans base, pour les tests des autres dossiers. */
    public static Joueur joueur(String nom) {
        return new Joueur(UUID.randomUUID(), nom, 1, true, false, false, 0);
    }

    /** Un responsable fait refaire une etape de l'histoire : ce qui est efface l'est aussi en base, meme refait dans la meme minute. */
    @Test
    void uneEtapeOublieeLEstAussiEnBase() throws Exception {
        UUID u = UUID.randomUUID();
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(u, "Ana", T0).join();
            for (String e : List.of("histoire/1/a", "histoire/1/b", "histoire/1/c")) j.etape(e);
            d.ecrire(List.of(j.prelever(T0 + 1))).join();
            j.oublier("histoire/1/a");
            j.oublier("histoire/1/b");
            assertTrue(j.etape("histoire/1/b"));
            j.etape("histoire/1/d");
            j.oublier("histoire/1/d");
            d.ecrire(List.of(j.prelever(T0 + 2))).join();
        }
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(u, "Ana", T0 + JOUR).join();
            assertEquals(List.of(false, true, true, false), java.util.stream.Stream.of("a", "b", "c", "d").map(e -> j.aEtape("histoire/1/" + e)).toList());
        }
    }

    @Test
    void unGainNEstPreleveQuUneFois() throws Exception {
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(UUID.randomUUID(), "Bo", T0).join();
            j.compter("BOIS", "OAK_LOG", 3);
            assertEquals(3L, j.prelever(T0).gains().get("BOIS/OAK_LOG"));
            assertTrue(j.prelever(T0).gains().isEmpty());
            assertEquals(3, j.total("BOIS", "OAK_LOG"));
        }
    }

    /** Dix clics sur un niveau verrouille : un message toutes les cinq secondes, et un autre refus n'attend pas. */
    @Test
    void leMemeRefusNeRemplitPasLeChat() throws Exception {
        try (Donnees d = ouvrir()) {
            Joueur j = d.arriver(UUID.randomUUID(), "Bo", T0).join();
            assertTrue(j.redire("palier 2", T0));
            for (int i = 1; i < 20; i++) assertFalse(j.redire("palier 2", T0 + i * 250));
            assertTrue(j.redire("palier 3", T0 + 300));
            assertTrue(j.redire("palier 2", T0 + Joueur.SILENCE));
            assertFalse(j.redire("palier 2", T0 + Joueur.SILENCE + 1));
        }
    }

    @Test
    void uneIleEstRetrouveeApresRedemarrage() throws Exception {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        FicheIle f = new FicheIle(a, 3, 20_000, 12, 15, -77);
        try (Donnees d = ouvrir()) {
            assertTrue(d.iles().join().isEmpty());
            d.ecrireIles(List.of(f, new FicheIle(b, 1, 20_000, 0, 0, 0))).join();
            d.ecrireIles(List.of(f.palier(4)));
            d.oublierIle(b);
        }
        try (Donnees d = ouvrir()) {
            assertEquals(java.util.Map.of(a, f.palier(4)), d.iles().join());
        }
    }

    /** Le plugin 1.1 relit une base ecrite par celui-ci : sans cela, le retour arriere automatique serait impossible. */
    @Test
    void lAncienPluginPeutEncoreLireLaBase() throws Exception {
        ouvrir().close();
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + dossier.resolve("g.db")); var r = c.createStatement().executeQuery("PRAGMA user_version")) {
            assertEquals(1, r.getInt(1));
        }
    }

    @Test
    void laRetentionNeCompteQueCeuxQuiOntEuLeTempsDeRevenir() throws Exception {
        try (Donnees d = ouvrir()) {
            UUID fidele = UUID.randomUUID(), perdu = UUID.randomUUID();
            Joueur j = d.arriver(fidele, "Fidele", T0).join();
            d.ecrire(List.of(j.prelever(T0 + 600_000))).join();
            d.arriver(perdu, "Perdu", T0).join();
            d.arriver(fidele, "Fidele", T0 + JOUR).join();
            d.arriver(UUID.randomUUID(), "Neuf", T0 + JOUR).join();
            var m = d.mesurer(T0 + JOUR).join();
            assertEquals(3, m.joueurs());
            assertEquals(new Donnees.Retour(1, 2, 1), m.retours().get(0));
            assertEquals(new Donnees.Retour(7, 0, 0), m.retours().get(1));
            assertEquals(10, m.minutesMoyennes());
        }
    }
}
