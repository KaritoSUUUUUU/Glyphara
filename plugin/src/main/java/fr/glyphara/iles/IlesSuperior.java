package fr.glyphara.iles;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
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
import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import com.bgsoftware.superiorskyblock.api.upgrades.Upgrade;
import com.bgsoftware.superiorskyblock.api.upgrades.UpgradeLevel;
import com.bgsoftware.superiorskyblock.api.upgrades.cost.UpgradeCost;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;

/** Les iles de SuperiorSkyblock2, par son API. */
public final class IlesSuperior implements Iles, Listener {
    private static final String GENERATEUR = "generator-rates";

    private final Plugin plugin;
    private final Supplier<List<IleDepart>> iles;
    private final Supplier<int[]> coffre;
    private final Consumer<Player> choisir;
    private final Consumer<Player> ameliorer;
    private final BiConsumer<Player, IleDepart> creee;

    /**
     * @param choisir remplace le menu de creation de SuperiorSkyblock2 (/is sans ile, /is create)
     * @param ameliorer remplace son menu d'ameliorations (/is upgrade)
     * @param creee   appele quand l'ile d'un joueur vient d'etre posee
     */
    public IlesSuperior(Plugin plugin, Supplier<List<IleDepart>> iles, Supplier<int[]> coffre, Consumer<Player> choisir, Consumer<Player> ameliorer,
                        BiConsumer<Player, IleDepart> creee) {
        this.plugin = plugin;
        this.iles = iles;
        this.coffre = coffre;
        this.choisir = choisir;
        this.ameliorer = ameliorer;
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

    // ------------------------------------------------------------------------------------------ generateur et argent
    private static Upgrade amelioration() {
        return SuperiorSkyblockAPI.getUpgrades().isUpgrade(GENERATEUR) ? SuperiorSkyblockAPI.getUpgrades().getUpgrade(GENERATEUR) : null;
    }

    @Override
    public Generateur generateur() {
        Upgrade u = amelioration();
        List<Generateur.Niveau> r = new java.util.ArrayList<>();
        var monde = SuperiorSkyblockAPI.getSettings().getWorlds().getDefaultWorldDimension();
        for (int i = 1; u != null && i <= u.getMaxUpgradeLevel(); i++) {
            UpgradeLevel l = u.getUpgradeLevel(i);
            java.util.Map<Material, Integer> taux = new java.util.HashMap<>();
            l.getGeneratorAmounts(monde).forEach((bloc, n) -> {
                Material m = Material.getMaterial(bloc);
                if (m == null) plugin.getLogger().severe("generateur : bloc inconnu au niveau " + l.getLevel() + ", " + bloc);
                else if (n > 0) taux.merge(m, n, Integer::sum);
            });
            long prix = i == u.getMaxUpgradeLevel() ? 0 : l.getCosts().stream().map(UpgradeCost::getCost).reduce(BigDecimal.ZERO, BigDecimal::add).longValue();
            r.add(new Generateur.Niveau(i, prix, taux));
        }
        return new Generateur(r);
    }

    @Override
    public int niveauGenerateur(Player p) {
        Island ile = SuperiorSkyblockAPI.getPlayer(p).getIsland();
        Upgrade u = amelioration();
        return ile == null || u == null ? 0 : ile.getUpgradeLevel(u).getLevel();
    }

    /** Passe par /is rankup : SuperiorSkyblock2 garde ses controles, son evenement et ses commandes. */
    @Override
    public Amelioration ameliorerGenerateur(Player p) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(p);
        int avant = niveauGenerateur(p);
        if (avant == 0 || avant >= amelioration().getMaxUpgradeLevel()) return Amelioration.REFUSEE;
        if (!sp.getIsland().hasPermission(sp, IslandPrivilege.getByName("RANKUP"))) return Amelioration.SANS_DROIT;
        if (!sp.getIsland().getUpgradeLevel(amelioration()).getCosts().stream().allMatch(c -> c.hasEnoughBalance(sp))) return Amelioration.TROP_CHER;
        p.performCommand("is rankup " + GENERATEUR);
        return niveauGenerateur(p) > avant ? Amelioration.FAITE : Amelioration.REFUSEE;
    }

    @Override
    public List<Player> equipe(Player p) {
        Island ile = SuperiorSkyblockAPI.getPlayer(p).getIsland();
        return ile == null ? List.of(p) : ile.getIslandMembers(true).stream().map(SuperiorPlayer::asPlayer).filter(java.util.Objects::nonNull).toList();
    }

    /** Le niveau de SuperiorSkyblock2, le meme que /is level, dont les decimales font l'XP. Le Lot 3 le remplacera par notre calcul, sur la meme echelle. */
    @Override
    public Progres progres(Player p) {
        Island ile = SuperiorSkyblockAPI.getPlayer(p).getIsland();
        if (ile == null) return null;
        long points = ile.getIslandLevel().max(BigDecimal.ZERO).movePointRight(2).longValue();
        return new Progres(points / Progres.XP_PAR_NIVEAU, (int) (points % Progres.XP_PAR_NIVEAU));
    }

    @Override
    public long argent(Player p) {
        return SuperiorSkyblockAPI.getProviders().getEconomyProvider().getBalance(SuperiorSkyblockAPI.getPlayer(p)).longValue();
    }

    @Override
    public boolean donner(Player p, long montant) {
        var r = SuperiorSkyblockAPI.getProviders().getEconomyProvider().depositMoney(SuperiorSkyblockAPI.getPlayer(p), montant);
        if (r.hasFailed()) plugin.getLogger().severe(montant + " non verses a " + p.getName() + " : " + r.getErrorMessage());
        return !r.hasFailed();
    }

    // ------------------------------------------------------------------------------------------ evenements
    /** /is sans ile et /is upgrade ouvrent nos menus. */
    @EventHandler(ignoreCancelled = true)
    public void menu(PlayerOpenMenuEvent e) {
        String menu = e.getMenuView() == null ? "" : e.getMenuView().getMenu().getIdentifier();
        Consumer<Player> suite = switch (menu) {
            case "MenuIslandCreation" -> choisir;
            case "MenuIslandUpgrades" -> ameliorer;
            default -> null;
        };
        if (suite == null) return;
        Player p = e.getPlayer().asPlayer();
        if (p == null) return;
        e.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isConnected()) suite.accept(p);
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
