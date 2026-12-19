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
        assertEquals(500, r.recompense());
    }

    /** Un fichier personnalise au Lot 1 ne doit pas empecher la mise a jour. */
    @Test
    void lesFichiersDuLot1RestentValides() throws Exception {
        Reglages r = Reglages.lire(f -> switch (f) {
            case "config.yml" -> jar(f).replaceAll("(?s)tutoriel:.*?mort:", "mort:");
            case "textes/messages.yml" -> "prefixe: \"Moi \"\nile-deja: \"Deja\"\n";
            default -> jar(f);
        });
        assertEquals(500, r.recompense());
        assertTrue(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(r.textes().lire("generateur-droit")).startsWith("Moi Ton r"));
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

    @Test
    void uneValeurDeMessageNePeutPasGlisserDeBalise() {
        var recu = new java.util.ArrayList<net.kyori.adventure.text.Component>();
        var joueur = new net.kyori.adventure.audience.Audience() {
            @Override
            public void sendMessage(net.kyori.adventure.text.Component c) {
                recu.add(c);
            }
        };
        new Textes(java.util.Map.of("m", "Rien sur {q}.")).envoyer(joueur, "m", "q", "<red><click:run_command:'/pay'>dragon");
        assertEquals(net.kyori.adventure.text.Component.text("Rien sur <red><click:run_command:'/pay'>dragon."), recu.getFirst().compact());
    }
}
