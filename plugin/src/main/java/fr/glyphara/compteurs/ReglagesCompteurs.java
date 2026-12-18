package fr.glyphara.compteurs;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.bukkit.Material;

import fr.glyphara.noyau.Lecteur;

/** compteurs.yml */
public record ReglagesCompteurs(int absentApres, Set<Material> mine, Set<Material> bois, Set<Material> cultures, Set<Material> colonnes,
                                Set<Material> fruits, Map<Material, Material> regrouper) {

    public static ReglagesCompteurs lire(Lecteur l) {
        Map<Material, Material> g = new EnumMap<>(Material.class);
        l.textes("regrouper").forEach((a, b) -> g.put(l.matiere("regrouper", a), l.matiere("regrouper." + a, b)));
        ReglagesCompteurs r = new ReglagesCompteurs(l.entier("absent-apres-secondes", 30, 3600), matieres(l, "mine"), matieres(l, "bois"),
                matieres(l, "cultures"), matieres(l, "colonnes"), matieres(l, "fruits"), g);
        Set<Material> vus = EnumSet.noneOf(Material.class);
        for (Set<Material> s : java.util.List.of(r.mine, r.bois, r.cultures, r.colonnes, r.fruits))
            for (Material m : s) if (!vus.add(m)) l.erreur(m.name(), "present dans deux listes");
        return r;
    }

    private static Set<Material> matieres(Lecteur l, String cle) {
        Set<Material> s = EnumSet.noneOf(Material.class);
        for (String n : l.liste(cle)) s.add(l.matiere(cle, n));
        return s;
    }

    public String cle(Material m) {
        return regrouper.getOrDefault(m, m).name();
    }

    /** Blocs dont il faut savoir s'ils ont ete poses a la main. */
    public boolean suivi(Material m) {
        return mine.contains(m) || bois.contains(m) || colonnes.contains(m) || fruits.contains(m);
    }
}
