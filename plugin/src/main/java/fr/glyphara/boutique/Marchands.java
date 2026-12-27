package fr.glyphara.boutique;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import io.papermc.paper.event.player.PlayerPurchaseEvent;

/**
 * Les villageois. Dix boules d'argile coutent $10 a la boutique, un villageois en donne une emeraude, qui se vend $40 : une boucle que les prix seuls
 * ne ferment pas. Un troc dont tout ce qu'on donne s'achete a la boutique, pour moins que ce que rapporte ce qu'on recoit, est donc refuse.
 */
public final class Marchands implements Listener {
    private final Supplier<Map<Material, Double>> couts;
    private final Supplier<ReglagesBoutique> boutique;
    private final Consumer<Player> refuser;

    /** @param couts voir Controle.couts */
    public Marchands(Supplier<Map<Material, Double>> couts, Supplier<ReglagesBoutique> boutique, Consumer<Player> refuser) {
        this.couts = couts;
        this.boutique = boutique;
        this.refuser = refuser;
    }

    @EventHandler(ignoreCancelled = true)
    public void troc(PlayerPurchaseEvent e) {
        List<ItemStack> demande = e.getTrade().getIngredients();
        Map<Material, Integer> m = new EnumMap<>(Material.class);
        for (int k = 0; k < demande.size(); k++) {
            ItemStack i = k == 0 ? e.getTrade().getAdjustedIngredient1() : demande.get(k);
            if (i != null && !i.isEmpty()) m.merge(i.getType(), i.getAmount(), Integer::sum);
        }
        ItemStack recu = e.getTrade().getResult();
        if (!Controle.troc(couts.get(), boutique.get().ventes(), m, recu.getType(), recu.getAmount())) return;
        e.setCancelled(true);
        refuser.accept(e.getPlayer());
    }
}
