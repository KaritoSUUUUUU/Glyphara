package fr.glyphara.wiki;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.bukkit.Material;

import fr.glyphara.boutique.ReglagesBoutique;
import fr.glyphara.iles.Generateur;
import fr.glyphara.iles.IleDepart;
import fr.glyphara.histoire.ReglagesHistoire;
import fr.glyphara.menus.Entree;
import fr.glyphara.menus.PagesHistoire;
import fr.glyphara.noyau.Reglages;
import fr.glyphara.noyau.Textes;
import fr.glyphara.paliers.ReglagesPaliers;
import fr.glyphara.paliers.ReglagesValeurs;

/** Le wiki : des fiches faites a partir des reglages reellement charges. Personne ne les ecrit. */
public record Wiki(ReglagesWiki textes, List<Categorie> categories, List<String> problemes) {
    /** 12 fiches au plus : au-dela, il faudra des pages. */
    public static final int MAX = 12;
    /** La rubrique dont chaque joueur ne voit que ce qu'il a deja croise : voir Glyphara.connue. */
    public static final String PERSONNAGES = "personnages";

    public record Categorie(String cle, ReglagesWiki.Rubrique rubrique, List<Fiche> fiches) { }

    /** Ou l'on est dans le wiki. categorie null : l'accueil ; fiche null : la categorie. */
    public record Endroit(Categorie categorie, Fiche fiche) { }

    /** @param outil pour un bloc : bois, pierre, fer ou diamant */
    public static Wiki faire(Reglages r, Generateur g, Function<Material, String> outil) {
        ReglagesWiki t = r.wiki();
        List<String> p = new ArrayList<>();
        List<Categorie> c = new ArrayList<>();
        for (String cle : ReglagesWiki.RUBRIQUES) {
            List<Fiche> f = switch (cle) {
                case "iles" -> iles(t, r.iles(), p);
                case PERSONNAGES -> personnages(r.histoire());
                case "paliers" -> paliers(t, r.paliers());
                case "generateur" -> niveaux(t, g, p);
                case "minerais" -> minerais(t, g, outil, r.rayons());
                case "valeurs" -> valeurs(t, r.valeurs());
                case "premiers-pas" -> etapes(t, r.tutoriel().entrees());
                default -> commandes(r.aide());
            };
            if (f.size() > MAX) p.add("wiki : " + f.size() + " fiches dans " + cle + ", " + MAX + " au plus");
            if (!f.isEmpty()) c.add(new Categorie(cle, t.rubriques().get(cle), List.copyOf(f)));
        }
        Set<String> cles = new HashSet<>();
        for (Categorie x : c) {
            if (!cles.add(x.cle())) p.add("wiki : deux pages s'appellent " + x.cle());
            for (Fiche f : x.fiches()) {
                if (!cles.add(f.cle())) p.add("wiki : deux fiches s'appellent " + f.cle());
                if (f.texte().isBlank()) p.add("wiki : fiche sans description, " + f.cle());
                if (!image(f.image())) p.add("wiki : image absente, " + f.image());
                for (Fiche.Objet o : f.objets()) if (!image(image(o.matiere()))) p.add("wiki : image absente, " + image(o.matiere()));
            }
        }
        return new Wiki(t, List.copyOf(c), p.stream().distinct().toList());
    }

    // ------------------------------------------------------------------------------------------ les fiches
    private static List<Fiche> iles(ReglagesWiki t, List<IleDepart> iles, List<String> p) {
        return iles.stream().map(i -> new Fiche(cle(i.nom()), i.nom(), t.phrases().get("ile"), i.icone(), image(i.icone()), "", i.texte(), t.phrases().get("ile-coffre"),
                List.of(), i.contenu().stream().map(x -> new Fiche.Objet(x.objet(), nom(t, x.objet(), p), x.nombre(), "× " + x.nombre(), "")).toList(), List.of())).toList();
    }

    private static List<Fiche> personnages(ReglagesHistoire h) {
        return PagesHistoire.connaissables(h).stream().map(p -> new Fiche(PagesHistoire.fiche(p), p.nom(), p.role(), Material.PLAYER_HEAD, p.visage(), "", p.texte(), "", List.of(), List.of(), List.of())).toList();
    }

