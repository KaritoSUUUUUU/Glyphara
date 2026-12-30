package fr.glyphara.iles;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Deux reglages d'origine de SuperiorSkyblock2 creent de l'argent hors de notre economie : ses missions (jusqu'a $1 000 000, et des niveaux de generateur
 * qui ignorent les paliers) et les interets de la banque (10 % par jour). Le lot5b-securite les coupe ; ce controle previent s'ils reviennent.
 */
public final class ArgentGratuit {
    private ArgentGratuit() { }

    /** @param modules le dossier modules de SuperiorSkyblock2. Sans fichier, il prend ses valeurs d'origine : actif. */
    public static List<String> ouverts(File modules) {
        List<String> r = new ArrayList<>();
        if (actif(modules, "missions", "enabled")) r.add("Les missions d'origine de SuperiorSkyblock2 sont actives : elles donnent de l'argent et des niveaux de generateur. Deploie le lot5b-securite.");
        if (actif(modules, "bank", "enabled") && actif(modules, "bank", "bank-interest.enabled")) r.add("La banque des iles verse des interets chaque jour. Deploie le lot5b-securite.");
        return r;
    }

    private static boolean actif(File modules, String module, String cle) {
        return YamlConfiguration.loadConfiguration(new File(modules, module + "/config.yml")).getBoolean(cle, true);
    }
}
