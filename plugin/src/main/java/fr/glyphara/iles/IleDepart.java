package fr.glyphara.iles;

import java.util.List;

import org.bukkit.Material;

/** Une ile proposee a la creation (iles.yml). */
public record IleDepart(String cle, String nom, String texte, String schema, String biome, Material icone, List<Lot> contenu) {
    public record Lot(Material objet, int nombre) { }

    public IleDepart {
        contenu = List.copyOf(contenu);
    }
}
