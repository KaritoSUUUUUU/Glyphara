package fr.glyphara.histoire;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import fr.glyphara.donnees.DonneesTest;
import fr.glyphara.donnees.Joueur;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Genre;
import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.ErreurReglages;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.ReglagesTest;
import fr.glyphara.wiki.WikiTest;

public class HistoireTest {
    private static final String CHAPITRE = "histoire/chapitre-01.yml", PERSONNAGES = "histoire/personnages.yml";

    /** @param etapes les marques qu'il a deja */
    public static Joueur joueur(String nom, String... etapes) {
        Joueur j = DonneesTest.joueur(nom);
        for (String e : etapes) j.etape(e);
        return j;
    }

    private static ReglagesHistoire livree() throws Exception {
        return Reglages.lire(ReglagesTest::jar).histoire();
    }

    private static String erreurs(String fichier, String avant, String apres) {
        ErreurReglages e = assertThrows(ErreurReglages.class, () -> Reglages.lire(f -> {
            String s = ReglagesTest.jar(f);
            if (!f.equals(fichier)) return s;
            assertTrue(s.contains(avant), avant);
            return s.replace(avant, apres);
        }), apres);
        return String.join("\n", e.erreurs());
    }

    // ------------------------------------------------------------------------------------------ ce qui est livre
    @Test
    void leChapitre1EstComplet() throws Exception {
        Reglages r = Reglages.lire(ReglagesTest::jar);
        ReglagesHistoire h = r.histoire();
        Chapitre c = h.chapitres().getFirst();
        // ces noms sont dans la base des joueurs : en changer un ferait refaire l'etape a tout le monde
        assertEquals(List.of("reveil", "petit-dejeuner", "village", "aldric", "premier-arbre", "replanter", "generateur", "consolider"), c.etapes().stream().map(Etape::id).toList());
        assertEquals(List.of("Le réveil", "Le village", "L'île"), c.parties());
        assertEquals(List.of(), h.problemes(WikiTest.generateur(), r.compteurs()));
        Chapitre.Livraison l = c.etape("consolider").livraison();
        assertEquals(List.of(16, 64), l.besoins().stream().map(Besoin::nombre).toList());
        assertTrue(l.besoins().getFirst().objets().containsAll(List.of(Material.OAK_LOG, Material.PALE_OAK_LOG, Material.STRIPPED_BIRCH_LOG)) || l.besoins().getFirst().objets().contains(Material.PALE_OAK_LOG), "n'importe quel bois");
        assertEquals(150, c.etape("consolider").argent());
        assertEquals(150, c.etapes().stream().mapToLong(Etape::argent).sum(), "seule la livraison rapporte de l'argent");
    }

    @Test
    void lesPeauxSontDansLePackDuServeur() throws Exception {
        for (Personnage p : livree().personnages().values()) {
            if (!p.renard()) assertTrue(Files.exists(Path.of("../serveur/plugins/Nexo/pack/assets/glyphara/textures/entity/pnj/" + p.peau() + ".png")), p.peau() + " : lance python3 design/pnj/pnj.py");
        }
    }

    /** Deux pages du meme nom, et un dialogue en remplacerait un autre. */
    @Test
    void chaqueSceneASaPage() throws Exception {
        List<String> noms = new ArrayList<>();
        for (Scene s : livree().scenes()) for (int i = 1; i <= s.bulles().size(); i++) {
            noms.add(s.page(i));
            assertEquals(i, s.bulle(s.page(i)));
        }
        assertEquals(noms.size(), noms.stream().distinct().count());
        Scene s = livree().scenes().getFirst();
        assertEquals(0, s.bulle("menus"));
        assertEquals(0, s.bulle(null));
        assertEquals(0, s.bulle("dialogue-1-reveil-lysa-9"));
        assertEquals(0, s.bulle("dialogue-1-reveil-lysa-2-3"));
    }

