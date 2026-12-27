package fr.glyphara.paliers;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.bukkit.Material;

import fr.glyphara.noyau.Lecteur;

/**
 * valeurs.yml : ce que rapporte chaque bloc pose sur une ile.
 *
 * @param plein   un meme bloc compte plein jusqu'a ce nombre
 * @param demi    puis a moitie jusqu'a celui-ci, puis plus du tout
 * @param pareils bloc, puis celui sous le nom duquel il compte
 */
public record ReglagesValeurs(int parNiveau, int plein, int demi, List<Famille> familles, Map<Material, String> noms, Map<Material, Material> pareils) {
    public record Famille(String cle, String nom, String texte, Material icone, Map<Material, Integer> blocs) { }

    public static ReglagesValeurs lire(Lecteur l) {
        List<Integer> seuils = l.entiers("seuils", 2);
        if (seuils.get(0) < 1 || seuils.get(1) < seuils.get(0)) l.erreur("seuils", "deux nombres croissants attendus, a partir de 1");
        Map<Material, String> noms = new LinkedHashMap<>();
        l.textes("noms").forEach((k, v) -> noms.put(l.matiere("noms", k), v));
        List<Famille> familles = new ArrayList<>();
        Set<Material> vus = new HashSet<>();
        for (var s : l.sections("familles")) {
            Lecteur x = s.getValue();
            Map<Material, Integer> blocs = new LinkedHashMap<>();
            x.textes("blocs").forEach((k, v) -> {
                Material m = x.matiere("blocs", k);
                if (!v.matches("[1-9]\\d{0,5}")) x.erreur("blocs." + k, "nombre de points attendu, de 1 a 999999 : " + v);
                else blocs.put(m, Integer.parseInt(v));
                if (!vus.add(m)) x.erreur("blocs." + k, "present deux fois");
                if (!noms.containsKey(m)) l.erreur("noms." + k, "texte manquant");
            });
            if (blocs.size() > 9) x.erreur("blocs", blocs.size() + " blocs, 9 au plus par famille");
            familles.add(new Famille(s.getKey(), x.texte("nom"), x.texte("texte"), x.matiere("icone"), blocs));
        }
        Map<Material, Material> pareils = new EnumMap<>(Material.class);
        for (String k : l.cles("pareils")) {
            Material vers = l.matiere("pareils", k);
            if (!vus.contains(vers)) l.erreur("pareils." + k, "ce bloc n'a pas de valeur");
            for (String n : l.liste("pareils." + k)) {
                Material m = l.matiere("pareils." + k, n);
                if (vus.contains(m) || pareils.put(m, vers) != null) l.erreur("pareils." + k, "present deux fois : " + n);
            }
        }
        return new ReglagesValeurs(l.entier("points-par-niveau", 1, 1_000_000), seuils.get(0), seuils.get(1), List.copyOf(familles), noms, pareils);
    }

    /** Tous les blocs qui comptent, par nom : la liste que SuperiorSkyblock2 doit suivre. */
    public Map<String, Integer> suivis() {
        Map<String, Integer> r = new TreeMap<>();
        for (Famille f : familles) f.blocs().forEach((m, v) -> r.put(m.name(), v));
        pareils.forEach((m, vers) -> r.put(m.name(), r.get(vers.name())));
        return r;
    }

    /** Change avec la liste des blocs, leurs points ou l'echelle des niveaux : les iles sont alors recomptees une fois. */
    public int empreinte() {
        return (suivis() + "/" + plein + "/" + demi + "/" + parNiveau).hashCode();
    }

    /** Points d'une ile, d'apres ses blocs poses par les joueurs. */
    public long points(Map<Material, Long> blocs) {
        Map<Material, Long> groupes = new EnumMap<>(Material.class);
        blocs.forEach((m, n) -> groupes.merge(pareils.getOrDefault(m, m), Math.max(0, n), Long::sum));
        long doubles = 0;       // en demi-points : la seconde tranche compte a moitie
        for (Famille f : familles) {
            for (var b : f.blocs().entrySet()) {
                long n = groupes.getOrDefault(b.getKey(), 0L), entiers = Math.min(n, plein), moities = Math.min(n, demi) - entiers;
                doubles += b.getValue() * (2 * entiers + moities);
            }
        }
        return doubles / 2;
    }

    public int niveau(Map<Material, Long> blocs) {
        return (int) Math.min(Integer.MAX_VALUE, points(blocs) / parNiveau);
    }
}
