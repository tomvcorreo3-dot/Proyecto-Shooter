#!/bin/sh
# Compila la lógica sin Android y ejecuta las pruebas.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
SRC=app/src/main/java/com/vertex/shooter
javac -encoding UTF-8 -d "$OUT" \
  $SRC/core/*.java $SRC/physics/*.java $SRC/combat/*.java $SRC/audio/Synth.java $SRC/ui/HudState.java $SRC/ui/Painter.java $SRC/ui/HudRenderer.java $SRC/graphics/Mat4.java $SRC/graphics/Mesh.java $SRC/graphics/IndexedMesh.java $SRC/graphics/Textures.java $SRC/graphics/ArenaMesh.java $SRC/graphics/GroundShade.java $SRC/graphics/SoldierRig.java $SRC/graphics/Models.java $SRC/graphics/GunAsset.java $SRC/graphics/Scene.java $SRC/graphics/Shaders.java $SRC/levels/*.java $SRC/ai/*.java $SRC/player/*.java \
  $SRC/weapons/*.java $SRC/systems/*.java $SRC/optimization/*.java \
  $SRC/controls/*.java tests/CoreTest.java
java -cp "$OUT" CoreTest
