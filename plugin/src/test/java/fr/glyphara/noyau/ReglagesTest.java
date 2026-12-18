package fr.glyphara.noyau;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

public class ReglagesTest {
    public static String jar(String f) throws IOException {
        try (var in = ReglagesTest.class.getResourceAsStream("/" + f)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String erreurs(String fichier, String avant, String apres) {
        ErreurReglages e = assertThrows(ErreurReglages.class, () -> Reglages.lire(f -> {
            String s = jar(f);
            if (f.equals(fichier)) {
                assertTrue(s.contains(avant), avant);
                s = s.replace(avant, apres);
            }
            return s;
        }));
        return String.join("\n", e.erreurs());
    }

    @Test
    void lesReglagesLivresSontValides() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        assertEquals(3, r.iles().size());
        assertEquals(8, r.tutoriel().entrees().size());
        assertTrue(r.garderInventaire());
        assertTrue(r.ouvrirRegles());
    }

    @Test
    void uneErreurNommeLeFichierEtLaCle() {
        String e = erreurs("iles.yml", "LAVA_BUCKET 1, ICE 2, WHEAT_SEEDS 8, OAK_SAPLING 2", "LAVE 1, ICE 99");
        assertTrue(e.contains("iles.yml") && e.contains("LAVE") && e.contains("ICE 99"), e);     // les deux d'un coup
        e = erreurs("textes/menus.yml", "action: ile", "action: voler");
        assertTrue(e.contains("textes/menus.yml") && e.contains("voler"), e);
        e = erreurs("config.yml", "garder-inventaire: true", "garder-inventaire: peut-etre");
        assertTrue(e.contains("garder-inventaire"), e);
    }

    @Test
    void unYamlCasseEstSignale() {
        assertTrue(erreurs("compteurs.yml", "mine: [", "mine: [[").contains("compteurs.yml"));
    }
}
