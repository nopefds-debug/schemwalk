Schematic Walk (Fabric, Minecraft 1.21.11, needs Fabric API)

BUILD (GitHub, no tools needed)
1. Make a new GitHub repo and upload everything in this folder, including the hidden .github folder.
   If .github does not upload, create the file .github/workflows/build.yml on GitHub and paste it in.
2. Open the Actions tab, wait for "build", download schemwalk-jar.
3. Put schemwalk-1.0.0.jar (not a -sources jar) and Fabric API in %appdata%\.minecraft\mods

USE
Schematics go in .minecraft\schematics (.litematic, .schem, .nbt; old .schematic is not supported)
K  pick a schematic      J  walk mode on/off      V  fly on/off
Left click break, right click place, walk over drops to pick up, 1-9 or scroll picks a slot.
Turning walk mode off hides the build so your real body can't stand on it.
