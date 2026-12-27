package fr.glyphara.compteurs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.ItemStack;

import fr.glyphara.donnees.Joueur;
import fr.glyphara.donnees.Joueurs;
import fr.glyphara.iles.Iles;

/** Le seul endroit qui compte les actions des joueurs. Quetes, collections, metiers et grimoire liront ces totaux. */
public final class Compteurs implements Listener {
    private final Supplier<ReglagesCompteurs> reglages;
    private final Joueurs joueurs;
    private final Iles iles;
    private final BlocsPoses poses;
    private final Map<UUID, Long> mouvements = new HashMap<>();
    /** Prevenu de tout ce qui vient d'etre compte : l'histoire suit ainsi les memes regles, bloc pose puis recasse compris. */
    private final Suivi suivi;

    public interface Suivi {
        void compte(Player p, Type type, long n);
    }

    public Compteurs(NamespacedKey cle, Supplier<ReglagesCompteurs> reglages, Joueurs joueurs, Iles iles, Suivi suivi) {
        this.reglages = reglages;
        this.joueurs = joueurs;
        this.iles = iles;
        this.poses = new BlocsPoses(cle);
        this.suivi = suivi;
    }

    /** Point d'entree unique, aussi pour la boutique et la forge des lots suivants. */
    public void compter(Player p, Type type, String cle, long n) {
        Joueur j = joueurs.de(p);
        if (j == null || n <= 0) return;
        j.compter(type.name(), cle, n);
        if (type == Type.MINE) j.etape("premier-bloc");
        if (type == Type.RECOLTE) j.etape("premiere-recolte");
        suivi.compte(p, type, n);
    }

    private boolean compte(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL && iles.estMondeIle(p.getWorld()) && !absent(p);
    }

    public boolean absent(Player p) {
        return System.currentTimeMillis() - mouvements.getOrDefault(p.getUniqueId(), 0L) > reglages.get().absentApres() * 1000L;
    }

    /** Seul le regard compte : un courant d'eau ou un wagonnet deplacent un joueur absent, pas ses yeux. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void regard(PlayerMoveEvent e) {
        if (e.getFrom().getYaw() != e.getTo().getYaw() || e.getFrom().getPitch() != e.getTo().getPitch()) {
            mouvements.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
        }
    }

    @EventHandler
    public void depart(PlayerQuitEvent e) {
        mouvements.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pose(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (!iles.estMondeIle(b.getWorld())) return;
        if (reglages.get().suivi(b.getType())) poses.poser(b);
        else poses.retirer(b);
    }

    /** Un bloc forme par le jeu (le generateur, meme quand SuperiorSkyblock2 annule l'evenement pour poser un minerai) efface une marque laissee par un bloc detruit autrement qu'a la main. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void forme(BlockFormEvent e) {
        if (iles.estMondeIle(e.getBlock().getWorld())) poses.retirer(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void arbre(StructureGrowEvent e) {
        if (iles.estMondeIle(e.getWorld())) e.getBlocks().forEach(b -> poses.retirer(b.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void piston(BlockPistonExtendEvent e) {
        pousser(e.getBlocks(), e.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void piston(BlockPistonRetractEvent e) {
        pousser(e.getBlocks(), e.getDirection());
    }

    private void pousser(List<Block> blocs, BlockFace vers) {
        if (blocs.isEmpty() || !iles.estMondeIle(blocs.getFirst().getWorld())) return;
        List<Block> marques = new ArrayList<>(blocs);
        marques.removeIf(b -> !poses.retirer(b));
        marques.forEach(b -> poses.poser(b.getRelative(vers)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void casse(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!iles.estMondeIle(b.getWorld())) return;
        ReglagesCompteurs r = reglages.get();
        Material m = b.getType();
        boolean compte = compte(e.getPlayer());
        if (r.colonnes().contains(m)) {
            int n = 0;
            String cle = r.cle(m);
            for (Block c = b; r.colonnes().contains(c.getType()) && r.cle(c.getType()).equals(cle); c = c.getRelative(BlockFace.UP)) {
                if (!poses.retirer(c)) n++;
            }
            if (compte) compter(e.getPlayer(), Type.RECOLTE, cle, n);
            return;
        }
        boolean pose = poses.retirer(b);
        if (!compte || pose) return;
        if (r.mine().contains(m)) compter(e.getPlayer(), Type.MINE, r.cle(m), 1);
        else if (r.bois().contains(m)) compter(e.getPlayer(), Type.BOIS, r.cle(m), 1);
        else if (r.fruits().contains(m) || r.cultures().contains(m) && b.getBlockData() instanceof Ageable a && a.getAge() == a.getMaximumAge()) {
            compter(e.getPlayer(), Type.RECOLTE, r.cle(m), 1);
        }
    }

    /** Baies : recoltees d'un clic droit. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void cueille(PlayerHarvestBlockEvent e) {
        if (!compte(e.getPlayer())) return;
        for (ItemStack i : e.getItemsHarvested()) compter(e.getPlayer(), Type.RECOLTE, i.getType().name(), i.getAmount());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void mort(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p != null && !(e.getEntity() instanceof Player) && compte(p)) compter(p, Type.MONSTRE, e.getEntityType().name(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void peche(PlayerFishEvent e) {
        if (e.getState() == PlayerFishEvent.State.CAUGHT_FISH && e.getCaught() instanceof Item i && compte(e.getPlayer())) {
            compter(e.getPlayer(), Type.PECHE, i.getItemStack().getType().name(), i.getItemStack().getAmount());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void fabrique(CraftItemEvent e) {
        ItemStack r = e.getInventory().getResult();
        if (r == null || !(e.getWhoClicked() instanceof Player p) || !compte(p)) return;
        int fois = 1;
        if (e.isShiftClick()) {
            int ingredients = Integer.MAX_VALUE, place = 0;
            for (ItemStack i : e.getInventory().getMatrix()) if (i != null && !i.isEmpty()) ingredients = Math.min(ingredients, i.getAmount());
            for (ItemStack i : p.getInventory().getStorageContents()) {
                if (i == null || i.isEmpty()) place += r.getMaxStackSize();
                else if (i.isSimilar(r)) place += Math.max(0, i.getMaxStackSize() - i.getAmount());
            }
            fois = fabrications(ingredients, r.getAmount(), place);
        } else if (!e.getClick().isKeyboardClick() && !e.getCursor().isEmpty()
                && (!e.getCursor().isSimilar(r) || e.getCursor().getAmount() + r.getAmount() > r.getMaxStackSize())) {
            return;     // la main est pleine : le jeu ne fabrique rien
        }
        compter(p, Type.FABRICATION, r.getType().name(), (long) fois * r.getAmount());
    }

    /** Fabrications d'un coup de Maj : limitees par les ingredients et par la place (le jeu acheve la derniere, meme si elle deborde). */
    static int fabrications(int ingredients, int parFois, int place) {
        return ingredients == Integer.MAX_VALUE || place <= 0 ? 0 : Math.min(ingredients, (place + parFois - 1) / parFois);
    }

    @EventHandler
    public void decharge(ChunkUnloadEvent e) {
        if (iles.estMondeIle(e.getWorld())) poses.oublier(e.getChunk());
    }

    public void ecrireBlocsPoses() {
        poses.ecrireTout();
    }
}
