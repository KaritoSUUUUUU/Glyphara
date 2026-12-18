package fr.glyphara.donnees;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Les joueurs connectes : charges a l'arrivee, ecrits par paquets et au depart. */
public final class Joueurs implements Listener {
    private final Plugin plugin;
    private final Donnees donnees;
    private final BiConsumer<Player, Joueur> pret;
    private final Map<UUID, Joueur> charges = new HashMap<>();
    /** Departs dont l'ecriture a echoue : retentes avec le paquet suivant. */
    private final List<Joueur.Ecriture> aRefaire = new java.util.ArrayList<>();

    /** @param pret appele sur le fil principal quand la fiche d'un joueur vient d'etre chargee */
    public Joueurs(JavaPlugin plugin, Donnees donnees, BiConsumer<Player, Joueur> pret) {
        this.plugin = plugin;
        this.donnees = donnees;
        this.pret = pret;
    }

    /** null pendant le chargement, quelques millisecondes apres l'arrivee. */
    public Joueur de(Player p) {
        return charges.get(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void arrivee(PlayerJoinEvent e) {
        charger(e.getPlayer());
    }

    public void charger(Player p) {
        donnees.arriver(p.getUniqueId(), p.getName(), System.currentTimeMillis()).whenComplete((j, err) -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (err != null) {
                    plugin.getLogger().log(Level.SEVERE, "Fiche de " + p.getName() + " illisible : rien ne sera compte pour cette session", err);
                } else if (p.isConnected()) {
                    charges.put(p.getUniqueId(), j);
                    pret.accept(p, j);
                }
            });
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void depart(PlayerQuitEvent e) {
        Joueur j = charges.remove(e.getPlayer().getUniqueId());
        if (j == null) return;
        Joueur.Ecriture f = j.prelever(System.currentTimeMillis());
        donnees.ecrire(List.of(f)).whenComplete((v, err) -> {
            if (err == null) return;
            plugin.getLogger().log(Level.SEVERE, "Depart de " + f.nom() + " pas encore ecrit, nouvel essai au prochain paquet", err);
            synchronized (aRefaire) {
                aRefaire.add(f);
            }
        });
    }

    public void ecrireTout() {
        long t = System.currentTimeMillis();
        Map<Joueur, Joueur.Ecriture> m = new HashMap<>();
        for (Joueur j : charges.values()) m.put(j, j.prelever(t));
        List<Joueur.Ecriture> retard;
        synchronized (aRefaire) {
            retard = List.copyOf(aRefaire);
            aRefaire.clear();
        }
        Collection<Joueur.Ecriture> paquet = new java.util.ArrayList<>(retard);
        paquet.addAll(m.values());
        if (paquet.isEmpty()) return;
        donnees.ecrire(paquet).whenComplete((v, err) -> {
            if (err == null) return;
            plugin.getLogger().log(Level.SEVERE, "Ecriture des compteurs echouee, nouvel essai au prochain paquet", err);
            synchronized (aRefaire) {       // l'ecriture garde ses gains : elle repart telle quelle
                aRefaire.addAll(paquet);
            }
        });
    }
}
