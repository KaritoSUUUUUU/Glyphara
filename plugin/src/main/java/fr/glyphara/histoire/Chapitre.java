package fr.glyphara.histoire;

import java.util.List;
import java.util.Map;

import org.bukkit.Material;

/** Un fichier histoire/chapitre-NN.yml : des etapes, dans l'ordre. @param suite ce que dit le journal une fois le chapitre fini */
public record Chapitre(int numero, String titre, Hub hub, List<Etape> etapes, String suite) {
    public enum Genre { PARLER, FAIRE, LIVRER }

    /** Ce que « faire » compte. */
    public enum Geste { BOIS, GENERATEUR, POUSSE }

    /**
     * @param depart     repere ou le joueur se tient au debut de l'etape, vide s'il est libre
     * @param places     personnage, puis le repere ou il attend pendant cette etape
     * @param rencontres ceux a qui parler, dans l'ordre que le joueur veut
     * @param refuser    « Plus tard » est aussi ecrit a cote du dernier bouton
     * @param ensuite    vide, ou creer-ile
     */
    public record Etape(String id, String partie, Genre genre, String but, String aide, String depart, Map<String, String> places, List<Rencontre> rencontres, boolean refuser, List<Don> dons,
                        Geste geste, int nombre, Livraison livraison, long argent, String ensuite) {
        public Rencontre rencontre(String qui) {
            return rencontres.stream().filter(r -> r.avec().equals(qui)).findFirst().orElse(null);
        }
    }

    /** @param siIle ce qu'il dit a un joueur qui a deja une ile, vide s'il dit la meme chose a tous */
    public record Rencontre(String avec, String but, List<String> dialogue, List<String> siIle, String bouton) { }

    /** Un objet offert, une seule fois par joueur. Il porte la marque glyphara:histoire. */
    public record Don(Material objet, int nombre, String nom) { }

    /**
     * @param demande ce qu'il dit tant qu'il manque quelque chose
     * @param merci   ce qu'il dit une fois servi
     */
    public record Livraison(String avec, List<Besoin> besoins, List<String> demande, List<String> merci) { }

    /** @param objets tous ceux qui conviennent : n'importe quel bois, par exemple */
    public record Besoin(String nom, Material icone, java.util.Set<Material> objets, int nombre) { }

    /** Les parties, dans l'ordre : le reveil, le village... */
    public List<String> parties() {
        return etapes.stream().map(Etape::partie).distinct().toList();
    }

    public Etape etape(String id) {
        return etapes.stream().filter(e -> e.id().equals(id)).findFirst().orElse(null);
    }
}
