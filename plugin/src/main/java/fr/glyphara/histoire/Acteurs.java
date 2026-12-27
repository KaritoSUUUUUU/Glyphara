package fr.glyphara.histoire;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerTextures.SkinModel;

import fr.glyphara.noyau.Textes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

/**
 * Les personnages dans les hubs. Chacun existe une fois par repere ou l'histoire peut le placer, et chaque joueur ne voit que celui de son etape :
 * Lysa est dans la chambre pour l'un, a sa cible pour l'autre. Rien n'est enregistre dans le monde.
 */
final class Acteurs {
    /**
     * @param corps    le mannequin et sa peau, ou le renard
     * @param sansPack le villageois montre a qui n'a pas le pack, null pour le renard
     * @param signe    « ! », pour qui il a quelque chose a dire
     */
    record Acteur(Personnage qui, Hub hub, String repere, Entity corps, Entity sansPack, Entity nom, Entity signe) {
        List<Entity> tout() {
            List<Entity> l = new ArrayList<>(List.of(corps, nom, signe));
            if (sansPack != null) l.add(sansPack);
            return l;
        }
    }

    private final Plugin plugin;
    private final List<Acteur> acteurs = new ArrayList<>();
    /** Joueur, puis ce qu'on lui montre en ce moment. */
    private final Map<UUID, Set<Entity>> vus = new HashMap<>();
    /** Un rechargement pendant que les morceaux du monde arrivent : les acteurs d'avant ne doivent plus entrer. */
    private int mise;

    Acteurs(Plugin plugin) {
        this.plugin = plugin;
    }

    void placer(ReglagesHistoire r, Hubs hubs) {
        retirer();
        int moi = mise;
        for (Hub h : r.hubs().values()) {
            if (!hubs.ouvert(h)) continue;
            for (Personnage p : r.personnages().values()) for (String repere : r.places(h, p)) {
                Location ou = Hubs.lieu(h, h.reperes().get(repere));
                ou.getWorld().getChunkAtAsync(ou).whenComplete((c, err) -> {
                    if (moi != mise || !plugin.isEnabled()) return;
                    if (err != null) {
                        plugin.getLogger().log(Level.SEVERE, p.nom() + " ne peut pas entrer en scene", err);
                        return;
                    }
                    c.addPluginChunkTicket(plugin);     // quelques morceaux seulement : un personnage ne disparait jamais
                    acteurs.add(entrer(p, h, repere, ou));
                });
            }
        }
    }

    /** Un « /kill @e » d'un responsable emporte aussi les personnages. */
    boolean manquants() {
        return acteurs.stream().anyMatch(a -> a.tout().stream().anyMatch(e -> !e.isValid()));
    }

    void retirer() {
        mise++;
        for (Acteur a : acteurs) a.tout().forEach(Entity::remove);
        acteurs.clear();
        vus.clear();
    }

