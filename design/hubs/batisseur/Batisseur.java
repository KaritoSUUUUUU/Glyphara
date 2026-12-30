import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import net.kyori.adventure.text.Component;

/**
 * Pose un hub, bloc par bloc, dans un monde neuf. Sert une fois, sur un Paper jetable, pour fabriquer le monde d'un lot :
 *   1. python3 design/hubs/brumebourg.py <dossier>                          ecrit brumebourg.txt
 *   2. datapack design/hubs/brume dans <monde principal>/datapacks/, avant le demarrage (le biome y est)
 *   3. en console : batir hub_brumebourg <dossier>/brumebourg.txt 80        puis arreter le serveur
 *   4. le lot ne prend que level.dat et region/*.mca
 */
public final class Batisseur extends JavaPlugin {
    /** Troncons batis autour de l'origine : le village tient dedans. */
    private static final int RAYON = 4;

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (a.length != 3) return false;
        if (Bukkit.getWorld(a[0]) != null || Path.of(a[0]).toFile().exists()) {
            s.sendMessage("Le monde " + a[0] + " existe deja : rien n'a ete touche.");
            return true;
        }
        try {
            batir(a[0], Files.readAllLines(Path.of(a[1])), Integer.parseInt(a[2]));
        } catch (Exception e) {
            getLogger().log(java.util.logging.Level.SEVERE, "echec", e);
        }
        return true;
    }

    private void batir(String nom, List<String> lignes, int base) {
        Biome biome = Registry.BIOME.get(new NamespacedKey("glyphara", nom.replace("hub_", "")));
        if (biome == null) throw new IllegalStateException("biome absent : le datapack « brume » n'est pas charge");
        World w = new WorldCreator(nom).generator(new ChunkGenerator() { }).generateStructures(false).createWorld();
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_FIRE_TICK, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        for (int x = -RAYON; x < RAYON; x++) for (int z = -RAYON; z < RAYON; z++) {
            w.getChunkAt(x, z).addPluginChunkTicket(this);
            for (int bx = 0; bx < 16; bx += 4) for (int bz = 0; bz < 16; bz += 4) for (int y = w.getMinHeight(); y < w.getMaxHeight(); y += 4) w.setBiome(x * 16 + bx, y, z * 16 + bz, biome);
        }
        Map<String, BlockData> etats = new HashMap<>();
        List<Block> poses = new ArrayList<>();
        for (String ligne : lignes) {       // x y z etat, puis le texte d'un panneau
            String[] c = ligne.split(" ", 5);
            Block b = w.getBlockAt(Integer.parseInt(c[0]), base + Integer.parseInt(c[1]), Integer.parseInt(c[2]));
            b.setBlockData(etats.computeIfAbsent(c[3], k -> Bukkit.createBlockData("minecraft:" + k)), false);
            poses.add(b);
            if (c.length < 5) continue;
            Sign p = (Sign) b.getState();
            for (Side cote : Side.values()) {
                p.getSide(cote).line(1, Component.text(c[4]));
                p.getSide(cote).setColor(DyeColor.WHITE);
                p.getSide(cote).setGlowingText(true);
            }
            p.setWaxed(true);
            p.update(true, false);
        }
        long faux = poses.stream().filter(b -> !b.getBlockData().isSupported(b)).peek(b -> getLogger().warning("ne tient pas : " + b.getBlockData().getAsString() + " " + b.getLocation().toVector())).count();
        w.setSpawnLocation(new Location(w, 4, base + 1, 3));
        w.save(true);
        getLogger().info(nom + " : " + poses.size() + " blocs, " + faux + " ne tiennent pas, " + w.getEntityCount() + " entites");
    }
}
