package fr.glyphara.histoire;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.bukkit.Material;

import fr.glyphara.compteurs.ReglagesCompteurs;
import fr.glyphara.histoire.Chapitre.Besoin;
import fr.glyphara.histoire.Chapitre.Don;
import fr.glyphara.histoire.Chapitre.Etape;
import fr.glyphara.histoire.Chapitre.Genre;
import fr.glyphara.histoire.Chapitre.Geste;
import fr.glyphara.histoire.Chapitre.Livraison;
import fr.glyphara.histoire.Chapitre.Rencontre;
import fr.glyphara.histoire.Hub.Point;
import fr.glyphara.histoire.Hub.Repere;
import fr.glyphara.iles.Generateur;
import fr.glyphara.noyau.Lecteur;

/** hubs.yml, histoire/ et textes/histoire.yml, verifies ensemble : un chapitre ne peut citer que ce qui existe. */
public record ReglagesHistoire(Map<String, Hub> hubs, Map<String, Personnage> personnages, List<Chapitre> chapitres, Map<String, String> mots) {
    /** Les chapitres livres. En ajouter un : son fichier, et sa ligne ici. */
    public static final List<String> CHAPITRES = List.of("histoire/chapitre-01.yml");
    /** Ce qui tient dans le bandeau, sur une ligne du journal, et sur un bouton. */
    static final int BULLE = 190, BUT = 34, BOUTON = 18, AIDE = 110;
    private static final List<String> MOTS = List.of("continuer", "plus-tard", "au-revoir", "donner", "compris", "espace", "titre", "sous-titre", "termine", "en-cours", "en-cours-seule", "a-venir", "a-suivre", "recompense", "village",
            "ile", "rencontres", "rencontres-aide", "rencontres-vide", "fin-titre", "fin-texte", "salue", "pas-salue", "fermer", "reuni", "manque");
    private static final Set<String> METIERS = Set.of("ARMORER", "BUTCHER", "CARTOGRAPHER", "CLERIC", "FARMER", "FISHERMAN", "FLETCHER", "LEATHERWORKER", "LIBRARIAN", "MASON", "SHEPHERD", "TOOLSMITH", "WEAPONSMITH");
    private static final String CLE = "[a-z0-9]+(-[a-z0-9]+)*";

    // ------------------------------------------------------------------------------------------ lecture
    /** @param bois les buches de compteurs.yml : elles conviennent toutes quand un chapitre demande du « bois » */
    public static ReglagesHistoire lire(Lecteur hubs, Lecteur personnages, List<Lecteur> chapitres, Lecteur textes, Set<Material> bois) {
        Map<String, Hub> h = new LinkedHashMap<>();
        hubs.sections().forEach(x -> h.put(x.getKey(), hub(x.getKey(), x.getValue())));
        Map<String, Personnage> p = new LinkedHashMap<>();
        personnages.sections().forEach(x -> p.put(x.getKey(), personnage(x.getKey(), x.getValue(), h.values())));
        List<Chapitre> c = new ArrayList<>();
        for (Lecteur l : chapitres) {
            Chapitre x = chapitre(l, h, p, bois);
            if (x.numero() != c.size() + 1) l.erreur("numero", (c.size() + 1) + " attendu");
            c.add(x);
        }
        MOTS.forEach(textes::texte);
        return new ReglagesHistoire(h, p, List.copyOf(c), textes.textes());
    }

    private static Hub hub(String cle, Lecteur l) {
        Map<String, Repere> r = new LinkedHashMap<>();
        for (var x : l.sections("reperes")) {
            Lecteur y = x.getValue();
            Point devant = null;
            if (y.a("devant")) {
                List<Double> d = y.decimaux("devant", 3);
                devant = new Point(d.get(0), d.get(1), d.get(2));
            }
            r.put(x.getKey(), Repere.de(y.decimal("x"), y.decimal("y"), y.decimal("z"), (float) y.decimal("regard"), devant));
        }
        Hub h = new Hub(cle, l.texte("nom"), l.texte("monde"), l.entier("heure", 0, 23999), l.texte("accueil"), r);
        if (!r.containsKey(h.accueil())) l.erreur("accueil", "repere inconnu : " + h.accueil());
        if (!h.monde().matches("[a-z0-9_]+")) l.erreur("monde", "minuscules, chiffres et _ seulement : " + h.monde());
        return h;
    }

