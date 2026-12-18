package fr.glyphara.iles;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.events.PlayerOpenMenuEvent;
import com.bgsoftware.superiorskyblock.api.events.PostIslandCreateEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;

/** Les iles de SuperiorSkyblock2, par son API. */
public final class IlesSuperior implements Iles, Listener {
    private final Plugin plugin;
    private final Supplier<List<IleDepart>> iles;
    private final Supplier<int[]> coffre;
    private final Consumer<Player> choisir;
    private final BiConsumer<Player, IleDepart> creee;

    /**
     * @param choisir remplace le menu de creation de SuperiorSkyblock2 (/is sans ile, /is create)
     * @param creee   appele quand l'ile d'un joueur vient d'etre posee
     */
    public IlesSuperior(Plugin plugin, Supplier<List<IleDepart>> iles, Supplier<int[]> coffre, Consumer<Player> choisir, BiConsumer<Player, IleDepart> creee) {
        this.plugin = plugin;
        this.iles = iles;
        this.coffre = coffre;
        this.choisir = choisir;
        this.creee = creee;
    }

    public static Biome biome(String nom) {
        return Registry.BIOME.get(NamespacedKey.minecraft(nom.toLowerCase(java.util.Locale.ROOT)));
    }

    /** Ce qui empecherait de creer une ile : a signaler au demarrage, pas quand un joueur clique. */
    public List<String> problemes() {
        List<String> r = new java.util.ArrayList<>();
        for (IleDepart i : iles.get()) {
            if (SuperiorSkyblockAPI.getSchematics().getSchematic(i.schema()) == null) r.add("schema absent de SuperiorSkyblock2 : " + i.schema());
            if (biome(i.biome()) == null) r.add("biome inconnu : " + i.biome());
        }
        return r;
    }

    @Override
    public boolean aUneIle(Player p) {
        return SuperiorSkyblockAPI.getPlayer(p).hasIsland();
    }

    @Override
    public boolean creer(Player p, IleDepart ile) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(p);
        Biome b = biome(ile.biome());
        if (sp.hasIsland() || b == null || SuperiorSkyblockAPI.getGrid().hasActiveCreateRequest(sp)
                || SuperiorSkyblockAPI.getSchematics().getSchematic(ile.schema()) == null) return false;
        // dernier argument : les blocs de depart ne comptent pas dans la valeur de l'ile
        SuperiorSkyblockAPI.getGrid().createIsland(sp, ile.schema(), BigDecimal.ZERO, BigDecimal.ZERO, b, "", true);
        return true;
    }

    @Override
    public void aller(Player p) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(p);
        if (sp.hasIsland()) sp.teleport(sp.getIsland());
    }

    @Override
    public boolean estMondeIle(World w) {
        return SuperiorSkyblockAPI.getGrid().isIslandsWorld(w);
    }

    @EventHandler(ignoreCancelled = true)
    public void menuCreation(PlayerOpenMenuEvent e) {
        if (e.getMenuView() == null || !"MenuIslandCreation".equals(e.getMenuView().getMenu().getIdentifier())) return;
        Player p = e.getPlayer().asPlayer();
        if (p == null) return;
        e.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isConnected()) choisir.accept(p);
        });
    }

    @EventHandler
    public void creee(PostIslandCreateEvent e) {
        Island ile = e.getIsland();
        Player p = e.getPlayer().asPlayer();
        IleDepart d = iles.get().stream().filter(i -> i.schema().equals(ile.getSchematicName())).findFirst().orElse(null);
        if (d == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            remplir(ile, d);
            if (p != null && p.isConnected()) creee.accept(p, d);
        });
    }

    private void remplir(Island ile, IleDepart d) {
        int[] o = coffre.get();
        Location l = ile.getCenter(SuperiorSkyblockAPI.getSettings().getWorlds().getDefaultWorldDimension()).getBlock().getLocation().add(o[0], o[1], o[2]);
        l.getWorld().getChunkAtAsync(l).thenAccept(c -> {
            if (l.getBlock().getState() instanceof Container k) {
                for (IleDepart.Lot x : d.contenu()) k.getInventory().addItem(new ItemStack(x.objet(), x.nombre()));
            } else {
                plugin.getLogger().severe("Pas de coffre en " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + " sur l'ile " + d.cle()
                        + " : " + l.getBlock().getType() + ". Verifie « coffre » dans iles.yml.");
            }
        });
    }
}
