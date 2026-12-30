package fr.glyphara.iles;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArgentGratuitTest {
    @TempDir
    Path modules;

    private void ecrire(String module, String texte) throws IOException {
        Files.createDirectories(modules.resolve(module));
        Files.writeString(modules.resolve(module + "/config.yml"), texte);
    }

    @Test
    void lesReglagesDOrigineSontSignales() throws IOException {
        assertEquals(2, ArgentGratuit.ouverts(modules.toFile()).size());
        ecrire("missions", "enabled: true\n");
        ecrire("bank", "enabled: true\nbank-interest:\n  enabled: true\n  percentage: 10\n");
        assertEquals(2, ArgentGratuit.ouverts(modules.toFile()).size());
    }

    @Test
    void leLotSecuriteLesFerme() throws IOException {
        ecrire("missions", "enabled: false\n");
        ecrire("bank", "enabled: true\nbank-interest:\n  enabled: false\n");
        assertEquals(0, ArgentGratuit.ouverts(modules.toFile()).size());
        ecrire("bank", "enabled: false\nbank-interest:\n  enabled: true\n");
        assertEquals(0, ArgentGratuit.ouverts(modules.toFile()).size());
    }
}
