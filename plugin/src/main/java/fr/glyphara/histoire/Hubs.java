package fr.glyphara.histoire;

import java.io.File;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.Plugin;

import fr.glyphara.histoire.Hub.Point;
import fr.glyphara.histoire.Hub.Repere;

/**
 * Les mondes des hubs. Ils arrivent par un lot et deploy.sh, jamais par la mise a jour automatique : tant qu'un monde manque, son hub est ferme et le reste marche.
 * WorldGuard les protege de la casse, comme le spawn ; ici, seulement ce qu'il ne fait pas.
 */
public final class Hubs implements Listener {
    /** Blocs de chute sous le hub avant d'y etre ramene. */
    private static final int CHUTE = 24;

    private final Plugin plugin;
    private Collection<Hub> hubs = java.util.List.of();

    public Hubs(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Charge les mondes livres. Un monde absent n'est jamais cree : il serait vide, et le lot refuserait ensuite d'y poser le sien. */
    public void charger(Collection<Hub> l) {
        hubs = java.util.List.copyOf(l);
        for (Hub h : hubs) {
            if (Bukkit.getWorld(h.monde()) == null) {
                if (!new File(Bukkit.getWorldContainer(), h.monde() + "/level.dat").isFile()) {
                    plugin.getLogger().warning("Hub " + h.nom() + " ferme : le monde " + h.monde() + " n'est pas installe.");
                    continue;
                }
                new WorldCreator(h.monde()).generator(new ChunkGenerator() { }).generateStructures(false).createWorld();
            }
            World w = Bukkit.getWorld(h.monde());
            if (w == null) {
                plugin.getLogger().severe("Hub " + h.nom() + " ferme : le monde " + h.monde() + " ne se charge pas.");
                continue;
            }
            // Un monde vide ferait tomber les joueurs en boucle : la place les ramene au-dessus du vide
            if (lieu(h, h.reperes().get(h.accueil())).getBlock().getRelative(BlockFace.DOWN).isPassable()) {
                plugin.getLogger().severe("Hub " + h.nom() + " ferme : le monde " + h.monde() + " est vide, il n'y a pas de sol sur la place. Redeploie son lot.");
                Bukkit.unloadWorld(w, false);
                continue;
            }
            for (GameRule<Boolean> r : java.util.List.of(GameRule.DO_DAYLIGHT_CYCLE, GameRule.DO_WEATHER_CYCLE, GameRule.DO_MOB_SPAWNING, GameRule.DO_FIRE_TICK, GameRule.ANNOUNCE_ADVANCEMENTS)) w.setGameRule(r, false);
            w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
            w.setTime(h.heure());
            w.setStorm(false);
            w.setPVP(false);
            if (Registry.BIOME.get(new NamespacedKey("glyphara", h.cle())) == null) plugin.getLogger().warning("Hub " + h.nom() + " : pas de brume, le datapack « brume » manque dans le monde principal.");
        }
    }

    public boolean ouvert(Hub h) {
        return Bukkit.getWorld(h.monde()) != null;
    }

    /** Le hub ou se trouve ce joueur, null s'il est ailleurs. */
    Hub ici(Player p) {
        String m = p.getWorld().getName();
        for (Hub h : hubs) if (h.monde().equals(m)) return h;
        return null;
    }

    static Location lieu(Hub h, Repere r) {
        return new Location(Bukkit.getWorld(h.monde()), r.x(), r.y(), r.z(), r.regard(), 0);
    }

    /** Face a celui qui se tient sur ce repere. */
    static Location devant(Hub h, Repere r) {
        Point d = r.devant();
        Location l = new Location(Bukkit.getWorld(h.monde()), d.x(), d.y(), d.z());
        return l.setDirection(new org.bukkit.util.Vector(r.x() - d.x(), 0, r.z() - d.z()));
    }

    /** @param repere vide pour l'accueil du hub */
    CompletableFuture<Boolean> aller(Player p, Hub h, String repere) {
        p.leaveVehicle();
        // Un peu au-dessus du sol : la petite chute signale que le joueur voit le hub (voir Histoire.charge)
        return p.teleportAsync(lieu(h, h.reperes().get(repere.isEmpty() ? h.accueil() : repere)).add(0, .1, 0), TeleportCause.PLUGIN);
    }

    /** A appeler chaque seconde : qui tombe du village y revient, sans attendre le fond du vide. */
    void rattraper(Player p, Hub h) {
        if (p.getLocation().getY() < h.reperes().get(h.accueil()).y() - CHUTE && !p.isDead()) {
            p.setFallDistance(0);
            aller(p, h, "");
        }
    }

    /** On ne se blesse pas dans un hub. /kill marche toujours. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void degat(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getCause() != EntityDamageEvent.DamageCause.KILL && ici(p) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void faim(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && e.getFoodLevel() < p.getFoodLevel() && ici(p) != null) e.setCancelled(true);
    }
}
