# Lot 1 : le plugin Glyphara, les 3 iles de depart, le tutoriel, les regles et /menus. Lu par deploy.sh.
LIBELLE="Lot 1, plugin Glyphara 1.0.0 : iles de depart, menus, tutoriel, regles, compteurs"
EXIGE=(Nexo SuperiorSkyblock2 LuckPerms MCGUI)
# Menu de creation d'ile d'origine de SuperiorSkyblock2 2026.3
REMPLACE=("231c21001537d4ee3c4046eb08c84ca333e31a04975bd0d1d93e938ad9a808a1  plugins/SuperiorSkyblock2/menus/island-creation.yml")
# Pages de demonstration de MC GUI 0.9.1. Il ne les recopie que si le dossier pages n'existe pas : elles ne reviendront pas.
RETIRE=(
    "8924d25134ffb91639439ddcbb1a1a0264cd86d8c20e043712394e8b8dd8f684  plugins/MCGUI/pages/lantern.html"
    "38da846cd84c9f7c1094db489f132800a4fb64243b8237d861c7945d8478d2c5  plugins/MCGUI/pages/menu.html"
    "1e2eb8943c74a6d6e64faa9d96914641459a3568a27446ba2260fbd826e7542e  plugins/MCGUI/pages/minecraft.css"
    "cbe9f5d602481853690d07b7c401f103e937bf0937b0f4cf736e0ece38d0eeb2  plugins/MCGUI/pages/profile.html"
    "c12ac3c29582a1aa88ab35b7d084139c212664376f6673da65dc2b716d5986f4  plugins/MCGUI/pages/quests.html"
    "d3984b42fb73c764ba9ad18467766686b61c5f6dcc1f9078a621390517acc4a9  plugins/MCGUI/pages/rules.html"
    "f452de87fec19c24fe3dd05bd320e55051e7057351998f1fe585e533b5374e4d  plugins/MCGUI/pages/shop.html"
)

reglages() {
    local ssb=plugins/SuperiorSkyblock2/config.yml
    valeur $ssb default-values.island-size 20 25                    # rayon : 51 x 51 blocs au depart
    valeur $ssb island-names.required-for-creation true false       # /is suffit, sans nom a donner
    valeur $ssb schematic-name-argument true false                  # le choix se fait dans le menu
    valeur plugins/MCGUI/config.yml views.shaders-notice \
        "Ce menu ne s'affiche pas avec des shaders. Désactive-les (Iris : touche K ; OptiFine : Options vidéo, Shaders, OFF), puis rouvre-le." \
        "\"Cette page ne s'affiche pas avec un shader. Accroupis-toi pour sortir, puis tape /menus coffre : tes menus s'ouvriront en coffre.\""
}