    private static List<Fiche> niveaux(ReglagesWiki t, Generateur g, List<String> p) {
        for (Generateur.Niveau n : g.niveaux()) {
            for (Material m : n.taux().keySet()) if (!t.minerais().containsKey(m)) p.add("wiki : " + m + " sort du generateur mais manque dans textes/wiki.yml > minerais");
        }
        List<Fiche> r = new ArrayList<>();
        for (Generateur.Niveau n : g.niveaux()) {
            Generateur.Niveau avant = g.niveau(n.numero() - 1);
            List<Fiche.Objet> o = new ArrayList<>();
            List<String> neufs = new ArrayList<>();
            t.minerais().forEach((m, x) -> {
                if (n.taux(m) == 0) return;
                o.add(new Fiche.Objet(m, x.nom(), n.taux(m), n.taux(m) + " %", cle(x.nom())));
                if (avant != null && avant.taux(m) == 0) neufs.add(x.nom());
            });
            String texte = avant == null ? t.phrases().get("niveau-premier") : neufs.isEmpty() ? t.phrases().get("niveau-rien")
                    : Textes.remplir(t.phrases().get("niveau-nouveau"), "noms", String.join(", ", neufs));
            String prix = avant == null ? "" : Textes.argent(avant.prixSuivant());
            r.add(new Fiche("niveau-" + n.numero(), Textes.remplir(t.phrases().get("niveau"), "niveau", n.numero()), avant == null ? t.phrases().get("niveau-depart") : prix,
                    Material.COBBLESTONE, "n-" + n.numero(), "", texte, t.phrases().get("niveau-taux"), List.of(), o,
                    avant == null ? List.of() : List.of(Textes.remplir(t.phrases().get("niveau-prix"), "prix", prix, "avant", avant.numero()))));
        }
        return r;
    }

    private static List<Fiche> minerais(ReglagesWiki t, Generateur g, Function<Material, String> outil, ReglagesBoutique b) {
        List<Fiche> r = new ArrayList<>();
        t.minerais().forEach((m, x) -> {
            int premier = g.niveaux().stream().filter(n -> n.taux(m) > 0).mapToInt(Generateur.Niveau::numero).findFirst().orElse(0);
            if (premier == 0) return;       // le generateur ne le donne plus : sa fiche disparait
            List<String> faits = new ArrayList<>(List.of(Textes.remplir(t.phrases().get("minerai-outil"), "outil", t.outils().get(outil.apply(m)))));
            b.rayons(true).stream().flatMap(y -> y.articles().stream()).filter(a -> a.nom().equals(x.nom())).findFirst()
                    .ifPresent(a -> faits.add(Textes.remplir(t.phrases().get("minerai-prix"), "prix", Textes.prix(a.prix()))));
            r.add(new Fiche(cle(x.nom()), x.nom(), Textes.remplir(t.phrases().get("niveau"), "niveau", premier), m, image(m), "", x.texte(), t.phrases().get("minerai-taux"),
                    g.niveaux().stream().map(n -> new Fiche.Barre(Textes.remplir(t.phrases().get("minerai-niveau"), "niveau", n.numero()), n.taux(m), "niveau-" + n.numero())).toList(),
                    List.of(), faits));
        });
        return r;
    }

    private static List<Fiche> paliers(ReglagesWiki t, ReglagesPaliers r) {
        List<Fiche> l = new ArrayList<>();
        Map<String, String> m = t.phrases();
        for (ReglagesPaliers.Palier p : r.paliers()) {
            boolean premier = p.numero() == 1, paye = p.prix() > 0;
            Object[] v = {"niveau", p.niveau(), "generateur", p.generateur(), "prix", Textes.argent(p.prix())};
            List<String> faits = new ArrayList<>(List.of(Textes.remplir(m.get("palier-taille"), "cote", p.cote()), Textes.remplir(m.get("palier-membres"), "membres", p.membres())));
            int ouvert = ReglagesPaliers.generateurMax(p.numero());
            if (ouvert <= ReglagesPaliers.GENERATEURS) faits.add(Textes.remplir(m.get("palier-generateur"), "generateur", ouvert));
            l.add(new Fiche(cle(p.nom()), p.nom(), premier ? m.get("palier-depart") : Textes.remplir(m.get(paye ? "palier-court-prix" : "palier-court"), v), Material.BEACON,
                    "n-" + p.numero(), "", Textes.remplir(m.get(premier ? "palier-premier" : paye ? "palier-prix" : "palier-texte"), v), "", List.of(), List.of(), faits));
        }
        return l;
    }

    private static List<Fiche> valeurs(ReglagesWiki t, ReglagesValeurs r) {
        Map<String, String> m = t.phrases();
        String detail = Textes.remplir(m.get("valeur-niveau"), "n", r.parNiveau()),
                seuils = Textes.remplir(m.get("valeur-seuils"), "plein", Textes.nombre(r.plein()), "demi", Textes.nombre(r.demi()));
        return r.familles().stream().map(f -> new Fiche("valeur-" + f.cle(), f.nom(), Textes.remplir(m.get("valeur-court"), "n", f.blocs().size()), f.icone(), image(f.icone()), "", f.texte(), detail, List.of(),
                f.blocs().entrySet().stream().map(b -> new Fiche.Objet(b.getKey(), r.noms().get(b.getKey()), 1,
                        Textes.remplir(m.get(b.getValue() == 1 ? "valeur-point" : "valeur-points"), "n", Textes.nombre(b.getValue())), "")).toList(), List.of(seuils))).toList();
    }

