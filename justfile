help:
    just --list

bootstrap:
    python3 bootstrap-cello.py
    python3 bootstrap-ibiosim.py

bootstrap-apt:
    sudo apt install -y default-jdk maven yosys yosys-dev verilator sbt bison flex swig libxml2-dev python-is-python3 python3 python3-numpy python3-matplotlib autoconf

cello in:
    docker run --rm -i \
        -v .:/root/input \
        -t cidarlab/cello-dnacompiler:latest \
        java -classpath /root/app.jar org.cellocad.v2.DNACompiler.runtime.Main \
        -inputNetlist /root/input/{{in}} \
        -userConstraintsFile /root/input/files/Eco1C1G1T1.UCF.json \
        -inputSensorFile /root/input/files/Eco1C1G1T1.input.json \
        -outputDeviceFile /root/input/files/Eco1C1G1T1.output.json \
        -pythonEnv python \
        -outputDir output

run project:
    sbt '{{ project }}/run'

dbg project:
    sbt --debug -Dchiselcello.debug=true '{{ project }}/run'

test project:
    sbt '{{ project }}/test'
