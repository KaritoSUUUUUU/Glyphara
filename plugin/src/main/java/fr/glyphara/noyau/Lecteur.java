package fr.glyphara.noyau;

import java.util.List;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/** Lit une section YAML en notant chaque erreur avec son chemin, au lieu de s'arreter a la premiere. */
public final class Lecteur {
    private final String ou;
    private final ConfigurationSection s;
    private final List<String> erreurs;

    public Lecteur(String fichier, ConfigurationSection s, List<String> erreurs) {
        this.ou = fichier;
        this.s = s;
        this.erreurs = erreurs;
    }

    public static Lecteur de(String fichier, String yaml, List<String> erreurs) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            erreurs.add(fichier + " : YAML illisible, " + String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
        }
        return new Lecteur(fichier, y, erreurs);
    }

    public void erreur(String cle, String probleme) {
        erreurs.add(ou + " > " + cle + " : " + probleme);
    }

    public String texte(String cle) {
        String v = s.getString(cle);
        if (v == null || v.isBlank()) {
            erreur(cle, "texte manquant");
            return "";
        }
        return v;
    }

    public String texte(String cle, String defaut) {
        return s.getString(cle, defaut);
    }

    public int entier(String cle, int min, int max) {
        if (!s.isInt(cle) || s.getInt(cle) < min || s.getInt(cle) > max) {
            erreur(cle, "nombre entier attendu, de " + min + " a " + max);
            return min;
        }
        return s.getInt(cle);
    }

    /** Pour un reglage ajoute apres coup : un fichier plus ancien reste valide. */
    public int entier(String cle, int min, int max, int defaut) {
        return s.contains(cle) ? entier(cle, min, max) : defaut;
    }

    /** Nom d'un glyphe livre avec le plugin. */
    public String glyphe(String cle) {
        String g = texte(cle);
        if (Lecteur.class.getResource("/pages/g-" + g + "-jade.png") == null) erreur(cle, "inconnu : " + g);
        return g;
    }

    public boolean a(String cle) {
        return s.contains(cle);
    }

    /** Un prix en dollars, deux decimales au plus, rendu en centimes. */
    public long centimes(String cle) {
        try {
            long n = new java.math.BigDecimal(String.valueOf(s.get(cle))).movePointRight(2).longValueExact();
            if (n > 0 && n <= 100_000_000) return n;
        } catch (ArithmeticException | NumberFormatException e) {
            // dit juste apres
        }
        erreur(cle, "prix attendu, de 0.01 a 1000000 avec deux decimales au plus : " + s.get(cle));
        return 1;
    }

    public boolean ouiNon(String cle) {
        if (!s.isBoolean(cle)) erreur(cle, "true ou false attendu");
        return s.getBoolean(cle);
    }

    /** Pour un reglage ajoute apres coup : un fichier plus ancien reste valide. */
    public boolean ouiNon(String cle, boolean defaut) {
        return s.contains(cle) ? ouiNon(cle) : defaut;
    }

    public Material matiere(String cle) {
        return matiere(cle, s.getString(cle));
    }

    public Material matiere(String cle, String nom) {
        Material m = nom == null ? null : Material.getMaterial(nom);
        if (m == null) erreur(cle, "objet Minecraft inconnu : " + nom);
        return m == null ? Material.STONE : m;
    }

    public List<String> liste(String cle) {
        if (!s.isList(cle)) erreur(cle, "liste attendue");
        return s.getStringList(cle);
    }

    /** Noms des cles d'une section, dans l'ordre du fichier. */
    public List<String> cles(String cle) {
        ConfigurationSection c = s.getConfigurationSection(cle);
        if (c == null) {
            erreur(cle, "section manquante");
            return List.of();
        }
        return List.copyOf(c.getKeys(false));
    }

    public List<Integer> entiers(String cle, int combien) {
        List<Integer> l = s.getIntegerList(cle);
        if (l.size() == combien) return l;
        erreur(cle, combien + " nombres entiers attendus");
        return java.util.Collections.nCopies(combien, 0);
    }

    public double decimal(String cle) {
        if (!s.isDouble(cle) && !s.isInt(cle)) erreur(cle, "nombre attendu");
        return s.getDouble(cle);
    }

    public List<Double> decimaux(String cle, int combien) {
        List<Double> l = s.getDoubleList(cle);
        if (l.size() == combien) return l;
        erreur(cle, combien + " nombres attendus");
        return java.util.Collections.nCopies(combien, 0.);
    }

    public Lecteur section(String cle) {
        ConfigurationSection c = s.getConfigurationSection(cle);
        if (c == null) erreur(cle, "section manquante");
        return new Lecteur(ou + " > " + cle, c == null ? new MemoryConfiguration() : c, erreurs);
    }

    /** Sous-sections d'une section, dans l'ordre du fichier. */
    public List<Map.Entry<String, Lecteur>> sections(String cle) {
        return section(cle).sections();
    }

    /** Celles de tout en haut du fichier. */
    public List<Map.Entry<String, Lecteur>> sections() {
        return s.getKeys(false).stream().filter(s::isConfigurationSection).map(k -> Map.entry(k, new Lecteur(ou + " > " + k, s.getConfigurationSection(k), erreurs))).toList();
    }

    /** Elements d'une liste de blocs (- cle: valeur). */
    public List<Lecteur> elements(String cle) {
        List<Map<?, ?>> l = s.getMapList(cle);
        if (l.isEmpty()) erreur(cle, "liste vide ou manquante");
        return java.util.stream.IntStream.range(0, l.size()).mapToObj(i -> {
            MemoryConfiguration m = new MemoryConfiguration();
            l.get(i).forEach((k, v) -> {
                if (v instanceof Map<?, ?> x) m.createSection(String.valueOf(k), x);
                else m.set(String.valueOf(k), v);
            });
            return new Lecteur(ou + " > " + cle + " n° " + (i + 1), m, erreurs);
        }).toList();
    }

    public Map<String, String> textes() {
        Map<String, String> r = new java.util.LinkedHashMap<>();
        for (String k : s.getKeys(false)) r.put(k, String.valueOf(s.get(k)));
        return r;
    }

    /** Textes d'une section dont toutes ces cles sont obligatoires. */
    public Map<String, String> textes(String section, List<String> cles) {
        Map<String, String> r = textes(section);
        for (String c : cles) if (r.getOrDefault(c, "").isBlank()) erreur(section + "." + c, "texte manquant");
        return r;
    }

    public Map<String, String> textes(String cle) {
        ConfigurationSection c = s.getConfigurationSection(cle);
        if (c == null) {
            erreur(cle, "section manquante");
            return Map.of();
        }
        return new Lecteur(ou, c, erreurs).textes();
    }
}