    private static List<Fiche> etapes(ReglagesWiki t, List<Entree> l) {
        List<Fiche> r = new ArrayList<>();
        for (Entree e : l) {
            r.add(new Fiche(cle(e.court()), e.court(), Textes.remplir(t.phrases().get("etape"), "niveau", r.size() + 1), e.icone(), "g-" + e.glyphe() + "-jade", e.scene(),
                    e.texte(), "", List.of(), List.of(), List.of()));
        }
        return r;
    }

    /** Une fiche par groupe. */
    private static List<Fiche> commandes(ReglagesAide a) {
        return a.groupes().stream().map(g -> new Fiche("commandes-" + g.cle(), g.nom(), String.join(", ", g.commandes().stream().limit(5).map(c -> c.commande().replace(' ', '\u00a0')).toList()) + (g.commandes().size() > 5 ? "..." : ""), g.icone(),
                "g-" + g.glyphe() + "-jade", "", g.texte(), "", List.of(), List.of(), List.of(), g.commandes())).toList();
    }

    private static String nom(ReglagesWiki t, Material m, List<String> p) {
        if (t.minerais().containsKey(m)) return t.minerais().get(m).nom();
        if (!t.objets().containsKey(m)) p.add("wiki : " + m + " n'a pas de nom dans textes/wiki.yml > objets");
        return t.objets().getOrDefault(m, m.name());
    }

    public static String image(Material m) {
        return "o-" + m.name().toLowerCase(Locale.ROOT);
    }

    /** L'image est-elle livree avec le plugin ? */
    public static boolean image(String nom) {
        return Wiki.class.getResource("/pages/" + nom + ".png") != null;
    }

    // ------------------------------------------------------------------------------------------ s'y retrouver
    /** « Émeraude » donne emeraude, « /is invite » donne is-invite. */
    public static String cle(String texte) {
        return Normalizer.normalize(texte.replace("œ", "oe"), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    public int nombre() {
        return categories.stream().mapToInt(c -> c.fiches().size()).sum();
    }

    /** L'accueil pour une cle vide, null pour une cle inconnue. */
    public Endroit aller(String cle) {
        if (cle.isEmpty()) return new Endroit(null, null);
        for (Categorie c : categories) {
            if (c.cle().equals(cle)) return new Endroit(c, null);
            for (Fiche f : c.fiches()) if (f.cle().equals(cle)) return new Endroit(c, f);
        }
        return null;
    }

    /** Fiches qui correspondent : un seul resultat si le nom est exact, sinon celles qui contiennent tous les mots. */
    public List<Fiche> chercher(String texte, Predicate<Fiche> connue) {
        String q = cle(texte);
        if (q.isEmpty()) return List.of();
        List<Fiche> toutes = categories.stream().flatMap(c -> c.fiches().stream()).filter(connue).toList();
        for (Fiche f : toutes) if (f.cle().equals(q) || f.commandes().stream().anyMatch(c -> cle(c.commande()).equals(q))) return List.of(f);
        return toutes.stream().filter(f -> {
            String ou = f.cle() + "-" + cle(f.court());
            return java.util.Arrays.stream(q.split("-")).allMatch(ou::contains);
        }).toList();
    }

    /** Pour la completion de /wiki. */
    public List<String> cles(Predicate<Fiche> connue) {
        return categories.stream().flatMap(c -> java.util.stream.Stream.concat(java.util.stream.Stream.of(c.cle()), c.fiches().stream().filter(connue).map(Fiche::cle))).sorted().collect(Collectors.toList());
    }

    /** Des fleches vers les fiches voisines ? Pas entre personnages : elles meneraient a quelqu'un que le joueur n'a pas rencontre. */
    public static boolean feuilleter(Categorie c) {
        return c.fiches().size() > 1 && !c.cle().equals(PERSONNAGES);
    }

    /** La fiche voisine dans la meme categorie, en boucle. */
    public static Fiche voisine(Categorie c, Fiche f, int pas) {
        int n = c.fiches().size();
        return c.fiches().get(Math.floorMod(c.fiches().indexOf(f) + pas, n));
    }

    public String mot(String cle) {
        return textes.mots().get(cle);
    }

    public Map<Material, ReglagesWiki.Minerai> nomsDesMinerais() {
        return textes.minerais();
    }
}
