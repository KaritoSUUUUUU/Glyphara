package fr.glyphara.ecran;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
import fr.glyphara.paliers.Paliers.Progres;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

class EcranTest {
    private static List<String> tableau(ReglagesEcran r, Map<String, String> v) {
        return Ecran.lignes(r, v).stream().map(PlainTextComponentSerializer.plainText()::serialize).filter(t -> !t.isBlank()).toList();
    }

    private static ReglagesEcran livre() throws Exception {
        return Reglages.lire(ReglagesTest::jar).ecran();
    }

    @Test
    void leNiveauLaisseLaPlaceAPasEncoreDIle() throws Exception {
        ReglagesEcran r = livre();
        assertEquals(List.of("Pas encore d'île", "/menus tous les menus", "play.karito.fr"), tableau(r, Ecran.valeurs(r, null, 0)));
        assertEquals(List.of("Niveau d'île 12", "■■■■■■■■■■ 45 / 100 XP", "/aide les commandes", "play.karito.fr"), tableau(r, Ecran.valeurs(r, new Progres(12, 45), 6)));
    }

    @Test
    void leChapitreASaPlaceDesQuIlAUneValeur() throws Exception {
        ReglagesEcran r = livre();
        Map<String, String> v = Ecran.valeurs(r, new Progres(0, 0), 0);
        assertFalse(v.containsKey("chapitre"));
        int avant = Ecran.lignes(r, v).size();
        v.putAll(Ecran.etape("Miner 32 pierres au générateur", 7, 32));
        assertTrue(Ecran.lignes(r, v).size() > avant);
        assertEquals(List.of("Miner 32 pierres au", "générateur", "7 / 32"), tableau(r, v).subList(2, 5));
    }

    @Test
    void chaqueCommandePasseAToutDeRole() throws Exception {
        ReglagesEcran r = livre();
        Set<String> vues = new HashSet<>();
        for (int s = 0; s < r.astuceSecondes() * r.astuces().size(); s++) vues.add(Ecran.valeurs(r, null, 1_800_000_000L + s).get("astuce"));
        assertEquals(new HashSet<>(r.astuces()), vues);
        assertEquals(13, vues.size());
    }

    /** Le site change dans config.yml, et un config.yml d'avant ces reglages reste valide. */
    @Test
    void leSiteVientDeLaConfiguration() throws Exception {
        assertEquals("glyphara.fr", Reglages.lire(f -> ReglagesTest.jar(f).replace("site: \"karito.fr\"", "site: \"glyphara.fr\"")).ecran().site());
        ReglagesEcran vieux = Reglages.lire(f -> f.equals("config.yml") ? ReglagesTest.jar(f).replaceAll("(?s)ecran:.*", "") : ReglagesTest.jar(f)).ecran();
        assertEquals("karito.fr", vieux.site());
        assertTrue(vieux.tableau() && vieux.barre());
    }

    @Test
    void uneValeurInconnueEstRefusee() {
        ErreurReglages e = assertThrows(ErreurReglages.class, () -> Reglages.lire(f -> ReglagesTest.jar(f).replace("{adresse}", "{adress}")));
        assertTrue(e.erreurs().toString().contains("textes/ecran.yml") && e.erreurs().toString().contains("{adress}"), e.erreurs().toString());
    }
}
