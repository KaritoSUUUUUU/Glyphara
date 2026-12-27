package fr.glyphara.menus;

import org.bukkit.Material;

/** Une ligne d'un menu. affichage : "page", "coffre", ou vide pour les deux. */
public record Entree(String glyphe, Material icone, String court, String titre, String texte, String scene, String action, String affichage) {
    public boolean visible(String mode) {
        return affichage.isEmpty() || affichage.equals(mode);
    }

    /** Un reglage plutot qu'une destination : la page le met en haut, a cote du titre. */
    public boolean enTete() {
        return action.equals("affichage-coffre");
    }
}