    private static Personnage personnage(String cle, Lecteur l, Iterable<Hub> hubs) {
        boolean renard = l.texte("animal", "").equals("renard");
        Personnage p = new Personnage(cle, l.texte("nom"), l.texte("role"), renard ? "" : l.texte("peau"), l.texte("bras", "large").equals("fin"), renard ? "" : l.texte("sans-pack"),
                l.a("main") ? l.matiere("main") : null, l.texte("chez"), l.liste("salut"), l.texte("texte", ""));
        if (!cle.matches(CLE)) l.erreur("", "minuscules, chiffres et tirets seulement : " + cle);
        boolean connu = false;
        for (Hub h : hubs) connu |= h.reperes().containsKey(p.chez());
        if (!connu) l.erreur("chez", "repere inconnu : " + p.chez());
        if (p.salut().isEmpty()) l.erreur("salut", "une phrase au moins");
        if (!renard) {
            if (!METIERS.contains(p.metier())) l.erreur("sans-pack", "metier de villageois inconnu : " + p.metier() + " (choix : " + String.join(", ", new TreeSet<>(METIERS)) + ")");
            for (String image : List.of("p-" + cle, "t-" + cle)) if (ReglagesHistoire.class.getResource("/pages/" + image + ".png") == null) l.erreur("peau", "image absente, " + image + " : lance design/pnj/pnj.py");
        }
        bulles(l, "salut", p.salut());
        return p;
    }

    private static Chapitre chapitre(Lecteur l, Map<String, Hub> hubs, Map<String, Personnage> personnages, Set<Material> bois) {
        Hub hub = hubs.get(l.texte("hub"));
        if (hub == null) {
            l.erreur("hub", "inconnu : " + l.texte("hub", ""));
            hub = new Hub("", "", "", 0, "", Map.of());
        }
        List<Etape> etapes = new ArrayList<>();
        Set<String> ids = new HashSet<>(), parties = new HashSet<>();
        for (Lecteur x : l.elements("etapes")) {
            Etape e = etape(x, hub, personnages, bois);
            if (!e.id().matches(CLE)) x.erreur("id", "minuscules, chiffres et tirets seulement : " + e.id());
            if (!ids.add(e.id())) x.erreur("id", "deux etapes s'appellent " + e.id());
            if (parties.add(e.partie()) ? false : !etapes.getLast().partie().equals(e.partie())) x.erreur("partie", "« " + e.partie() + " » revient apres une autre partie");
            etapes.add(e);
        }
        if (parties.size() > 3) l.erreur("etapes", parties.size() + " parties, 3 au plus dans le journal");
        return new Chapitre(l.entier("numero", 1, 35), l.texte("titre"), hub, List.copyOf(etapes), l.texte("suite"));
    }

