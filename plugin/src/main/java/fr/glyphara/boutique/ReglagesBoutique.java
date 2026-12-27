package fr.glyphara.boutique;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import fr.glyphara.noyau.Lecteur;
import fr.glyphara.wiki.Wiki;

/** boutique.yml. Tous les prix sont en centimes : un prix a virgule se tromperait en s'additionnant. */
public record ReglagesBoutique(List<Rayon> rayons, List<Interdit> interdits) {
    /** @param vente true : le joueur vend ; false : il achete */
    public record Rayon(String cle, String nom, String texte, String glyphe, Material icone, boolean vente, List<Article> articles) { }

    /**
     * @param cle    unique dans toute la boutique : minerais-iron_ingot
     * @param formes ce qui se vend sous ce nom, avec son prix ; l'objet lui-meme en premier
     * @param paquet le plus grand achat en un clic
     */
    public record Article(String cle, Material objet, String nom, String texte, Map<Material, Long> formes, int paquet) {
        public long prix() {
            return formes.get(objet);
        }

        /** Quantites proposees a l'achat. */
        public List<Integer> lots() {
            return paquet == 1 ? List.of(1) : List.of(1, paquet / 4, paquet);
        }
    }

    /**
     * Une ligne de « jamais-vendre » : un objet du jeu, ou une marque invisible posee sur un objet par un plugin.
     *
     * @param valeur ce que dit la marque, null pour n'importe quoi
     */
    public record Interdit(Material objet, NamespacedKey marque, String valeur) {
        boolean vise(ItemStack i) {
            if (objet != null) return i.getType() == objet;
            var m = i.getPersistentDataContainer();
            return valeur == null ? m.has(marque) : m.has(marque, PersistentDataType.STRING) && valeur.equals(m.get(marque, PersistentDataType.STRING));
        }
    }

    /** Un rayon, ou un de ses articles. rayon null : l'accueil. */
    public record Endroit(Rayon rayon, Article article) { }

    public static ReglagesBoutique lire(Lecteur l) {
        List<Rayon> rayons = new ArrayList<>();
        Map<Material, String> vendus = new LinkedHashMap<>(), achetes = new LinkedHashMap<>();
        for (var s : l.sections("rayons")) {
            Lecteur x = s.getValue();
            if (!s.getKey().matches("[a-z]+")) x.erreur("nom du rayon", "lettres minuscules sans accent attendues");
            String sens = x.texte("sens");
            if (!List.of("vente", "achat").contains(sens)) x.erreur("sens", "vente ou achat attendu");
            boolean vente = sens.equals("vente");
            List<Article> articles = new ArrayList<>();
            for (var a : x.sections("articles")) {
                Lecteur y = a.getValue();
                Material m = image(y, y.matiere("objet", a.getKey()));
                Map<Material, Long> formes = new LinkedHashMap<>();
                formes.put(m, y.centimes("prix"));
                if (y.a("aussi")) for (String k : y.cles("aussi")) formes.put(y.matiere("aussi", k), y.centimes("aussi." + k));
                if (!vente && formes.size() > 1) y.erreur("aussi", "seulement pour un rayon de vente");
                for (Material f : formes.keySet()) if ((vente ? vendus : achetes).put(f, a.getKey()) != null) y.erreur(f.name(), "present deux fois");
                int paquet = y.entier("paquet", 1, 64, 64);
                if (!List.of(1, 16, 64).contains(paquet)) y.erreur("paquet", "1, 16 ou 64 attendu");
                articles.add(new Article(s.getKey() + "-" + a.getKey().toLowerCase(Locale.ROOT), m, y.texte("nom"), y.texte("texte"), formes, paquet));
            }
            if (articles.isEmpty() || articles.size() > 10) x.erreur("articles", articles.size() + " articles, de 1 a 10 par rayon");
            rayons.add(new Rayon(s.getKey(), x.texte("nom"), x.texte("texte"), x.glyphe("glyphe"), x.matiere("icone"), vente, List.copyOf(articles)));
        }
        long ventes = rayons.stream().filter(Rayon::vente).count(), achats = rayons.size() - ventes;
        if (ventes < 1 || ventes > 3) l.erreur("rayons", ventes + " rayons de vente, de 1 a 3");
        if (achats < 1 || achats > 5) l.erreur("rayons", achats + " rayons d'achat, de 1 a 5");
        rayons.sort(java.util.Comparator.comparing(r -> !r.vente()));       // la vente d'abord, quel que soit l'ordre du fichier
        return new ReglagesBoutique(List.copyOf(rayons), interdits(l));
    }

    private static List<Interdit> interdits(Lecteur l) {
        List<Interdit> r = new ArrayList<>();
        for (String x : l.liste("jamais-vendre")) {
            if (x.matches("[A-Z0-9_]+")) {
                r.add(new Interdit(l.matiere("jamais-vendre", x), null, null));
                continue;
            }
            String[] m = x.split("=", 2);
            NamespacedKey k = m[0].contains(":") ? NamespacedKey.fromString(m[0]) : null;
            if (k == null) l.erreur("jamais-vendre", "« OBJET », « plugin:marque » ou « plugin:marque=valeur » attendu : " + x);
            else r.add(new Interdit(null, k, m.length == 2 ? m[1] : null));
        }
        return List.copyOf(r);
    }

    private static Material image(Lecteur x, Material m) {
        if (!Wiki.image(Wiki.image(m))) x.erreur(m.name(), "pas d'image sur les pages : lance python3 design/interface/charte.py");
        return m;
    }

    /** La meme boutique, sans ces objets : ni a vendre, ni a acheter. Un rayon vide disparait. */
    public ReglagesBoutique sans(Set<Material> refuses) {
        if (refuses.isEmpty()) return this;
        List<Rayon> l = new ArrayList<>();
        for (Rayon r : rayons) {
            List<Article> a = new ArrayList<>();
            for (Article x : r.articles()) {
                if (refuses.contains(x.objet())) continue;
                Map<Material, Long> formes = new LinkedHashMap<>(x.formes());
                formes.keySet().removeAll(refuses);
                a.add(new Article(x.cle(), x.objet(), x.nom(), x.texte(), formes, x.paquet()));
            }
            if (!a.isEmpty()) l.add(new Rayon(r.cle(), r.nom(), r.texte(), r.glyphe(), r.icone(), r.vente(), List.copyOf(a)));
        }
        return new ReglagesBoutique(List.copyOf(l), interdits);
    }

    /** null pour une cle inconnue, l'accueil pour une cle vide. */
    public Endroit aller(String cle) {
        if (cle.isEmpty()) return new Endroit(null, null);
        for (Rayon r : rayons) {
            if (r.cle().equals(cle)) return new Endroit(r, null);
            for (Article a : r.articles()) if (a.cle().equals(cle)) return new Endroit(r, a);
        }
        return null;
    }

    public List<Rayon> rayons(boolean vente) {
        return rayons.stream().filter(r -> r.vente() == vente).toList();
    }

    /** Tout ce qui se vend, et sous quel article. */
    public Map<Material, Article> ventes() {
        Map<Material, Article> m = new LinkedHashMap<>();
        for (Rayon r : rayons(true)) for (Article a : r.articles()) a.formes().keySet().forEach(f -> m.put(f, a));
        return m;
    }

    public Map<Material, Long> achats() {
        Map<Material, Long> m = new LinkedHashMap<>();
        for (Rayon r : rayons(false)) for (Article a : r.articles()) m.put(a.objet(), a.prix());
        return m;
    }

    public int nombre() {
        return rayons.stream().mapToInt(r -> r.articles().size()).sum();
    }
}
