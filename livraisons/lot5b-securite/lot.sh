# Securite n° 1 : ferme deux sources d'argent sans travail, laissees ouvertes par les reglages d'origine de SuperiorSkyblock2. Lu par deploy.sh.
LIBELLE="Securite n° 1 : missions d'origine et interets de la banque coupes"
EXIGE=(SuperiorSkyblock2 LuckPerms)

reglages() {
    local m=plugins/SuperiorSkyblock2/modules
    valeur "$m/missions/config.yml" enabled true false              # Miner I : 64 blocs mines, $1 000 et un niveau de generateur offert
    valeur "$m/bank/config.yml" bank-interest.enabled true false    # 10 % par jour, sans plafond
}
