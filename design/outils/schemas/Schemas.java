import java.io.File;
import java.nio.file.Files;
import java.util.*;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;

/**
 * Outil de fabrication, pour le Paper jetable seulement.
 * /schemas enregistrer <dossier> : pose chaque glyphara_*.txt dans le monde, verifie que tout tient, et fait ecrire le .schematic par SuperiorSkyblock2.
 * /schemas comparer <joueur> <fichier.txt> : compare l'ile du joueur a ses blocs d'origine.
 */
public class Schemas extends JavaPlugin {
    record P(int x, int y, int z) { }

    private static final BlockFace[] FACES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private static Map<P, BlockData> lire(File f) throws Exception {
        Map<P, BlockData> m = new LinkedHashMap<>();
        for (String l : Files.readAllLines(f.toPath())) {
            String[] c = l.split(" ");
            m.put(new P(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2])), Bukkit.createBlockData("minecraft:" + c[3]));
        }
        // distance au tronc, calculee comme le jeu : sinon les feuilles tomberaient toutes seules
        Map<P, Integer> d = new HashMap<>();
        Deque<P> file = new ArrayDeque<>();
        m.forEach((p, b) -> { if (Tag.LOGS.isTagged(b.getMaterial())) { d.put(p, 0); file.add(p); } });
        while (!file.isEmpty()) {
            P p = file.poll();
            for (BlockFace v : FACES) {
                P q = new P(p.x + v.getModX(), p.y + v.getModY(), p.z + v.getModZ());
                if (m.get(q) instanceof Leaves && !d.containsKey(q)) { d.put(q, d.get(p) + 1); file.add(q); }
            }
        }
        m.forEach((p, b) -> { if (b instanceof Leaves f1) { f1.setDistance(Math.min(7, d.getOrDefault(p, 7))); f1.setPersistent(f1.getDistance() == 7); } });
        return m;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        try {
            if (a[0].equals("enregistrer")) enregistrer(s, new File(a[1]));
            else comparer(s, a[1], new File(a[2]));
        } catch (Exception e) {
            s.sendMessage("ECHEC " + e);
            getLogger().log(java.util.logging.Level.SEVERE, "schemas", e);
        }
        return true;
    }

    private void enregistrer(CommandSender s, File dossier) throws Exception {
        World w = Bukkit.getWorld("spawn");
        int n = 0;
        File[] fichiers = dossier.listFiles((d, f) -> f.startsWith("glyphara_") && f.endsWith(".txt"));
        Arrays.sort(fichiers);
        for (File f : fichiers) {
            Map<P, BlockData> m = lire(f);
            Location o = new Location(w, 1000 + 100 * n++, 150, 1000);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.getChunkAt((o.getBlockX() >> 4) + x, (o.getBlockZ() >> 4) + z).addPluginChunkTicket(this);
            m.forEach((p, b) -> o.clone().add(p.x, p.y, p.z).getBlock().setBlockData(b, false));
            int[] i = {99, 99, 99}, j = {-99, -99, -99};
            for (var e : m.entrySet()) {
                P p = e.getKey();
                int[] v = {p.x, p.y, p.z};
                for (int k = 0; k < 3; k++) { i[k] = Math.min(i[k], v[k]); j[k] = Math.max(j[k], v[k]); }
                Block b = o.clone().add(p.x, p.y, p.z).getBlock();
                if (!b.getBlockData().isSupported(b)) s.sendMessage("NE TIENT PAS " + f.getName() + " " + p + " " + e.getValue().getAsString());
                if (b.getType().hasGravity() && b.getType() != Material.POINTED_DRIPSTONE && b.getRelative(BlockFace.DOWN).isEmpty()) s.sendMessage("TOMBERAIT " + f.getName() + " " + p);
            }
            String nom = f.getName().replace(".txt", "");
            // le point d'arrivee (0, 1, 0) : le decalage designe le bloc sous les pieds ; yaw 180 = face au golem
            SuperiorSkyblockAPI.getSchematics().saveSchematic(o.clone().add(i[0], i[1], i[2]), o.clone().add(j[0], j[1], j[2]), -i[0], -i[1], -i[2], 180f, 0f, nom,
                    () -> getLogger().info("ENREGISTRE " + nom + " " + m.size() + " blocs"));
        }
    }

    private void comparer(CommandSender s, String joueur, File f) throws Exception {
        Map<P, BlockData> m = lire(f);
        var ile = SuperiorSkyblockAPI.getPlayer(joueur).getIsland();
        Location o = ile.getCenter(SuperiorSkyblockAPI.getSettings().getWorlds().getDefaultWorldDimension()).getBlock().getLocation();
        // ou est le bloc (0, 0, 0) par rapport au centre ?
        for (int dy = -2; dy <= 2; dy++) {
            int faux = 0, trop = 0;
            List<String> ex = new ArrayList<>();
            for (var e : m.entrySet()) {
                P p = e.getKey();
                Block b = o.clone().add(p.x, p.y + dy, p.z).getBlock();
                if (b.getBlockData().equals(e.getValue())) continue;
                if (b.getType() == Material.CACTUS && e.getValue().getMaterial() == Material.CACTUS) continue;      // un cactus pousse
                faux++;
                if (ex.size() < 6) ex.add(p + " " + e.getValue().getAsString(true) + " -> " + b.getBlockData().getAsString(true));
            }
            if (faux > m.size() / 4) continue;
            for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) for (int y = -25; y <= 20; y++)
                if (!m.containsKey(new P(x, y, z)) && !o.clone().add(x, y + dy, z).getBlock().isEmpty()) trop++;
            s.sendMessage("COMPARE " + f.getName() + " sol=centre" + (dy >= 0 ? "+" : "") + dy + " differents=" + faux + " en-trop=" + trop + " biome=" + o.getBlock().getBiome().getKey() + " taille=" + ile.getIslandSize() + " " + ex);
            return;
        }
        s.sendMessage("COMPARE " + f.getName() + " : ile introuvable autour du centre " + o);
    }
}
