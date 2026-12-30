package fr.glyphara.donnees;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Base SQLite du plugin. Tout passe par un seul fil, dans l'ordre des demandes : un joueur qui revient juste apres etre parti relit bien
 * ce que son depart vient d'ecrire. Les compteurs s'ecrivent en gains (total = total + n), jamais en totaux.
 */
public final class Donnees implements AutoCloseable {
    /**
     * Ne change que si une version plus ancienne du plugin ne peut plus lire la base : elle refuserait alors de demarrer, et le retour
     * arriere automatique avec elle. Une table de plus n'est pas une raison.
     */
    private static final int VERSION = 1;
    private final Connection base;
    private final ZoneId zone;
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> new Thread(r, "Glyphara-donnees"));

    public Donnees(File fichier, ZoneId zone) throws SQLException {
        this.zone = zone;
        base = DriverManager.getConnection("jdbc:sqlite:" + fichier.getPath());
        try (Statement s = base.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("PRAGMA synchronous=NORMAL");
            s.execute("PRAGMA busy_timeout=5000");
            int v;
            try (ResultSet r = s.executeQuery("PRAGMA user_version")) {
                v = r.next() ? r.getInt(1) : 0;
            }
            if (v > VERSION) throw new SQLException("base ecrite par une version plus recente du plugin (" + v + " > " + VERSION + ")");
            s.execute("CREATE TABLE IF NOT EXISTS joueurs (uuid TEXT PRIMARY KEY, nom TEXT NOT NULL, premiere INTEGER NOT NULL, premier_jour INTEGER NOT NULL, "
                    + "derniere INTEGER NOT NULL, en_coffre INTEGER NOT NULL DEFAULT 0, page_vue INTEGER NOT NULL DEFAULT 0, regles INTEGER NOT NULL DEFAULT 0)");
            s.execute("CREATE TABLE IF NOT EXISTS compteurs (uuid TEXT NOT NULL, cle TEXT NOT NULL, total INTEGER NOT NULL, PRIMARY KEY (uuid, cle)) WITHOUT ROWID");
            s.execute("CREATE TABLE IF NOT EXISTS etapes (uuid TEXT NOT NULL, etape TEXT NOT NULL, moment INTEGER NOT NULL, PRIMARY KEY (uuid, etape)) WITHOUT ROWID");
            s.execute("CREATE TABLE IF NOT EXISTS sessions (id INTEGER PRIMARY KEY, uuid TEXT NOT NULL, jour INTEGER NOT NULL, debut INTEGER NOT NULL, fin INTEGER NOT NULL)");
            s.execute("CREATE INDEX IF NOT EXISTS sessions_joueur ON sessions (uuid, jour)");
            s.execute("CREATE TABLE IF NOT EXISTS iles (uuid TEXT PRIMARY KEY, palier INTEGER NOT NULL, semaine INTEGER NOT NULL, lundi INTEGER NOT NULL, record INTEGER NOT NULL, compte INTEGER NOT NULL) WITHOUT ROWID");
            s.execute("PRAGMA user_version=" + VERSION);
        } catch (SQLException e) {
            fil.shutdown();
            base.close();
            throw e;
        }
        base.setAutoCommit(false);
    }

    private interface Travail<T> {
        T faire() throws SQLException;
    }

    private <T> CompletableFuture<T> demander(Travail<T> t) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                T r = t.faire();
                base.commit();
                return r;
            } catch (SQLException | RuntimeException e) {
                try {
                    base.rollback();
                } catch (SQLException ignore) {
                    e.addSuppressed(ignore);
                }
                throw new CompletionException(e);
            }
        }, fil);
    }

    private int executer(String sql, Object... v) throws SQLException {
        try (PreparedStatement p = base.prepareStatement(sql)) {
            for (int i = 0; i < v.length; i++) p.setObject(i + 1, v[i]);
            return p.executeUpdate();
        }
    }

    long jour(long moment) {
        return Instant.ofEpochMilli(moment).atZone(zone).toLocalDate().toEpochDay();
    }

    /** Un joueur arrive : sa fiche est lue, ou creee, et sa session commence. */
    public CompletableFuture<Joueur> arriver(UUID uuid, String nom, long moment) {
        return demander(() -> {
            String u = uuid.toString();
            boolean nouveau = executer("INSERT OR IGNORE INTO joueurs (uuid, nom, premiere, premier_jour, derniere) VALUES (?, ?, ?, ?, ?)",
                    u, nom, moment, jour(moment), moment) == 1;
            long session;
            executer("INSERT INTO sessions (uuid, jour, debut, fin) VALUES (?, ?, ?, ?)", u, jour(moment), moment, moment);
            try (Statement s = base.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                r.next();
                session = r.getLong(1);
            }
            Joueur j;
            try (PreparedStatement p = base.prepareStatement("SELECT en_coffre, page_vue, regles FROM joueurs WHERE uuid = ?")) {
                p.setString(1, u);
                try (ResultSet r = p.executeQuery()) {
                    r.next();
                    j = new Joueur(uuid, nom, session, nouveau, r.getInt(1) == 1, r.getInt(2) == 1, r.getInt(3));
                }
            }
            j.totaux.putAll(compteurs(u));
            try (PreparedStatement p = base.prepareStatement("SELECT etape FROM etapes WHERE uuid = ?")) {
                p.setString(1, u);
                try (ResultSet r = p.executeQuery()) {
                    while (r.next()) j.etapes.add(r.getString(1));
                }
            }
            return j;
        });
    }

    private Map<String, Long> compteurs(String uuid) throws SQLException {
        Map<String, Long> m = new LinkedHashMap<>();
        try (PreparedStatement p = base.prepareStatement("SELECT cle, total FROM compteurs WHERE uuid = ? ORDER BY cle")) {
            p.setString(1, uuid);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) m.put(r.getString(1), r.getLong(2));
            }
        }
        return m;
    }

    /** Ecrit tout le paquet, ou rien. */
    public CompletableFuture<Void> ecrire(Collection<Joueur.Ecriture> paquet) {
        return demander(() -> {
            for (Joueur.Ecriture e : paquet) {
                String u = e.uuid().toString();
                executer("UPDATE joueurs SET nom = ?, derniere = ?, en_coffre = ?, page_vue = ?, regles = ? WHERE uuid = ?",
                        e.nom(), e.moment(), e.enCoffre() ? 1 : 0, e.pageVue() ? 1 : 0, e.regles(), u);
                executer("UPDATE sessions SET fin = ? WHERE id = ?", e.moment(), e.session());
                for (String etape : e.oubliees()) executer("DELETE FROM etapes WHERE uuid = ? AND etape = ?", u, etape);
                for (String etape : e.etapes()) executer("INSERT OR IGNORE INTO etapes VALUES (?, ?, ?)", u, etape, e.moment());
                try (PreparedStatement p = base.prepareStatement("INSERT INTO compteurs VALUES (?, ?, ?) ON CONFLICT (uuid, cle) DO UPDATE SET total = total + excluded.total")) {
                    for (var g : e.gains().entrySet()) {
                        p.setString(1, u);
                        p.setString(2, g.getKey());
                        p.setLong(3, g.getValue());
                        p.addBatch();
                    }
                    p.executeBatch();
                }
            }
            return null;
        });
    }

    /** Toutes les iles connues. */
    public CompletableFuture<Map<UUID, FicheIle>> iles() {
        return demander(() -> {
            Map<UUID, FicheIle> m = new java.util.HashMap<>();
            try (Statement s = base.createStatement(); ResultSet r = s.executeQuery("SELECT uuid, palier, semaine, lundi, record, compte FROM iles")) {
                while (r.next()) {
                    UUID u = UUID.fromString(r.getString(1));
                    m.put(u, new FicheIle(u, r.getInt(2), r.getLong(3), r.getInt(4), r.getInt(5), r.getInt(6)));
                }
            }
            return m;
        });
    }

    public CompletableFuture<Void> ecrireIles(Collection<FicheIle> l) {
        return demander(() -> {
            for (FicheIle f : l) executer("INSERT OR REPLACE INTO iles VALUES (?, ?, ?, ?, ?, ?)", f.ile().toString(), f.palier(), f.semaine(), f.lundi(), f.record(), f.compte());
            return null;
        });
    }

    /** L'ile n'existe plus. */
    public CompletableFuture<Void> oublierIle(UUID ile) {
        return demander(() -> {
            executer("DELETE FROM iles WHERE uuid = ?", ile.toString());
            return null;
        });
    }

    /** Compteurs d'un joueur, connecte ou non, d'apres son nom ; null s'il est inconnu. */
    public CompletableFuture<Map<String, Long>> compteursDe(String nom) {
        return demander(() -> {
            try (PreparedStatement p = base.prepareStatement("SELECT uuid FROM joueurs WHERE nom = ? COLLATE NOCASE ORDER BY derniere DESC LIMIT 1")) {
                p.setString(1, nom);
                try (ResultSet r = p.executeQuery()) {
                    return r.next() ? compteurs(r.getString(1)) : null;
                }
            }
        });
    }

    /** Retour apres n jours : parmi les joueurs arrives il y a au moins n jours, ceux revenus n jours apres leur arrivee ou plus tard. */
    public record Retour(int jours, int joueurs, int revenus) { }

    public record Mesure(int joueurs, int actifs7, long minutesMoyennes, List<Retour> retours, Map<String, Integer> etapes) { }

    public CompletableFuture<Mesure> mesurer(long moment) {
        return demander(() -> {
            long auj = jour(moment);
            List<Retour> retours = new ArrayList<>();
            for (int n : new int[] {1, 7, 30}) {
                retours.add(new Retour(n, (int) nombre("SELECT COUNT(*) FROM joueurs WHERE premier_jour <= ?", auj - n),
                        (int) nombre("SELECT COUNT(*) FROM joueurs j WHERE premier_jour <= ? AND EXISTS (SELECT 1 FROM sessions s WHERE s.uuid = j.uuid AND s.jour >= j.premier_jour + ?)",
                                auj - n, n)));
            }
            Map<String, Integer> etapes = new LinkedHashMap<>();
            try (Statement s = base.createStatement(); ResultSet r = s.executeQuery("SELECT etape, COUNT(*) FROM etapes GROUP BY etape")) {
                while (r.next()) etapes.put(r.getString(1), r.getInt(2));
            }
            return new Mesure((int) nombre("SELECT COUNT(*) FROM joueurs"), (int) nombre("SELECT COUNT(DISTINCT uuid) FROM sessions WHERE jour > ?", auj - 7),
                    nombre("SELECT COALESCE(AVG(fin - debut), 0) / 60000 FROM sessions WHERE fin > debut"), retours, etapes);
        });
    }

    private long nombre(String sql, Object... v) throws SQLException {
        try (PreparedStatement p = base.prepareStatement(sql)) {
            for (int i = 0; i < v.length; i++) p.setObject(i + 1, v[i]);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getLong(1) : 0;
            }
        }
    }

    /** Attend la fin des ecritures en cours, puis ferme. */
    @Override
    public void close() throws SQLException {
        fil.shutdown();
        try {
            if (!fil.awaitTermination(20, TimeUnit.SECONDS)) throw new SQLException("ecritures encore en cours apres 20 secondes");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        base.close();
    }
}
