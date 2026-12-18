# Lot 0 : socle technique de Glyphara (plugins de base, spawn vide protege, SuperiorSkyblock2). Lu par deploy.sh.
LIBELLE="Lot 0, socle (SuperiorSkyblock2 2026.3, 7 plugins de base, spawn vide)"
EXIGE=(Nexo ModelEngine)

reglages() {
    local r
    propriete level-name spawn
    propriete level-type 'minecraft\:flat'
    propriete generator-settings '{"layers"\:[],"biome"\:"minecraft\:the_void","structure_overrides"\:[]}'
    propriete generate-structures false
    propriete spawn-protection 0        # WorldGuard protege tout le monde spawn
    for r in noteblock tripwire chorus-plant; do    # conseille par Nexo au demarrage
        valeur config/paper-global.yml "block-updates.disable-$r-updates" false true
    done
}
