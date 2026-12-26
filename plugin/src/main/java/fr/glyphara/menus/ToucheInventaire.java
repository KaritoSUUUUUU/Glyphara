package fr.glyphara.menus;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Nautilus;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

/**
 * La touche d'inventaire devant une page. Le jeu ouvre l'inventaire sans prevenir le serveur, sauf quand le joueur est sur une monture a sacoche : il n'ouvre
 * alors rien, et demande au serveur. On fait donc croire a son jeu, et a lui seul, qu'il est assis sur un nautile invisible, la ou MC GUI le tient deja.
 * Sur le serveur, rien n'existe : aucun animal dans le monde, aucun evenement pour les plugins de protection.
 * Un nautile et pas un cheval : le cheval tourne la tete de son cavalier en l'asseyant, et le pointeur de MC GUI suit la tete.
 *
 * <p>Paper n'offre pas ces paquets dans son API : ils sont atteints par reflexion, tous verifies au demarrage. Si une version les renomme, le
 * journal le dit une fois et la touche redevient celle du jeu.
 */
final class ToucheInventaire {
    private static final String LECTEUR = "glyphara_inventaire", JEU = "net.minecraft.network.protocol.game.";

    private final Plugin plugin;
    private final Consumer<Player> appui;
    /** Joueur, puis numero de sa monture. */
    private final Map<UUID, Integer> montures = new HashMap<>();

    private final Method animal, joueur, placer, siege, attache, donnees, donneesChangees, attribut, genre, envoyer, lireSiege, ecrireNombre, ecrireNombres, action, oublierVol;
    private final Field connexion, reseau, canal, x, y, z;
    private final Constructor<?> tampon, apparition, apparence, attributs, retrait, barre, lot;
    private final Object codecSiege, immobile, vide, vieMax, ouvrirInventaire;
    private final Class<?> commande;

    ToucheInventaire(Plugin plugin, Consumer<Player> appui) throws ReflectiveOperationException {
        this.plugin = plugin;
        this.appui = appui;
        String craft = Bukkit.getServer().getClass().getPackageName();
        Class<?> entite = Class.forName("net.minecraft.world.entity.Entity"), vivant = Class.forName("net.minecraft.world.entity.LivingEntity"),
                position = Class.forName("net.minecraft.world.phys.Vec3"),
                texte = Class.forName("net.minecraft.network.chat.Component"), flux = Class.forName("net.minecraft.network.FriendlyByteBuf"),
                paquet = Class.forName("net.minecraft.network.protocol.Packet"), support = Class.forName("net.minecraft.core.Holder"),
                synchro = Class.forName("net.minecraft.network.syncher.SynchedEntityData"),
                ecoute = Class.forName("net.minecraft.server.network.ServerCommonPacketListenerImpl"),
                codec = Class.forName("net.minecraft.network.codec.StreamDecoder");
        animal = Class.forName(craft + ".entity.CraftEntity").getMethod("getHandle");
        joueur = Class.forName(craft + ".entity.CraftPlayer").getMethod("getHandle");
        placer = entite.getMethod("setPosRaw", double.class, double.class, double.class);
        siege = entite.getMethod("getPassengerRidingPosition", entite);
        attache = entite.getMethod("getVehicleAttachmentPoint", entite);
        x = position.getField("x");
        y = position.getField("y");
        z = position.getField("z");
        donnees = entite.getMethod("getEntityData");
        donneesChangees = synchro.getMethod("getNonDefaultValues");
        attribut = vivant.getMethod("getAttribute", support);
        vieMax = Class.forName("net.minecraft.world.entity.ai.attributes.Attributes").getField("MAX_HEALTH").get(null);
        connexion = joueur.getReturnType().getField("connection");
        reseau = ecoute.getField("connection");
        canal = reseau.getType().getField("channel");
        envoyer = ecoute.getMethod("send", paquet);
        oublierVol = connexion.getType().getMethod("resetFlyingTicks");
        immobile = position.getField("ZERO").get(null);
        genre = entite.getMethod("getType");
        vide = texte.getMethod("empty").invoke(null);
        tampon = flux.getConstructor(ByteBuf.class);
        ecrireNombre = flux.getMethod("writeVarInt", int.class);
        ecrireNombres = flux.getMethod("writeVarIntArray", int[].class);
        lireSiege = codec.getMethod("decode", Object.class);
        codecSiege = Class.forName(JEU + "ClientboundSetPassengersPacket").getField("STREAM_CODEC").get(null);
        apparition = Class.forName(JEU + "ClientboundAddEntityPacket").getConstructor(int.class, UUID.class, double.class, double.class, double.class, float.class,
                float.class, genre.getReturnType(), int.class, position, double.class);
        apparence = Class.forName(JEU + "ClientboundSetEntityDataPacket").getConstructor(int.class, List.class);
        attributs = Class.forName(JEU + "ClientboundUpdateAttributesPacket").getConstructor(int.class, Collection.class);
        retrait = Class.forName(JEU + "ClientboundRemoveEntitiesPacket").getConstructor(int[].class);
        barre = Class.forName(JEU + "ClientboundSetActionBarTextPacket").getConstructor(texte);
        lot = Class.forName(JEU + "ClientboundBundlePacket").getConstructor(Iterable.class);
        commande = Class.forName(JEU + "ServerboundPlayerCommandPacket");
        action = commande.getMethod("getAction");
        ouvrirInventaire = Arrays.stream(action.getReturnType().getEnumConstants()).filter(a -> ((Enum<?>) a).name().equals("OPEN_INVENTORY")).findFirst()
                .orElseThrow(() -> new NoSuchFieldException("OPEN_INVENTORY"));
    }

