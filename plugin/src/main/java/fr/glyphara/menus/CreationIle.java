package fr.glyphara.menus;

import java.util.List;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.iles.IleDepart;
import fr.glyphara.noyau.Textes;
import net.kyori.adventure.text.Component;

/** Menu de choix de l'ile : trois tableaux dessines dans le fond, chaque case d'un tableau choisit son ile. */
public final class CreationIle {
    private static final String FOND = "glyphara_creation", TITRE = "Choisis ton île";

    private CreationIle() { }

    /** @param avecPack sans pack, le fond serait illisible : trois icones suffisent */
    public static void ouvrir(Player p, List<IleDepart> iles, boolean avecPack, Logger log) {
        boolean fond = avecPack && FondNexo.charge(FOND, log);
        Component titre = Component.text(TITRE, Textes.ENCRE);
        Coffres.Coffre c = Coffres.creer(fond ? 5 : 3, fond ? Component.text(FondNexo.balises(FOND)).append(titre) : titre);
        for (int n = 0; n < iles.size(); n++) {
            IleDepart ile = iles.get(n);
            ItemStack objet = Coffres.objet(fond ? Material.PAPER : ile.icone(), ile.nom(), ile.texte());
            if (!fond) {
                placer(c, 11 + 2 * n, objet, ile);
                continue;
            }
            objet.editMeta(m -> m.setItemModel(NamespacedKey.minecraft("air")));      // invisible : le dessin est dans le fond
            for (int l = 0; l < 5; l++) for (int k = 0; k < 3; k++) placer(c, 9 * l + 3 * n + k, objet, ile);
        }
        p.openInventory(c.vue);
    }

    private static void placer(Coffres.Coffre c, int ou, ItemStack objet, IleDepart ile) {
        c.vue.setItem(ou, objet);
        c.actions.put(ou, "creer:" + ile.cle());
    }
}