    // ------------------------------------------------------------------------------------------ erreurs de reglage
    @Test
    void uneErreurDansUnChapitreEstNommee() {
        assertTrue(erreurs(CHAPITRE, "avec: hilda", "avec: hilde").contains("personnage inconnu : hilde"));
        assertTrue(erreurs(CHAPITRE, "avec: hilda", "avec: grelot").contains("ne parle pas"));
        assertTrue(erreurs(CHAPITRE, "a: chambre-lysa", "a: grenier").contains("repere inconnu : grenier"));
        assertTrue(erreurs(CHAPITRE, "casser: generateur", "casser: tout").contains("casser"));
        assertTrue(erreurs(CHAPITRE, "id: replanter", "id: village").contains("deux etapes"));
        assertTrue(erreurs(CHAPITRE, "but: \"Écouter Lysa\"", "but: \"Écouter Lysa jusqu'au bout sans jamais la couper\"").contains("34 au plus"));
        assertTrue(erreurs(CHAPITRE, "Mmh. Des mains", "Mmh. " + "Des mains ".repeat(20)).contains("190 au plus"));
        assertTrue(erreurs(CHAPITRE, "objet: COBBLESTONE", "objet: PIERRE").contains("PIERRE"));
        assertTrue(erreurs(CHAPITRE, "argent: 150", "argent: -150").contains("argent"));
        assertTrue(erreurs(PERSONNAGES, "sans-pack: ", "sans-pack: X").contains("metier de villageois inconnu"));
        assertTrue(erreurs("hubs.yml", "accueil: place", "accueil: gare").contains("gare"));
        assertTrue(erreurs("hubs.yml", "devant: [15, 81, -2.5]", "devant: [15, 81]").contains("devant"));
        assertTrue(erreurs("textes/histoire.yml", "donner:", "dooner:").contains("donner"));
    }

    @Test
    void uneRessourceIntrouvableEstRefusee() throws Exception {
        Reglages r = Reglages.lire(f -> ReglagesTest.jar(f).replace("objet: COBBLESTONE", "objet: ANCIENT_DEBRIS"));
        assertTrue(r.histoire().problemes(WikiTest.generateur(), r.compteurs()).toString().contains("consolider"));
        Reglages livres = Reglages.lire(ReglagesTest::jar);
        assertEquals(1, livres.histoire().problemes(new Generateur(List.of()), livres.compteurs()).size());
    }

    // ------------------------------------------------------------------------------------------ avancer
    /** Joue une etape comme le ferait un joueur qui reussit tout. */
    private static void finir(ReglagesHistoire r, Joueur j, Etape e) {
        Chapitre c = r.chapitres().getFirst();
        assertTrue(Progression.de(r, j).est(e), e.id());
        switch (e.genre()) {
            case PARLER -> {
                for (int i = 0; i < e.rencontres().size(); i++) assertEquals(i == e.rencontres().size() - 1, Progression.saluer(j, c, e, e.rencontres().get(i)));
            }
            case FAIRE -> {
                for (int i = 1; i < e.nombre(); i++) assertFalse(Progression.compter(j, c, e, 1));
                assertTrue(Progression.compter(j, c, e, 1));
            }
            case LIVRER -> Progression.valider(Progression.livrer(r, j, List.of(j), c, e), c, e);
        }
        assertFalse(Progression.de(r, j).est(e), e.id());
    }

    @Test
    void lesEtapesSeSuiventDansLOrdre() throws Exception {
        ReglagesHistoire r = livree();
        Chapitre c = r.chapitres().getFirst();
        Joueur j = joueur("Ana");
        for (Etape e : c.etapes()) finir(r, j, e);
        assertNull(Progression.de(r, j).etape());
        assertEquals(c, Progression.de(r, j).chapitre());
        assertEquals("chef", Progression.place(Progression.de(r, j), r.personnages().get("aldric")));
    }

    /** Dans le village, l'ordre des saluts est libre, et saluer deux fois ne compte qu'une fois. */
    @Test
    void lesSalutsSontLibres() throws Exception {
        ReglagesHistoire r = livree();
        Chapitre c = r.chapitres().getFirst();
        Etape v = c.etape("village");
        Joueur j = joueur("Ana", "histoire/1/reveil", "histoire/1/petit-dejeuner");
        Progression.Ici ici = Progression.de(r, j);
        assertTrue(Stream.of("tobin", "bram", "garreth").allMatch(x -> Progression.attendu(j, ici, x)));
        assertFalse(Progression.attendu(j, ici, "aldric"));
        assertFalse(Progression.saluer(j, c, v, v.rencontre("garreth")));
        assertFalse(Progression.saluer(j, c, v, v.rencontre("garreth")));
        assertEquals(1, Progression.fait(j, c, v));
        assertFalse(Progression.attendu(j, ici, "garreth"));
        assertFalse(Progression.saluer(j, c, v, v.rencontre("tobin")));
        assertTrue(Progression.saluer(j, c, v, v.rencontre("bram")));
        assertFalse(Progression.saluer(j, c, v, v.rencontre("bram")), "l'etape ne se finit qu'une fois");
    }

    /** Lysa quitte la chambre et Grelot descend, une fois le joueur leve. */
    @Test
    void lesPersonnagesSontLaOuLEtapeLesVeut() throws Exception {
        ReglagesHistoire r = livree();
        Joueur j = joueur("Ana");
        assertEquals("chambre-lysa", Progression.place(Progression.de(r, j), r.personnages().get("lysa")));
        assertEquals("chambre-lit", Progression.place(Progression.de(r, j), r.personnages().get("grelot")));
        j.etape("histoire/1/reveil");
        assertEquals("entrainement", Progression.place(Progression.de(r, j), r.personnages().get("lysa")));
        assertEquals("auberge-foyer", Progression.place(Progression.de(r, j), r.personnages().get("grelot")));
        assertEquals(java.util.Set.of("chambre-lysa", "entrainement"), r.places(r.chapitres().getFirst().hub(), r.personnages().get("lysa")));
    }

