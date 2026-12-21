help:
    just --list

bootstrap:
    python3 bootstrap-cello.py
    python3 bootstrap-ibiosim.py

test-cello:
    java --add-opens java.base/java.lang=ALL-UNNAMED \
        --add-opens java.base/java.util=ALL-UNNAMED \
        -classpath lib/mvel2-2.6.0.Final.jar:lib/cello2.jar \
        org.cellocad.v2.DNACompiler.runtime.Main \
        -inputNetlist files/and.v \
        -userConstraintsFile files/Eco1C1G1T1.UCF.json \
        -inputSensorFile files/Eco1C1G1T1.input.json \
        -outputDeviceFile files/Eco1C1G1T1.output.json \
        -pythonEnv python \
        -outputDir output