# Lot 5 : le village provisoire de Brumebourg, sa brume et sa protection. Lu par deploy.sh.
LIBELLE="Lot 5, hub provisoire : monde hub_brumebourg, datapack de la brume, protection WorldGuard"
EXIGE=(Glyphara WorldGuard Nexo)

reglages() {        # rien a changer : seulement un controle, avant la premiere ecriture
    grep -qx 'level-name=spawn' "$V/server.properties" || stop "le monde principal ne s'appelle pas spawn : la brume irait au mauvais endroit."
    echo "  monde principal : spawn"
}
