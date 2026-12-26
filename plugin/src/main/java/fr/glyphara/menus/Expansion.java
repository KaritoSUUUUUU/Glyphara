package fr.glyphara.menus;

import java.util.Map;
import java.util.UUID;

import org.bukkit.OfflinePlayer;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

/** Donne a MC GUI, par PlaceholderAPI, les valeurs preparees a l'ouverture de la page. Rien n'est calcule ici. */
final class Expansion extends PlaceholderExpansion {
    private final String version;
    private final Map<UUID, Map<String, String>> valeurs;

    Expansion(String version, Map<UUID, Map<String, String>> valeurs) {
        this.version = version;
        this.valeurs = valeurs;
    }

    @Override
    public String getIdentifier() {
        return "glyphara";
    }

    @Override
    public String getAuthor() {
        return "Glyphara";
    }

    @Override
    public String getVersion() {
        return version;
    }

    /** Survit a /papi reload. */
    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer p, String cle) {
        return p == null ? "" : valeurs.getOrDefault(p.getUniqueId(), Map.of()).getOrDefault(cle, "");
    }
}
