package fr.glyphara.compteurs;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;

/** Quels blocs ont ete poses a la main. Garde dans les donnees du chunk : l'information suit le monde, sauvegardes comprises. */
final class BlocsPoses {
    private record Ou(UUID monde, long chunk) { }

    private final NamespacedKey cle;
    private final Map<Ou, Set<Integer>> memoire = new HashMap<>();
    private final Set<Ou> modifies = new HashSet<>();

    BlocsPoses(NamespacedKey cle) {
        this.cle = cle;
    }

    static int position(int x, int y, int z) {
        return (y + 2048) << 8 | (x & 15) << 4 | z & 15;
    }

    private static Ou ou(Chunk c) {
        return new Ou(c.getWorld().getUID(), c.getChunkKey());
    }

    private Set<Integer> dans(Chunk c) {
        return memoire.computeIfAbsent(ou(c), k -> {
            Set<Integer> s = new HashSet<>();
            int[] lu = c.getPersistentDataContainer().get(cle, PersistentDataType.INTEGER_ARRAY);
            if (lu != null) for (int i : lu) s.add(i);
            return s;
        });
    }

    boolean contient(Block b) {
        return dans(b.getChunk()).contains(position(b.getX(), b.getY(), b.getZ()));
    }

    void poser(Block b) {
        if (dans(b.getChunk()).add(position(b.getX(), b.getY(), b.getZ()))) modifies.add(ou(b.getChunk()));
    }

    /** @return true si le bloc etait pose a la main */
    boolean retirer(Block b) {
        boolean r = dans(b.getChunk()).remove(position(b.getX(), b.getY(), b.getZ()));
        if (r) modifies.add(ou(b.getChunk()));
        return r;
    }

    void ecrire(Chunk c) {
        Ou o = ou(c);
        if (!modifies.remove(o)) return;
        Set<Integer> s = memoire.get(o);
        if (s.isEmpty()) c.getPersistentDataContainer().remove(cle);
        else c.getPersistentDataContainer().set(cle, PersistentDataType.INTEGER_ARRAY, s.stream().mapToInt(Integer::intValue).toArray());
    }

    void oublier(Chunk c) {
        ecrire(c);
        memoire.remove(ou(c));
    }

    void ecrireTout() {
        for (Ou o : Set.copyOf(modifies)) {
            var w = org.bukkit.Bukkit.getWorld(o.monde);
            int x = (int) o.chunk, z = (int) (o.chunk >> 32);
            if (w != null && w.isChunkLoaded(x, z)) ecrire(w.getChunkAt(x, z));
        }
    }
}
