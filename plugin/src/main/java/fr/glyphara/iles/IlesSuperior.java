package fr.glyphara.iles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Container;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblock;
import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.commands.SuperiorCommand;
import com.bgsoftware.superiorskyblock.api.events.IslandDisbandEvent;
import com.bgsoftware.superiorskyblock.api.events.IslandUpgradeEvent;
import com.bgsoftware.superiorskyblock.api.events.PlayerOpenMenuEvent;
import com.bgsoftware.superiorskyblock.api.events.PostIslandCreateEvent;
import com.bgsoftware.superiorskyblock.api.events.SendMessageEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import com.bgsoftware.superiorskyblock.api.key.Key;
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
    private final Ecoute ecoute;

    /** Ce que le plugin d'iles nous fait savoir. */
    public interface Ecoute {
        /** Il allait ouvrir un de ses menus : le notre le remplace. */
        void menu(Player p, Ecran ecran);

        /** L'ile d'un joueur vient d'etre posee. */
        void creee(Player p, IleDepart d);

        void supprimee(UUID ile);

        /** @return false pour empecher un joueur d'acheter ce niveau de generateur, y compris avec /is rankup */
        boolean peutAcheter(Player p, UUID ile, int niveau);

        /** Le niveau de cette ile selon valeurs.yml. Peut etre appele hors du fil principal. */
        int niveau(Etat ile);
    }

    /** L'ile que /is info est en train de decrire. SuperiorSkyblock2 envoie toutes ses lignes a la suite, sur le meme fil. */
    private final ThreadLocal<Island> decrite = new ThreadLocal<>();

    public enum Ecran { CREATION, AMELIORATIONS, CLASSEMENT, VALEURS, PALIER }

    public IlesSuperior(Plugin plugin, Supplier<List<IleDepart>> iles, Supplier<int[]> coffre, Ecoute ecoute) {
        this.plugin = plugin;
        this.iles = iles;
        this.coffre = coffre;
        this.ecoute = ecoute;
        SuperiorSkyblockAPI.registerCommand(new Niveau());
    }

    /**
     * /is level et /is recalc, a la place de ceux de SuperiorSkyblock2 : il ignore nos seuils et donnerait un autre niveau que le tableau de droite.
     * Recompte l'ile, comme avant, puis montre le palier. Le delai entre deux recomptages reste celui de son config.yml.
     */
    private final class Niveau implements SuperiorCommand {
        @Override
        public List<String> getAliases() {
            return List.of("recalc", "recalculate", "level");
        }

        @Override
        public String getPermission() {
            return "superior.island.recalc";
        }

        @Override
        public String getUsage(java.util.Locale l) {
            return "level";
        }

        @Override
        public String getDescription(java.util.Locale l) {
            return "Le niveau et le palier de ton île.";
        }

        @Override
        public int getMinArgs() {
            return 1;
        }

        @Override
        public int getMaxArgs() {
            return 1;
        }

        @Override
        public boolean canBeExecutedByConsole() {
            return false;
        }

        @Override
        public boolean displayCommand() {
            return true;
        }

        @Override
        public void execute(SuperiorSkyblock s, CommandSender qui, String[] a) {
            if (!(qui instanceof Player p)) return;
            Island ile = SuperiorSkyblockAPI.getPlayer(p).getIsland();
            Runnable montrer = () -> {
                if (p.isConnected()) ecoute.menu(p, Ecran.PALIER);
            };
            if (ile == null || ile.isBeingRecalculated()) montrer.run();
            else recompter(ile.getUniqueId(), montrer);
        }

        @Override
        public List<String> tabComplete(SuperiorSkyblock s, CommandSender qui, String[] a) {
            return List.of();
        }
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

    /**
     * SuperiorSkyblock2 ne compte que les blocs dont il connait la valeur, et son worth.yml d'origine en ignore beaucoup. On lui donne donc
     * les notres ici, sans toucher a ses fichiers. Une valeur deja donnee ne change plus avant un redemarrage : sans effet, le niveau est calcule par valeurs.yml.
     */
    @Override
    public void suivre(java.util.Map<String, Integer> blocs, int parNiveau) {
        var v = SuperiorSkyblockAPI.getBlockValues();
        blocs.forEach((b, n) -> v.registerCustomKey(Key.of(Material.valueOf(b)), BigDecimal.valueOf(n), BigDecimal.valueOf(n).divide(BigDecimal.valueOf(parNiveau), 4, java.math.RoundingMode.HALF_UP)));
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
        if (!peutAmeliorer(p)) return Amelioration.SANS_DROIT;
        if (!sp.getIsland().getUpgradeLevel(amelioration()).getCosts().stream().allMatch(c -> c.hasEnoughBalance(sp))) return Amelioration.TROP_CHER;
        p.performCommand("is rankup " + GENERATEUR);
        return niveauGenerateur(p) > avant ? Amelioration.FAITE : Amelioration.REFUSEE;
    }

    @Override
    public List<Player> equipe(Player p) {
        Island ile = SuperiorSkyblockAPI.getPlayer(p).getIsland();
        return ile == null ? List.of(p) : ile.getIslandMembers(true).stream().map(SuperiorPlayer::asPlayer).filter(java.util.Objects::nonNull).toList();
    }

    // ------------------------------------------------------------------------------------------ blocs, taille et equipe
    /** Blocs par matiere. SuperiorSkyblock2 compte aussi ceux de l'ile de depart : on les retire ici. */
    private static Etat etat(Island i) {
        java.util.Map<Material, Long> m = new java.util.EnumMap<>(Material.class);
        i.getBlockCountsAsBigInteger().forEach((k, n) -> {
            Material b = Material.getMaterial(k.getGlobalKey());
            if (b != null) m.merge(b, n.longValue(), Long::sum);
        });
        var schema = SuperiorSkyblockAPI.getSchematics().getSchematic(i.getSchematicName());
        if (schema != null) schema.getBlockCounts().forEach((k, n) -> {
            Material b = Material.getMaterial(k.getGlobalKey());
            if (b != null) m.computeIfPresent(b, (x, v) -> Math.max(0, v - n));
        });
        return new Etat(i.getUniqueId(), i.getOwner().getName(), m, i.getIslandMembers(true).size());
    }

    @Override
    public Etat etat(Player p) {
        Island i = SuperiorSkyblockAPI.getPlayer(p).getIsland();
        return i == null ? null : etat(i);
    }

    @Override
    public List<Etat> toutes() {
        return SuperiorSkyblockAPI.getGrid().getIslands().stream().map(IlesSuperior::etat).toList();
    }

    @Override
    public void agrandir(UUID ile, int rayon, int membres) {
        Island i = SuperiorSkyblockAPI.getGrid().getIslandByUUID(ile);
        if (i == null) return;
        if (i.getIslandSize() < rayon) i.setIslandSize(rayon);
        if (i.getTeamLimit() < membres) i.setTeamLimit(membres);
    }

    @Override
    public void recompter(UUID ile, Runnable fini) {
        Island i = SuperiorSkyblockAPI.getGrid().getIslandByUUID(ile);
        if (i != null) i.calcIslandWorth(null, () -> {
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, fini);
        });
    }

    @Override
    public boolean peutAmeliorer(Player p) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(p);
        return sp.hasIsland() && sp.getIsland().hasPermission(sp, IslandPrivilege.getByName("RANKUP"));
    }

    @Override
    public long centimes(Player p) {
        BigDecimal n = SuperiorSkyblockAPI.getProviders().getEconomyProvider().getBalance(SuperiorSkyblockAPI.getPlayer(p));
        // SuperiorSkyblock2 tronque : 1968776.80 arrive en 1968776.799. EssentialsX, lui, refuserait un retrait de trop
        return n.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).min(BigDecimal.valueOf(Long.MAX_VALUE)).longValue();
    }

    @Override
    public boolean prendreCentimes(Player p, long n) {
        if (n < 0 || centimes(p) < n) return false;
        return n == 0 || fait(p, "pris a", n, SuperiorSkyblockAPI.getProviders().getEconomyProvider().withdrawMoney(SuperiorSkyblockAPI.getPlayer(p), n / 100.));
    }

    @Override
    public boolean donnerCentimes(Player p, long n) {
        return n >= 0 && fait(p, "verses a", n, SuperiorSkyblockAPI.getProviders().getEconomyProvider().depositMoney(SuperiorSkyblockAPI.getPlayer(p), n / 100.));
    }

    private boolean fait(Player p, String quoi, long n, com.bgsoftware.superiorskyblock.api.hooks.EconomyProvider.EconomyResult r) {
        if (r.hasFailed()) plugin.getLogger().severe("$" + n / 100. + " pas " + quoi + " " + p.getName() + " : " + r.getErrorMessage());
        return !r.hasFailed();
    }

    // ------------------------------------------------------------------------------------------ evenements
    /** /is sans ile, /is upgrade, /is top, /is values et /is counts ouvrent nos menus. */
    @EventHandler(ignoreCancelled = true)
    public void menu(PlayerOpenMenuEvent e) {
        Ecran ecran = switch (e.getMenuView() == null ? "" : e.getMenuView().getMenu().getIdentifier()) {
            case "MenuIslandCreation" -> Ecran.CREATION;
            case "MenuIslandUpgrades" -> Ecran.AMELIORATIONS;
            case "MenuTopIslands" -> Ecran.CLASSEMENT;
            case "MenuIslandValues", "MenuCounts" -> Ecran.VALEURS;
            default -> null;
        };
        if (ecran == null) return;
        Player p = e.getPlayer().asPlayer();
        if (p == null) return;
        e.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isConnected()) ecoute.menu(p, ecran);
        });
    }

    /** /is info et /is value donneraient le niveau et la valeur de SuperiorSkyblock2, qui ignore nos seuils et compte l'ile de depart. */
    @EventHandler(ignoreCancelled = true)
    public void message(SendMessageEvent e) {
        switch (e.getMessageType()) {
            case "ISLAND_INFO_OWNER" -> {
                SuperiorPlayer chef = SuperiorSkyblockAPI.getPlayer(String.valueOf(e.getArgument(0)));
                decrite.set(chef == null ? null : chef.getIsland());
            }
            case "ISLAND_INFO_LEVEL" -> {
                Island i = decrite.get();
                decrite.remove();
                if (i == null) e.setCancelled(true);
                else e.setArgument(0, ecoute.niveau(etat(i)));
            }
            case "ISLAND_INFO_WORTH", "BLOCK_LEVEL", "BLOCK_LEVEL_WORTHLESS" -> e.setCancelled(true);
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void achat(IslandUpgradeEvent e) {
        Player p = e.getPlayer() == null ? null : e.getPlayer().asPlayer();
        if (p == null || e.getCause() != IslandUpgradeEvent.Cause.PLAYER_RANKUP || !GENERATEUR.equals(e.getUpgradeName())) return;
        if (!ecoute.peutAcheter(p, e.getIsland().getUniqueId(), e.getIsland().getUpgradeLevel(e.getUpgrade()).getLevel() + 1)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dissoute(IslandDisbandEvent e) {
        ecoute.supprimee(e.getIsland().getUniqueId());
    }

    @EventHandler
    public void creee(PostIslandCreateEvent e) {
        Island ile = e.getIsland();
        Player p = e.getPlayer().asPlayer();
        IleDepart d = iles.get().stream().filter(i -> i.schema().equals(ile.getSchematicName())).findFirst().orElse(null);
        if (d == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            remplir(ile, d);
            if (p != null && p.isConnected()) ecoute.creee(p, d);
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
