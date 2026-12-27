help:
    just --list

bootstrap:
    python3 bootstrap-cello.py
    python3 bootstrap-ibiosim.py

bootstrap-apt:
    sudo apt install -y default-jdk maven yosys yosys-dev verilator sbt bison flex swig libxml2-dev python-is-python3 python3 python3-numpy python3-matplotlib autoconf

test-cello1:
    python3 bootstrap-cello1.py
    cd cello1 && mvn -q -DskipTests=true -PCelloMain -Dexec.args="-verilog demo/demo_verilog.v -eugene false -plasmid false -nA 1 -output_directory ../output/cello1/" test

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

run project:
    sbt '{{ project }}/run'

test project:
    sbt '{{ project }}/test'