    private Acteur entrer(Personnage p, Hub h, String repere, Location ou) {
        LivingEntity corps, sansPack = null;
        if (p.renard()) {
            corps = ou.getWorld().spawn(ou, Fox.class, f -> {
                commun(f, ou);
                f.setAI(false);
                f.setSleeping(true);
            });
        } else {
            corps = ou.getWorld().spawn(ou, Mannequin.class, m -> {
                commun(m, ou);
                m.setImmovable(true);
                m.setDescription(null);
                m.setProfile(ResolvableProfile.resolvableProfile().skinPatch(k -> k.body(Key.key("glyphara", "entity/pnj/" + p.peau())).model(p.fin() ? SkinModel.SLIM : SkinModel.CLASSIC)).build());
                if (p.main() != null) m.getEquipment().setItemInMainHand(ItemStack.of(p.main()));
            });
            sansPack = ou.getWorld().spawn(ou, Villager.class, v -> {
                commun(v, ou);
                v.setAI(false);
                v.setProfession(Registry.VILLAGER_PROFESSION.getOrThrow(NamespacedKey.minecraft(p.metier().toLowerCase(java.util.Locale.ROOT))));
                v.setVillagerLevel(1);
                v.setVillagerExperience(1);
                v.setRecipes(List.of());
            });
        }
        double haut = p.renard() ? .75 : 2.1;
        Entity nom = panneau(ou, haut, t -> t.text(Component.text(p.nom(), Textes.CRAIE)));
        Entity signe = panneau(ou, haut + .3, t -> {
            t.text(Component.text("!", Textes.LAITON));
            t.setSeeThrough(true);      // il guide a travers les murs
            t.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(2.4f), new org.joml.Quaternionf()));
            t.setBrightness(new Display.Brightness(15, 15));
        });
        return new Acteur(p, h, repere, corps, sansPack, nom, signe);
    }

    private static void commun(LivingEntity e, Location ou) {
        e.setVisibleByDefault(false);
        e.setPersistent(false);
        e.setInvulnerable(true);
        e.setSilent(true);
        e.setGravity(false);
        e.setCollidable(false);
        e.setCanPickupItems(false);
        e.setRemoveWhenFarAway(false);
        e.setBodyYaw(ou.getYaw());
    }

    private static TextDisplay panneau(Location ou, double haut, Consumer<TextDisplay> reste) {
        return ou.getWorld().spawn(ou.clone().add(0, haut, 0), TextDisplay.class, t -> {
            t.setVisibleByDefault(false);
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setBackgroundColor(Color.fromARGB(0));
            t.setShadowed(true);
            reste.accept(t);
        });
    }

    /** Le personnage que ce joueur vient de toucher, null si ce n'en est pas un. */
    Acteur de(Entity e) {
        for (Acteur a : acteurs) if (e.equals(a.corps()) || e.equals(a.sansPack())) return a;
        return null;
    }

    /** L'acteur que ce joueur voit jouer ce personnage. */
    Acteur de(Hub h, String personnage, Progression.Ici ici) {
        for (Acteur a : acteurs) if (a.hub().equals(h) && a.qui().cle().equals(personnage) && a.repere().equals(Progression.place(ici, a.qui()))) return a;
        return null;
    }

    /**
     * Montre a ce joueur ce qu'il doit voir, et seulement cela. Appele chaque seconde, et des que quelque chose change.
     *
     * @param pack    a-t-il le pack du serveur, qui porte les peaux ?
     * @param parle   celui a qui il parle devant une page, qui montre deja son nom ; null sinon
     */
    void montrer(Player p, Hub h, fr.glyphara.donnees.Joueur j, Progression.Ici ici, boolean pack, Acteur parle) {
        Set<Entity> voulu = new HashSet<>();
        for (Acteur a : acteurs) {
            if (!a.hub().equals(h) || !a.repere().equals(Progression.place(ici, a.qui()))) continue;
            voulu.add(pack || a.sansPack() == null ? a.corps() : a.sansPack());
            if (a == parle) continue;
            voulu.add(a.nom());
            if (Progression.attendu(j, ici, a.qui().cle())) voulu.add(a.signe());
        }
        Set<Entity> avant = vus.getOrDefault(p.getUniqueId(), Set.of());
        for (Entity e : avant) if (!voulu.contains(e)) p.hideEntity(plugin, e);
        for (Entity e : voulu) if (!avant.contains(e)) p.showEntity(plugin, e);
        vus.put(p.getUniqueId(), voulu);
    }

    /** Le joueur est parti du hub, ou du serveur. */
    void oublier(Player p) {
        Set<Entity> avant = vus.remove(p.getUniqueId());
        if (avant != null && p.isConnected()) avant.forEach(e -> p.hideEntity(plugin, e));
    }

    void oublierTous() {
        for (UUID u : List.copyOf(vus.keySet())) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) oublier(p);
        }
    }

    int nombre() {
        return acteurs.size();
    }
}
