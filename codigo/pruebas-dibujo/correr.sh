#!/bin/bash
# Dibuja el widget con Java normal (sin Android) y deja las imágenes en /tmp/wg-*.png. Antes: gradle testReleaseUnitTest
cd "$(dirname "$0")/../app"
L=$(find ~/.gradle -name 'junit-4.13.2.jar' -o -name 'hamcrest-core-1.3.jar' -o -name 'json-20240303.jar' | tr '\n' ':')
K=$(find build/intermediates/javac/release build/intermediates/javac/releaseUnitTest -type d -name classes | tr '\n' ':'); R=$(find build/intermediates -name R.jar | grep -i release | head -1)
C=/tmp/wgc; rm -rf $C; mkdir -p $C; P="$C:$K$L$R:src/test/resources:$HOME/sdk/platforms/android-35/android.jar"
javac -encoding UTF-8 -nowarn -d $C -cp "$P" ../pruebas-dibujo/DibujoTest.java 2>&1 | grep -A3 error
java -Djava.awt.headless=true -cp "$P" org.junit.runner.JUnitCore app.marycielo.rapanui.DibujoTest 2>&1 | grep -v Picked | head -14