    boolean posee(Player p) {
        return montures.containsKey(p.getUniqueId());
    }

    /** Assied le jeu du joueur sur la monture, sans le deplacer d'un cheveu : MC GUI remet en place un joueur qui bouge. */
    void poser(Player p) {
        if (posee(p) || p.isInsideVehicle()) return;
        try {
            Location ici = p.getLocation();
            Nautilus h = p.getWorld().createEntity(ici, Nautilus.class);        // cree, mais jamais ajoute au monde
            h.setInvisible(true);
            h.setSilent(true);
            h.setGravity(false);
            h.getAttribute(Attribute.MAX_HEALTH).setBaseValue(1);       // sans cela, ses coeurs remplacent la barre de faim
            Object monture = animal.invoke(h), lui = joueur.invoke(p);
            double[] ou = asseoir(monture, lui, ici);
            if (ou == null) return;
            int n = h.getEntityId();
            Object b = tampon.newInstance(Unpooled.buffer());
            ecrireNombre.invoke(b, n);
            ecrireNombres.invoke(b, (Object) new int[] {p.getEntityId()});
            // un seul lot : le jeu annonce « Maj pour descendre » des qu'il est en selle, et l'efface dans la meme image
            envoyer(lui, lot.newInstance(List.of(apparition.newInstance(n, h.getUniqueId(), ou[0], ou[1], ou[2], 0f, 0f, genre.invoke(monture), 0, immobile, 0d), apparence.newInstance(n, donneesChangees.invoke(donnees.invoke(monture))),
                    attributs.newInstance(n, List.of(attribut.invoke(monture, vieMax))), lireSiege.invoke(codecSiege, b), barre.newInstance(vide))));
            montures.put(p.getUniqueId(), n);
            ecouter(p, (Channel) canal.get(reseau.get(connexion.get(lui))));
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "Touche d'inventaire indisponible devant les pages pour " + p.getName(), e);
        }
    }

    /** Ou mettre la monture pour que son cavalier soit exactement la, arrondis compris. null si c'est impossible a cet endroit. */
    private double[] asseoir(Object monture, Object lui, Location ici) throws ReflectiveOperationException {
        double[] ou = {ici.getX(), ici.getY(), ici.getZ()}, voulu = ou.clone();
        for (int essai = 0; essai < 8; essai++) {
            placer.invoke(monture, ou[0], ou[1], ou[2]);
            Object s = siege.invoke(monture, lui), a = attache.invoke(lui, monture);
            double[] e = {voulu[0] - (x.getDouble(s) - x.getDouble(a)), voulu[1] - (y.getDouble(s) - y.getDouble(a)), voulu[2] - (z.getDouble(s) - z.getDouble(a))};
            if (e[0] == 0 && e[1] == 0 && e[2] == 0) return ou;
            for (int i = 0; i < 3; i++) ou[i] += e[i];
        }
        return null;
    }

    /** A faire avant que MC GUI ne ramene le joueur : assis, son jeu ignore toute teleportation. @return true s'il etait assis */
    boolean retirer(Player p) {
        Integer n = montures.remove(p.getUniqueId());
        if (n == null || !p.isOnline()) return n != null;
        try {
            envoyer(joueur.invoke(p), retrait.newInstance((Object) new int[] {n}));
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "Monture de " + p.getName() + " pas retiree", e);
        }
        return true;
    }

    /**
     * MC GUI tient en l'air un joueur qui ouvre une page en sautant ou en tombant. Le serveur compte ce temps comme du vol et, sitot la page fermee,
     * l'expulse au bout de quatre secondes en tout : on repart de zero.
     */
    void oublierVol(Player p) {
        try {
            oublierVol.invoke(connexion.get(joueur.invoke(p)));
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().log(Level.WARNING, "Compteur de vol de " + p.getName() + " pas remis a zero", e);
        }
    }

    private void envoyer(Object lui, Object paquet) throws ReflectiveOperationException {
        envoyer.invoke(connexion.get(lui), paquet);
    }

    private void ecouter(Player p, Channel c) {
        c.eventLoop().execute(() -> {
            if (c.pipeline().get("packet_handler") == null || c.pipeline().get(LECTEUR) != null) return;
            c.pipeline().addBefore("packet_handler", LECTEUR, new ChannelInboundHandlerAdapter() {
                @Override
                public void channelRead(ChannelHandlerContext ctx, Object m) throws Exception {
                    if (commande.isInstance(m) && action.invoke(m) == ouvrirInventaire && plugin.isEnabled()) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (posee(p)) appui.accept(p);
                        });
                    }
                    super.channelRead(ctx, m);
                }
            });
        });
    }
}