    // ------------------------------------------------------------------------------------------ la livraison, et les tricheurs
    private static Joueur alaLivraison(String nom) {
        return joueur(nom, Stream.of("reveil", "petit-dejeuner", "village", "aldric", "premier-arbre", "replanter", "generateur").map(x -> "histoire/1/" + x).toArray(String[]::new));
    }

    @Test
    void uneLivraisonNeSeFaitQuUneFoisParJoueur() throws Exception {
        ReglagesHistoire r = livree();
        Chapitre c = r.chapitres().getFirst();
        Etape e = c.etape("consolider");
        Joueur j = alaLivraison("Ana");
        assertEquals(List.of(j), Progression.livrer(r, j, List.of(j), c, e));
        assertFalse(j.aEtape("recu/1/consolider"), "demander qui validera ne valide rien");
        Progression.valider(List.of(j), c, e);
        assertEquals(List.of(), Progression.livrer(r, j, List.of(j), c, e));
        assertFalse(Progression.attendu(j, Progression.de(r, j), "aldric"));
        assertEquals(List.of(), Progression.livrer(r, joueur("Neuf"), List.of(), c, e), "pas encore arrive a cette etape");
    }

    /** A trois : une seule livraison, qui vaut pour les trois. Ni l'un ni l'autre ne la refait, meme en changeant de groupe. */
    @Test
    void uneLivraisonNeSeFaitQuUneFoisParGroupe() throws Exception {
        ReglagesHistoire r = livree();
        Chapitre c = r.chapitres().getFirst();
        Etape e = c.etape("consolider");
        Joueur ana = alaLivraison("Ana"), bo = alaLivraison("Bo"), cyr = joueur("Cyr", "histoire/1/reveil"), dan = alaLivraison("Dan");
        List<Joueur> valides = Progression.livrer(r, ana, List.of(ana, bo, cyr), c, e);
        assertEquals(List.of(ana, bo), valides, "celui qui n'en est pas la garde sa progression");
        Progression.valider(valides, c, e);
        assertEquals(List.of(), Progression.livrer(r, bo, List.of(ana, bo, cyr), c, e));
        assertEquals(List.of(), Progression.livrer(r, bo, List.of(bo, dan), c, e), "nouveau groupe, meme refus");
        assertTrue(bo.aEtape("recu/1/consolider"), "l'argent du groupe ne se touche qu'une fois");
        assertEquals(List.of(dan), Progression.livrer(r, dan, List.of(dan, ana, bo), c, e), "Dan ne l'a jamais faite");
        assertEquals("petit-dejeuner", Progression.de(r, cyr).etape().id());
    }

    /** Un responsable fait refaire le chapitre : la progression repart, l'argent et le pain ne sont pas redonnes. */
    @Test
    void refaireNeDonneRienDeuxFois() throws Exception {
        ReglagesHistoire r = livree();
        Chapitre c = r.chapitres().getFirst();
        Joueur j = joueur("Ana");
        for (Etape e : c.etapes()) {
            finir(r, j, e);
            if (!e.dons().isEmpty()) assertTrue(j.etape(Progression.recu(c, e)));
        }
        Progression.aller(r, j, c, c.etape("petit-dejeuner"));
        assertEquals("petit-dejeuner", Progression.de(r, j).etape().id());
        assertEquals(0, Progression.fait(j, c, c.etape("generateur")));
        for (Etape e : c.etapes()) if (!e.dons().isEmpty() || e.argent() > 0) assertFalse(j.etape(Progression.recu(c, e)), e.id());
        for (Etape e : c.etapes().subList(1, c.etapes().size())) finir(r, j, e);
        Joueur neuf = joueur("Bo");
        Progression.aller(r, neuf, c, c.etape("generateur"));
        assertEquals("generateur", Progression.de(r, neuf).etape().id());
        assertEquals(Genre.FAIRE, Progression.de(r, neuf).etape().genre());
    }

    @Test
    void ilManqueCeQuIlManque() throws Exception {
        List<Besoin> b = livree().chapitres().getFirst().etape("consolider").livraison().besoins();
        assertEquals(Map.of(b.getFirst(), 1), Progression.manques(b, x -> x == b.getFirst() ? 15 : 64));
        assertEquals(Map.of(b.getFirst(), 16, b.getLast(), 64), Progression.manques(b, x -> 0));
        assertEquals(Map.of(), Progression.manques(b, x -> 500));
    }
}
