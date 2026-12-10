#!/usr/bin/env bash
# Fabrique pc/build/discipline-pc.jar (programme + moteur Android compilé tel quel + org.json)
# et pc/build/discipline-firefox.zip (l'extension, à faire signer par Mozilla).
set -e
cd "$(dirname "$0")"
JDK="${JAVA_HOME:-C:/Users/user/android-outils/jdk-17.0.20.1+1}"
A=../android/app/src/main/java/fr/discipline/app
# Le moteur du téléphone, sans une ligne de changée : le PC n'en a pas d'autre.
MOTEUR="Moteur Limite Condition Periode Cibles Sites Journal Donnees Horloge"
SOURCES=$(find src -name '*.java')
for f in $MOTEUR; do SOURCES="$SOURCES $A/$f.java"; done
rm -rf build && mkdir -p build/classes
"$JDK/bin/javac" -encoding UTF-8 -nowarn --release 17 -d build/classes -cp lib/json-20240303.jar $SOURCES
(cd build/classes && "$JDK/bin/jar" xf ../../lib/json-20240303.jar org && rm -rf META-INF)
printf 'Main-Class: fr.discipline.app.Pc\n' > build/manifeste.txt
"$JDK/bin/jar" cfm build/discipline-pc.jar build/manifeste.txt -C build/classes .
"$JDK/bin/jar" cfM build/discipline-firefox.zip -C firefox .
echo "build/discipline-pc.jar et build/discipline-firefox.zip prêts"
