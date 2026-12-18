package fr.glyphara.donnees;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DonneesTest {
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
