package fr.glyphara.histoire;

import java.util.List;

import org.bukkit.Material;

/**
 * Un personnage de l'histoire. Sa place vient de hubs.yml, jamais d'ici.
 *
 * @param peau   image de la peau, vide pour Grelot, qui est un renard du jeu
 * @param fin    bras fins
 * @param metier du villageois montre a ceux qui n'ont pas le pack
 * @param main   objet tenu, null s'il a les mains vides
 * @param chez   son repere, quand aucune etape ne le place ailleurs
 * @param texte  sa fiche du wiki, vide s'il n'en a pas
 */
public record Personnage(String cle, String nom, String role, String peau, boolean fin, String metier, Material main, String chez, List<String> salut, String texte) {
    public boolean renard() {
        return peau.isEmpty();
    }

    /** L'image du visage, dans les pages. */
    public String visage() {
        return "t-" + cle;
    }
}
