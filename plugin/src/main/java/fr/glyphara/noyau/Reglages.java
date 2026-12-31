package fr.glyphara.noyau;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.compteurs.ReglagesCompteurs;
import fr.glyphara.ecran.ReglagesEcran;
import fr.glyphara.histoire.ReglagesHistoire;
import fr.glyphara.iles.IleDepart;
import fr.glyphara.menus.Entree;
import fr.glyphara.menus.Menu;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesValeurs;
import fr.glyphara.wiki.ReglagesAide;
import fr.glyphara.wiki.ReglagesWiki;

/** Tous les reglages, lus et verifies d'un bloc : soit tout est bon, soit rien ne change. */
public record Reglages(boolean ouvrirRegles, int attentePack, int recompense, boolean garderInventaire, int ecritureSecondes, Textes textes,
                       Menu accueil, Menu tutoriel, Menu regles, int versionRegles, List<IleDepart> iles, int[] coffre,
                       ReglagesCompteurs compteurs, Map<String, String> generateur, ReglagesWiki wiki, ReglagesEcran ecran,
                       ReglagesPaliers paliers, ReglagesValeurs valeurs, Map<String, String> palier, Map<String, String> classement,
                       ReglagesBoutique rayons, Map<String, String> boutique, ReglagesAide aide, ReglagesHistoire histoire) {

    public static final List<String> FICHIERS = java.util.stream.Stream.concat(ReglagesHistoire.CHAPITRES.stream(), java.util.stream.Stream.of("config.yml", "compteurs.yml", "iles.yml", "paliers.yml", "valeurs.yml", "boutique.yml", "textes/menus.yml", "textes/tutoriel.yml",
            "textes/regles.yml", "textes/messages.yml", "textes/generateur.yml", "textes/palier.yml", "textes/classement.yml", "textes/boutique.yml", "textes/wiki.yml", "textes/ecran.yml", "textes/aide.yml",
            "hubs.yml", "histoire/personnages.yml", "textes/histoire.yml")).toList();
    private static final Set<String> ACTIONS = Set.of("ile", "palier", "ameliorations", "boutique", "classement", "wiki", "tutoriel", "regles", "journal", "hub", "affichage-coffre", "affichage-page", "fermer");
    private static final List<String> GENERATEUR = List.of("titre", "niveau", "niveau-passe", "niveau-actuel", "niveau-futur", "taux", "wiki", "wiki-texte", "retour", "ameliorer",
            "gain", "gain-nouveau", "prix", "argent", "maximum", "palier"),
            PALIER = List.of("titre", "ile", "pour", "gains", "dernier-titre", "dernier-texte", "passer", "passer-court", "retour", "valeurs", "classement", "ok", "clique",
                    "condition-generateur", "manque-generateur", "condition-niveau", "manque-niveau", "manque-un-niveau", "condition-prix", "manque-prix",
                    "gain-taille", "gain-membres", "gain-generateur", "avant-taille", "avant-membres", "avant-generateur", "etat-passe", "etat-actuel", "etat-futur"),
            CLASSEMENT = List.of("titre", "rythme", "niveau", "semaine", "palier", "valeur-niveau", "valeur-semaine", "mon-ile", "sans-place", "sans-ile", "place-semaine", "vide", "retour",
                    "mon-palier", "mur-niveau", "mur-niveau-texte", "mur-semaine", "mur-semaine-texte"),
            BOUTIQUE = List.of("titre", "sous-titre", "argent", "tu-vends", "tu-achetes", "retour", "sac-plein", "sac-un", "sac-vide", "sac-noms", "sac-noms-autres", "sac-aide", "sac-barre", "tout-vendre",
                    "rayon-plein", "rayon-vide", "rayon-entier", "rayon-articles", "choisir-vente", "choisir-achat", "vendre-rayon", "unite", "vendre", "acheter", "a-vendre", "sur-toi", "lot", "tout", "barre",
                    "manque", "clic-vendre", "clic-acheter", "clic-acheter-un", "clic-acheter-seize", "vendu", "vendu-ici", "vendu-sac", "achete", "achete-ici", "rien", "pas-assez", "rien-barre", "main-vide", "special", "sans-prix",
                    "trop-cher", "sans-place", "creatif", "echec", "troc");

    /** D'ou vient le texte d'un fichier : le dossier du plugin, ou le jar. */
    public interface Source {
        String lire(String fichier) throws IOException;
    }

    public static Reglages lire(Source source) throws ErreurReglages {
        List<String> erreurs = new ArrayList<>();
        java.util.Map<String, Lecteur> f = new java.util.HashMap<>();
        for (String nom : FICHIERS) {
            try {
                f.put(nom, Lecteur.de(nom, source.lire(nom), erreurs));
            } catch (IOException e) {
                erreurs.add(nom + " : illisible (" + e.getMessage() + ")");
            }
        }
        if (!erreurs.isEmpty()) throw new ErreurReglages(erreurs);
        Lecteur c = f.get("config.yml"), r = f.get("textes/regles.yml"), i = f.get("iles.yml");
        // un fichier personnalise avant une mise a jour n'a pas les nouveaux messages : ceux du jar les remplacent
        Map<String, String> messages = messagesDuJar(erreurs);
        messages.putAll(f.get("textes/messages.yml").textes());
        ReglagesCompteurs compteurs = ReglagesCompteurs.lire(f.get("compteurs.yml"));
        Reglages lu = new Reglages(c.ouiNon("accueil.ouvrir-regles"), c.entier("accueil.attente-pack-secondes", 1, 120), c.entier("tutoriel.recompense", 0, 1_000_000, 500), c.ouiNon("mort.garder-inventaire"),
                c.entier("donnees.ecriture-secondes", 5, 600), new Textes(messages), accueil(f.get("textes/menus.yml")), tutoriel(f.get("textes/tutoriel.yml")),
                regles(r), r.entier("version", 1, 100000), iles(i), i.entiers("coffre", 3).stream().mapToInt(Integer::intValue).toArray(),
                compteurs, mots(f.get("textes/generateur.yml"), GENERATEUR), ReglagesWiki.lire(f.get("textes/wiki.yml")),
                ReglagesEcran.lire(c, f.get("textes/ecran.yml")),
                ReglagesPaliers.lire(f.get("paliers.yml")), ReglagesValeurs.lire(f.get("valeurs.yml")), mots(f.get("textes/palier.yml"), PALIER), mots(f.get("textes/classement.yml"), CLASSEMENT),
                ReglagesBoutique.lire(f.get("boutique.yml")), mots(f.get("textes/boutique.yml"), BOUTIQUE), ReglagesAide.lire(f.get("textes/aide.yml"), ACTIONS),
                ReglagesHistoire.lire(f.get("hubs.yml"), f.get("histoire/personnages.yml"), ReglagesHistoire.CHAPITRES.stream().map(f::get).toList(), f.get("textes/histoire.yml"), compteurs.bois()));
        if (!erreurs.isEmpty()) throw new ErreurReglages(erreurs);
        return lu;
    }

    /** Les memes, avec une boutique dont certains prix ont ete refuses. */
    public Reglages avec(ReglagesBoutique b) {
        return new Reglages(ouvrirRegles, attentePack, recompense, garderInventaire, ecritureSecondes, textes, accueil, tutoriel, regles, versionRegles, iles, coffre, compteurs, generateur, wiki, ecran,
                paliers, valeurs, palier, classement, b, boutique, aide, histoire);
    }

    /** Un fichier de textes simples, dont toutes ces cles sont obligatoires. */
    private static Map<String, String> mots(Lecteur l, List<String> cles) {
        cles.forEach(l::texte);
        return l.textes();
    }

    private static Map<String, String> messagesDuJar(List<String> erreurs) {
        try (var in = Reglages.class.getResourceAsStream("/textes/messages.yml")) {
            return Lecteur.de("messages.yml du jar", new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), erreurs).textes();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Menu accueil(Lecteur l) {
        List<Entree> e = new ArrayList<>();
        for (Lecteur x : l.elements("entrees")) {
            String action = x.texte("action"), affichage = x.texte("affichage", "");
            if (!ACTIONS.contains(action)) x.erreur("action", "inconnue : " + action + " (choix : " + String.join(", ", new java.util.TreeSet<>(ACTIONS)) + ")");
            if (!Set.of("", "page", "coffre").contains(affichage)) x.erreur("affichage", "page ou coffre attendu");
            String t = x.texte("texte");
            if (t.length() > 34 && !affichage.equals("coffre")) x.erreur("texte", t.length() + " caracteres, 34 au plus sur une page");
            e.add(new Entree(glyphe(x), x.matiere("icone"), x.texte("titre"), x.texte("titre"), t, "", action, affichage));
        }
        long pages = e.stream().filter(x -> x.visible("page") && !x.enTete()).count(), coffres = e.stream().filter(x -> x.visible("coffre")).count();
        if (pages > 8) l.erreur("entrees", pages + " entrees en version page, 8 au plus");
        if (coffres > 10) l.erreur("entrees", coffres + " entrees en version coffre, 10 au plus");
        return new Menu(Menu.ACCUEIL, l.texte("titre"), l.texte("sous-titre"), e, java.util.Map.of("fermer", l.texte("fermer"), "retour", l.texte("retour", "Retour"), "rappel", l.texte("rappel", "`Shift` pour quitter")));
    }

    private static Menu tutoriel(Lecteur l) {
        List<Entree> e = new ArrayList<>();
        for (Lecteur x : l.elements("etapes")) {
            String scene = x.texte("scene");
            if (Reglages.class.getResource("/pages/scene-" + scene + ".png") == null) x.erreur("scene", "image inconnue : " + scene);
            e.add(new Entree(glyphe(x), x.matiere("icone"), x.texte("court"), x.texte("titre"), x.texte("texte"), scene, "", ""));
        }
        if (e.size() > 9) l.erreur("etapes", e.size() + " etapes, 9 au plus");
        return new Menu(Menu.TUTORIEL, l.texte("titre"), l.texte("sous-titre"), e,
                java.util.Map.of("suivant", l.texte("suivant"), "page-vue", l.texte("page-vue"), "fin", l.texte("fin")));
    }

    private static Menu regles(Lecteur l) {
        List<Entree> e = new ArrayList<>();
        for (Lecteur x : l.elements("regles")) {
            String t = x.texte("texte");
            if (t.length() > 55) x.erreur("texte", t.length() + " caracteres, 55 au plus");
            e.add(new Entree("regle", x.matiere("icone"), x.texte("titre"), x.texte("titre"), t, "", "", ""));
        }
        if (e.size() > 6) l.erreur("regles", e.size() + " regles, 6 au plus sur une page");
        return new Menu(Menu.REGLES, l.texte("titre"), "", e, java.util.Map.of("coche", l.texte("coche"), "accepter", l.texte("accepter")));
    }

    private static String glyphe(Lecteur x) {
        return x.glyphe("glyphe");
    }

    private static List<IleDepart> iles(Lecteur l) {
        List<IleDepart> r = new ArrayList<>();
        Set<String> schemas = new HashSet<>();
        for (var s : l.sections("iles")) {
            Lecteur x = s.getValue();
            List<IleDepart.Lot> contenu = new ArrayList<>();
            for (String ligne : x.liste("contenu")) {
                String[] m = ligne.trim().split("\\s+");
                int n = m.length == 2 && m[1].matches("\\d{1,2}") ? Integer.parseInt(m[1]) : 0;
                if (n < 1 || n > 64) x.erreur("contenu", "« OBJET nombre » attendu, de 1 a 64 : " + ligne);
                contenu.add(new IleDepart.Lot(x.matiere("contenu", m[0]), n));
            }
            if (contenu.size() > 27) x.erreur("contenu", "27 objets au plus");
            IleDepart ile = new IleDepart(s.getKey(), x.texte("nom"), x.texte("texte"), x.texte("schema"), x.texte("biome"), x.matiere("icone"), contenu);
            if (!ile.biome().matches("[A-Z_]+")) x.erreur("biome", "nom en majuscules attendu");
            if (!schemas.add(ile.schema())) x.erreur("schema", "deja pris par une autre ile");
            r.add(ile);
        }
        if (r.size() != 3) l.erreur("iles", r.size() + " iles, 3 attendues");
        return r;
    }
}