    private static Etape etape(Lecteur l, Hub hub, Map<String, Personnage> personnages, Set<Material> bois) {
        Genre genre = switch (l.texte("type")) {
            case "parler" -> Genre.PARLER;
            case "faire" -> Genre.FAIRE;
            case "livrer" -> Genre.LIVRER;
            default -> {
                l.erreur("type", "parler, faire ou livrer attendu");
                yield Genre.PARLER;
            }
        };
        String but = but(l), aide = l.texte("aide", ""), depart = l.texte("depart", ""), ensuite = l.texte("ensuite", "");
        if (aide.length() > AIDE) l.erreur("aide", aide.length() + " caracteres, " + AIDE + " au plus");
        if (genre == Genre.FAIRE && aide.isBlank()) l.erreur("aide", "texte manquant : le joueur est seul sur son ile");
        if (!depart.isEmpty() && !hub.reperes().containsKey(depart)) l.erreur("depart", "repere inconnu : " + depart);
        if (!Set.of("", "creer-ile").contains(ensuite)) l.erreur("ensuite", "creer-ile attendu");
        Map<String, String> places = new LinkedHashMap<>();
        if (l.a("a")) places.put(l.texte("avec"), l.texte("a"));
        if (l.a("aussi")) places.putAll(l.textes("aussi"));
        places.forEach((qui, ou) -> {
            if (!personnages.containsKey(qui)) l.erreur("aussi", "personnage inconnu : " + qui);
            if (!hub.reperes().containsKey(ou)) l.erreur("a", "repere inconnu : " + ou);
        });
        List<Rencontre> rencontres = new ArrayList<>();
        Livraison livraison = null;
        Geste geste = null;
        int nombre = 0;
        switch (genre) {
            case PARLER -> (l.a("rencontres") ? l.elements("rencontres") : List.of(l)).forEach(x -> rencontres.add(new Rencontre(qui(x, hub, places, personnages), but(x), bulles(x, "dialogue"),
                    x.a("si-ile") ? bulles(x, "si-ile") : List.of(), bouton(x))));
            case FAIRE -> {
                Lecteur f = l.section("faire");
                String quoi = f.a("casser") ? "casser " + f.texte("casser") : "poser " + f.texte("poser");
                geste = switch (quoi) {
                    case "casser bois" -> Geste.BOIS;
                    case "casser generateur" -> Geste.GENERATEUR;
                    case "poser pousse" -> Geste.POUSSE;
                    default -> {
                        f.erreur("casser", "« casser: bois », « casser: generateur » ou « poser: pousse » attendu");
                        yield Geste.BOIS;
                    }
                };
                nombre = f.entier("nombre", 1, 100_000);
            }
            case LIVRER -> {
                List<Besoin> besoins = new ArrayList<>();
                for (Lecteur x : l.elements("livrer")) {
                    boolean tout = x.texte("objet").equals("bois");
                    Material m = tout ? Material.OAK_LOG : x.matiere("objet");
                    besoins.add(new Besoin(x.texte("nom"), m, Set.copyOf(tout ? bois : EnumSet.of(m)), x.entier("nombre", 1, 2304)));
                }
                if (besoins.size() > 3) l.erreur("livrer", besoins.size() + " ressources, 3 au plus dans le journal");
                livraison = new Livraison(qui(l, hub, places, personnages), List.copyOf(besoins), bulles(l, "demande"), bulles(l, "dialogue"));
            }
        }
        if (rencontres.size() > 3) l.erreur("rencontres", rencontres.size() + " rencontres, 3 au plus dans le journal");
        List<Don> dons = new ArrayList<>();
        if (l.a("donne")) for (Lecteur x : l.elements("donne")) dons.add(new Don(x.matiere("objet"), x.entier("nombre", 1, 64), x.texte("nom")));
        return new Etape(l.texte("id"), l.texte("partie"), genre, but, aide, depart, Map.copyOf(places), List.copyOf(rencontres), l.ouiNon("refuser", false), List.copyOf(dons), geste, nombre, livraison,
                l.a("recompense") ? l.section("recompense").entier("argent", 1, 1_000_000) : 0, ensuite);
    }

    private static String but(Lecteur l) {
        String t = l.texte("but");
        if (t.length() > BUT) l.erreur("but", t.length() + " caracteres, " + BUT + " au plus");
        return t;
    }

    private static String bouton(Lecteur l) {
        String t = l.texte("bouton", "");
        if (t.length() > BOUTON) l.erreur("bouton", t.length() + " caracteres, " + BOUTON + " au plus");
        return t;
    }

    /** Celui a qui parler. Il doit pouvoir parler, et se trouver dans le hub du chapitre. */
    private static String qui(Lecteur l, Hub hub, Map<String, String> places, Map<String, Personnage> personnages) {
        String cle = l.texte("avec");
        Personnage p = personnages.get(cle);
        if (p == null) l.erreur("avec", "personnage inconnu : " + cle);
        else if (p.renard()) l.erreur("avec", p.nom() + " ne parle pas");
        else if (!places.containsKey(cle) && !hub.reperes().containsKey(p.chez())) l.erreur("avec", p.nom() + " n'est pas dans ce hub");
        return cle;
    }

