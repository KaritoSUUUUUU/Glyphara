package fr.glyphara.compteurs;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CompteursTest {
    @Test
    void fabricationsDUnCoupDeMaj() {
        assertEquals(16, Compteurs.fabrications(16, 4, 999));
        assertEquals(2, Compteurs.fabrications(16, 4, 8));
        assertEquals(3, Compteurs.fabrications(16, 4, 9));
        assertEquals(0, Compteurs.fabrications(16, 4, 0));
        assertEquals(0, Compteurs.fabrications(Integer.MAX_VALUE, 1, 64));
    }

    @Test
    void chaqueBlocDUnChunkASaPosition() {
        Set<Integer> vues = new HashSet<>();
        for (int x = -16; x < 0; x++) for (int z = 32; z < 48; z++) for (int y = -64; y < 320; y++) assertTrue(vues.add(BlocsPoses.position(x, y, z)));
    }
}
