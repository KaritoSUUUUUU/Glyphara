package fr.glyphara.menus;

import org.bukkit.Material;

/** Une ligne d'un menu. affichage : "page", "coffre", ou vide pour les deux. */
public record Entree(String glyphe, Material icone, String court, String titre, String texte, String scene, String action, String affichage) {
    public boolean visible(String mode) {
        return affichage.isEmpty() || affichage.equals(mode);
    }
}