    private static List<String> bulles(Lecteur l, String cle) {
        List<String> b = l.liste(cle);
        if (b.isEmpty()) l.erreur(cle, "une bulle au moins");
        bulles(l, cle, b);
        return List.copyOf(b);
    }

    private static void bulles(Lecteur l, String cle, List<String> b) {
        for (String t : b) if (t.length() > BULLE) l.erreur(cle, t.length() + " caracteres, " + BULLE + " au plus : " + t.substring(0, 40) + "...");
    }

    // ------------------------------------------------------------------------------------------ usage
    public String mot(String cle) {
        return mots.get(cle);
    }

    /** Une ressource demandee que l'ile ne peut pas encore produire bloquerait le joueur. */
    public List<String> problemes(Generateur g, ReglagesCompteurs c) {
        List<String> r = new ArrayList<>();
        // le generateur que le palier de depart permet : a relever quand un chapitre demandera un palier
        Generateur.Niveau n = g.niveau(2);
        for (Chapitre x : chapitres) for (Etape e : x.etapes()) {
            if (e.livraison() == null) continue;
            for (Besoin b : e.livraison().besoins()) {
                boolean produit = b.objets().stream().anyMatch(m -> c.bois().contains(m) || c.cultures().contains(m) || c.colonnes().contains(m) || c.fruits().contains(m) || n != null && n.taux(m) > 0);
                if (!produit) r.add("histoire : chapitre " + x.numero() + ", etape " + e.id() + " demande " + b.nom() + ", que l'ile ne produit pas encore");
            }
        }
        return r;
    }

    public Scene rencontre(Chapitre c, Etape e, Rencontre r, boolean ile) {
        boolean autre = ile && !r.siIle().isEmpty();
        return new Scene(Scene.PAGE + c.numero() + "-" + e.id() + "-" + r.avec() + (autre ? "-ile" : ""), personnages.get(r.avec()), autre ? r.siIle() : r.dialogue(),
                r.bouton().isEmpty() ? mot("continuer") : r.bouton(), e.refuser());
    }

    /** @param quoi demande : il manque quelque chose. pret : tout est la, et le dernier bouton le donne. merci : c'est fait */
    public Scene livraison(Chapitre c, Etape e, String quoi) {
        Livraison l = e.livraison();
        return new Scene(Scene.PAGE + c.numero() + "-" + e.id() + "-" + quoi, personnages.get(l.avec()), quoi.equals("merci") ? l.merci() : l.demande(), mot(quoi.equals("demande") ? "compris" : quoi.equals("pret") ? "donner" : "continuer"), quoi.equals("pret"));
    }

    /** @param i a partir de 0 */
    public Scene salut(Personnage p, int i) {
        return new Scene(Scene.PAGE + "salut-" + p.cle() + "-" + (i + 1), p, List.of(p.salut().get(i)), mot("au-revoir"), false);
    }

    /** Tout ce qui se dit : autant de pages a dessiner. */
    public List<Scene> scenes() {
        List<Scene> s = new ArrayList<>();
        for (Chapitre c : chapitres) for (Etape e : c.etapes()) {
            for (Rencontre r : e.rencontres()) {
                s.add(rencontre(c, e, r, false));
                if (!r.siIle().isEmpty()) s.add(rencontre(c, e, r, true));
            }
            if (e.livraison() != null) for (String quoi : List.of("demande", "pret", "merci")) s.add(livraison(c, e, quoi));
        }
        for (Personnage p : personnages.values()) if (!p.renard()) for (int i = 0; i < p.salut().size(); i++) s.add(salut(p, i));
        return s;
    }

    /** Ou ce personnage peut se trouver dans ce hub, une etape ou l'autre. */
    Set<String> places(Hub h, Personnage p) {
        Set<String> r = new TreeSet<>();
        if (h.reperes().containsKey(p.chez())) r.add(p.chez());
        for (Chapitre c : chapitres) if (c.hub().equals(h)) for (Etape e : c.etapes()) if (e.places().containsKey(p.cle())) r.add(e.places().get(p.cle()));
        return r;
    }
}
