package fr.glyphara.menus;

import org.bukkit.Material;

/**
 * Une ligne d'un menu.
 *
 * @param cadre     forme de son cadre dans l'arbre : tache, but ou defi
 * @param affichage "page", "coffre", ou vide pour les deux
 */
public record Entree(Material icone, String cadre, String court, String titre, String texte, String scene, String action, String affichage) {
    public boolean visible(String mode) {
        return affichage.isEmpty() || affichage.equals(mode);
    }
}
