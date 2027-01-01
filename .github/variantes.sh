#!/bin/bash
# Compila variantes sin resolución automática para comparar el coste real de cada cosa.
set -e
G=app/src/main/java/com/vertex/shooter
sed -i 's/MIN = 0.7f/MIN = 1f/' $G/optimization/ResolutionScaler.java
cp $G/graphics/Shaders.java /tmp/nuevo.java
build() { gradle -q :app:assembleRelease; cp app/build/outputs/apk/release/app-release.apk $1.apk; }
build v06
cp .github/opt-Shaders.java $G/graphics/Shaders.java; build opt
sed -i 's/true,    true,   true,    1024)/true,    true,   true,    0)/' $G/optimization/QualityProfile.java; build optsinsombra
sed -i 's/return c \* (1.0 - dot(q, q) \* 0.26);/return c;/; s/c = clamp(mix(vec3(dot/\/\/ c = clamp(mix(vec3(dot/; s/c = mix(c, c \* c \* (3.0/\/\/ c = mix(c, c * c * (3.0/' $G/graphics/Shaders.java
sed -i 's/fragColor = vec4(grade(color), 1.0);/fragColor = vec4(color, 1.0);/' $G/graphics/Shaders.java; build optsincolor
