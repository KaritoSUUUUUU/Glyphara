package fr.glyphara.menus;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.kyori.adventure.resource.ResourcePackInfo;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.plugin.Plugin;

/**
 * Le joueur a-t-il le pack de Nexo, celui qui porte les fonds et les icones des menus en coffre ?
 * Le pack de MC GUI est un autre pack : on peut avoir l'un sans l'autre.
 */
public final class PackNexo implements Listener {
    /** Nexo envoie son pack avant l'entree en jeu : seule la derniere reponse d'alors est connue, sans dire pour quel pack. */
    private final Map<UUID, Status> avantEntree = new HashMap<>();
    /** Joueur, puis pack, puis derniere reponse. */
    private final Map<UUID, Map<UUID, Status>> reponses = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void arrivee(PlayerJoinEvent e) {
        if (e.getPlayer().getResourcePackStatus() != null) avantEntree.put(e.getPlayer().getUniqueId(), e.getPlayer().getResourcePackStatus());
    }

    @EventHandler
    public void reponse(PlayerResourcePackStatusEvent e) {
        reponses.computeIfAbsent(e.getPlayer().getUniqueId(), x -> new HashMap<>()).put(e.getID(), e.getStatus());
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        avantEntree.remove(e.getPlayer().getUniqueId());
        reponses.remove(e.getPlayer().getUniqueId());
    }

    public boolean charge(Player p) {
        return selon(reponses.getOrDefault(p.getUniqueId(), Map.of()), pack(), avantEntree.get(p.getUniqueId()), p.hasResourcePack());
    }

    /**
     * @param pack  celui de Nexo, null s'il est inconnu
     * @param avant reponse recue avant l'entree en jeu, ou null
     * @param unPack au moins un pack charge, quel qu'il soit
     */
    static boolean selon(Map<UUID, Status> reponses, UUID pack, Status avant, boolean unPack) {
        Status s = pack == null ? null : reponses.get(pack);
        if (s == null) s = avant;
        return s == null ? unPack : s == Status.SUCCESSFULLY_LOADED;
    }

    private static UUID pack() {
        Plugin nexo = Bukkit.getPluginManager().getPlugin("Nexo");
        if (nexo == null || !nexo.isEnabled()) return null;
        try {
            Object serveur = nexo.getClass().getMethod("packServer").invoke(nexo);
            for (Class<?> c : serveur.getClass().getInterfaces()) {
                if (c.getSimpleName().equals("NexoPackServer")) return c.getMethod("packInfo").invoke(serveur) instanceof ResourcePackInfo i ? i.id() : null;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;        // on se contente alors de la reponse d'avant l'entree en jeu
        }
        return null;
    }
}
