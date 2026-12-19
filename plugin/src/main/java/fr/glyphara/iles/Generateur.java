package fr.glyphara.iles;

import java.util.List;
import java.util.Map;

import org.bukkit.Material;

/** Les niveaux du generateur, tels que le plugin d'iles les applique. Vide si l'amelioration n'existe pas. */
public record Generateur(List<Niveau> niveaux) {
    /**
     * @param prixSuivant pour passer au niveau suivant, 0 au dernier
     * @param taux        sur 100 blocs, sans les blocs absents
     */
    public record Niveau(int numero, long prixSuivant, Map<Material, Integer> taux) {
        public Niveau {
            taux = Map.copyOf(taux);
        }

        public int taux(Material m) {
            return taux.getOrDefault(m, 0);
        }
    }

    public Generateur {
        niveaux = List.copyOf(niveaux);
    }

    /** null si ce niveau n'existe pas */
    public Niveau niveau(int numero) {
        return numero < 1 || numero > niveaux.size() ? null : niveaux.get(numero - 1);
    }

    /** Ce qui rendrait le menu ou le wiki faux. Le menu a 8 cases de niveau. */
    public List<String> problemes() {
        if (niveaux.isEmpty()) return List.of("generateur : amelioration generator-rates absente de SuperiorSkyblock2");
        List<String> r = new java.util.ArrayList<>();
        if (niveaux.size() > 8) r.add("generateur : " + niveaux.size() + " niveaux, le menu en montre 8");
        for (Niveau n : niveaux) {
            int total = n.taux().values().stream().mapToInt(Integer::intValue).sum();
            if (total != 100) r.add("generateur : les taux du niveau " + n.numero() + " font " + total + " au lieu de 100");
        }
        return r;
    }
}
